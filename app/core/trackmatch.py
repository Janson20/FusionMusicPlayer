"""跨音源「同一首歌」判定：歌名 + 歌手 + 时长。

歌单导入（app.core.playlist_files）与跨源歌词兜底都要回答同一个问题：搜索结果里
哪一条才是**我这一首**，而不是同名翻唱、伴奏、Live 版或另一位歌手的同名单曲。
这个判断原先散在网易云的歌手页 / 专辑页 / 百科里（各自「按名字定位」一次），
每一处都得重新讨论一遍容差与优先级；导入几百行歌单时更不可能各写一套，所以抽成
一个纯函数模块，双端共用同一套规则。

三条规则（与项目既有的行为语义一致）：

* **歌名**：完全同名 > 去掉括号版本后同名 > 互相包含。拿不到时长时只认「完全同名」，
  否则「不存在的歌」会匹配到搜索结果里碰巧包含这几个字的标题。
* **歌手**：按分隔符拆成集合后取交集。周杰伦 与 周杰伦、费玉清 算匹配（合唱版），
  周杰伦 与 林俊杰 直接判定失败 —— 同名不同人的情况下时长往往也接近，
  只靠时长挡不住。
* **时长**：15 秒容差（与跨源兜底同一个口径，见
  app.sources.base.DURATION_TOLERANCE）。任一方时长未知时放行。

这里不联网、不碰 Qt，候选由调用方自己搜好传进来。
"""

from __future__ import annotations

import re
from typing import Iterable, List, Optional, Sequence

#: 时长容差（秒）。与 app.sources.base.DURATION_TOLERANCE 保持一致
DURATION_TOLERANCE = 15
#: 时长差小于这个值视为「同一版本」（现场版 / remaster 常常差一两秒）
DURATION_CLOSE = 5

#: 歌手分隔符：全应用统一用「、」，但导入来的第三方数据什么写法都有
_SINGER_SPLIT = re.compile(r"[、,，/&;；]|\s+feat\.?\s+|\s+ft\.?\s+", re.IGNORECASE)
#: 标题里的版本说明（(Live) / 【伴奏】/ [Remix] …）
_BRACKETS = re.compile(r"[（(\[【<].*?[）)\]】>]")
#: 归一化时抹掉的标点（不参与比较）
_PUNCT = re.compile(r"[\s·・\-—–_’‘“”!！?？.,。…~～]+")
#: 「A - B」这类拼接标题（第三方导出的 歌手 - 歌名）
_DASH_SPLIT = re.compile(r"\s+[-–—]\s+")


def normalize_text(text: object) -> str:
    """比较用的归一化：去空白与常见标点、转小写。"""
    return _PUNCT.sub("", str(text or "")).lower()


def core_title(name: object) -> str:
    """去掉版本说明后的标题主干（晴天 (Live) → 晴天）。"""
    return _BRACKETS.sub("", str(name or "")).strip()


def singer_set(singer: object) -> set:
    """把歌手串拆成集合（周杰伦、费玉清 → {周杰伦, 费玉清}）。"""
    out = set()
    for part in _SINGER_SPLIT.split(str(singer or "")):
        key = normalize_text(part)
        if key:
            out.add(key)
    return out


def _title_score(wanted: str, candidate: str, has_duration: bool) -> Optional[int]:
    """歌名匹配分：3 完全同名 / 2 主干同名 / 1 包含；None 表示不是同一首。"""
    full = normalize_text(wanted)
    cand = normalize_text(candidate)
    if not full or not cand:
        return None
    if full == cand:
        return 3
    wanted_core = normalize_text(core_title(wanted))
    cand_core = normalize_text(core_title(candidate))
    if wanted_core and wanted_core == cand_core:
        # 去掉括号版本后同名也要时长作证：「晴天」对「晴天（深情版）」在没有
        # 时长的情况下无法区分翻唱，宁可留成未匹配让用户手动确认
        return 2 if has_duration else None
    if not has_duration:
        # 没有时长作证时不敢认「包含」关系（晴天 vs 晴天（深情版））
        return None
    if wanted_core and cand_core and (wanted_core in cand_core or cand_core in wanted_core):
        return 1
    return None


def _singer_score(wanted: set, candidate: set) -> Optional[int]:
    """歌手匹配分：3 完全一致 / 2 有交集 / 1 一方为空；None 表示冲突。"""
    if not wanted or not candidate:
        return 1
    if wanted == candidate:
        return 3
    if wanted & candidate:
        return 2
    # 一方是另一方的子串（GARNiDELiA vs GARNiDELiA、xxx 这种未按分隔符写的）
    for a in wanted:
        for b in candidate:
            if a and b and (a in b or b in a):
                return 2
    return None


def _duration_score(wanted: int, candidate: int) -> Optional[int]:
    if int(wanted or 0) <= 0 or int(candidate or 0) <= 0:
        return 0
    diff = abs(int(candidate) - int(wanted))
    if diff <= DURATION_CLOSE:
        return 3
    if diff <= DURATION_TOLERANCE:
        return 2
    return None


def score(
    candidate: object,
    name: object,
    singer: object = "",
    interval: int = 0,
) -> Optional[int]:
    """给一条候选打分（None = 不是同一首）。

    candidate 只要有 name / singer / interval 三个属性即可（MusicInfo 与 Track
    都满足），方便两边复用。
    """
    cand_name = getattr(candidate, "name", "")
    cand_singer = getattr(candidate, "singer", "")
    cand_interval = int(getattr(candidate, "interval", 0) or 0)
    has_duration = int(interval or 0) > 0 and cand_interval > 0

    t = _title_score(str(name or ""), str(cand_name or ""), has_duration)
    if t is None:
        return None
    s = _singer_score(singer_set(singer), singer_set(cand_singer))
    if s is None:
        return None
    d = _duration_score(int(interval or 0), cand_interval)
    if d is None:
        return None
    return t * 10 + s * 3 + d


def pick_best(
    candidates: Iterable[object],
    name: object,
    singer: object = "",
    interval: int = 0,
    *,
    prefer_sources: Sequence[str] = (),
) -> Optional[object]:
    """从候选里挑最像的一条；都不像时返回 None。

    prefer_sources 只是同分时的次序偏好，不会让一个不匹配的候选胜出。
    """
    best = None
    best_key = None
    order = {str(s): i for i, s in enumerate(prefer_sources)}
    for cand in candidates or []:
        if cand is None:
            continue
        total = score(cand, name, singer, interval)
        if total is None:
            continue
        # 同分时优先用户偏好的音源，其次时长更接近的
        src = str(getattr(cand, "source", "") or "")
        src_rank = order.get(src, len(order))
        cand_interval = int(getattr(cand, "interval", 0) or 0)
        diff = abs(cand_interval - int(interval or 0)) if cand_interval and int(interval or 0) else 999
        key = (-total, src_rank, diff)
        if best_key is None or key < best_key:
            best, best_key = cand, key
    return best


def split_dash_title(text: str) -> tuple:
    """把「歌手 - 歌名」拆开（拆不开时歌手为空、整串当歌名）。"""
    raw = str(text or "").strip()
    parts = _DASH_SPLIT.split(raw, maxsplit=1)
    if len(parts) == 2 and parts[0].strip() and parts[1].strip():
        return parts[1].strip(), parts[0].strip()
    return raw, ""


def clean_rows(rows: Iterable[object]) -> List[object]:
    """过滤掉空行（导入时的通用收尾）。"""
    return [r for r in rows if r is not None]
