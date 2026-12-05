"""音源健康度：按音源记成功率与耗时，用来把不稳定的源自动往后排。

用户故事只说了「音源失效时要能快速换源」，没说怎么知道它失效了。纯靠用户发现
「某首歌放不出来」太慢 —— 实际情况是某个源开始风控、返回空结果或 403，另外几个
源还好着，跨源兜底照样能播，只是每次都先从最差的那个源试一遍。

所以这里在**取地址与搜索这两个真正的网络入口**记一笔，按源累计：

* 成功 / 失败次数，累计耗时与样本数；
* 最近成功、最近失败时间。

判定：样本数够（默认 8 次）且成功率低于 50% 时标记为「近期不可用」，兜底顺序里
排到最后；重新成功几次后自动恢复。数据落 data/source_health.json，双端同一 schema
（数据包会带上它，换机后不必从零积累）。
"""

from __future__ import annotations

import logging
import threading
import time
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional

from .. import jsonio, paths

logger = logging.getLogger(__name__)

SCHEMA_VERSION = 1
#: 至少这么多次样本才敢下「不可用」的结论
MIN_SAMPLES = 8
#: 低于这个成功率算不可用
BAD_RATE = 0.5
#: 计数上限：一直累加没有意义，到顶就折半（保留「最近表现」的权重）
MAX_COUNTER = 10_000
#: 落盘节流（秒）：每搜索一次就写一遍 JSON 太浪费，攒几秒再写
SAVE_INTERVAL = 4.0


def _clamp_counter(value: int) -> int:
    value = max(0, int(value or 0))
    return value // 2 if value > MAX_COUNTER else value


class SourceHealth:
    """音源健康度的读写与排序（线程安全 + 原子落盘）。"""

    def __init__(self, path: Optional[Path] = None):
        self._path = Path(path) if path else paths.data_dir() / "source_health.json"
        self._lock = threading.RLock()
        self._sources: Dict[str, Dict[str, int]] = {}
        self._dirty = False
        self._last_save = 0.0
        self.load()

    # ── 持久化 ──────────────────────────────────────────────

    def load(self) -> None:
        with self._lock:
            raw = jsonio.read_json(self._path, {"version": SCHEMA_VERSION, "sources": {}})
            sources = raw.get("sources") if isinstance(raw, dict) else None
            out: Dict[str, Dict[str, int]] = {}
            for key, value in (sources or {}).items():
                if isinstance(value, dict):
                    out[str(key)] = {k: int(v or 0) for k, v in value.items() if isinstance(v, (int, float))}
            self._sources = out

    def save(self) -> None:
        with self._lock:
            payload = {"version": SCHEMA_VERSION, "sources": dict(self._sources)}
            self._dirty = False
            self._last_save = time.monotonic()
        try:
            jsonio.atomic_write_json(self._path, payload, indent=1)
        except OSError as e:
            logger.warning("音源健康度保存失败: %s", e)

    def save_if_dirty(self) -> None:
        """按 SAVE_INTERVAL 节流落盘；退出前用 flush 保证写掉。"""
        with self._lock:
            dirty = self._dirty
        if not dirty:
            return
        if time.monotonic() - self._last_save < SAVE_INTERVAL:
            return
        self.save()

    def flush(self) -> None:
        with self._lock:
            dirty = self._dirty
        if dirty:
            self.save()

    # ── 记账 ────────────────────────────────────────────────

    def _entry(self, source_id: str) -> Dict[str, int]:
        key = str(source_id or "")
        entry = self._sources.get(key)
        if entry is None:
            entry = {
                "search_ok": 0,
                "search_fail": 0,
                "url_ok": 0,
                "url_fail": 0,
                "latency_ms": 0,
                "samples": 0,
                "last_ok": 0,
                "last_fail": 0,
            }
            self._sources[key] = entry
        return entry

    def _record(self, source_id: str, kind: str, ok: bool, elapsed_ms: int) -> None:
        key = str(source_id or "")
        if not key:
            return
        with self._lock:
            entry = self._entry(key)
            field = f"{kind}_{'ok' if ok else 'fail'}"
            entry[field] = _clamp_counter(entry.get(field, 0) + 1)
            entry["samples"] = _clamp_counter(entry.get("samples", 0) + 1)
            entry["latency_ms"] = _clamp_counter(entry.get("latency_ms", 0) + max(0, int(elapsed_ms or 0)))
            entry["last_ok" if ok else "last_fail"] = int(time.time())
            self._dirty = True

    def record_search(self, source_id: str, ok: bool, elapsed_ms: int = 0) -> None:
        self._record(source_id, "search", ok, elapsed_ms)
        self.save_if_dirty()

    def record_url(self, source_id: str, ok: bool, elapsed_ms: int = 0) -> None:
        self._record(source_id, "url", ok, elapsed_ms)
        self.save_if_dirty()

    # ── 统计 ────────────────────────────────────────────────

    def raw(self, source_id: str) -> Dict[str, int]:
        with self._lock:
            return dict(self._sources.get(str(source_id or "")) or {})

    def stats(self, source_id: str) -> Dict[str, Any]:
        entry = self.raw(source_id)
        ok = int(entry.get("search_ok", 0)) + int(entry.get("url_ok", 0))
        fail = int(entry.get("search_fail", 0)) + int(entry.get("url_fail", 0))
        total = ok + fail
        samples = int(entry.get("samples", 0))
        latency = int(entry.get("latency_ms", 0))
        rate = (ok / total) if total else 0.0
        avg_ms = int(latency / samples) if samples else 0
        degraded = samples >= MIN_SAMPLES and total > 0 and rate < BAD_RATE
        return {
            "source": str(source_id or ""),
            "ok": ok,
            "fail": fail,
            "samples": samples,
            "success_rate": rate,
            "avg_ms": avg_ms,
            "degraded": bool(degraded),
            "last_ok": int(entry.get("last_ok", 0)),
            "last_fail": int(entry.get("last_fail", 0)),
        }

    def snapshot(self, source_ids: Optional[Iterable[str]] = None) -> List[Dict[str, Any]]:
        with self._lock:
            ids = list(source_ids) if source_ids is not None else list(self._sources.keys())
        return [self.stats(source_id) for source_id in ids]

    def order(self, source_ids: Iterable[str], *, demote: bool = True) -> List[str]:
        """把音源按健康度重排：不可用的挪到最后，其余保持原顺序。

        只做「降级」不做「剔除」：一个源可能只是刚才那次请求失败，彻底不给它
        机会会让兜底少一条路。
        """
        items = [str(s) for s in source_ids]
        if not demote or not self._sources:
            return items
        healthy: List[str] = []
        degraded: List[str] = []
        for source_id in items:
            (degraded if self.stats(source_id)["degraded"] else healthy).append(source_id)
        return healthy + degraded

    def reset(self, source_id: Optional[str] = None) -> None:
        with self._lock:
            if source_id:
                self._sources.pop(str(source_id), None)
            else:
                self._sources.clear()
        self.save()
