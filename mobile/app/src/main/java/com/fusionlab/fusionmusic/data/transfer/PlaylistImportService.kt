package com.fusionlab.fusionmusic.data.transfer

import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.util.AppLog
import com.fusionlab.fusionmusic.core.util.TrackMatcher
import com.fusionlab.fusionmusic.data.config.ConfigRepository
import com.fusionlab.fusionmusic.data.local.LocalRepository
import com.fusionlab.fusionmusic.data.source.SourceHealth
import com.fusionlab.fusionmusic.data.source.SourceRegistry
import com.fusionlab.fusionmusic.data.store.LibraryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** 导入进度（阶段文案由界面拼：解析 / 匹配 / 已停止）。 */
data class ImportProgress(
    val done: Int = 0,
    val total: Int = 0,
    val matched: Int = 0,
    val missing: Int = 0,
    val cancelled: Boolean = false
)

/** 一次歌单导入的结果。 */
data class ImportResult(
    val playlistId: String,
    val total: Int,
    val matched: Int,
    val missing: Int,
    val cancelled: Boolean,
    val added: Int
) {
    fun summary(): String {
        val prefix = if (cancelled) "导入已停止" else "歌单导入完成"
        return prefix + "：匹配 " + matched + " 首，未匹配 " + missing + " 首"
    }
}

/**
 * 歌单导入匹配：把解析出来的原始行换成真正可播放的 Track。
 *
 * 与桌面端 app/bridges/library.py 的 _row_to_track 同一套判断顺序：
 *
 * 1. 行自带音源身份且该音源可用 → 直接构造（文件里已经写明了是哪首歌）；
 * 2. 本地路径存在 → 读文件标签（本地曲目本来就不需要联网）；
 * 3. 否则按「歌名 + 歌手 + 时长」在最多 4 个启用音源里搜，用 TrackMatcher 挑最像的。
 *
 * 匹配不到的用占位曲目（source=unmatched、missing=true）保留名字与时长，
 * 用户以后可以单曲「重新匹配」。
 *
 * 每行最多试 4 个源，不是「全网对账」：歌名 + 歌手 + 时长的判据已经很严，
 * 多搜几个源只是让导入慢一倍，命中率提升有限。
 */
