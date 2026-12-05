package com.fusionlab.fusionmusic.playback

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.fusionlab.fusionmusic.core.model.SourceRegistryMeta
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.util.AppLog
import com.fusionlab.fusionmusic.core.util.JsonFiles
import com.fusionlab.fusionmusic.core.util.TrackMatcher
import com.fusionlab.fusionmusic.data.config.ConfigRepository
import com.fusionlab.fusionmusic.data.lyrics.LyricOverrides
import com.fusionlab.fusionmusic.data.lyrics.Lyrics
import com.fusionlab.fusionmusic.data.net.Crypto
import com.fusionlab.fusionmusic.data.source.NeteaseExtras
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.SourceRegistry
import kotlinx.serialization.Serializable
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** 一份可显示的歌词：解析结果 + 来源说明（界面上那行小字）。 */
data class LoadedLyrics(
    val lyrics: Lyrics = Lyrics(),
    val sourceLabel: String = ""
)

/** 手动换源时的候选（源名 + 首行预览）。 */
data class LyricCandidate(
    val source: String,
    val sourceName: String,
    val songmid: String,
    val name: String,
    val singer: String,
    val interval: Int,
    val lrc: String,
    val preview: List<String> = emptyList()
)

@Serializable
private data class LyricCache(
    val lrc: String = "",
    val translation: String = "",
    val roma: String = "",
    val word: String = "",
    val wordTranslation: String = "",
    val wordRoma: String = "",
    val at: Long = 0L
)

/** 一次取回的原始载荷（缓存起来，拨偏移时只重新解析，不再联网）。 */
private data class RawLyrics(
    val lrc: String,
    val translation: String,
    val roma: String,
    val word: String,
    val sourceLabel: String,
    val identityKey: String
)

