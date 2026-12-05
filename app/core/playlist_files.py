"""歌单文件的读写：M3U8 / CSV / JSON。

第三方播放器导出的歌单是本项目「数据不被平台绑走」这条故事（P0-04）的入口，
所以这里只做两件事：把外部的歌单文件读成一批**原始条目**（歌名 + 歌手 + 时长 +
可能自带的音源身份），以及把本地歌单写回这三种格式。

读的时候刻意不猜测「这条能不能播」：解析层只管把文件读干净，能不能匹配到可播放
版本交给 app.bridges.library 去联网搜（它才有进度、取消与并发）。这样导入失败时
能明确区分「文件格式不对」与「歌源里找不到」。

格式约定（双端一致）：

* **M3U8**：标准 EXTINF 保留给别的播放器看，另加一行 #FUSION:{json} 携带音源
  身份 —— 注释行对别的播放器是透明的，但对我们自己重新导入时是无损的。
* **CSV**：表头固定为 名称,歌手,专辑,时长(秒),音源,音源ID，UTF-8 带 BOM
  （没 BOM 的 Excel 会把中文读成乱码）。
* **JSON**：{"format":"fusion-playlist","schema_version":1,"name":...,"tracks":[...]}，
  tracks 就是曲目的字典表示，与曲库里的落盘格式完全一致。
"""

from __future__ import annotations

import csv
import io
import json
import logging
import re
import time
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Sequence

from .models import Track

logger = logging.getLogger(__name__)

FORMAT_JSON = "json"
FORMAT_M3U8 = "m3u8"
FORMAT_CSV = "csv"
FORMAT_TEXT = "txt"

SCHEMA_VERSION = 1
PLAYLIST_FORMAT = "fusion-playlist"
#: M3U8 里携带音源身份的注释前缀
FUSION_TAG = "#FUSION:"
#: 导出时的虚拟位置前缀（在线曲目没有真实文件路径）
VIRTUAL_SCHEME = "fusion://track"

#: 扩展名 → 格式
EXTENSIONS = {
    ".m3u8": FORMAT_M3U8,
    ".m3u": FORMAT_M3U8,
    ".csv": FORMAT_CSV,
    ".json": FORMAT_JSON,
    ".txt": FORMAT_TEXT,
}
#: 导入对话框的过滤器
IMPORT_FILTERS = (
    "歌单文件 (*.m3u8 *.m3u *.csv *.json *.txt)",
    "M3U8 歌单 (*.m3u8 *.m3u)",
    "CSV 歌单 (*.csv)",
    "JSON 歌单 (*.json)",
    "文本列表 (*.txt)",
    "所有文件 (*)",
)
EXPORT_FILTERS = {
    FORMAT_M3U8: "M3U8 歌单 (*.m3u8)",
    FORMAT_CSV: "CSV 表格 (*.csv)",
    FORMAT_JSON: "JSON 歌单 (*.json)",
}
EXPORT_SUFFIX = {FORMAT_M3U8: ".m3u8", FORMAT_CSV: ".csv", FORMAT_JSON: ".json"}

#: CSV 表头（写）与可接受的别名（读）
CSV_HEADER = ["名称", "歌手", "专辑", "时长(秒)", "音源", "音源ID"]
_CSV_ALIASES = {
    "name": ("名称", "歌名", "标题", "歌曲", "title", "name", "song"),
    "singer": ("歌手", "艺人", "artist", "singer", "artists"),
    "album": ("专辑", "album"),
    "interval": ("时长(秒)", "时长", "秒", "duration", "interval", "length"),
    "source": ("音源", "来源", "source"),
    "songmid": ("音源id", "音源 ID", "歌曲id", "id", "songmid"),
}
#: 文本列表里的「歌手 - 歌名」分隔（只看带空格的短横线，歌名里的连字符不动）
_DASH = re.compile(r"\s+[-–—]\s+")
#: 纯数字时长（m:ss / h:mm:ss / 秒）
_TIME_RE = re.compile(r"^(?:(\d+):)?(\d{1,2}):(\d{1,2})$")