class PlaylistImportService(
    private val config: ConfigRepository,
    private val library: LibraryStore,
    private val sources: SourceRegistry,
    private val health: SourceHealth,
    private val localRepository: LocalRepository,
    private val log: AppLog
) {
    companion object {
        /** 参与匹配的音源上限（与桌面端一致）。 */
        const val MAX_SEARCH_SOURCES = 4

        /** 每批写入歌单的曲目数：只写一次盘、只通知一次。 */
        private const val BATCH_SIZE = 15

        /** 单音源搜索条数。 */
        private const val SEARCH_LIMIT = 10

        /** 占位曲目 uid 的摘要长度。 */
        private const val DIGEST_LENGTH = 16
    }

    /**
     * 导入一批行。
     *
     * [targetPlaylistId] 为空时新建歌单（同名时自动加「(2)」后缀）；
     * [onProgress] 返回 false 表示用户要求停止（也可以用取消 Job 的方式中止）。
     */
    suspend fun import(
        targetPlaylistId: String,
        playlistName: String,
        rows: List<ImportRow>,
        onProgress: (ImportProgress) -> Boolean = { true }
    ): ImportResult = withContext(Dispatchers.IO) {
        val total = rows.size
        if (total == 0) {
            return@withContext ImportResult(targetPlaylistId, 0, 0, 0, false, 0)
        }
        val playlistId = resolvePlaylistId(targetPlaylistId, playlistName)
        val sourceIds = searchSourceIds()
        var done = 0
        var matched = 0
        var missing = 0
        var added = 0
        var cancelled = false
        val batch = ArrayList<Track>(BATCH_SIZE)
        for (row in rows) {
            if (!currentCoroutineContext().isActive) {
                cancelled = true
                break
            }
            val track = try {
                resolveRow(row, sourceIds)
            } catch (_: CancellationException) {
                // 用户取消：已经匹配到的曲目仍然要落盘，这里把「取消」当成正常收尾
                cancelled = true
                break
            } catch (error: Exception) {
                log.d("PlaylistImport", "匹配失败「" + row.name + "」：" + error.message)
                null
            }
            if (track == null) {
                missing++
                batch.add(placeholder(row))
            } else {
                matched++
                batch.add(track)
            }
            done++
            if (batch.size >= BATCH_SIZE || done >= total) {
                added += library.addManyToPlaylist(playlistId, batch.toList())
                batch.clear()
            }
            if (done % 5 == 0 || done >= total) {
                if (!onProgress(ImportProgress(done, total, matched, missing, false))) {
                    cancelled = true
                    break
                }
            }
        }
        if (batch.isNotEmpty()) added += library.addManyToPlaylist(playlistId, batch.toList())
        if (!onProgress(ImportProgress(done, total, matched, missing, cancelled))) cancelled = true
        ImportResult(playlistId, total, matched, missing, cancelled, added)
    }

    /**
     * 给一条「未匹配」占位曲目再搜一次（曲目菜单里的「重新匹配这首歌」）。
     *
     * 只做搜索，不碰歌单：替换位置由 LibraryStore.replaceTrack 负责。
     */
    suspend fun rematch(track: Track): Track? = withContext(Dispatchers.IO) {
        if (track.name.isBlank()) return@withContext null
        val row = ImportRow(
            name = track.name,
            singer = track.singer,
            album = track.album,
            interval = track.interval
        )
        resolveRow(row, searchSourceIds())
    }

    /** 参与匹配的音源：启用 ∩ 优先级顺序，健康度降序，最多 4 个。 */
    fun searchSourceIds(): List<String> {
        val ids = sources.enabledSourceIds()
        // 与桌面端一致：导入匹配始终按健康度排，设置里的自动降级开关只影响跨源兜底
        return health.order(ids).take(MAX_SEARCH_SOURCES)
    }

    /** 把一行解析成可播放曲目；匹配不到返回 null（由调用方建占位曲目）。 */
    private suspend fun resolveRow(row: ImportRow, sourceIds: List<String>): Track? {
        if (row.hasIdentity && sources.getSource(row.source) != null) {
            return row.toTrack()
        }
        if (row.path.isNotBlank()) {
            val local = localRepository.readFileTrack(row.path)
            if (local != null) return local
        }
        val name = row.name.trim()
        if (name.isEmpty()) {
            // 只有音源身份但没有名字：拿身份直接构造，能不能播交给播放时判断
            return if (row.hasIdentity) row.toTrack() else null
        }
        val keyword = (name + " " + row.singer).trim()
        for (sourceId in sourceIds) {
            val items = sources.searchOne(sourceId, keyword, page = 1, limit = SEARCH_LIMIT)
            if (items.isEmpty()) continue
            val best = TrackMatcher.pickBest(
                items,
                name,
                row.singer,
                row.interval,
                preferSources = listOf(sourceId)
            ) ?: continue
            val track = Track.fromMusicInfo(best)
            return if (track.album.isBlank() && row.album.isNotBlank()) {
                track.copy(album = row.album)
            } else {
                track
            }
        }
        return null
    }

    /**
     * 没匹配到的一行保留成占位曲目。
     *
     * uid 用内容摘要而不是留空：几百条未匹配曲目共用同一个 uid 的话，
     * 去重、收藏与播放队列全会串在一起。
     */
    fun placeholder(row: ImportRow): Track = Track(
        source = Track.UNMATCHED_SOURCE,
        songmid = digest(row),
        name = row.name.ifBlank { "未匹配曲目" },
        singer = row.singer,
        album = row.album,
        interval = row.interval,
        missing = true
    )

    private fun digest(row: ImportRow): String {
        val raw = row.name + "|" + row.singer + "|" + row.interval + "|" + row.album
        val bytes = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }.take(DIGEST_LENGTH)
    }

    private fun resolvePlaylistId(targetId: String, playlistName: String): String {
        if (targetId.isNotBlank() && library.getPlaylist(targetId) != null) return targetId
        return library.createPlaylist(uniquePlaylistName(playlistName)).id
    }

    private fun uniquePlaylistName(raw: String): String {
        val base = raw.trim().ifBlank { "导入的歌单" }
        val existing = library.allPlaylists().map { it.name }.toSet()
        if (!existing.contains(base)) return base
        var suffix = 2
        while (existing.contains(base + " (" + suffix + ")")) suffix++
        return base + " (" + suffix + ")"
    }
}
