package com.fusionlab.fusionmusic.data.source

import android.content.Context
import com.fusionlab.fusionmusic.core.util.AppLog
import com.fusionlab.fusionmusic.core.util.JsonFiles
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.util.Locale

/**
 * 单个音源的累计计数（schema 与桌面端 app/core/source_health.py 一致）。
 *
 * 全部是「累计值」而不是滑动窗口：样本到顶后折半，保留最近表现权重即可，
 * 不需要额外的环形缓冲。
 */
@Serializable
data class SourceHealthEntry(
    @SerialName("search_ok") val searchOk: Int = 0,
    @SerialName("search_fail") val searchFail: Int = 0,
    @SerialName("url_ok") val urlOk: Int = 0,
    @SerialName("url_fail") val urlFail: Int = 0,
    @SerialName("latency_ms") val latencyMs: Int = 0,
    val samples: Int = 0,
    @SerialName("last_ok") val lastOk: Long = 0L,
    @SerialName("last_fail") val lastFail: Long = 0L
)

@Serializable
data class SourceHealthFile(
    val version: Int = SourceHealth.SCHEMA_VERSION,
    val sources: Map<String, SourceHealthEntry> = emptyMap()
)

/** 给界面看的派生统计（成功率 / 平均耗时 / 是否近期不可用）。 */
data class SourceHealthStats(
    val source: String,
    val ok: Int,
    val fail: Int,
    val samples: Int,
    val successRate: Double,
    val avgMs: Int,
    val degraded: Boolean,
    val lastOk: Long,
    val lastFail: Long
) {
    /** 成功率文案；没有样本时和桌面端一样显示「暂无数据」。 */
    val rateText: String
        get() = if (samples > 0) String.format(Locale.US, "%.0f%%", successRate * 100.0) else "暂无数据"

    val avgText: String
        get() = if (avgMs > 0) avgMs.toString() + " ms" else ""

    val statusText: String
        get() = when {
            degraded -> "近期不可用"
            samples > 0 -> "正常"
            else -> "未使用"
        }
}

/**
 * 音源健康度：按音源记成功率与耗时，用来把不稳定的源自动往后排。
 *
 * 可靠性问题不能等用户发现「某首歌放不出来」才暴露：实际情况往往是某个源开始
 * 风控、返回空结果或 403，另外几个源还好着，跨源兜底照样能播，只是每次都先从
 * 最差的那个源试一遍。所以这里在**取地址与搜索这两个真正的网络入口**记一笔
 * （记账点只在 data/source/SourceRegistry.kt，不要到处 record）。
 *
 * 判定：样本数够（8 次）且成功率低于 50% 时标记「近期不可用」，兜底顺序里排到
 * 最后；重新成功几次后自然恢复。数据落 data/source_health.json，双端同一 schema
 * （数据包会带上它，换机后不必从零积累）。
 */
class SourceHealth(context: Context, private val log: AppLog? = null) {
    private val dataDir = File(context.filesDir, "data").apply { mkdirs() }
    private val file = File(dataDir, FILE_NAME)
    private val lock = Any()
    private val saveLock = Any()
    private var sources: MutableMap<String, SourceHealthEntry> = LinkedHashMap()

    init {
        load()
    }

    // ── 持久化 ──────────────────────────────────────────────

    fun reload() {
        load()
    }

    private fun load() = synchronized(lock) {
        val loaded = JsonFiles.read(file, SourceHealthFile())
        sources = LinkedHashMap(loaded.sources)
    }

    private fun save() {
        synchronized(saveLock) {
            val snapshot = synchronized(lock) { SourceHealthFile(SCHEMA_VERSION, LinkedHashMap(sources)) }
            try {
                JsonFiles.writeAtomic(file, snapshot)
            } catch (error: Exception) {
                log?.w("SourceHealth", "保存音源健康度失败：" + error.message)
            }
        }
    }

    // ── 记账 ────────────────────────────────────────────────

    /** 搜索入口记账：接口通了（哪怕没搜到）算成功，抛异常算失败。 */
    fun recordSearch(sourceId: String, ok: Boolean, elapsedMs: Int = 0) {
        record(sourceId, "search", ok, elapsedMs)
    }