@dataclass
class ImportRow:
    """歌单文件里的一行（未必能播：在线身份可能缺失）。"""

    name: str = ""
    singer: str = ""
    album: str = ""
    interval: int = 0
    source: str = ""
    songmid: str = ""
    cover: str = ""
    path: str = ""
    #: 原始行文本（报错与「未匹配」列表里给用户看）
    raw: str = ""

    @property
    def has_identity(self) -> bool:
        return bool(self.source and self.songmid)

    def to_track(self) -> Track:
        return Track(
            source=self.source,
            songmid=self.songmid,
            name=self.name,
            singer=self.singer,
            album=self.album,
            interval=int(self.interval or 0),
            cover=self.cover or "",
            path=self.path or "",
        )


@dataclass
class ParsedPlaylist:
    name: str = ""
    rows: List[ImportRow] = field(default_factory=list)
    #: 识别到的格式（json / m3u8 / csv / txt）
    format: str = ""

    def __len__(self) -> int:
        return len(self.rows)


# ──────────────────────────────────────────────────────────────
# 通用工具
# ──────────────────────────────────────────────────────────────

def detect_format(path: str, data: bytes) -> str:
    """按扩展名判断；扩展名不认识时按内容嗅探。"""
    fmt = EXTENSIONS.get(Path(str(path or "")).suffix.lower(), "")
    if fmt:
        return fmt
    head = data[:4096].lstrip()
    if head[:1] in (b"{", b"["):
        return FORMAT_JSON
    if head.startswith(b"#EXTM3U"):
        return FORMAT_M3U8
    if b"," in head and (b"\n" in head):
        return FORMAT_CSV
    return FORMAT_TEXT


def decode_text(data: bytes) -> str:
    """按 UTF-8（含 BOM）→ UTF-16 → GB18030 的顺序解码。

    M3U8 实际上什么编码都有（国内播放器多数写 GBK），用 UTF-8 硬解会把中文
    变成乱码，而乱码的歌名一条都匹配不上。
    """
    for encoding in ("utf-8-sig", "utf-16", "gb18030"):
        try:
            return data.decode(encoding)
        except (UnicodeDecodeError, LookupError):
            continue
    return data.decode("utf-8", errors="replace")


def _to_int(value: Any) -> int:
    if isinstance(value, (int, float)):
        return max(0, int(value))
    text = str(value or "").strip()
    if not text:
        return 0
    m = _TIME_RE.match(text)
    if m:
        hours = int(m.group(1) or 0)
        minutes = int(m.group(2))
        seconds = int(m.group(3))
        return hours * 3600 + minutes * 60 + seconds
    # 「253.4s」/「253 秒」这类
    digits = re.match(r"^\d+", text)
    return int(digits.group(0)) if digits else 0


def load_file(path: str) -> ParsedPlaylist:
    """读一个歌单文件（抛出的异常带中文原因，界面直接显示）。"""
    target = Path(str(path or ""))
    try:
        data = target.read_bytes()
    except OSError as e:
        raise ValueError(f"读取文件失败：{e}") from e
    if not data:
        raise ValueError("文件是空的")
    fmt = detect_format(target.name, data)
    text = decode_text(data)
    return parse(text, fmt=fmt, name=target.stem)


def parse(text: str, *, fmt: str = "", name: str = "") -> ParsedPlaylist:
    """按格式解析文本；rows 为空时抛 ValueError。"""
    fmt = fmt or FORMAT_TEXT
    # 调用方可能直接把文件内容读成字符串传进来（BOM 还在），CSV 的第一列表头
    # 会因此认不出来，整份表头被当成一行数据
    if text.startswith("\ufeff"):
        text = text[1:]
    # 文件自己写的歌单名比文件名准（JSON 的 name、M3U8 的 #PLAYLIST:）
    embedded = _embedded_name(text, fmt)
    if fmt == FORMAT_JSON:
        rows = _parse_json(text)
    elif fmt == FORMAT_M3U8:
        rows = _parse_m3u8(text)
    elif fmt == FORMAT_CSV:
        rows = _parse_csv(text)
    else:
        rows = _parse_text(text)
    rows = [r for r in rows if r and (r.name or r.has_identity)]
    if not rows:
        raise ValueError("没有解析出任何歌曲")
    return ParsedPlaylist(name=embedded or name, rows=rows, format=fmt)


