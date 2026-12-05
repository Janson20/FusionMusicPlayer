package com.fusionlab.fusionmusic.core.util

import com.fusionlab.fusionmusic.core.model.MusicInfo
import com.fusionlab.fusionmusic.core.model.Track

/**
 * 跨音源「同一首歌」判定：歌名 + 歌手 + 时长。
 *
 * 歌单导入与跨源歌词兜底都要回答同一个问题：搜索结果里哪一条才是**我这一首**，
 * 而不是同名翻唱、伴奏、Live 版或另一位歌手的同名单曲。规则与桌面端
 * app/core/trackmatch.py 逐条对应（双端必须一致，否则同一份歌单在两端
 * 导入出来的曲目会不同）：
 *
 * - 歌名：完全同名 > 去掉括号版本后同名 > 互相包含。拿不到时长时只认
 *   「完全同名」—— 否则「不存在的歌」会匹配到搜索结果里碰巧包含这几个字的标题。
 * - 歌手：按分隔符拆成集合后取交集。周杰伦 与 周杰伦、费玉清 算匹配（合唱版），
 *   周杰伦 与 林俊杰 直接判定失败：同名不同人的情况下时长往往也接近，只靠时长挡不住。
 * - 时长：15 秒容差，任一方未知时放行（记为 0 分）。
 *
 * 这里不联网、不碰 UI，候选由调用方自己搜好传进来。
 */
object TrackMatcher {
    /** 时长容差（秒），与桌面端 trackmatch.DURATION_TOLERANCE 一致。 */
    const val DURATION_TOLERANCE = 15

    /** 时长差小于这个值视为「同一版本」（现场版 / remaster 常常差一两秒）。 */
    const val DURATION_CLOSE = 5

    /** 歌手分隔符：全应用统一用「、」，但导入来的第三方数据什么写法都有。 */
    private val SINGER_SPLIT = Regex("[、,，/&;；]|\\s+feat\\.?\\s+|\\s+ft\\.?\\s+", RegexOption.IGNORE_CASE)

    /** 标题里的版本说明（(Live) / 【伴奏】/ [Remix] …）。 */
    private val BRACKETS = Regex("[（(\\[【<].*?[）)\\]】>]")

    /** 归一化时抹掉的标点（不参与比较）。 */
    private val PUNCT = Regex("[\\s·・\\-—–_’‘“”!！?？.,。…~～]+")

    /** 「A - B」这类拼接标题（第三方导出的 歌手 - 歌名）。 */
    private val DASH_SPLIT = Regex("\\s+[-–—]\\s+")

    /** 比较用的归一化：去空白与常见标点、转小写。 */
    fun normalizeText(text: String?): String = PUNCT.replace(text.orEmpty(), "").lowercase()

    /** 去掉版本说明后的标题主干（晴天 (Live) → 晴天）。 */
    fun coreTitle(name: String?): String = BRACKETS.replace(name.orEmpty(), "").trim()

    /** 把歌手串拆成集合（周杰伦、费玉清 → {周杰伦, 费玉清}）。 */
    fun singerSet(singer: String?): Set<String> {
        val out = LinkedHashSet<String>()
        for (part in SINGER_SPLIT.split(singer.orEmpty())) {
            val key = normalizeText(part)
            if (key.isNotEmpty()) out.add(key)
        }
        return out
    }

    /**
     * 把「歌手 - 歌名」拆开（拆不开时歌手为空、整串当歌名）。
     *
     * 只看带空格的短横线：歌名里的连字符（例如「G-DRAGON」）不该被当成歌手分隔。
     */
    fun splitDashTitle(text: String?): Pair<String, String> {
        val raw = text.orEmpty().trim()
        val parts = DASH_SPLIT.split(raw, limit = 2)
        if (parts.size == 2 && parts[0].trim().isNotEmpty() && parts[1].trim().isNotEmpty()) {
            return parts[1].trim() to parts[0].trim()
        }
        return raw to ""
    }

    /** 给一条候选打分（null = 不是同一首）。三个字段分开传，方便调用方复用原始数据。 */
    fun score(
        candidateName: String,
        candidateSinger: String,
        candidateInterval: Int,
        name: String,
        singer: String,
        interval: Int
    ): Int? {
        val hasDuration = interval > 0 && candidateInterval > 0
        val title = titleScore(name, candidateName, hasDuration) ?: return null
        val artist = singerScore(singerSet(singer), singerSet(candidateSinger)) ?: return null
        val duration = durationScore(interval, candidateInterval) ?: return null
        return title * 10 + artist * 3 + duration
    }

    fun score(candidate: MusicInfo, name: String, singer: String, interval: Int): Int? =
        score(candidate.name, candidate.singer, candidate.interval, name, singer, interval)

    fun score(candidate: Track, name: String, singer: String, interval: Int): Int? =
        score(candidate.name, candidate.singer, candidate.interval, name, singer, interval)