    /**
     * 取播放地址入口记账。
     *
     * 这里与搜索不同：拿不到地址本身就是「这个源这次没给出可播结果」，
     * 与桌面端 get_music_url_exact 的口径一致，算失败。
     */
    fun recordUrl(sourceId: String, ok: Boolean, elapsedMs: Int = 0) {
        record(sourceId, "url", ok, elapsedMs)
    }

    private fun record(sourceId: String, kind: String, ok: Boolean, elapsedMs: Int) {
        if (sourceId.isBlank()) return
        synchronized(lock) {
            val entry = sources[sourceId] ?: SourceHealthEntry()
            val latency = clampCounter(entry.latencyMs + elapsedMs.coerceAtLeast(0))
            val next = when (kind) {
                "search" -> entry.copy(
                    searchOk = if (ok) clampCounter(entry.searchOk + 1) else entry.searchOk,
                    searchFail = if (ok) entry.searchFail else clampCounter(entry.searchFail + 1)
                )
                else -> entry.copy(
                    urlOk = if (ok) clampCounter(entry.urlOk + 1) else entry.urlOk,
                    urlFail = if (ok) entry.urlFail else clampCounter(entry.urlFail + 1)
                )
            }
            sources[sourceId] = next.copy(
                latencyMs = latency,
                samples = clampCounter(entry.samples + 1),
                lastOk = if (ok) nowSeconds() else entry.lastOk,
                lastFail = if (ok) entry.lastFail else nowSeconds()
            )
        }
        // 与桌面端一致：每次记账立刻落盘，进程被杀也不丢最近几次统计
        save()
    }

    // ── 统计 ────────────────────────────────────────────────

    fun raw(sourceId: String): SourceHealthEntry? = synchronized(lock) { sources[sourceId] }

    fun stats(sourceId: String): SourceHealthStats {
        val entry = raw(sourceId) ?: SourceHealthEntry()
        val ok = entry.searchOk + entry.urlOk
        val fail = entry.searchFail + entry.urlFail
        val total = ok + fail
        val rate = if (total > 0) ok.toDouble() / total else 0.0
        val avgMs = if (entry.samples > 0) entry.latencyMs / entry.samples else 0
        // 样本太少时不下结论：一次失败不该把源判成坏源
        val degraded = entry.samples >= MIN_SAMPLES && total > 0 && rate < BAD_RATE
        return SourceHealthStats(
            source = sourceId,
            ok = ok,
            fail = fail,
            samples = entry.samples,
            successRate = rate,
            avgMs = avgMs,
            degraded = degraded,
            lastOk = entry.lastOk,
            lastFail = entry.lastFail
        )
    }

    fun snapshot(sourceIds: List<String>? = null): List<SourceHealthStats> {
        val ids = synchronized(lock) { sourceIds?.toList() ?: sources.keys.toList() }
        return ids.map { stats(it) }
    }

    /**
     * 把音源按健康度重排：不可用的挪到最后，其余保持原顺序。
     *
     * 只做「降级」不做「剔除」：一个源可能只是刚才那次请求失败，彻底不给它
     * 机会会让兜底少一条路。
     */
    fun order(sourceIds: List<String>, demote: Boolean = true): List<String> {
        if (!demote) return sourceIds
        if (synchronized(lock) { sources.isEmpty() }) return sourceIds
        val healthy = ArrayList<String>(sourceIds.size)
        val degraded = ArrayList<String>()
        for (sourceId in sourceIds) {
            if (stats(sourceId).degraded) degraded.add(sourceId) else healthy.add(sourceId)
        }
        return healthy + degraded
    }

    fun reset(sourceId: String? = null) {
        synchronized(lock) {
            if (sourceId.isNullOrBlank()) sources.clear() else sources.remove(sourceId)
        }
        save()
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L

    /** 计数上限：一直累加没有意义，到顶就折半（保留「最近表现」的权重）。 */
    private fun clampCounter(value: Int): Int {
        val safe = value.coerceAtLeast(0)
        return if (safe > MAX_COUNTER) safe / 2 else safe
    }

    companion object {
        const val SCHEMA_VERSION = 1

        /** 至少这么多次样本才敢下「不可用」的结论。 */
        const val MIN_SAMPLES = 8

        /** 低于这个成功率算不可用。 */
        const val BAD_RATE = 0.5

        /** 计数上限。 */
        const val MAX_COUNTER = 10_000

        const val FILE_NAME = "source_health.json"
    }
}