def _embedded_name(text: str, fmt: str) -> str:
    """从文件内容里取歌单名（没有就返回空串）。"""
    if fmt == FORMAT_JSON:
        try:
            data = json.loads(text)
        except Exception:
            return ""
        if isinstance(data, dict):
            value = data.get("name")
            if isinstance(value, str):
                return value.strip()
        return ""
    if fmt == FORMAT_M3U8:
        for line in text.splitlines()[:20]:
            line = line.strip()
            if line.upper().startswith("#PLAYLIST:"):
                return line.split(":", 1)[1].strip()
        return ""
    return ""


# ──────────────────────────────────────────────────────────────
# 解析
# ──────────────────────────────────────────────────────────────

def _row_from_dict(data: Dict[str, Any], raw: str = "") -> Optional[ImportRow]:
    if not isinstance(data, dict):
        return None
    row = ImportRow(
        name=str(data.get("name") or "").strip(),
        singer=str(data.get("singer") or "").strip(),
        album=str(data.get("album") or "").strip(),
        interval=_to_int(data.get("interval")),
        source=str(data.get("source") or "").strip(),
        songmid=str(data.get("songmid") or "").strip(),
        cover=str(data.get("cover") or "").strip(),
        path=str(data.get("path") or "").strip(),
        raw=raw,
    )
    return row if (row.name or row.has_identity) else None


def _parse_json(text: str) -> List[ImportRow]:
    try:
        data = json.loads(text)
    except Exception as e:
        raise ValueError(f"JSON 解析失败：{e}") from e
    items: Sequence[Any] = []
    if isinstance(data, dict):
        items = data.get("tracks") or data.get("songs") or data.get("playlist") or []
    elif isinstance(data, list):
        items = data
    rows = [_row_from_dict(item) for item in items if isinstance(item, dict)]
    return [r for r in rows if r is not None]


def _parse_m3u8(text: str) -> List[ImportRow]:
    rows: List[ImportRow] = []
    pending: Dict[str, Any] = {}
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith(FUSION_TAG):
            try:
                payload = json.loads(line[len(FUSION_TAG):])
            except Exception:
                continue
            if isinstance(payload, dict):
                pending = payload
            continue
        if line.upper().startswith("#EXTINF:"):
            body = line[len("#EXTINF:"):]
            duration = 0
            title = body
            if "," in body:
                head, title = body.split(",", 1)
                duration = _to_int(head)
            else:
                duration = _to_int(body)
            pending["interval"] = pending.get("interval") or duration
            title = title.strip()
            if title and not pending.get("name"):
                if " - " in title:
                    singer, name = title.split(" - ", 1)
                    pending.setdefault("singer", singer.strip())
                    pending.setdefault("name", name.strip())
                else:
                    pending.setdefault("name", title)
            continue
        if line.startswith("#"):
            continue
        # 位置行：fusion:// 里带身份，本地文件路径也能反推
        row = _row_from_dict(pending, raw=line)
        if row is None and line:
            row = ImportRow(name=Path(line).stem, path=line, raw=line)
            _fill_from_virtual_url(row, line)
        elif row is not None:
            _fill_from_virtual_url(row, line)
            if not row.path and not line.startswith(VIRTUAL_SCHEME):
                row.path = line
        if row is not None:
            rows.append(row)
        pending = {}
    return rows


def _fill_from_virtual_url(row: ImportRow, line: str) -> None:
    """从 fusion://track?source=xx&id=yy 里补回音源身份。"""
    if not line.startswith(VIRTUAL_SCHEME):
        return
    query = line.split("?", 1)[1] if "?" in line else ""
    for part in query.split("&"):
        if "=" not in part:
            continue
        key, value = part.split("=", 1)
        if key == "source" and not row.source:
            row.source = value
        elif key in ("id", "songmid") and not row.songmid:
            row.songmid = value


def _parse_csv(text: str) -> List[ImportRow]:
    reader = csv.reader(io.StringIO(text))
    try:
        header = next(reader)
    except StopIteration:
        return []
    mapping = _map_header(header)
    # 没有表头（第一行就是数据）时按固定列序兜底
    if not mapping:
        mapping = {"name": 0, "singer": 1, "album": 2, "interval": 3, "source": 4, "songmid": 5}
        first = header
    else:
        first = None

    def build(cells: List[str]) -> Optional[ImportRow]:
        def at(key: str) -> str:
            index = mapping.get(key)
            if index is None or index >= len(cells):
                return ""
            return str(cells[index] or "").strip()

        row = ImportRow(
            name=at("name"),
            singer=at("singer"),
            album=at("album"),
            interval=_to_int(at("interval")),
            source=at("source"),
            songmid=at("songmid"),
            raw=",".join(cells),
        )
        return row if (row.name or row.has_identity) else None

    rows: List[ImportRow] = []
    if first is not None:
        row = build(first)
        if row:
            rows.append(row)
    for cells in reader:
        if not cells or not any(str(c).strip() for c in cells):
            continue
        row = build(cells)
        if row:
            rows.append(row)
    return rows


