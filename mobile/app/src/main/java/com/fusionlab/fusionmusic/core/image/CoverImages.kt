package com.fusionlab.fusionmusic.core.image

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.fusionlab.fusionmusic.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * 封面统一走一个进程级 ImageLoader：
 * - 关闭淡入，避免列表滚动时每张图都触发额外的过渡动画；
 * - 显式配置内存/磁盘缓存，退出页面再回来不需要重新下载；
 * - 预加载使用与真实显示完全相同的尺寸和内存键，命中率才可靠。
 */
object CoverImages {
    private const val DISK_CACHE_BYTES = 256L * 1024L * 1024L
    private const val DEFAULT_PRELOAD_LIMIT = 80

    fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .crossfade(false)
        .respectCacheHeaders(false)
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("cover_cache"))
                .maxSizeBytes(DISK_CACHE_BYTES)
                .build()
        }
        .build()

    fun request(context: Context, url: String, pixels: Int): ImageRequest {
        val builder = ImageRequest.Builder(context)
            .data(displayUrl(url, pixels))
            .crossfade(false)
            .memoryCacheKey(cacheKey(url, pixels))
        if (pixels > 0) {
            builder.size(pixels, pixels)
        }
        return builder.build()
    }

    fun cacheKey(url: String, pixels: Int): String =
        if (pixels > 0) url + "@" + pixels else url

    /**
     * 网易云 CDN 支持 ?param=宽y高 的缩略图。列表行只需要 48dp，
     * 直接下载原图会浪费流量并把解码压力留到滚动时。
     * 只改网易云自己的封面域名，其它音源保持原地址。
     */
    private fun displayUrl(url: String, pixels: Int): String {
        if (pixels <= 0) return url
        return runCatching {
            val parsed = url.toHttpUrlOrNull() ?: return url
            if (!parsed.host.endsWith("music.126.net")) return url
            parsed.newBuilder()
                .setQueryParameter("param", pixels.toString() + "y" + pixels)
                .build()
                .toString()
        }.getOrDefault(url)
    }

    /** 从设置页清理封面缓存；磁盘部分可能较慢，调用方应放到 IO 线程。 */
    @OptIn(ExperimentalCoilApi::class)
    fun clear(context: Context) {
        val loader = runCatching { Coil.imageLoader(context) }.getOrNull() ?: return
        loader.memoryCache?.clear()
        // 磁盘缓存清理是 best-effort：系统缓存目录不可写时不阻断设置页其余清理。
        try {
            loader.diskCache?.clear()
        } catch (_: Exception) {
        }
    }

    /**
     * 只入队，不阻塞界面。已经在内存缓存里的封面直接跳过；同一 URL 只提交一次。
     */
    fun preload(
        context: Context,
        urls: List<String?>,
        pixels: Int,
        limit: Int = DEFAULT_PRELOAD_LIMIT
    ) {
        if (urls.isEmpty() || pixels <= 0 || limit <= 0) return
        val loader = Coil.imageLoader(context)
        val memoryCache = loader.memoryCache
        val seen = HashSet<String>(minOf(urls.size, limit))
        var count = 0
        for (raw in urls) {
            val url = raw?.trim().orEmpty()
            if (url.isEmpty() || !seen.add(url)) continue
            if (memoryCache?.get(MemoryCache.Key(cacheKey(url, pixels))) != null) continue
            loader.enqueue(request(context, url, pixels))
            count++
            if (count >= limit) break
        }
    }
}

/**
 * 在列表数据到达后提前解码封面，滑到该行时通常已经能从内存缓存直接取图。
 * urls 需要由调用方 remember，避免每次重组都重复提交。
 */
@Composable
fun PreloadCovers(
    urls: List<String?>,
    size: Dp,
    limit: Int = 80
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pixels = remember(size, density) { with(density) { size.roundToPx() } }
    LaunchedEffect(urls, pixels, limit) {
        if (urls.isEmpty() || pixels <= 0) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            CoverImages.preload(context, urls, pixels, limit)
        }
    }
}

@Composable
fun PreloadTrackCovers(
    tracks: List<Track>,
    size: Dp = 48.dp,
    limit: Int = 80
) {
    val urls = remember(tracks, limit) {
        tracks.asSequence().take(limit).map { it.cover }.toList()
    }
    PreloadCovers(urls = urls, size = size, limit = limit)
}
