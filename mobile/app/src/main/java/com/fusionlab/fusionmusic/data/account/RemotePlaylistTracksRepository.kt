package com.fusionlab.fusionmusic.data.account

import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.util.AppLog
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.SourceRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class RemotePlaylistTracksState(
    val playlistId: String = "",
    /** 这份状态属于哪个账号、哪一版歌单列表；登录态或同步结果变化后旧状态不再展示。 */
    val accountKey: String = "",
    val tracks: List<Track> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

/**
 * 登录用户网易云歌单的曲目缓存（只放内存，不落盘）。
 *
 * 与桌面端 Library bridge 的 _remote_cache 一致：选中歌单先看缓存，没有才联网取；
 * 歌单列表每次重新同步、账号切换或退出登录，旧缓存都不再可用。
 */
class RemotePlaylistTracksRepository(
    private val account: AccountRepository,
    private val sources: SourceRegistry,
    private val log: AppLog,
    private val scope: CoroutineScope
) {
    private val state = MutableStateFlow(RemotePlaylistTracksState())
    val snapshot: StateFlow<RemotePlaylistTracksState> = state

    private val lock = Any()
    private val cache = LinkedHashMap<String, List<Track>>()
    private var cacheOwner = ""
    private var requestSerial = 0L

    /** 当前登录账号与歌单列表版本的标识；未登录时为 null。 */
    fun ownerKey(): String? {
        val current = account.snapshot.value
        if (!current.loggedIn) return null
        return current.userId.toString() + ":" + current.remotePlaylistsVersion
    }

    /** 读取指定网易云歌单的曲目；同一歌单正在加载时不会重复请求。 */
    fun load(playlistId: String) {
        if (playlistId.isBlank()) return
        val owner = ownerKey()
        if (owner == null) {
            synchronized(lock) {
                requestSerial += 1
                state.value = RemotePlaylistTracksState(
                    playlistId = playlistId,
                    error = "请先登录网易云账号"
                )
            }
            return
        }
        val serial = synchronized(lock) {
            useOwnerLocked(owner)
            val cached = cache[playlistId]
            if (cached != null) {
                requestSerial += 1
                state.value = RemotePlaylistTracksState(
                    playlistId = playlistId,
                    accountKey = owner,
                    tracks = cached
                )
                return
            }
            val current = state.value
            if (current.loading && current.playlistId == playlistId && current.accountKey == owner) return
            val next = ++requestSerial
            state.value = RemotePlaylistTracksState(
                playlistId = playlistId,
                accountKey = owner,
                loading = true
            )
            next
        }
        scope.launch {
            val source = sources.getSource("wy") as? NeteaseSource
            val tracks = try {
                source?.playlistTracks(playlistId)?.map { Track.fromMusicInfo(it) }
            } catch (error: Exception) {
                log.w("RemotePlaylist", "load playlist " + playlistId + " failed: " + error.message)
                null
            }
            synchronized(lock) {
                // 请求期间切换了歌单、退出登录或重新同步了歌单列表：迟到的结果直接丢弃。
                if (serial != requestSerial || ownerKey() != owner) return@synchronized
                if (tracks == null) {
                    state.value = RemotePlaylistTracksState(
                        playlistId = playlistId,
                        accountKey = owner,
                        error = "歌单加载失败，请检查网络后重试"
                    )
                } else {
                    useOwnerLocked(owner)
                    cache[playlistId] = tracks
                    state.value = RemotePlaylistTracksState(
                        playlistId = playlistId,
                        accountKey = owner,
                        tracks = tracks
                    )
                }
            }
        }
    }

    private fun useOwnerLocked(owner: String) {
        if (cacheOwner != owner) {
            cache.clear()
            cacheOwner = owner
        }
    }
}