def _map_header(header: Iterable[str]) -> Dict[str, int]:
    lowered = [str(h or "").strip().lower() for h in header]
    mapping: Dict[str, int] = {}
    for key, aliases in _CSV_ALIASES.items():
        for alias in aliases:
            alias_low = alias.lower()
            if alias_low in lowered:
                mapping[key] = lowered.index(alias_low)
                break
    # 至少要认出「名称」这一列，否则当作没有表头
    return mapping if "name" in mapping else {}


def _parse_text(text: str) -> List[ImportRow]:
    rows: List[ImportRow] = []
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        singer = ""
        name = line
        if " - " in line:
            left, right = line.split(" - ", 1)
            singer, name = left.strip(), right.strip()
        row = ImportRow(name=name, singer=singer, raw=line)
        if row.name:
            rows.append(row)
    return rows


# ──────────────────────────────────────────────────────────────
# 写出
# ──────────────────────────────────────────────────────────────

def _location(track: Track) -> str:
    if track.is_local and track.path:
        return track.path
    if track.source and track.songmid:
        return f"{VIRTUAL_SCHEME}?source={track.source}&id={track.songmid}"
    return ""


def dump_m3u8(name: str, tracks: Iterable[Track]) -> str:
    lines = ["#EXTM3U", f"#PLAYLIST:{name or '歌单'}"]
    for track in tracks:
        seconds = int(track.interval or 0)
        title = f"{track.singer} - {track.name}" if track.singer else track.name
        lines.append(f"#EXTINF:{seconds},{title}")
        payload = {
            "source": track.source,
            "songmid": track.songmid,
            "name": track.name,
            "singer": track.singer,
            "album": track.album,
            "interval": seconds,
        }
        if track.cover:
            payload["cover"] = track.cover
        lines.append(FUSION_TAG + json.dumps(payload, ensure_ascii=False, separators=(",", ":")))
        location = _location(track)
        if location:
            lines.append(location)
        lines.append("")
    return "\n".join(lines)


def dump_csv(tracks: Iterable[Track]) -> str:
    buffer = io.StringIO()
    writer = csv.writer(buffer, lineterminator="\r\n")
    writer.writerow(CSV_HEADER)
    for track in tracks:
        writer.writerow([
            track.name,
            track.singer,
            track.album,
            int(track.interval or 0),
            track.source,
            track.songmid,
        ])
    return "\ufeff" + buffer.getvalue()


def dump_json(name: str, tracks: Iterable[Track]) -> Dict[str, Any]:
    return {
        "format": PLAYLIST_FORMAT,
        "schema_version": SCHEMA_VERSION,
        "name": name or "歌单",
        "exported_at": int(time.time()),
        "tracks": [t.to_dict() for t in tracks],
    }


def write_file(path: str, fmt: str, name: str, tracks: Iterable[Track]) -> int:
    """按格式写盘，返回写出的曲目数。调用方负责挑路径与处理异常。"""
    items = list(tracks)
    fmt = fmt.lower()
    if fmt == FORMAT_M3U8:
        text = dump_m3u8(name, items)
    elif fmt == FORMAT_CSV:
        text = dump_csv(items)
    elif fmt == FORMAT_JSON:
        text = json.dumps(dump_json(name, items), ensure_ascii=False, indent=1)
    else:
        raise ValueError(f"不支持的导出格式：{fmt}")
    target = Path(path)
    target.parent.mkdir(parents=True, exist_ok=True)
    # 与全局落盘策略一致：先写临时文件再原子替换，写到一半失败不会留下半个歌单
    from .. import jsonio

    jsonio.atomic_write_bytes(target, text.encode("utf-8"))
    return len(items)


def suggest_filename(name: str, fmt: str) -> str:
    from .naming import sanitize_filename

    stem = sanitize_filename(name or "歌单", "歌单")
    return stem + EXPORT_SUFFIX.get(fmt, ".m3u8")
