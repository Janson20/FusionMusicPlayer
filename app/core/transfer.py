"""数据包：把 data 目录里的「书签级」数据打成一个可搬走的 zip。

跨设备同步（P1-01）与数据备份（P1-07）在最小实现上是同一件事：导出一个文件，
在另一台设备导入。局域网同步、WebDAV 都只是这个包的传输方式，所以格式必须先
定下来，而且**双端必须一致**（桌面 Python 与 Android Kotlin 各写一遍读写）。

包里只放「换台设备仍然有意义」的数据：

* playlists.json / favorites.json / history.json —— 歌单、收藏、历史；
* lyrics_overrides.json —— 歌词手动替换与偏移；
* source_health.json —— 音源健康度（换机后不必从零积累）；
* config.json —— 仅当用户勾选「包含设置」时。

故意不放：local.json（里面是绝对路径 / SAF URI，换机必坏）、session.json
（一次性播放状态）、loudness.json（动辄上万条，且重新分析只是费点时间）、
credentials.enc（凭据不该跟着备份到处跑，要迁移登录态走扫码）。

导入是「先校验、再备份、最后落地」：任何一条摘要对不上就整包拒绝，绝不写入
一半；落地前把现有文件原样拷进 data/backups/ 下，用户后悔了能自己捞回来。
"""

from __future__ import annotations

import hashlib
import json
import logging
import os
import time
import zipfile
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Tuple

from .. import jsonio
from .._version import APP_VERSION

logger = logging.getLogger(__name__)

BUNDLE_FORMAT = "fmpbackup"
BUNDLE_APP = "fusion-music-player"
SCHEMA_VERSION = 1
MANIFEST_NAME = "manifest.json"

#: 必带的数据文件（缺一个就当包不完整）
CORE_FILES: Tuple[str, ...] = (
    "playlists.json",
    "favorites.json",
    "history.json",
    "lyrics_overrides.json",
    "source_health.json",
)
#: 可选文件
OPTIONAL_FILES: Tuple[str, ...] = ("config.json",)

#: 单个包的大小上限（防有人拿一个超大 zip 把内存 / 磁盘塞满）
MAX_BUNDLE_BYTES = 256 * 1024 * 1024
#: 解压后单文件上限
MAX_ENTRY_BYTES = 128 * 1024 * 1024
#: 历史条数（与 store.MAX_HISTORY 一致）
MAX_HISTORY = 300


class BundleError(ValueError):
    """包不合法 / 校验失败。界面直接把消息显示给用户。"""


# ──────────────────────────────────────────────────────────────
# 导出
# ──────────────────────────────────────────────────────────────

def _sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def _read_file(path: Path) -> bytes:
    try:
        return path.read_bytes()
    except FileNotFoundError:
        return b""
    except OSError as e:
        raise BundleError(f"读取 {path.name} 失败：{e}") from e


def _counts(data_dir: Path) -> Dict[str, int]:
    """包里各文件记录了多少条（manifest 里给人看的摘要）。"""
    def load(name: str, default: Any) -> Any:
        return jsonio.read_json(data_dir / name, default)

    playlists = load("playlists.json", {}) or {}
    items = playlists.get("playlists") if isinstance(playlists, dict) else None
    overrides = load("lyrics_overrides.json", {}) or {}
    tracks = overrides.get("tracks") if isinstance(overrides, dict) else None
    return {
        "playlists": len(items or []),
        "favorites": len(load("favorites.json", []) or []),
        "history": len(load("history.json", []) or []),
        "lyric_overrides": len(tracks or {}),
    }


def build_manifest(data_dir: Path, *, include_config: bool, platform: str) -> Tuple[Dict[str, Any], Dict[str, bytes]]:
    """收集文件并生成 manifest + 各文件的字节。"""
    names = list(CORE_FILES) + (["config.json"] if include_config else [])
    payload: Dict[str, bytes] = {}
    files: Dict[str, Dict[str, Any]] = {}
    for name in names:
        data = _read_file(data_dir / name)
        payload[name] = data
        files[name] = {"size": len(data), "sha256": _sha256(data)}
    manifest = {
        "format": BUNDLE_FORMAT,
        "app": BUNDLE_APP,
        "schema_version": SCHEMA_VERSION,
        "app_version": APP_VERSION,
        "platform": platform,
        "created_at": int(time.time()),
        "includes_config": bool(include_config),
        "counts": _counts(data_dir),
        "files": files,
    }
    return manifest, payload


