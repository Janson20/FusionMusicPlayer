"""歌词覆盖：手动换源与时间轴校准。

在线歌词有三类不稳定：拿不到（没版权 / B 面曲目）、版本对不上（换源后歌词错位，
README 里记过这条用户反馈）、时间轴偏了（现场版 / 演唱会版与原版差几秒）。
自动兜底只能解决第一类，后两类必须让用户自己挑一份、自己拨一下，然后**记住**。

所以这里存两样东西，按曲目 uid 索引：

* offset_ms：用户手动校准的偏移（毫秒，正数 = 歌词晚出来）；
* text / source / songmid：用户从别的音源挑中的那份歌词（连文本一起存下来，
  下次不必再依赖那个音源还能返回同一份）。

只存覆盖，不存整库歌词：没有覆盖记录的曲目照旧走自动链路，缓存仍然生效。
文件是 data/lyrics_overrides.json，双端同一个 schema（数据包会带上它）。
"""

from __future__ import annotations

import logging
import threading
import time
from pathlib import Path
from typing import Any, Dict, Optional

from .. import jsonio, paths

logger = logging.getLogger(__name__)

SCHEMA_VERSION = 1
#: 偏移的上下限（再大就不像「校准」而像「另一首歌」了）
MAX_OFFSET_MS = 60_000
#: 手动歌词文本的长度上限（正常 LRC 几十 KB，超了多半是拿错了文件）
MAX_TEXT_CHARS = 512 * 1024


class LyricOverrides:
    """歌词覆盖的读写（线程安全 + 原子落盘）。"""

    def __init__(self, path: Optional[Path] = None):
        self._path = Path(path) if path else paths.data_dir() / "lyrics_overrides.json"
        self._lock = threading.RLock()
        self._tracks: Dict[str, Dict[str, Any]] = {}
        self.load()

    # ── 读写 ────────────────────────────────────────────────

    def load(self) -> None:
        with self._lock:
            raw = jsonio.read_json(self._path, {"version": SCHEMA_VERSION, "tracks": {}})
            tracks = raw.get("tracks") if isinstance(raw, dict) else None
            self._tracks = {
                str(k): dict(v) for k, v in (tracks or {}).items() if isinstance(v, dict)
            }

    def save(self) -> None:
        with self._lock:
            try:
                jsonio.atomic_write_json(
                    self._path, {"version": SCHEMA_VERSION, "tracks": self._tracks}, indent=1
                )
            except OSError as e:
                logger.error("歌词覆盖保存失败: %s", e)

    # ── 查询 ────────────────────────────────────────────────

    def get(self, uid: str) -> Dict[str, Any]:
        with self._lock:
            return dict(self._tracks.get(str(uid or "")) or {})

    def offset(self, uid: str) -> int:
        return int(self.get(uid).get("offset_ms") or 0)

    def text(self, uid: str) -> str:
        return str(self.get(uid).get("text") or "")

    def identity(self, uid: str) -> tuple:
        record = self.get(uid)
        return (str(record.get("source") or ""), str(record.get("songmid") or ""))

    def count(self) -> int:
        with self._lock:
            return len(self._tracks)

    def has(self, uid: str) -> bool:
        return bool(self.get(uid))

    # ── 写入 ────────────────────────────────────────────────

    def _put(self, uid: str, record: Dict[str, Any]) -> None:
        with self._lock:
            self._tracks[str(uid)] = record
        self.save()

    def _touch(self, uid: str, **fields: Any) -> Dict[str, Any]:
        with self._lock:
            record = dict(self._tracks.get(str(uid)) or {})
        record.update(fields)
        record["updated_at"] = int(time.time())
        self._put(uid, record)
        return record

    def set_offset(self, uid: str, offset_ms: int) -> int:
        """设置用户校准偏移（夹在 ±60 秒内），返回实际生效的值。"""
        value = max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, int(offset_ms)))
        self._touch(uid, offset_ms=value)
        return value

    def nudge_offset(self, uid: str, delta_ms: int) -> int:
        return self.set_offset(uid, self.offset(uid) + int(delta_ms))

    def set_text(self, uid: str, text: str, source: str = "", songmid: str = "", title: str = "") -> None:
        """保存手动挑中的歌词文本（空文本 = 清除手动歌词，保留偏移）。"""
        clipped = str(text or "")[:MAX_TEXT_CHARS]
        self._touch(
            uid,
            text=clipped,
            source=str(source or "") if clipped else "",
            songmid=str(songmid or "") if clipped else "",
            title=str(title or "") if clipped else "",
        )

    def clear(self, uid: str) -> None:
        """清掉整条覆盖（手动歌词 + 偏移）。"""
        with self._lock:
            removed = self._tracks.pop(str(uid), None)
        if removed is not None:
            self.save()
