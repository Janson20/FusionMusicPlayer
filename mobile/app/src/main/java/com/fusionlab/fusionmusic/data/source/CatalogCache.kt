package com.fusionlab.fusionmusic.data.source

import com.fusionlab.fusionmusic.core.model.MusicInfo

data class DiscoverContent(
    val playlists: List<DiscoverPlaylist>,
    val newSongs: List<MusicInfo>,
    val toplists: List<ToplistInfo>
)

data class RoamContent(val items: List<Pair<MusicInfo, String>>)

data class PlaylistContent(
    val info: PlaylistInfo?,
    val songs: List<MusicInfo>
)

data class CachedContent<T>(
    val value: T,
    val savedAt: Long = System.currentTimeMillis()
) {
    fun isFresh(ttlMs: Long = DEFAULT_TTL_MS): Boolean =
        System.currentTimeMillis() - savedAt < ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 20L * 60L * 1000L
    }
}

/**
 * 页面级内存缓存。Compose 的 remember 会随着返回栈销毁，
 * 如果只依赖 remember，切到别的页面再回来就会重新请求并闪一次加载态。
 *
 * 缓存放在进程级，重新进入页面时先同步取出旧数据立即渲染；
 * 超过 TTL 只在后台静默刷新，不清空已有内容。
 */
class CatalogCache {
    @Volatile
    private var discoverCache: CachedContent<DiscoverContent>? = null

    @Volatile
    private var roamCache: CachedContent<RoamContent>? = null

    private val playlistLock = Any()
    private val playlistCache = LinkedHashMap<String, CachedContent<PlaylistContent>>()

    fun discover(): CachedContent<DiscoverContent>? = discoverCache

    fun putDiscover(content: DiscoverContent) {
        discoverCache = CachedContent(content)
    }

    fun roam(): CachedContent<RoamContent>? = roamCache

    fun putRoam(content: RoamContent) {
        roamCache = CachedContent(content)
    }

    fun playlist(id: String): CachedContent<PlaylistContent>? = synchronized(playlistLock) {
        playlistCache[id]
    }

    fun putPlaylist(id: String, content: PlaylistContent) {
        synchronized(playlistLock) {
            playlistCache[id] = CachedContent(content)
            while (playlistCache.size > MAX_PLAYLISTS) {
                val iterator = playlistCache.entries.iterator()
                if (!iterator.hasNext()) break
                iterator.next()
                iterator.remove()
            }
        }
    }

    private companion object {
        const val MAX_PLAYLISTS = 24
    }
}