def create_bundle(
    dest: str,
    data_dir: Optional[Path] = None,
    *,
    include_config: bool = True,
    platform: str = "desktop",
) -> Dict[str, Any]:
    """把 data 目录打成 zip，返回摘要（给界面提示用）。"""
    root = Path(data_dir) if data_dir else _default_data_dir()
    manifest, payload = build_manifest(root, include_config=include_config, platform=platform)
    target = Path(dest)
    target.parent.mkdir(parents=True, exist_ok=True)
    temp = target.with_name(target.name + ".tmp")
    try:
        with zipfile.ZipFile(temp, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as zf:
            zf.writestr(MANIFEST_NAME, json.dumps(manifest, ensure_ascii=False, indent=1))
            for name, data in payload.items():
                zf.writestr(name, data)
        os.replace(temp, target)
    except Exception:
        try:
            temp.unlink()
        except OSError:
            pass
        raise
    logger.info("已导出数据包 %s（%d 个文件）", target.name, len(payload))
    result = dict(manifest.get("counts") or {})
    result.update({
        "path": str(target),
        "size": target.stat().st_size if target.exists() else 0,
        "includes_config": include_config,
    })
    return result


def _default_data_dir() -> Path:
    from .. import paths

    return paths.data_dir()


# ──────────────────────────────────────────────────────────────
# 读包 / 校验
# ──────────────────────────────────────────────────────────────

def read_manifest(path: str) -> Dict[str, Any]:
    """只读 manifest（导入前预览用，不落盘）。"""
    with _open_zip(path) as zf:
        return _load_manifest(zf)


def _open_zip(path: str) -> zipfile.ZipFile:
    target = Path(str(path or ""))
    try:
        size = target.stat().st_size
    except OSError as e:
        raise BundleError(f"读取数据包失败：{e}") from e
    if size > MAX_BUNDLE_BYTES:
        raise BundleError("数据包过大（超过 256 MB），已拒绝")
    try:
        return zipfile.ZipFile(target, "r")
    except zipfile.BadZipFile as e:
        raise BundleError("这不是一个有效的数据包（zip 解析失败）") from e


def _load_manifest(zf: zipfile.ZipFile) -> Dict[str, Any]:
    try:
        raw = zf.read(MANIFEST_NAME)
    except KeyError as e:
        raise BundleError("数据包缺少 manifest.json，不是本程序导出的备份") from e
    try:
        manifest = json.loads(raw.decode("utf-8"))
    except Exception as e:
        raise BundleError(f"manifest.json 解析失败：{e}") from e
    if not isinstance(manifest, dict):
        raise BundleError("manifest.json 格式不对")
    if manifest.get("format") != BUNDLE_FORMAT or manifest.get("app") != BUNDLE_APP:
        raise BundleError("这不是 Fusion Music Player 的数据包")
    try:
        version = int(manifest.get("schema_version") or 0)
    except (TypeError, ValueError):
        version = 0
    if version <= 0:
        raise BundleError("数据包缺少版本号")
    if version > SCHEMA_VERSION:
        raise BundleError(
            f"数据包版本（{version}）比当前程序（{SCHEMA_VERSION}）新，请先升级程序"
        )
    files = manifest.get("files")
    if not isinstance(files, dict) or not files:
        raise BundleError("manifest.json 没有文件清单")
    return manifest


def _extract_verified(zf: zipfile.ZipFile, manifest: Dict[str, Any]) -> Dict[str, bytes]:
    """按清单逐条校验并读出字节；任何一条对不上都整包拒绝。"""
    allowed = set(CORE_FILES) | set(OPTIONAL_FILES)
    files = manifest.get("files") or {}
    out: Dict[str, bytes] = {}
    names_in_zip = set(zf.namelist())
    for name, meta in files.items():
        entry = str(name or "")
        if entry not in allowed:
            raise BundleError(f"数据包里含有不认识的条目：{entry}")
        if not isinstance(meta, dict):
            raise BundleError(f"清单条目格式不对：{entry}")
        if entry not in names_in_zip:
            raise BundleError(f"数据包缺少文件：{entry}")
        info = zf.getinfo(entry)
        if info.file_size > MAX_ENTRY_BYTES:
            raise BundleError(f"{entry} 过大，已拒绝")
        data = zf.read(entry)
        expected_size = meta.get("size")
        if expected_size is not None and int(expected_size) != len(data):
            raise BundleError(f"{entry} 大小校验失败（可能被改动过）")
        expected_hash = str(meta.get("sha256") or "")
        if expected_hash and _sha256(data) != expected_hash:
            raise BundleError(f"{entry} 校验失败（摘要对不上，文件可能损坏或被改动）")
        out[entry] = data
    missing = [n for n in CORE_FILES if n not in out]
    if missing:
        raise BundleError("数据包不完整，缺少：" + "、".join(missing))
    return out


def _parse_payload(entries: Dict[str, bytes]) -> Dict[str, Any]:
    """把每个文件先解析一遍，确认语义合法（避免写进去一个坏文件）。"""
    parsed: Dict[str, Any] = {}
    for name, data in entries.items():
        text = data.decode("utf-8", errors="replace") if data else ""
        if not text.strip():
            parsed[name] = None if name != "playlists.json" else {"playlists": []}
            continue
        try:
            parsed[name] = json.loads(text)
        except Exception as e:
            raise BundleError(f"{name} 不是合法的 JSON：{e}") from e
    playlists = parsed.get("playlists.json")
    if not isinstance(playlists, (dict, list)):
        raise BundleError("playlists.json 结构不对")
    for name in ("favorites.json", "history.json"):
        value = parsed.get(name)
        if value is not None and not isinstance(value, list):
            raise BundleError(f"{name} 结构不对（应为数组）")
    for name in ("lyrics_overrides.json", "source_health.json", "config.json"):
        value = parsed.get(name)
        if value is not None and not isinstance(value, dict):
            raise BundleError(f"{name} 结构不对（应为对象）")
    return parsed


# ──────────────────────────────────────────────────────────────
# 合并规则
# ──────────────────────────────────────────────────────────────

def _track_key(track: Dict[str, Any]) -> str:
    source = str(track.get("source") or "")
    songmid = str(track.get("songmid") or "")
    if source and songmid:
        return f"{source}:{songmid}"
    return "|".join(
        (
            str(track.get("name") or ""),
            str(track.get("singer") or ""),
            str(track.get("interval") or 0),
        )
    )


def _merge_tracks(
    local: Optional[List[Dict[str, Any]]],
    incoming: Optional[List[Dict[str, Any]]],
    *,
    limit: int = 0,
) -> Tuple[List[Dict[str, Any]], int]:
    """按 uid 取并集，本地在前、导入的补在后，最后按添加时间倒序。"""
    seen = set()
    merged: List[Dict[str, Any]] = []
    added = 0
    for track in local or []:
        if not isinstance(track, dict):
            continue
        key = _track_key(track)
        if key in seen:
            continue
        seen.add(key)
        merged.append(track)
    for track in incoming or []:
        if not isinstance(track, dict):
            continue
        key = _track_key(track)
        if key in seen:
            continue
        seen.add(key)
        merged.append(track)
        added += 1
    merged.sort(key=lambda t: int(t.get("added_at") or 0), reverse=True)
    if limit:
        merged = merged[:limit]
    return merged, added


def _merge_playlists(
    local: Any, incoming: Any
) -> Tuple[Dict[str, Any], int, int]:
    """歌单按 id 合并；同一个 id 取并集，名字与排序方式保留本地。"""
    local_items = _playlist_items(local)
    incoming_items = _playlist_items(incoming)
    by_id = {str(p.get("id") or ""): p for p in local_items}
    playlists_added = 0
    songs_added = 0
    for item in incoming_items:
        pid = str(item.get("id") or "")
        if not pid:
            continue
        current = by_id.get(pid)
        if current is None:
            by_id[pid] = item
            playlists_added += 1
            songs_added += len(_song_items(item))
            continue
        merged_songs, added = _merge_tracks(_song_items(current), _song_items(item))
        merged = dict(current)
        merged["songs"] = merged_songs
        if not merged.get("name"):
            merged["name"] = item.get("name") or "未命名歌单"
        merged["updated_at"] = max(
            float(current.get("updated_at") or 0), float(item.get("updated_at") or 0)
        )
        by_id[pid] = merged
        songs_added += added
    ordered = list(by_id.values())
    return {"version": SCHEMA_VERSION, "playlists": ordered}, playlists_added, songs_added


def _playlist_items(payload: Any) -> List[Dict[str, Any]]:
    if isinstance(payload, dict):
        items = payload.get("playlists")
    elif isinstance(payload, list):
        items = payload
    else:
        items = None
    return [i for i in (items or []) if isinstance(i, dict)]


def _song_items(playlist: Dict[str, Any]) -> List[Dict[str, Any]]:
    songs = playlist.get("songs")
    return [s for s in (songs or []) if isinstance(s, dict)]


def _merge_overrides(local: Any, incoming: Any) -> Tuple[Dict[str, Any], int]:
    """按曲目 uid 合并，updated_at 更新的那份胜出。"""
    local_map = dict((local or {}).get("tracks") or {}) if isinstance(local, dict) else {}
    incoming_map = dict((incoming or {}).get("tracks") or {}) if isinstance(incoming, dict) else {}
    merged = dict(local_map)
    updated = 0
    for uid, value in incoming_map.items():
        if not isinstance(value, dict):
            continue
        current = merged.get(uid)
        if not isinstance(current, dict) or float(value.get("updated_at") or 0) >= float(
            current.get("updated_at") or 0
        ):
            if current != value:
                merged[uid] = value
                updated += 1
    return {"version": SCHEMA_VERSION, "tracks": merged}, updated


def _merge_health(local: Any, incoming: Any) -> Tuple[Dict[str, Any], int]:
    """健康度取「各计数取大」：两端各自累计，不能简单相加（会重复计同一批请求）。"""
    local_map = dict((local or {}).get("sources") or {}) if isinstance(local, dict) else {}
    incoming_map = dict((incoming or {}).get("sources") or {}) if isinstance(incoming, dict) else {}
    merged: Dict[str, Any] = dict(local_map)
    merged_count = 0
    keys = ("search_ok", "search_fail", "url_ok", "url_fail", "latency_ms", "samples")
    for source_id, value in incoming_map.items():
        if not isinstance(value, dict):
            continue
        current = dict(merged.get(source_id) or {}) if isinstance(merged.get(source_id), dict) else {}
        out = dict(current)
        for key in keys:
            out[key] = max(int(current.get(key) or 0), int(value.get(key) or 0))
        out["last_ok"] = max(int(current.get("last_ok") or 0), int(value.get("last_ok") or 0))
        out["last_fail"] = max(int(current.get("last_fail") or 0), int(value.get("last_fail") or 0))
        if out != current:
            merged[source_id] = out
            merged_count += 1
    return {"version": SCHEMA_VERSION, "sources": merged}, merged_count


# ──────────────────────────────────────────────────────────────
# 导入
# ──────────────────────────────────────────────────────────────

def default_bundle_name() -> str:
    return "FusionMusic-backup-" + time.strftime("%Y%m%d-%H%M%S") + ".fmpbackup"


def _backup_current(root: Path, names: Iterable[str]) -> Optional[str]:
    """把将被覆盖的文件拷进 data/backups/<时间戳>/，返回相对目录名。"""
    stamp = time.strftime("%Y%m%d-%H%M%S")
    target = root / "backups" / stamp
    if target.exists():  # 同一秒内连续导入两次
        target = root / "backups" / (stamp + "-" + str(int(time.time() * 1000))[-3:])
    try:
        target.mkdir(parents=True, exist_ok=True)
        copied = 0
        for name in names:
            source = root / name
            if source.exists():
                (target / name).write_bytes(source.read_bytes())
                copied += 1
        if not copied:
            try:
                target.rmdir()
            except OSError:
                pass
            return None
        logger.info("导入前已备份到 %s", target)
        return str(target.relative_to(root))
    except OSError as e:
        # 备份失败就不许继续：宁可不导入，也不能让用户丢掉现有数据
        raise BundleError(f"备份现有数据失败，已中止导入：{e}") from e


def _apply_replace(root: Path, entries: Dict[str, bytes]) -> Dict[str, Any]:
    written = 0
    for name, data in entries.items():
        if not data:
            # 导出时源文件不存在（比如还没用过歌词覆盖）会写成空字节：
            # 重建一个合法的空结构，别把 0 字节留给下一次读取
            if name == "playlists.json":
                data = json.dumps({"version": SCHEMA_VERSION, "playlists": []}).encode("utf-8")
            elif name in ("favorites.json", "history.json"):
                data = b"[]"
            elif name in ("lyrics_overrides.json", "source_health.json"):
                data = json.dumps({"version": SCHEMA_VERSION}).encode("utf-8")
            elif name == "config.json":
                continue
        jsonio.atomic_write_bytes(root / name, data)
        written += 1
    return {"files_written": written, "config_replaced": "config.json" in entries}


def _apply_merge(root: Path, entries: Dict[str, bytes], parsed: Dict[str, Any]) -> Dict[str, Any]:
    playlists, playlists_added, songs_added = _merge_playlists(
        jsonio.read_json(root / "playlists.json", {"version": SCHEMA_VERSION, "playlists": []}),
        parsed.get("playlists.json"),
    )
    jsonio.atomic_write_json(root / "playlists.json", playlists, indent=1)

    favorites, favorites_added = _merge_tracks(
        jsonio.read_json(root / "favorites.json", []), parsed.get("favorites.json")
    )
    jsonio.atomic_write_json(root / "favorites.json", favorites)

    history, history_added = _merge_tracks(
        jsonio.read_json(root / "history.json", []),
        parsed.get("history.json"),
        limit=MAX_HISTORY,
    )
    jsonio.atomic_write_json(root / "history.json", history)

    overrides, overrides_merged = _merge_overrides(
        jsonio.read_json(root / "lyrics_overrides.json", {"version": SCHEMA_VERSION, "tracks": {}}),
        parsed.get("lyrics_overrides.json"),
    )
    jsonio.atomic_write_json(root / "lyrics_overrides.json", overrides)

    health, health_merged = _merge_health(
        jsonio.read_json(root / "source_health.json", {"version": SCHEMA_VERSION, "sources": {}}),
        parsed.get("source_health.json"),
    )
    jsonio.atomic_write_json(root / "source_health.json", health)

    return {
        "playlists_added": playlists_added,
        "songs_added": songs_added,
        "favorites_added": favorites_added,
        "history_added": history_added,
        "overrides_merged": overrides_merged,
        "health_merged": health_merged,
        # 合并模式不动设置：两端的界面项本来就不同，硬合会把对方不认识的键带进来
        "config_replaced": False,
    }


def import_bundle(
    path: str,
    data_dir: Optional[Path] = None,
    *,
    mode: str = "replace",
    backup: bool = True,
) -> Dict[str, Any]:
    """校验并导入数据包，返回可直接显示的统计。"""
    mode = str(mode or "replace").lower()
    if mode not in ("replace", "merge"):
        raise BundleError("未知的导入方式")
    root = Path(data_dir) if data_dir else _default_data_dir()
    root.mkdir(parents=True, exist_ok=True)
    with _open_zip(path) as zf:
        manifest = _load_manifest(zf)
        entries = _extract_verified(zf, manifest)
    parsed = _parse_payload(entries)
    backup_dir = _backup_current(root, entries.keys()) if backup else None

    result: Dict[str, Any] = {
        "mode": mode,
        "backup": backup_dir,
        "platform_from": manifest.get("platform") or "",
        "created_at": int(manifest.get("created_at") or 0),
        "schema_version": int(manifest.get("schema_version") or 0),
    }
    if mode == "merge":
        result.update(_apply_merge(root, entries, parsed))
    else:
        result.update(_apply_replace(root, entries))
    logger.info("数据包已导入（%s）：%s", mode, result)
    return result
