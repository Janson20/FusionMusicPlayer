"""音乐库控制器：歌单 / 我喜欢 / 历史 / 本地音乐。"""

from __future__ import annotations

import concurrent.futures
import hashlib
import logging
import os
import threading
from typing import Dict, List

from PySide6.QtCore import QObject, Property, Signal, Slot

from .. import paths
from ..core import localmatch, playlist_files, trackmatch
from ..core.models import UNMATCHED_SOURCE, Track, TrackListModel
from ..core.resolver import AUDIO_EXTENSIONS, resolve_local_metadata, scan_local_folder
from ..core.store import (
    FAVORITES_ID,
    HISTORY_ID,
    SORT_LABELS,
    Library,
    name_sort_key,
)
from ..core.trackutil import as_track
# 文件夹选择器给的 URL 与手输路径的归一在 paths 里（下载目录也用它）
from ..paths import normalize_folder

logger = logging.getLogger(__name__)


def _placeholder_track(row) -> Track:
    """把「没匹配到」的一行保留成占位曲目。

    歌名 / 歌手 / 时长照原样留着：用户右键「重新匹配」时还要靠它们再搜一次；
    uid 用内容摘要而不是留空 —— 几百条未匹配曲目共用同一个 uid 的话，去重、
    收藏与播放队列全会串在一起。
    """
    digest = hashlib.sha1(
        f"{row.name}|{row.singer}|{row.interval}|{row.album}".encode("utf-8", "ignore")
    ).hexdigest()[:16]
    return Track(
        source=UNMATCHED_SOURCE,
        songmid=digest,
        name=str(row.name or "未匹配曲目"),
        singer=str(row.singer or ""),
        album=str(row.album or ""),
        interval=int(row.interval or 0),
        missing=True,
    )


def _match_one(netease, track: Track) -> bool:
    """工作线程里跑的一次匹配（网易云搜索 + 歌名/时长核对）。"""
    try:
        info = netease.search_song_match(track.name, track.singer, track.interval)
    except Exception as e:
        logger.debug("在线匹配失败「%s」: %s", track.name, e)
        return False
    return localmatch.apply_match(track, info)


class _Emitter(QObject):
    scanProgress = Signal(object)
    scanDone = Signal(object)
    remoteTracks = Signal(object)
    #: 歌单导入：进度 / 一批已解析好的曲目 / 结束汇总
    importProgress = Signal(object)
    importBatch = Signal(object)
    importDone = Signal(object)
    #: 占位曲目重新匹配成功（playlist_id, 旧 uid, 新曲目）
    rematchDone = Signal(str, str, object)


