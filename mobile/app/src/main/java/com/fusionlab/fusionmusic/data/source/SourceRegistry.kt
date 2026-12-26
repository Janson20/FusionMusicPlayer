package com.fusionlab.fusionmusic.data.source

import com.fusionlab.fusionmusic.core.model.MusicInfo
import com.fusionlab.fusionmusic.core.model.QualityLevel
import com.fusionlab.fusionmusic.core.model.SourceRegistryMeta
import com.fusionlab.fusionmusic.core.model.durationMatches
import com.fusionlab.fusionmusic.core.util.AppLog
import com.fusionlab.fusionmusic.data.config.ConfigRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class SearchGroup(
    val source: String,
    val results: List<MusicInfo>,
    val total: Int
)

/** 并发搜索的结果报告：区分「接口正常但没搜到」与「音源请求失败」。 */
data class SearchOutcome(
    val groups: List<SearchGroup>,
    val failedSources: List<String>,
    val succeededSources: List<String>
)

private data class SearchAttempt(
    val source: String,
    val group: SearchGroup?,
    val failed: Boolean
)

data class FallbackResult(
    val info: MusicInfo,
    val url: String,
    val quality: String
)

class SourceRegistry(
    private val config: ConfigRepository,
    private val log: AppLog,
    private val health: SourceHealth
) {
    private val instances = ConcurrentHashMap<String, BaseMusicSource>()

    fun getSource(sourceId: String): BaseMusicSource? {
        val existing = instances[sourceId]
        if (existing != null) return existing
        val timeout = config.getInt("advanced.timeout", 15).coerceIn(5, 60)
        val proxy = config.getString("advanced.proxy", "")
        val created = when (sourceId) {
            "wy" -> NeteaseSource(timeout, proxy, log)
            "tx" -> QQMusicSource(timeout, proxy, log)
            "kw" -> KuwoMusicSource(timeout, proxy, log)
            "kg" -> KugouMusicSource(timeout, proxy, log)
            "mg" -> MiguMusicSource(timeout, proxy, log)
            "bili" -> BilibiliMusicSource(timeout, proxy, log)
            else -> null
        } ?: return null
        val raced = instances.putIfAbsent(sourceId, created)
        return raced ?: created
    }

    fun enabledSourceIds(): List<String> {
        val raw = config.getStringList("sources.enabled")
        val enabled = SourceRegistryMeta.normalizeLegacyEnabled(raw).toSet()
        return priorityIds().filter { enabled.contains(it) && getSource(it) != null }
    }

    fun allSourceIds(): List<String> = SourceRegistryMeta.SOURCE_META.map { it.id }

    fun resetInstances() {
        instances.clear()
    }

    fun priorityIds(): List<String> {
        val known = SourceRegistryMeta.SOURCE_META.map { it.id }
        val saved = config.getStringList("sources.priority").filter { known.contains(it) }
        return (saved + known.filterNot { saved.contains(it) }).distinct()
    }

    suspend fun searchAll(
        keyword: String,
        page: Int = 1,
        limit: Int = 20,
        sourceIds: List<String>? = null
    ): List<SearchGroup> = searchWithReport(keyword, page, limit, sourceIds).groups

    suspend fun searchWithReport(
        keyword: String,
        page: Int = 1,
        limit: Int = 20,
        sourceIds: List<String>? = null
    ): SearchOutcome = coroutineScope {
        val query = keyword.trim()
        if (query.isEmpty()) return@coroutineScope SearchOutcome(emptyList(), emptyList(), emptyList())
        val ids = (sourceIds ?: enabledSourceIds()).filter { SourceRegistryMeta.SOURCE_NAMES.containsKey(it) }
        if (ids.isEmpty()) return@coroutineScope SearchOutcome(emptyList(), emptyList(), emptyList())
        val results = ids.map { id ->
            async(Dispatchers.IO) {
                val source = getSource(id) ?: run {
                    health.recordSearch(id, false, 0)
                    return@async SearchAttempt(id, null, true)
                }
                val started = System.currentTimeMillis()
                try {
                    val items = source.search(query, page, minOf(limit, source.searchLimit))
                    // 空结果也算成功：接口通了只是没搜到（「不存在的歌」不该把音源判成坏源），
                    // 真正的失败是抛异常。
                    health.recordSearch(id, true, (System.currentTimeMillis() - started).toInt())
                    SearchAttempt(
                        source = id,
                        group = if (items.isEmpty()) null else SearchGroup(id, items, source.lastSearchTotal),
                        failed = false
                    )
                } catch (error: Exception) {
                    health.recordSearch(id, false, (System.currentTimeMillis() - started).toInt())
                    log.w("SourceRegistry", "search failed " + id + ": " + error.message)
                    SearchAttempt(id, null, true)
                }
            }
        }.awaitAll()
        val priority = priorityIds()
        SearchOutcome(
            groups = results.mapNotNull { it.group }.sortedBy { group -> priority.indexOf(group.source) },
            failedSources = results.filter { it.failed }.map { it.source },
            succeededSources = results.filterNot { it.failed }.map { it.source }
        )
    }

    /**
     * 单音源搜索：异常一律吞掉返回空列表，同时记一笔健康度。
     *
     * 歌单导入与歌词兜底都走这里，而不是绕过注册表直接调 source.search ——
     * 记账点只能有一处，否则设置页看到的成功率跟实际兜底顺序会对不上。
     */
    suspend fun searchOne(sourceId: String, keyword: String, page: Int = 1, limit: Int = 30): List<MusicInfo> =
        withContext(Dispatchers.IO) {
            val query = keyword.trim()
            if (query.isEmpty()) return@withContext emptyList()
            val source = getSource(sourceId) ?: run {
                health.recordSearch(sourceId, false, 0)
                return@withContext emptyList()
            }
            val started = System.currentTimeMillis()
            try {
                val items = source.search(query, page, minOf(limit, source.searchLimit))
                health.recordSearch(sourceId, true, (System.currentTimeMillis() - started).toInt())
                items
            } catch (error: Exception) {
                health.recordSearch(sourceId, false, (System.currentTimeMillis() - started).toInt())
                log.w("SourceRegistry", "search failed " + sourceId + ": " + error.message)
                emptyList()
            }
        }

    fun qualityOrder(info: MusicInfo, quality: String = "320k", sourceId: String? = null): List<String> {
        val source = getSource(sourceId ?: info.source)
        val best = try {
            source?.getBestQuality(info, quality) ?: quality
        } catch (_: Exception) {
            quality
        }
        if (best == QualityLevel.AUTO || !QualityLevel.ALL.contains(best)) {
            return SourceRegistryMeta.RESOLVE_QUALITY_ORDER.toList()
        }
        return listOf(best) + SourceRegistryMeta.RESOLVE_QUALITY_ORDER.filter { it != best }
    }

    /*!
        只按指定档位取地址，不做降级。

        这里**不记健康度**：一个源没有无损档位是正常现象，把「这一档取不到」当成
        失败会让缺档位的源被误判成坏源。健康度只记「这个源能不能把这首歌放出来」，
        见 [recordResolution]（播放链路）与 [resolveTrack]（跨源兜底）。
    */
    fun getMusicUrlExact(info: MusicInfo, quality: String, sourceId: String? = null): String? {
        val source = getSource(sourceId ?: info.source) ?: return null
        return try {
            source.getMusicUrl(info, quality)
        } catch (error: Exception) {
            log.w("SourceRegistry", "url failed " + info.source + ": " + error.message)
            null
        }
    }

    /** 播放链路按「整首歌」记一次健康度（任意一档取到地址就算成功）。 */
    fun recordResolution(sourceId: String, ok: Boolean, elapsedMs: Int = 0) {
        health.recordUrl(sourceId, ok, elapsedMs)
    }

    fun getMusicUrl(info: MusicInfo, quality: String = "320k", sourceId: String? = null): String? {
        val key = sourceId ?: info.source
        val started = System.currentTimeMillis()
        var url: String? = null
        for (candidate in qualityOrder(info, quality, sourceId)) {
            url = getMusicUrlExact(info, candidate, sourceId)
            if (!url.isNullOrBlank()) break
        }
        health.recordUrl(key, !url.isNullOrBlank(), (System.currentTimeMillis() - started).toInt())
        return url
    }

    fun getLyric(info: MusicInfo, sourceId: String? = null): String? {
        val source = getSource(sourceId ?: info.source) ?: return null
        return try {
            source.getLyric(info)
        } catch (error: Exception) {
            log.w("SourceRegistry", "lyric failed " + info.source + ": " + error.message)
            null
        }
    }

    fun getPicUrl(info: MusicInfo, sourceId: String? = null): String? {
        val source = getSource(sourceId ?: info.source) ?: return null
        return try {
            source.getPicUrl(info)
        } catch (error: Exception) {
            log.w("SourceRegistry", "pic failed " + info.source + ": " + error.message)
            null
        }
    }

    fun downloadHeaders(sourceId: String): Map<String, String> {
        return try {
            getSource(sourceId)?.getDownloadHeaders() ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun downloadCookies(sourceId: String): Map<String, String> {
        return try {
            getSource(sourceId)?.getDownloadCookies() ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun resolveTrack(
        info: MusicInfo,
        quality: String = "320k",
        excludedSources: List<String> = emptyList(),
        limit: Int = 20
    ): FallbackResult? = coroutineScope {
        if (info.name.isBlank()) return@coroutineScope null
        val excluded = (excludedSources + info.source).toSet()
        val candidates = priorityIds().filter { !excluded.contains(it) && getSource(it) != null }
        // 兜底本来就慢，再从刚风控过的源开始试只是白等；只降级不剔除
        val ids = if (config.getBoolean("sources.auto_demote", true)) health.order(candidates) else candidates
        if (ids.isEmpty()) return@coroutineScope null
        val keyword = (info.name + " " + info.singer).trim().ifEmpty { info.name }
        val order = qualityOrder(info, quality)
        suspend fun attempt(id: String): FallbackResult? {
            val source = getSource(id) ?: return null
            return try {
                val preferOriginal = config.getBoolean("sources.prefer_original", true)
                val matches = source.search(keyword, page = 1, limit = limit)
                    .filter { durationMatches(it, info.interval) }
                    .sortedWith(
                        compareBy(
                            { if (preferOriginal && it.isOriginal) 0 else 1 },
                            { kotlin.math.abs(it.interval - info.interval) }
                        )
                    )
                for (candidate in matches) {
                    for (candidateQuality in order) {
                        val url = try {
                            source.getMusicUrl(candidate, candidateQuality)
                        } catch (_: Exception) {
                            null
                        }
                        if (!url.isNullOrBlank()) {
                            return FallbackResult(candidate, url, candidateQuality)
                        }
                    }
                }
                null
            } catch (error: Exception) {
                log.w("SourceRegistry", "fallback failed " + id + ": " + error.message)
                null
            }
        }
        val results = ids.map { id ->
            async(Dispatchers.IO) {
                // 一次兜底尝试 = 一个健康度样本：这个源到底能不能放出这首歌
                val started = System.currentTimeMillis()
                val result = attempt(id)
                health.recordUrl(id, result != null, (System.currentTimeMillis() - started).toInt())
                result
            }
        }.awaitAll()
        results.firstOrNull { it != null }
    }
}