class LyricsLoader(
    private val context: Context,
    private val config: ConfigRepository,
    private val sources: SourceRegistry,
    private val log: AppLog,
    private val overrides: LyricOverrides
) {
    private val cacheDir = File(context.filesDir, "data/cache/lyric").apply { mkdirs() }
    //: 按曲目 uid 缓存原始载荷；手动换源 / 清空覆盖会换 identityKey，自动失效
    private val rawCache = ConcurrentHashMap<String, RawLyrics>()
    private val neteaseExtras: NeteaseExtras?
        get() = (sources.getSource("wy") as? NeteaseSource)?.let { NeteaseExtras(it) }

    fun load(track: Track): LoadedLyrics {
        val uid = track.uid
        val manual = overrides.text(uid)
        val (overrideSource, overrideSongmid) = overrides.identity(uid)
        val ownSource = if (track.isLocal) track.matchSource else track.source
        val ownSong = if (track.isLocal) track.matchSongmid else track.songmid
        val fetchSource = if (overrideSource.isNotBlank()) overrideSource else ownSource
        val fetchSong = if (overrideSource.isNotBlank()) overrideSongmid else ownSong
        val identityKey = manual.hashCode().toString() + "|" + fetchSource + ":" + fetchSong

        val cachedRaw = rawCache[uid]
        val raw = if (cachedRaw != null && cachedRaw.identityKey == identityKey) {
            cachedRaw
        } else {
            val fetched = fetchRaw(track, manual, fetchSource, fetchSong, identityKey)
            if (fetched != null) rawCache[uid] = fetched
            fetched
        } ?: return LoadedLyrics(Lyrics(), "")

        val dynamic = config.getBoolean("lyrics.dynamic", true)
        val showTranslation = config.getBoolean("lyrics.show_translation", true)
        val showRoma = config.getBoolean("lyrics.show_romaji", false)
        val lyrics = build(
            raw = raw.lrc,
            translation = if (showTranslation) raw.translation else "",
            roma = if (showRoma) raw.roma else "",
            word = if (dynamic) raw.word else "",
            dynamic = dynamic
        )
        lyrics.applyUserOffset(overrides.offset(uid))
        return LoadedLyrics(lyrics, raw.sourceLabel)
    }

    /** 去其它音源搜索可选的歌词（手动换源）。调用方负责放到 IO 线程。 */
    fun searchCandidates(track: Track, limit: Int = 6): List<LyricCandidate> {
        val keyword = (track.name + " " + track.singer).trim()
        if (keyword.isBlank()) return emptyList()
        val ownSource = if (track.isLocal) track.matchSource else track.source
        val ids = candidateSourceIds(ownSource)
        val out = mutableListOf<LyricCandidate>()
        for (id in ids) {
            if (out.size >= limit) break
            val source = sources.getSource(id) ?: continue
            val items = try {
                source.search(keyword, 1, 10)
            } catch (error: Exception) {
                log.w("LyricsLoader", "lyric search failed " + id + ": " + error.message)
                continue
            }
            val best = TrackMatcher.pickBest(
                items,
                track.name,
                track.singer,
                track.interval,
                listOf(id)
            ) ?: continue
            val lrc = try {
                sources.getLyric(best, id)
            } catch (_: Exception) {
                null
            }
            if (lrc.isNullOrBlank()) continue
            out.add(
                LyricCandidate(
                    source = id,
                    sourceName = SourceRegistryMeta.display(id),
                    songmid = best.songmid,
                    name = best.name,
                    singer = best.singer,
                    interval = best.interval,
                    lrc = lrc,
                    preview = preview(lrc)
                )
            )
        }
        return out
    }

    private fun candidateSourceIds(ownSource: String): List<String> {
        val enabled = sources.enabledSourceIds().ifEmpty { sources.priorityIds() }
        return enabled.filter { it != ownSource && it != "bili" }.take(4)
    }

    private fun fetchRaw(
        track: Track,
        manual: String,
        sourceId: String,
        songId: String,
        identityKey: String
    ): RawLyrics? {
        val dynamic = config.getBoolean("lyrics.dynamic", true)
        val showTranslation = config.getBoolean("lyrics.show_translation", true)
        val showRoma = config.getBoolean("lyrics.show_romaji", false)

        // 1) 手动指定：文本就在覆盖里，不再联网
        if (manual.isNotBlank()) {
            return RawLyrics(manual, "", "", "", "手动指定", identityKey)
        }

        // 2) 本地文件同目录的 .lrc 优先于在线
        if (track.isLocal) {
            val sidecar = readLocalSidecar(track.path)
            if (sidecar.isNotBlank()) {
                return RawLyrics(sidecar, "", "", "", "本地 .lrc", identityKey)
            }
        }

        // 3) 本曲身份（或用户手动换过的源）
        var raw = ""
        var translation = ""
        var roma = ""
        var word = ""
        var label = ""
        if (sourceId.isNotBlank() && songId.isNotBlank()) {
            val cacheEnabled = config.getBoolean("storage.cache_lyric", true)
            val cacheFile = cacheFile(sourceId, songId)
            if (cacheEnabled && cacheFile.exists()) {
                val cached = JsonFiles.read(cacheFile, LyricCache(), JsonFiles.pretty)
                if (cached.lrc.isNotBlank() || cached.word.isNotBlank()) {
                    return RawLyrics(
                        cached.lrc,
                        if (showTranslation) cached.translation else "",
                        if (showRoma) cached.roma else "",
                        if (dynamic) cached.word else "",
                        SourceRegistryMeta.display(sourceId),
                        identityKey
                    )
                }
            }
            try {
                if (sourceId == "wy") {
                    val bundle = neteaseExtras?.fetchLyricBundle(songId, showTranslation, showRoma, dynamic)
                    if (bundle != null) {
                        raw = bundle.lrc
                        translation = bundle.translation
                        roma = bundle.roma
                        word = bundle.word
                    }
                }
                if (raw.isBlank() && songId.isNotBlank()) {
                    val info = track.toMusicInfo().copy(source = sourceId, songmid = songId)
                    raw = sources.getLyric(info, sourceId) ?: ""
                }
            } catch (error: Exception) {
                log.w("LyricsLoader", "lyric fetch failed: " + error.message)
            }
            if (raw.isNotBlank() || word.isNotBlank()) {
                label = SourceRegistryMeta.display(sourceId)
                if (cacheEnabled) {
                    try {
                        JsonFiles.writeAtomic(
                            cacheFile,
                            LyricCache(
                                lrc = raw,
                                translation = translation,
                                roma = roma,
                                word = word,
                                at = System.currentTimeMillis()
                            ),
                            JsonFiles.compact
                        )
                    } catch (_: Exception) {
                        // 缓存失败不影响本次歌词显示。
                    }
                }
            }
        }

        // 4) 跨源兜底：自动挑一条，但不落盘 —— 自动挑的未必对，用户随时可以换
        if (raw.isBlank() && word.isBlank() &&
            config.getBoolean("lyrics.fallback", true)
        ) {
            val candidate = searchCandidates(track, limit = 1).firstOrNull()
            if (candidate != null) {
                return RawLyrics(
                    candidate.lrc,
                    "",
                    "",
                    "",
                    candidate.sourceName + " 兜底",
                    identityKey
                )
            }
        }

        if (raw.isBlank() && word.isBlank()) return null
        return RawLyrics(raw, translation, roma, word, label, identityKey)
    }

    fun forget(uid: String) {
        rawCache.remove(uid)
    }

    fun forgetAll() {
        rawCache.clear()
    }

    private fun build(raw: String, translation: String, roma: String, word: String, dynamic: Boolean): Lyrics {
        val lyrics = Lyrics()
        if (raw.isNotBlank()) lyrics.parse(raw)
        if (lyrics.lines.isEmpty() && raw.isNotBlank()) return lyrics
        if (translation.isNotBlank()) lyrics.setTranslation(translation)
        if (roma.isNotBlank()) lyrics.setRoma(roma)
        if (dynamic) {
            if (word.isNotBlank()) lyrics.setWords(word)
            lyrics.applyPseudo()
        }
        return lyrics
    }

    private fun preview(raw: String, count: Int = 4): List<String> {
        val out = mutableListOf<String>()
        for (line in raw.split("\n")) {
            val text = line.replace(Regex("\\[[^\\]]*\\]"), "").trim()
            if (text.isBlank() || text.startsWith("//")) continue
            out.add(text)
            if (out.size >= count) break
        }
        return out
    }

    private fun cacheFile(sourceId: String, songId: String): File {
        val key = Crypto.sha256Bytes((sourceId + ":" + songId).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        return File(cacheDir, key + ".json")
    }

    private fun readLocalSidecar(path: String): String {
        if (path.isBlank()) return ""
        return try {
            if (path.startsWith("content://")) {
                val doc = DocumentFile.fromSingleUri(context, Uri.parse(path)) ?: return ""
                val name = doc.name ?: return ""
                val parent = doc.parentFile ?: return ""
                val stem = name.substringBeforeLast('.', name)
                val lrc = parent.findFile(stem + ".lrc") ?: return ""
                context.contentResolver.openInputStream(lrc.uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText().take(MAX_LYRIC_CHARS)
                } ?: ""
            } else {
                val file = if (path.startsWith("file://")) {
                    File(Uri.parse(path).path ?: return "")
                } else {
                    File(path)
                }
                val stem = file.name.substringBeforeLast('.', file.name)
                val lrc = File(file.parentFile, stem + ".lrc")
                if (!lrc.exists()) "" else lrc.readText(Charsets.UTF_8).take(MAX_LYRIC_CHARS)
            }
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val MAX_LYRIC_CHARS = 512 * 1024
    }
}