class LibraryController(QObject):
    """统一暴露本地音乐数据给 QML。"""

    playlistsChanged = Signal()
    tracksChanged = Signal()
    favoritesChanged = Signal()
    historyChanged = Signal()
    localChanged = Signal()
    scanningChanged = Signal()
    remoteChanged = Signal()
    importingChanged = Signal()
    message = Signal(str)
    errorOccurred = Signal(str)
    selectionChanged = Signal()

    REMOTE_PREFIX = "wy:"

    def __init__(self, config, library: Library, parent=None):
        super().__init__(parent)
        self._config = config
        self._library = library
        self._emitter = _Emitter(self)
        self._emitter.scanDone.connect(self._on_scan_done)
        self._emitter.scanProgress.connect(self._on_scan_progress)
        self._emitter.remoteTracks.connect(self._on_remote_tracks)
        self._emitter.importProgress.connect(self._on_import_progress)
        self._emitter.importBatch.connect(self._on_import_batch)
        self._emitter.importDone.connect(self._on_import_done)
        self._emitter.rematchDone.connect(self._on_rematch_done)

        self._tracks_model = TrackListModel()
        self._favorites_model = TrackListModel()
        self._history_model = TrackListModel()
        self._local_model = TrackListModel()

        self._selected_id: str = ""
        self._selected_name: str = ""
        self._scanning = False
        self._scan_total = 0
        self._scan_done = 0
        self._scan_phase = ""

        # 歌单导入（工作线程只做解析与联网匹配，落盘一律回主线程）
        self._importing = False
        self._import_phase = ""
        self._import_total = 0
        self._import_done = 0
        self._import_matched = 0
        self._import_missing = 0
        self._import_playlist_id = ""
        self._import_cancel = threading.Event()

        # 网易云歌单（内存态，不落盘）
        self._remote: List[Dict] = []
        self._remote_subscribed: List[Dict] = []
        self._remote_cache: Dict[str, List[Track]] = {}
        self._remote_loading = False

        self._library.add_listener(self._on_library_event)
        self.refresh_all()

    # ── 属性 ────────────────────────────────────────────────

    @Property(QObject, constant=True)
    def tracksModel(self):  # noqa: N802
        return self._tracks_model

    @Property(QObject, constant=True)
    def favoritesModel(self):  # noqa: N802
        return self._favorites_model

    @Property(QObject, constant=True)
    def historyModel(self):  # noqa: N802
        return self._history_model

    @Property(QObject, constant=True)
    def localModel(self):  # noqa: N802
        return self._local_model

    @Property("QVariantList", notify=playlistsChanged)
    def playlists(self):  # noqa: N802
        out = [
            {
                "id": FAVORITES_ID,
                "name": "我喜欢的音乐",
                "count": self._favorites_model.length(),
                "system": True,
                "icon": "Heart",
            },
            {
                "id": HISTORY_ID,
                "name": "最近播放",
                "count": self._history_model.length(),
                "system": True,
                "icon": "History",
            },
            {
                "id": "__local__",
                "name": "本地音乐",
                "count": self._local_model.length(),
                "system": True,
                "icon": "Folder",
            },
        ]
        for pl in self._library.playlists():
            out.append(
                {
                    "id": pl.id,
                    "name": pl.name,
                    "count": pl.count,
                    "system": False,
                    "icon": "List",
                }
            )
        return out

    @Property(str, notify=selectionChanged)
    def selectedId(self) -> str:  # noqa: N802
        return self._selected_id

    @Property(str, notify=selectionChanged)
    def selectedName(self) -> str:  # noqa: N802
        if self._selected_name:
            return self._selected_name
        for p in self.playlists:
            if p["id"] == self._selected_id:
                return str(p["name"])
        return ""

    @Property(bool, notify=selectionChanged)
    def selectedIsRemote(self) -> bool:  # noqa: N802
        return self._selected_id.startswith(self.REMOTE_PREFIX)

    @Property(bool, notify=remoteChanged)
    def remoteLoading(self) -> bool:  # noqa: N802
        return self._remote_loading

    @Property("QVariantList", notify=remoteChanged)
    def remotePlaylists(self):  # noqa: N802
        """登录用户创建的网易云歌单（含「我喜欢的音乐」）。"""
        return list(self._remote)

    @Property("QVariantList", notify=remoteChanged)
    def remoteSubscribedPlaylists(self):  # noqa: N802
        """登录用户收藏（订阅）的网易云歌单。"""
        return list(self._remote_subscribed)

    @Property(int, notify=tracksChanged)
    def selectedCount(self) -> int:  # noqa: N802
        # 注意 notify 用 tracksChanged 而不是 selectionChanged：
        # 网易云歌单是异步拉取的，曲目到达时只会触发 tracksChanged
        return self._tracks_model.length()

    @Property(bool, notify=scanningChanged)
    def scanning(self) -> bool:
        return self._scanning

    @Property(int, notify=scanningChanged)
    def scanProgress(self) -> int:  # noqa: N802
        if not self._scan_total:
            return 0
        return int(self._scan_done * 100 / self._scan_total)

    @Property(str, notify=scanningChanged)
    def scanPhase(self) -> str:  # noqa: N802
        """当前扫描阶段（``扫描文件`` / ``匹配封面与歌词``），进度条按阶段各自算。"""
        return self._scan_phase

    @Property(str, notify=scanningChanged)
    def scanDetail(self) -> str:  # noqa: N802
        """``已处理/总数``，扫描阶段的计数比百分比更有信息量。"""
        if not self._scan_total:
            return ""
        return f"{self._scan_done}/{self._scan_total}"

    @Property("QVariantList", constant=True)
    def sortModes(self):  # noqa: N802
        return [{"id": k, "name": v} for k, v in SORT_LABELS.items()]

    @Property("QVariantList", notify=localChanged)
    def localFolders(self):  # noqa: N802
        return list(self._config.get("local.folders", []) or [])

    # ── 选中与刷新 ──────────────────────────────────────────

    @Slot(str)
    def select(self, playlist_id: str) -> None:
        playlist_id = playlist_id or ""
        if playlist_id.startswith(self.REMOTE_PREFIX):
            self.selectRemote(playlist_id[len(self.REMOTE_PREFIX):])
            return
        self._selected_id = playlist_id
        self._selected_name = ""
        self._reload_tracks()
        self.selectionChanged.emit()

    # ── 网易云歌单 ──────────────────────────────────────────

    @Slot(object, object)
    def setRemotePlaylists(self, items, subscribed_items) -> None:
        """由 AccountManager 推送登录用户创建与收藏（订阅）的歌单列表。"""
        self._remote = self._normalize_remote(items)
        self._remote_subscribed = self._normalize_remote(subscribed_items)
        # 任一歌单列表变了，缓存的曲目都可能已过期
        self._remote_cache.clear()
        self.remoteChanged.emit()

    @staticmethod
    def _normalize_remote(items) -> List[Dict]:
        out: List[Dict] = []
        for item in items or []:
            try:
                out.append(
                    {
                        "id": str(item.get("id") or ""),
                        "name": str(item.get("name") or ""),
                        "count": int(item.get("track_count") or 0),
                        "cover": str(item.get("cover_url") or ""),
                        "system": False,
                        "remote": True,
                        "icon": "Cloud",
                    }
                )
            except Exception:
                continue
        return [x for x in out if x["id"]]

    @Slot(str, str)
    def selectRemote(self, playlist_id: str, name: str = "") -> None:  # noqa: N802
        """选中某个网易云歌单，异步拉取其曲目。"""
        playlist_id = str(playlist_id or "")
        if not playlist_id:
            return
        self._selected_id = self.REMOTE_PREFIX + playlist_id
        self._selected_name = name or self._name_of_remote(playlist_id)
        self.selectionChanged.emit()

        cached = self._remote_cache.get(playlist_id)
        if cached is not None:
            self._tracks_model.set_tracks(cached)
            self.tracksChanged.emit()
            return

        self._tracks_model.clear()
        self._remote_loading = True
        self.tracksChanged.emit()
        self.remoteChanged.emit()
        threading.Thread(
            target=self._remote_worker, args=(playlist_id,), daemon=True, name="wy-playlist"
        ).start()

    def _name_of_remote(self, playlist_id: str) -> str:
        for p in self._remote + self._remote_subscribed:
            if p["id"] == playlist_id:
                return str(p["name"])
        return "网易云歌单"

    def _remote_worker(self, playlist_id: str) -> None:
        tracks: List[Track] = []
        error = ""
        try:
            from ..sources import netease

            infos = netease.playlist_tracks(playlist_id)
            tracks = [Track.from_music_info(mi) for mi in (infos or [])]
        except Exception as e:
            logger.warning("拉取网易云歌单失败 (%s): %s", playlist_id, e)
            error = str(e)
        self._emitter.remoteTracks.emit((playlist_id, tracks, error))

    @Slot(object)
    def _on_remote_tracks(self, payload) -> None:
        playlist_id, tracks, error = payload
        self._remote_loading = False
        self.remoteChanged.emit()

        if not error:
            self._remote_cache[playlist_id] = list(tracks)

        # 期间用户可能已经切走了
        if self._selected_id != self.REMOTE_PREFIX + playlist_id:
            return

        self._tracks_model.set_tracks(tracks)
        self.tracksChanged.emit()
        if error:
            self.errorOccurred.emit(f"拉取歌单失败：{error}")
        elif not tracks:
            self.message.emit("这个歌单没有可显示的歌曲")

    def _reload_tracks(self) -> None:
        pid = self._selected_id
        if pid.startswith(self.REMOTE_PREFIX):
            # 网易云歌单不在本地曲库里，不能按本地歌单 ID 去查（查不到就会把曲目清空）。
            # 播放记录、收藏、本地歌单等变化都会触发刷新；远程歌单的曲目只由
            # selectRemote / _on_remote_tracks 维护，这里保持当前模型不动。
            return
        if pid == FAVORITES_ID:
            self._tracks_model.set_tracks(self._library.favorites())
        elif pid == HISTORY_ID:
            self._tracks_model.set_tracks(self._library.history())
        elif pid == "__local__":
            self._tracks_model.set_tracks(self._library.local_tracks())
        else:
            pl = self._library.get_playlist(pid)
            self._tracks_model.set_tracks(pl.songs if pl else [])
        self.tracksChanged.emit()

    def refresh_all(self) -> None:
        self._favorites_model.set_tracks(self._library.favorites())
        self._history_model.set_tracks(self._library.history())
        self._local_model.set_tracks(self._library.local_tracks())
        self._reload_tracks()
        self.favoritesChanged.emit()
        self.historyChanged.emit()
        self.localChanged.emit()
        self.playlistsChanged.emit()

    # ── 歌单导入 / 导出 ─────────────────────────────────────

    @Property(bool, notify=importingChanged)
    def importing(self) -> bool:  # noqa: N802
        return self._importing

    @Property(int, notify=importingChanged)
    def importProgress(self) -> int:  # noqa: N802
        if not self._import_total:
            return 0
        return int(self._import_done * 100 / self._import_total)

    @Property(str, notify=importingChanged)
    def importPhase(self) -> str:  # noqa: N802
        return self._import_phase

    @Property(str, notify=importingChanged)
    def importDetail(self) -> str:  # noqa: N802
        """「匹配 120/300 · 已匹配 98 · 未匹配 12」这种一行明细。"""
        if not self._importing and not self._import_total:
            return ""
        return (
            f"{self._import_done}/{self._import_total} · "
            f"已匹配 {self._import_matched} · 未匹配 {self._import_missing}"
        )

    @Property("QVariantList", constant=True)
    def importFilters(self):  # noqa: N802
        return list(playlist_files.IMPORT_FILTERS)

    @Property("QVariantList", constant=True)
    def exportFormats(self):  # noqa: N802
        return [
            {"id": fmt, "name": name, "suffix": playlist_files.EXPORT_SUFFIX[fmt]}
            for fmt, name in (
                (playlist_files.FORMAT_M3U8, "M3U8 歌单"),
                (playlist_files.FORMAT_CSV, "CSV 表格"),
                (playlist_files.FORMAT_JSON, "JSON 歌单"),
            )
        ]

    @Slot(str, str, result=bool)
    def importPlaylist(self, url: str, target_playlist_id: str = "") -> bool:  # noqa: N802
        """导入歌单文件（M3U8 / CSV / JSON / TXT）。

        文件解析在当前线程（很快），联网匹配放到工作线程（几十到几百次搜索）。
        目标歌单为空时按文件名新建一个。
        """
        if self._importing:
            self.errorOccurred.emit("已有导入任务在进行")
            return False
        path = paths.from_file_url(url) or str(url or "")
        if not path:
            self.errorOccurred.emit("没有选择歌单文件")
            return False
        try:
            parsed = playlist_files.load_file(path)
        except Exception as e:
            self.errorOccurred.emit(f"读取歌单失败：{e}")
            return False

        target = str(target_playlist_id or "").strip()
        if target and target not in (FAVORITES_ID, HISTORY_ID):
            pl = self._library.get_playlist(target)
            if pl is None:
                self.errorOccurred.emit("目标歌单不存在")
                return False
            playlist_id, name = pl.id, pl.name
        else:
            name = (parsed.name or "导入的歌单").strip() or "导入的歌单"
            existing = {p.name for p in self._library.playlists()}
            if name in existing:
                suffix = 2
                while f"{name} ({suffix})" in existing:
                    suffix += 1
                name = f"{name} ({suffix})"
            playlist_id = self._library.create_playlist(name).id

        self._importing = True
        self._import_phase = f"正在匹配「{name}」"
        self._import_total = len(parsed.rows)
        self._import_done = 0
        self._import_matched = 0
        self._import_missing = 0
        self._import_playlist_id = playlist_id
        self._import_cancel = threading.Event()
        self.importingChanged.emit()
        self.playlistsChanged.emit()

        source_ids = self._search_source_ids()
        threading.Thread(
            target=self._import_worker,
            args=(playlist_id, parsed, source_ids, self._import_cancel),
            daemon=True,
            name="playlist-import",
        ).start()
        return True

    @Slot()
    def cancelImport(self) -> None:  # noqa: N802
        if self._importing:
            self._import_cancel.set()
            self.message.emit("正在停止导入…")

    def _search_source_ids(self) -> List[str]:
        """参与匹配的音源（按设置里的启用与优先级，最多 4 个）。

        匹配不是「全网对账」：歌名 + 歌手 + 时长的判据已经很严，多搜几个源
        只是让导入慢一倍，命中率的提升有限。
        """
        from ..sources import DEFAULT_SEARCH_SOURCES, SOURCE_NAMES, order_by_health

        enabled = self._config.get("sources.enabled", None)
        ids: List[str] = []
        if isinstance(enabled, list):
            ids = [str(s) for s in enabled if str(s) in SOURCE_NAMES]
        if not ids:
            ids = [s for s in DEFAULT_SEARCH_SOURCES if s in SOURCE_NAMES]
        priority = self._config.get("sources.priority", None)
        if isinstance(priority, list):
            order = {str(s): i for i, s in enumerate(priority)}
            ids.sort(key=lambda s: order.get(s, len(order)))
        return order_by_health(ids)[:4]

    def _row_to_track(self, row, source_ids: List[str]):
        """一行 → 可播放的曲目；匹配不到返回 None（由调用方建占位曲目）。"""
        from .. import sources

        if row.has_identity and sources.is_source_available(row.source):
            return row.to_track()
        if row.path and os.path.isfile(str(row.path)):
            try:
                from ..core.resolver import resolve_local_metadata

                local = resolve_local_metadata(str(row.path))
                if local is not None:
                    return local
            except Exception as e:
                logger.debug("导入时读取本地文件失败 %s: %s", row.path, e)
        name = str(row.name or "").strip()
        if not name:
            # 只有音源身份但没有名字：拿身份直接构造，能不能播交给播放时判断
            return row.to_track() if row.has_identity else None
        keyword = f"{name} {row.singer}".strip()
        for source_id in source_ids:
            items = sources.search_one(source_id, keyword, page=1, limit=10)
            if not items:
                continue
            best = trackmatch.pick_best(
                items,
                name,
                row.singer,
                int(row.interval or 0),
                prefer_sources=[source_id],
            )
            if best is None:
                continue
            track = Track.from_music_info(best)
            if not track.album and row.album:
                track.album = row.album
            return track
        return None

    def _import_worker(self, playlist_id: str, parsed, source_ids: List[str], cancel) -> None:
        matched = 0
        missing = 0
        done = 0
        batch: List[Track] = []
        total = len(parsed.rows)
        for row in parsed.rows:
            if cancel.is_set():
                break
            track = None
            try:
                track = self._row_to_track(row, source_ids)
            except Exception as e:
                logger.debug("导入匹配失败「%s」: %s", row.name, e)
            if track is None:
                track = _placeholder_track(row)
                missing += 1
            else:
                matched += 1
            batch.append(track)
            done += 1
            if len(batch) >= 15 or done >= total:
                self._emitter.importBatch.emit(list(batch))
                batch = []
            if done % 5 == 0 or done >= total:
                self._emitter.importProgress.emit({
                    "done": done, "total": total, "matched": matched, "missing": missing,
                })
        self._emitter.importDone.emit({
            "playlist_id": playlist_id,
            "done": done,
            "total": total,
            "matched": matched,
            "missing": missing,
            "canceled": bool(cancel.is_set()),
        })

    @Slot(object)
    def _on_import_progress(self, payload) -> None:  # noqa: N802
        data = dict(payload or {})
        self._import_done = int(data.get("done") or 0)
        self._import_total = int(data.get("total") or self._import_total)
        self._import_matched = int(data.get("matched") or 0)
        self._import_missing = int(data.get("missing") or 0)
        self.importingChanged.emit()

    @Slot(object)
    def _on_import_batch(self, batch) -> None:  # noqa: N802
        items = [t for t in (batch or []) if isinstance(t, Track)]
        if not items:
            return
        self._library.add_many_to_playlist(self._import_playlist_id, items)
        self._library.save_if_dirty()
        if self._selected_id in (self._import_playlist_id, FAVORITES_ID):
            self._reload_tracks()

    @Slot(object)
    def _on_import_done(self, payload) -> None:  # noqa: N802
        data = dict(payload or {})
        self._importing = False
        self._import_phase = ""
        self._import_total = 0
        self._import_done = 0
        self._import_matched = 0
        self._import_missing = 0
        self.importingChanged.emit()
        self.playlistsChanged.emit()
        self._reload_tracks()
        matched = int(data.get("matched") or 0)
        missing = int(data.get("missing") or 0)
        prefix = "导入已停止" if data.get("canceled") else "歌单导入完成"
        self.message.emit(f"{prefix}：匹配 {matched} 首，未匹配 {missing} 首")

    # ── 歌单导出 ────────────────────────────────────────────

    def _playlist_tracks(self, playlist_id: str):
        if playlist_id == FAVORITES_ID:
            return self._library.favorites(), "我喜欢的音乐"
        pl = self._library.get_playlist(playlist_id)
        if pl is None:
            return [], ""
        return list(pl.songs), pl.name

    @Slot(str, str, str, result=bool)
    def exportPlaylist(self, playlist_id: str, url: str, fmt: str) -> bool:  # noqa: N802
        """把歌单导出成 M3U8 / CSV / JSON（url 是另存为对话框给的 file 地址）。"""
        tracks, name = self._playlist_tracks(str(playlist_id or ""))
        if not tracks:
            self.errorOccurred.emit("这个歌单里没有歌曲")
            return False
        path = paths.from_file_url(url) or str(url or "")
        if not path:
            self.errorOccurred.emit("没有选择保存位置")
            return False
        choice = str(fmt or "").lower()
        if choice not in playlist_files.EXPORT_SUFFIX:
            suffix = os.path.splitext(path)[1].lower().lstrip(".")
            choice = suffix if suffix in playlist_files.EXPORT_SUFFIX else playlist_files.FORMAT_M3U8
        try:
            count = playlist_files.write_file(path, choice, name, tracks)
        except Exception as e:
            self.errorOccurred.emit(f"导出失败：{e}")
            return False
        self.message.emit(f"已导出 {count} 首到 {os.path.basename(path)}")
        return True

    @Slot(str, str, result=str)
    def exportHint(self, playlist_id: str, fmt: str) -> str:  # noqa: N802
        """另存为对话框的默认文件名（带正确的扩展名）。"""
        _tracks, name = self._playlist_tracks(str(playlist_id or ""))
        return playlist_files.suggest_filename(name or "歌单", str(fmt or playlist_files.FORMAT_M3U8))

    # ── 占位曲目重新匹配 ────────────────────────────────────

    @Slot(str, str, result=bool)
    def rematchTrack(self, playlist_id: str, uid: str) -> bool:  # noqa: N802
        """给导入时没匹配上的占位曲目再搜一次。"""
        pl = self._library.get_playlist(str(playlist_id or ""))
        if pl is None:
            return False
        target = None
        for track in pl.songs:
            if track.uid == uid:
                target = track
                break
        if target is None or not target.missing:
            return False
        threading.Thread(
            target=self._rematch_worker,
            args=(pl.id, target, self._search_source_ids()),
            daemon=True,
            name="playlist-rematch",
        ).start()
        self.message.emit(f"正在重新匹配「{target.name}」…")
        return True

    def _rematch_worker(self, playlist_id: str, track: Track, source_ids: List[str]) -> None:
        found = None
        try:
            found = self._row_to_track(
                playlist_files.ImportRow(
                    name=track.name,
                    singer=track.singer,
                    album=track.album,
                    interval=int(track.interval or 0),
                ),
                source_ids,
            )
        except Exception as e:
            logger.debug("重新匹配失败「%s」: %s", track.name, e)
        self._emitter.rematchDone.emit(playlist_id, track.uid, found)

    @Slot(str, str, object)
    def _on_rematch_done(self, playlist_id: str, uid: str, track) -> None:  # noqa: N802
        if not isinstance(track, Track):
            self.errorOccurred.emit("仍然没有找到可播放的版本")
            return
        if self._library.replace_track(playlist_id, uid, track):
            self._library.save_if_dirty()
            self._reload_tracks()
            self.playlistsChanged.emit()
            self.message.emit(f"已匹配到「{track.name}」（{track.source_text}）")

    # ── 下载完成后加入曲库 ──────────────────────────────────

    @Slot(str)
    def addLocalFile(self, path: str) -> None:  # noqa: N802
        """把刚下载好的文件加进「本地音乐」曲库（设置里的「完成后加入曲库」）。

        会被下载控制器在**主线程**上调用（信号投递，见 bridges/download.py）。
        读标签要开文件，同一个文件不会重复入索引（按规范化路径去重）。
        """
        target = str(path or "").strip()
        if not target or not os.path.isfile(target):
            return
        try:
            track = resolve_local_metadata(target)
        except Exception as e:  # pragma: no cover - 读标签失败不该影响下载结果
            logger.debug("读取下载文件标签失败 %s: %s", target, e)
            return
        if track is None:
            return
        key = os.path.normcase(os.path.abspath(target))
        tracks = list(self._library.local_tracks())
        for existing in tracks:
            if existing.path and os.path.normcase(os.path.abspath(existing.path)) == key:
                return
        tracks.append(track)
        self._library.set_local_tracks(tracks)
        self._library.save()
        self.localChanged.emit()

    def _on_library_event(self, what: str) -> None:
        if what == "favorites":
            self._favorites_model.set_tracks(self._library.favorites())
            self.favoritesChanged.emit()
        elif what == "history":
            self._history_model.set_tracks(self._library.history())
            self.historyChanged.emit()
        elif what == "local":
            self._local_model.set_tracks(self._library.local_tracks())
            self.localChanged.emit()
        if self._selected_id and what in ("playlists", "favorites", "history", "local"):
            self._reload_tracks()
        self.playlistsChanged.emit()

    # ── 歌单 CRUD ───────────────────────────────────────────

    @Slot(str, result="QVariant")
    def createPlaylist(self, name: str):  # noqa: N802
        name = (name or "").strip()
        if not name:
            self.errorOccurred.emit("歌单名不能为空")
            return None
        pl = self._library.create_playlist(name)
        self._library.save()
        self.playlistsChanged.emit()
        self.message.emit(f"已创建歌单「{pl.name}」")
        return {"id": pl.id, "name": pl.name, "count": 0}

    @Slot(str, str, result=bool)
    def renamePlaylist(self, playlist_id: str, new_name: str) -> bool:  # noqa: N802
        ok = self._library.rename_playlist(playlist_id, new_name)
        if ok:
            self._library.save()
            self.playlistsChanged.emit()
            if self._selected_id == playlist_id:
                self.selectionChanged.emit()
            self.message.emit("歌单已重命名")
        else:
            self.errorOccurred.emit("系统歌单不可重命名")
        return ok

    @Slot(str, result=bool)
    def deletePlaylist(self, playlist_id: str) -> bool:  # noqa: N802
        ok = self._library.delete_playlist(playlist_id)
        if ok:
            self._library.save()
            if self._selected_id == playlist_id:
                self.select("")
            self.playlistsChanged.emit()
            self.message.emit("歌单已删除")
        else:
            self.errorOccurred.emit("系统歌单不可删除")
        return ok

    @Slot(str, "QVariant", result=bool)
    def addToPlaylist(self, playlist_id: str, value) -> bool:  # noqa: N802
        track = as_track(value)
        if not track or not track.name:
            return False
        added = self._library.add_to_playlist(playlist_id, track)
        self._library.save()
        self.playlistsChanged.emit()
        if not added:
            self.message.emit("该歌曲已在歌单中")
        else:
            self.message.emit("已添加到歌单")
        return added

    @Slot(str, "QVariant", result=bool)
    def removeTrack(self, playlist_id: str, value) -> bool:  # noqa: N802
        track = as_track(value)
        if not track:
            return False
        ok = self._library.remove_from_playlist(playlist_id, track.uid)
        if ok:
            self._library.save()
            self.playlistsChanged.emit()
            self.message.emit("已从歌单移除")
        return ok

    @Slot(str, int, int, result=bool)
    def moveTrack(self, playlist_id: str, src: int, dst: int) -> bool:  # noqa: N802
        ok = self._library.move_in_playlist(playlist_id, int(src), int(dst))
        if ok:
            self._library.save()
        return ok

    @Slot("QVariant", result=bool)
    def toggleFavorite(self, value) -> bool:  # noqa: N802
        track = as_track(value)
        if not track or not track.name:
            return False
        state = self._library.toggle_favorite(track)
        self._library.save()
        self._favorites_model.set_tracks(self._library.favorites())
        self.favoritesChanged.emit()
        self.playlistsChanged.emit()
        self.message.emit("已加入我喜欢的音乐" if state else "已取消喜欢")
        return state

    @Slot("QVariant", result=int)
    def addManyToFavorites(self, items) -> int:  # noqa: N802
        """批量加入「我喜欢」，返回实际新增数量。"""
        added = 0
        for value in items or []:
            track = as_track(value)
            if not track or not track.name:
                continue
            if not self._library.is_favorite(track):
                self._library.toggle_favorite(track)
                added += 1
        if added:
            self._library.save()
            self._favorites_model.set_tracks(self._library.favorites())
            self.favoritesChanged.emit()
            self.playlistsChanged.emit()
            self.message.emit(f"已添加 {added} 首到我喜欢的音乐")
        else:
            self.message.emit("这些歌曲都已经在「我喜欢」里了")
        return added

    @Slot("QVariant", result=bool)
    def isFavorite(self, value) -> bool:  # noqa: N802
        track = as_track(value)
        return bool(track and self._library.is_favorite(track))

    @Slot("QVariant", result="QVariantList")
    def playlistsContaining(self, value):  # noqa: N802
        track = as_track(value)
        if not track:
            return []
        return self._library.playlists_containing(track)

    @Slot(str, result=int)
    def get_playlist_count(self, playlist_id: str) -> int:  # noqa: N802
        pl = self._library.get_playlist(playlist_id)
        return pl.count if pl else 0

    @Slot(str, result=bool)
    def clearPlaylist(self, playlist_id: str) -> bool:  # noqa: N802
        ok = self._library.clear_playlist(playlist_id)
        if ok:
            self._library.save()
            self._reload_tracks()
            self.playlistsChanged.emit()
            self.message.emit("歌单已清空")
        else:
            self.errorOccurred.emit("系统歌单不可清空")
        return ok

    @Slot(str, str, result=bool)
    def setSortMode(self, playlist_id: str, mode: str) -> bool:  # noqa: N802
        ok = self._library.set_sort_mode(playlist_id, mode)
        if ok:
            self._library.save()
            self._reload_tracks()
        return ok

    @Slot(result=bool)
    def clearHistory(self) -> bool:  # noqa: N802
        self._library.clear_history()
        self._library.save()
        self._history_model.clear()
        self.historyChanged.emit()
        self.playlistsChanged.emit()
        self.message.emit("播放历史已清空")
        return True

    # ── 本地音乐 ────────────────────────────────────────────

    @Slot(str)
    def addLocalFolder(self, folder: str) -> None:
        folder = normalize_folder(folder)
        if not folder or not os.path.isdir(folder):
            self.errorOccurred.emit("请选择有效的文件夹")
            return
        folders = list(self._config.get("local.folders", []) or [])
        if folder in folders:
            self.message.emit("该文件夹已添加")
            return
        folders.append(folder)
        self._config.set("local.folders", folders)
        self.localChanged.emit()
        self.scan()

    @Slot(str)
    def removeLocalFolder(self, folder: str) -> None:
        folders = [f for f in (self._config.get("local.folders", []) or []) if f != folder]
        self._config.set("local.folders", folders)
        remaining = [t for t in self._library.local_tracks() if not t.path.startswith(folder)]
        self._library.set_local_tracks(remaining)
        self._library.save()
        self.localChanged.emit()
        self._on_library_event("local")

    @Slot()
    def scan(self) -> None:
        if self._scanning:
            return
        folders = list(self._config.get("local.folders", []) or [])
        if not folders:
            self.errorOccurred.emit("请先添加要扫描的文件夹")
            return
        self._scanning = True
        self._scan_total = 0
        self._scan_done = 0
        self._scan_phase = localmatch.PHASE_SCAN
        self.scanningChanged.emit()
        exts = self._config.get("local.extensions", None)
        threading.Thread(
            target=self._scan_worker, args=(folders, exts), daemon=True, name="scan-local"
        ).start()

    def _scan_worker(self, folders: List[str], exts) -> None:
        try:
            files: List[str] = []
            for folder in folders:
                files.extend(scan_local_folder(folder, exts or AUDIO_EXTENSIONS))
            # 去重
            seen = set()
            unique = []
            for f in files:
                key = os.path.normcase(os.path.abspath(f))
                if key not in seen:
                    seen.add(key)
                    unique.append(f)
            unique.sort(key=lambda p: name_sort_key(os.path.basename(p)))

            # 上次匹配过的结果：文件没变就直接沿用，重扫不必把几千次搜索再打一遍
            previous = localmatch.reuse_matches(self._library.local_tracks())

            tracks: List[Track] = []
            for i, path in enumerate(unique):
                track = resolve_local_metadata(path)
                if track is not None:
                    localmatch.adopt_match(track, previous.get(localmatch.key_for_path(path)))
                    tracks.append(track)
                self._emitter.scanProgress.emit((i + 1, len(unique), localmatch.PHASE_SCAN))

            if bool(self._config.get("local.match_online", True)):
                self._match_online(tracks)
            self._emitter.scanDone.emit(tracks)
        except Exception as e:
            logger.exception("扫描本地音乐失败")
            self._emitter.scanDone.emit(e)

    def _match_online(self, tracks: List[Track]) -> None:
        """给还缺封面 / 歌词的曲目在线匹配（并发 4，逐个回报进度）。

        只做「搜一次」这一个请求 —— 歌词留到播放时按匹配到的身份去取，
        不然扫一次库就是几千个歌词请求（见 :mod:`app.core.localmatch`）。
        """
        from ..sources import netease

        todo = localmatch.pending_matches(tracks)
        total = len(todo)
        self._emitter.scanProgress.emit((0, max(total, 1), localmatch.PHASE_MATCH))
        if not total:
            return

        done = 0
        with concurrent.futures.ThreadPoolExecutor(
            max_workers=localmatch.MATCH_WORKERS
        ) as pool:
            futures = [pool.submit(_match_one, netease, track) for track in todo]
            for _future in concurrent.futures.as_completed(futures):
                done += 1
                self._emitter.scanProgress.emit((done, total, localmatch.PHASE_MATCH))

    @Slot(object)
    def _on_scan_progress(self, payload) -> None:
        try:
            done, total, phase = payload
        except (TypeError, ValueError):
            return
        self._scan_done = int(done)
        self._scan_total = int(total)
        self._scan_phase = str(phase or "")
        self.scanningChanged.emit()

    @Slot(object)
    def _on_scan_done(self, payload) -> None:
        self._scanning = False
        self._scan_phase = ""
        self.scanningChanged.emit()
        if isinstance(payload, Exception):
            self.errorOccurred.emit(f"扫描失败：{payload}")
            return
        tracks = list(payload or [])
        self._library.set_local_tracks(tracks)
        self._library.save()
        self.localChanged.emit()
        self._on_library_event("local")
        matched = localmatch.matched_count(tracks)
        if matched:
            self.message.emit(
                f"扫描完成，共 {len(tracks)} 首本地歌曲，{matched} 首匹配到封面与歌词"
            )
        else:
            self.message.emit(f"扫描完成，共 {len(tracks)} 首本地歌曲")