    /**
     * 从候选里挑最像的一条；都不像时返回 null。
     *
     * preferSources 只是同分时的次序偏好，不会让一个不匹配的候选胜出。
     */
    fun pickBest(
        candidates: List<MusicInfo>,
        name: String,
        singer: String,
        interval: Int,
        preferSources: List<String> = emptyList()
    ): MusicInfo? = pickBestInternal(candidates, name, singer, interval, preferSources) { candidate ->
        MatchFields(candidate.name, candidate.singer, candidate.interval, candidate.source)
    }

    fun pickBest(
        candidates: List<Track>,
        name: String,
        singer: String,
        interval: Int,
        preferSources: List<String> = emptyList()
    ): Track? = pickBestInternal(candidates, name, singer, interval, preferSources) { candidate ->
        MatchFields(candidate.name, candidate.singer, candidate.interval, candidate.source)
    }

    /** 歌名匹配分：3 完全同名 / 2 主干同名 / 1 包含；null 表示不是同一首。 */
    private fun titleScore(wanted: String, candidate: String, hasDuration: Boolean): Int? {
        val full = normalizeText(wanted)
        val cand = normalizeText(candidate)
        if (full.isEmpty() || cand.isEmpty()) return null
        if (full == cand) return 3
        val wantedCore = normalizeText(coreTitle(wanted))
        val candCore = normalizeText(coreTitle(candidate))
        if (wantedCore.isNotEmpty() && wantedCore == candCore) {
            // 去掉括号版本后同名也要时长作证：「晴天」对「晴天（深情版）」在没有
            // 时长的情况下无法区分翻唱，宁可留成未匹配让用户手动确认。
            return if (hasDuration) 2 else null
        }
        if (!hasDuration) {
            // 没有时长作证时不敢认「包含」关系（晴天 vs 晴天（深情版））。
            return null
        }
        if (wantedCore.isNotEmpty() && candCore.isNotEmpty() &&
            (wantedCore.contains(candCore) || candCore.contains(wantedCore))
        ) {
            return 1
        }
        return null
    }

    /** 歌手匹配分：3 完全一致 / 2 有交集 / 1 一方为空；null 表示冲突。 */
    private fun singerScore(wanted: Set<String>, candidate: Set<String>): Int? {
        if (wanted.isEmpty() || candidate.isEmpty()) return 1
        if (wanted == candidate) return 3
        if (wanted.any { candidate.contains(it) }) return 2
        // 一方是另一方的子串（未按分隔符写的英文歌手名，例如 GARNiDELiA 与 GARNiDELiA、xxx）
        for (a in wanted) {
            for (b in candidate) {
                if (a.isNotEmpty() && b.isNotEmpty() && (a.contains(b) || b.contains(a))) return 2
            }
        }
        return null
    }

    /** 时长分：3 接近 / 2 容差内 / 0 未知；null 表示差太远。 */
    private fun durationScore(wanted: Int, candidate: Int): Int? {
        if (wanted <= 0 || candidate <= 0) return 0
        val diff = kotlin.math.abs(candidate - wanted)
        if (diff <= DURATION_CLOSE) return 3
        if (diff <= DURATION_TOLERANCE) return 2
        return null
    }

    private data class MatchFields(
        val name: String,
        val singer: String,
        val interval: Int,
        val source: String
    )

    private data class MatchKey(
        val total: Int,
        val sourceRank: Int,
        val durationDiff: Int
    ) : Comparable<MatchKey> {
        override fun compareTo(other: MatchKey): Int {
            // 先比总分（越高越好），再比音源偏好，最后比时长更接近
            if (total != other.total) return other.total.compareTo(total)
            if (sourceRank != other.sourceRank) return sourceRank.compareTo(other.sourceRank)
            return durationDiff.compareTo(other.durationDiff)
        }
    }

    private fun <T> pickBestInternal(
        candidates: List<T>,
        name: String,
        singer: String,
        interval: Int,
        preferSources: List<String>,
        fields: (T) -> MatchFields
    ): T? {
        val order = HashMap<String, Int>(preferSources.size * 2)
        preferSources.forEachIndexed { index, source ->
            if (!order.containsKey(source)) order[source] = index
        }
        var best: T? = null
        var bestKey: MatchKey? = null
        for (candidate in candidates) {
            val item = fields(candidate)
            val total = score(item.name, item.singer, item.interval, name, singer, interval) ?: continue
            val key = MatchKey(
                total = total,
                sourceRank = order[item.source] ?: preferSources.size,
                durationDiff = if (item.interval > 0 && interval > 0) {
                    kotlin.math.abs(item.interval - interval)
                } else {
                    999
                }
            )
            val current = bestKey
            if (current == null || key < current) {
                best = candidate
                bestKey = key
            }
        }
        return best
    }
}
