package com.fusionlab.fusionmusic

import android.content.Context
import com.fusionlab.fusionmusic.core.util.AppLog
import com.fusionlab.fusionmusic.data.config.ConfigRepository
import com.fusionlab.fusionmusic.data.legal.LegalRepository
import com.fusionlab.fusionmusic.data.lyrics.LyricOverrides
import com.fusionlab.fusionmusic.data.source.CatalogCache
import com.fusionlab.fusionmusic.data.source.SourceHealth
import com.fusionlab.fusionmusic.data.source.SourceRegistry
import com.fusionlab.fusionmusic.data.store.LibraryStore
import com.fusionlab.fusionmusic.data.store.SessionStore
import com.fusionlab.fusionmusic.data.transfer.DataBundle
import com.fusionlab.fusionmusic.data.transfer.DataTransfer
import com.fusionlab.fusionmusic.data.transfer.PlaylistImportService
import com.fusionlab.fusionmusic.playback.LoudnessService
import com.fusionlab.fusionmusic.playback.LyricsLoader
import com.fusionlab.fusionmusic.playback.MediaCache
import com.fusionlab.fusionmusic.playback.PlaybackRepository
import com.fusionlab.fusionmusic.playback.TrackResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val log: AppLog = AppLog(appContext)
    val config: ConfigRepository = ConfigRepository(appContext, appScope)
    /** 用户协议与隐私声明：首次启动及版本更新时的同意门禁。 */
    val legal: LegalRepository = LegalRepository(appContext)
    val library: LibraryStore = LibraryStore(appContext)
    val sessionStore: SessionStore = SessionStore(appContext)
    /** 歌词手动换源与时间轴校准（播放链路与设置页共用这一份内存态）。 */
    val lyricOverrides: LyricOverrides = LyricOverrides(appContext)
    /** 音源健康度：搜索 / 取地址时记账，跨源兜底按它排序。 */
    val sourceHealth: SourceHealth = SourceHealth(appContext, log)
    val playbackRepository: PlaybackRepository = PlaybackRepository(
        config = config,
        library = library,
        sessionStore = sessionStore,
        scope = appScope
    )
    val sourceRegistry: SourceRegistry by lazy { SourceRegistry(config, log, sourceHealth) }
    /** 数据包（备份 / 迁移）：打包、校验、导入。 */
    val dataTransfer: DataTransfer = DataBundle(appContext, library, config, lyricOverrides, sourceHealth)
    /** 歌单文件导入匹配（联网搜索 + TrackMatcher）。 */
    val playlistImport: PlaylistImportService by lazy {
        PlaylistImportService(config, library, sourceRegistry, sourceHealth, localRepository, log)
    }
    val catalogCache: CatalogCache = CatalogCache()
    val neteaseCatalog: com.fusionlab.fusionmusic.data.source.NeteaseCatalog by lazy {
        com.fusionlab.fusionmusic.data.source.NeteaseCatalog {
            sourceRegistry.getSource("wy") as? com.fusionlab.fusionmusic.data.source.NeteaseSource
        }
    }
    val account: com.fusionlab.fusionmusic.data.account.AccountRepository =
        com.fusionlab.fusionmusic.data.account.AccountRepository(
            context = appContext,
            config = config,
            sources = sourceRegistry,
            log = log,
            scope = appScope
        )
    /** 登录用户网易云歌单的曲目（内存缓存，与桌面端远程歌单一致，只读不写入本地歌单库）。 */
    val remotePlaylistTracks: com.fusionlab.fusionmusic.data.account.RemotePlaylistTracksRepository by lazy {
        com.fusionlab.fusionmusic.data.account.RemotePlaylistTracksRepository(
            account = account,
            sources = sourceRegistry,
            log = log,
            scope = appScope
        )
    }
    val downloadRepository: com.fusionlab.fusionmusic.data.download.DownloadRepository =
        com.fusionlab.fusionmusic.data.download.DownloadRepository(appContext)
    val localRepository: com.fusionlab.fusionmusic.data.local.LocalRepository by lazy {
        com.fusionlab.fusionmusic.data.local.LocalRepository(
            context = appContext,
            config = config,
            library = library,
            sources = sourceRegistry,
            log = log,
            scope = appScope
        )
    }
    val mediaCache: MediaCache by lazy { MediaCache(appContext, log) }
    val artworkCache: com.fusionlab.fusionmusic.playback.ArtworkCache by lazy {
        com.fusionlab.fusionmusic.playback.ArtworkCache(appContext, log)
    }
    val trackResolver: TrackResolver by lazy {
        TrackResolver(appContext, config, sourceRegistry, mediaCache, log)
    }
    val lyricsLoader: LyricsLoader by lazy {
        LyricsLoader(appContext, config, sourceRegistry, log, lyricOverrides)
    }
    val loudnessService: LoudnessService by lazy {
        LoudnessService(appContext, config, sourceRegistry, log, appScope)
    }
    val updateRepository: com.fusionlab.fusionmusic.data.update.UpdateRepository by lazy {
        com.fusionlab.fusionmusic.data.update.UpdateRepository(appContext, config, log, appScope)
    }

    fun shutdown() {
        log.i("AppContainer", "shutting down")
        playbackRepository.saveSession()
        appScope.cancel()
    }
}
