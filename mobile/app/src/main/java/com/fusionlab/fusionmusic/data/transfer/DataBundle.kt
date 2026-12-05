package com.fusionlab.fusionmusic.data.transfer

import android.content.Context
import android.net.Uri
import com.fusionlab.fusionmusic.BuildConfig
import com.fusionlab.fusionmusic.core.util.JsonFiles
import com.fusionlab.fusionmusic.data.config.ConfigRepository
import com.fusionlab.fusionmusic.data.lyrics.LyricOverrides
import com.fusionlab.fusionmusic.data.source.SourceHealth
import com.fusionlab.fusionmusic.data.store.LibraryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 数据包不合法 / 校验失败。消息已经是给用户看的中文，界面直接显示。 */
class BundleException(message: String) : IllegalArgumentException(message)

/** 导入方式：merge（并进现有数据）/ replace（整体替换）。 */
enum class BundleImportMode(val wire: String, val label: String) {
    MERGE("merge", "合并"),
    REPLACE("replace", "整体替换");

    companion object {
        fun fromWire(value: String): BundleImportMode =
            entries.firstOrNull { it.wire == value.lowercase(Locale.ROOT) } ?: REPLACE
    }
}

/** 包里各文件记录了多少条（manifest 里给人看的摘要）。 */
data class BundleCounts(
    val playlists: Int = 0,
    val favorites: Int = 0,
    val history: Int = 0,
    val lyricOverrides: Int = 0
)

/** 导入前的预览（只读 manifest，不落盘）。 */
data class BundlePreview(
    val platform: String = "",
    val appVersion: String = "",
    val createdAt: Long = 0L,
    val schemaVersion: Int = 0,
    val includesConfig: Boolean = false,
    val counts: BundleCounts = BundleCounts()
) {
    val platformText: String
        get() = when (platform) {
            "android" -> "Android"
            "desktop" -> "桌面端"
            else -> platform.ifBlank { "未知" }
        }

    val createdAtText: String
        get() = if (createdAt > 0) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(createdAt * 1000L))
        } else {
            "未知"
        }
}

data class BundleExportResult(
    val size: Long,
    val includesConfig: Boolean,
    val counts: BundleCounts
)

/** 导入结果（统计可直接显示给用户）。 */
data class BundleImportResult(
    val mode: BundleImportMode,
    val platformFrom: String = "",
    val createdAt: Long = 0L,
    val schemaVersion: Int = 0,
    val backupDir: String = "",
    val filesWritten: Int = 0,
    val playlistsAdded: Int = 0,
    val songsAdded: Int = 0,
    val favoritesAdded: Int = 0,
    val historyAdded: Int = 0,
    val overridesMerged: Int = 0,
    val healthMerged: Int = 0,
    val configReplaced: Boolean = false
) {
    fun summary(): String {
        val builder = StringBuilder("数据包已导入")
        if (mode == BundleImportMode.MERGE) {
            builder.append("（新增歌单 ").append(playlistsAdded)
                .append(" 个、歌曲 ").append(songsAdded).append(" 首")
            if (favoritesAdded > 0 || historyAdded > 0) {
                builder.append("，收藏 +").append(favoritesAdded).append("、历史 +").append(historyAdded)
            }
            builder.append("）")
        }
        if (configReplaced) builder.append("，设置已替换")
        if (backupDir.isNotBlank()) builder.append("，原数据已备份到 ").append(backupDir)
        return builder.toString()
    }
}

/**
 * 数据包：把 data 目录里的「书签级」数据打成一个可搬走的 zip。
 *
 * 跨设备同步与数据备份在最小实现上是同一件事：导出一个文件，在另一台设备导入。
 * 格式与桌面端 app/core/transfer.py 完全一致（双端互相导入必须校验得过去）。
 *
 * 包里只放「换台设备仍然有意义」的数据：
 * playlists / favorites / history / lyrics_overrides / source_health，
 * config.json 仅在用户勾选「包含设置」时带上。
 *
 * 故意不放：local.json（里面是绝对路径 / SAF URI，换机必坏）、session.json
 * （一次性播放状态）、loudness.json（动辄上万条，重新分析只是费点时间）、
 * 凭据（不该跟着备份到处跑，迁移登录态走扫码）。
 *
 * 导入是「先校验、再备份、最后落地」：任何一条摘要对不上就整包拒绝，绝不写入
 * 一半；落地前把现有文件原样拷进 data/backups/，用户后悔了能自己捞回来。
 */
class DataBundle(
    private val context: Context,
    private val library: LibraryStore,
    private val config: ConfigRepository,
    private val lyricOverrides: LyricOverrides,
    private val sourceHealth: SourceHealth
) {
    private val dataDir = File(context.filesDir, "data").apply { mkdirs() }

    // ── 导出 ────────────────────────────────────────────────

    /** 收集文件、写 zip 到 SAF 输出流；全部在 IO 线程完成。 */
    suspend fun export(output: Uri, includeConfig: Boolean): BundleExportResult = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openOutputStream(output, "wt")
            ?: throw BundleException("无法写入导出文件")
        raw.use { export(it, includeConfig) }
    }

    /** 打包到任意输出流（SAF 之外也复用同一条路径：摘要与实际写出的字节必须一致）。 */
    suspend fun export(output: OutputStream, includeConfig: Boolean): BundleExportResult =
        withContext(Dispatchers.IO) {
            // 配置写盘是 300ms 防抖的：导出前先落盘，否则包里会是改设置之前的那一版
            if (includeConfig) config.saveNowBlocking()
            val names = CORE_FILES + if (includeConfig) listOf(CONFIG_NAME) else emptyList()
            val payload = LinkedHashMap<String, ByteArray>()
            val fileEntries = LinkedHashMap<String, JsonElement>()
            for (name in names) {
                val bytes = readFileBytes(File(dataDir, name))
                payload[name] = bytes
                fileEntries[name] = buildJsonObject {
                    put("size", bytes.size.toLong())
                    put("sha256", sha256Hex(bytes))
                }
            }
            val counts = countPayload(payload)
            val manifest = buildManifest(includeConfig, counts, fileEntries)
            val counting = CountingOutputStream(output)
            ZipOutputStream(BufferedOutputStream(counting)).use { zip ->
                zip.setLevel(6)
                zip.putNextEntry(ZipEntry(MANIFEST_NAME))
                zip.write(
                    JsonFiles.pretty
                        .encodeToString(JsonObject.serializer(), manifest)
                        .toByteArray(Charsets.UTF_8)
                )
                zip.closeEntry()
                for ((name, data) in payload) {
                    zip.putNextEntry(ZipEntry(name))
                    if (data.isNotEmpty()) zip.write(data)
                    zip.closeEntry()
                }
            }
            BundleExportResult(size = counting.count, includesConfig = includeConfig, counts = counts)
        }

    /** 导出对话框的默认文件名。 */
    fun defaultBundleName(): String =
        "FusionMusic-backup-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".fmpbackup"

    private fun buildManifest(
        includeConfig: Boolean,
        counts: BundleCounts,
        files: Map<String, JsonElement>
    ): JsonObject = buildJsonObject {
        put("format", BUNDLE_FORMAT)
        put("app", BUNDLE_APP)
        put("schema_version", SCHEMA_VERSION)
        put("app_version", appVersion())
        put("platform", PLATFORM)
        put("created_at", System.currentTimeMillis() / 1000L)
        put("includes_config", includeConfig)
        put("counts", buildJsonObject {
            put("playlists", counts.playlists)
            put("favorites", counts.favorites)
            put("history", counts.history)
            put("lyric_overrides", counts.lyricOverrides)
        })
        put("files", JsonObject(files))
    }

    private fun appVersion(): String {
        val value = runCatching { BuildConfig.APP_VERSION }.getOrDefault("")
        return value.ifBlank { "unknown" }
    }

    // ── 预览 ────────────────────────────────────────────────

    /** 只读 manifest（导入前确认弹窗用，不落盘）。 */
    suspend fun readManifest(input: InputStream): BundlePreview = withContext(Dispatchers.IO) {
        previewOf(readManifestFrom(input))
    }

    suspend fun readManifest(uri: Uri): BundlePreview = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw BundleException("无法读取数据包")
        stream.use { previewOf(readManifestFrom(it)) }
    }

    private fun readManifestFrom(input: InputStream): JsonObject {
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == MANIFEST_NAME) {
                    return loadManifest(readLimited(zip, MAX_MANIFEST_BYTES))
                }
            }
        }
        throw BundleException("数据包缺少 manifest.json，不是本程序导出的备份")
    }

    private fun previewOf(manifest: JsonObject): BundlePreview {
        val counts = manifest["counts"] as? JsonObject
        return BundlePreview(
            platform = text(manifest["platform"]),
            appVersion = text(manifest["app_version"]),
            createdAt = longOf(manifest["created_at"]),
            schemaVersion = intOf(manifest["schema_version"]),
            includesConfig = boolOf(manifest["includes_config"]),
            counts = BundleCounts(
                playlists = intOf(counts?.get("playlists")),
                favorites = intOf(counts?.get("favorites")),
                history = intOf(counts?.get("history")),
                lyricOverrides = intOf(counts?.get("lyric_overrides"))
            )
        )
    }

    // ── 导入 ────────────────────────────────────────────────

    suspend fun import(uri: Uri, mode: BundleImportMode = BundleImportMode.REPLACE): BundleImportResult =
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw BundleException("无法读取数据包")
            stream.use { import(it, mode) }
        }

    /** 校验并导入数据包；返回可直接显示的统计。整包拒绝，不会写入一半。 */
    suspend fun import(input: InputStream, mode: BundleImportMode = BundleImportMode.REPLACE): BundleImportResult =
        withContext(Dispatchers.IO) {
            // 先落到临时文件：ZipFile 需要随机访问，整包读进内存又会把 256 MB 的包压爆
            val temp = File(context.cacheDir, "fmpbackup-" + System.currentTimeMillis() + ".zip")
            try {
                temp.outputStream().use { out -> copyLimited(input, out, MAX_BUNDLE_BYTES) }
                importFile(temp, mode)
            } finally {
                temp.delete()
            }
        }

    private fun importFile(file: File, mode: BundleImportMode): BundleImportResult {
        if (file.length() > MAX_BUNDLE_BYTES) throw BundleException("数据包过大（超过 256 MB），已拒绝")
        // 先取消防抖中的配置写入：否则它可能在包内容落地之后才执行，把替换结果盖回旧值
        config.saveNowBlocking()
        ZipFile(file).use { zip ->
            val manifestEntry = zip.getEntry(MANIFEST_NAME)
                ?: throw BundleException("数据包缺少 manifest.json，不是本程序导出的备份")
            val manifest = zip.getInputStream(manifestEntry).use {
                loadManifest(readLimited(it, MAX_MANIFEST_BYTES))
            }
            val entries = extractVerified(zip, manifest)
            val parsed = parsePayload(entries)
            val backupDir = backupCurrent(entries.keys)
            val base = BundleImportResult(
                mode = mode,
                platformFrom = text(manifest["platform"]),
                createdAt = longOf(manifest["created_at"]),
                schemaVersion = intOf(manifest["schema_version"]),
                backupDir = backupDir
            )
            val result = if (mode == BundleImportMode.REPLACE) {
                applyReplace(entries, base)
            } else {
                applyMerge(parsed, base)
            }
            // 内存态生效：这些对象各自持有启动时从盘上读出来的副本
            library.reload()
            lyricOverrides.reload()
            sourceHealth.reload()
            if (result.configReplaced) config.reload()
            return result
        }
    }

    private fun loadManifest(bytes: ByteArray): JsonObject {
        val root = try {
            JsonFiles.pretty.parseToJsonElement(bytes.toString(Charsets.UTF_8))
        } catch (error: Exception) {
            throw BundleException("manifest.json 解析失败：" + (error.message ?: ""))
        }
        val manifest = root as? JsonObject ?: throw BundleException("manifest.json 格式不对")
        if (text(manifest["format"]) != BUNDLE_FORMAT || text(manifest["app"]) != BUNDLE_APP) {
            throw BundleException("这不是 Fusion Music Player 的数据包")
        }
        val version = intOf(manifest["schema_version"])
        if (version <= 0) throw BundleException("数据包缺少版本号")
        if (version > SCHEMA_VERSION) {
            throw BundleException("数据包版本（" + version + "）比当前程序（" + SCHEMA_VERSION + "）新，请先升级程序")
        }
        val files = manifest["files"]
        if (files !is JsonObject || files.isEmpty()) throw BundleException("manifest.json 没有文件清单")
        return manifest
    }

    /** 按清单逐条校验并读出字节；任何一条对不上都整包拒绝。 */
    private fun extractVerified(zip: ZipFile, manifest: JsonObject): Map<String, ByteArray> {
        val files = manifest["files"] as? JsonObject ?: throw BundleException("manifest.json 没有文件清单")
        val allowed = (CORE_FILES + OPTIONAL_FILES).toSet()
        val out = LinkedHashMap<String, ByteArray>()
        for ((name, meta) in files) {
            if (!allowed.contains(name)) throw BundleException("数据包里含有不认识的条目：" + name)
            val metaObject = meta as? JsonObject ?: throw BundleException("清单条目格式不对：" + name)
            val entry = zip.getEntry(name) ?: throw BundleException("数据包缺少文件：" + name)
            val data = try {
                zip.getInputStream(entry).use { readLimited(it, MAX_ENTRY_BYTES) }
            } catch (error: BundleException) {
                throw error
            } catch (error: Exception) {
                throw BundleException(name + " 读取失败：" + (error.message ?: ""))
            }
            val expectedSize = text(metaObject["size"]).toLongOrNull()
            if (expectedSize != null && expectedSize != data.size.toLong()) {
                throw BundleException(name + " 大小校验失败（可能被改动过）")
            }
            val expectedHash = text(metaObject["sha256"])
            if (expectedHash.isNotBlank() && sha256Hex(data) != expectedHash) {
                throw BundleException(name + " 校验失败（摘要对不上，文件可能损坏或被改动）")
            }
            out[name] = data
        }
        val missing = CORE_FILES.filterNot { out.containsKey(it) }
        if (missing.isNotEmpty()) throw BundleException("数据包不完整，缺少：" + missing.joinToString("、"))
        return out
    }

    /** 把每个文件先解析一遍确认语义合法，避免写进去一个坏文件。 */
    private fun parsePayload(entries: Map<String, ByteArray>): Map<String, JsonElement?> {
        val parsed = LinkedHashMap<String, JsonElement?>()
        for ((name, data) in entries) {
            val text = data.toString(Charsets.UTF_8)
            if (text.isBlank()) {
                parsed[name] = null
                continue
            }
            val element = try {
                JsonFiles.pretty.parseToJsonElement(text)
            } catch (error: Exception) {
                throw BundleException(name + " 不是合法的 JSON：" + (error.message ?: ""))
            }
            when (name) {
                PLAYLISTS_NAME -> if (element !is JsonObject && element !is JsonArray) {
                    throw BundleException("playlists.json 结构不对")
                }
                FAVORITES_NAME, HISTORY_NAME -> if (element !is JsonArray) {
                    throw BundleException(name + " 结构不对（应为数组）")
                }
                LYRICS_OVERRIDES_NAME, SOURCE_HEALTH_NAME, CONFIG_NAME -> if (element !is JsonObject) {
                    throw BundleException(name + " 结构不对（应为对象）")
                }
            }
            parsed[name] = element
        }
        return parsed
    }

    /** 把将被覆盖的文件原样拷进 data/backups/<时间戳>/，返回相对目录名。 */
    private fun backupCurrent(names: Set<String>): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        var target = File(File(dataDir, "backups"), stamp)
        if (target.exists()) {
            // 同一秒内连续导入两次：追加毫秒尾数，别覆盖上一次的备份
            val suffix = (System.currentTimeMillis() % 1000).toString().padStart(3, '0')
            target = File(target.parentFile, stamp + "-" + suffix)
        }
        try {
            target.mkdirs()
            var copied = 0
            for (name in names) {
                val source = File(dataDir, name)
                if (!source.exists()) continue
                source.copyTo(File(target, name), overwrite = true)
                copied++
            }
            if (copied == 0) {
                target.delete()
                return ""
            }
            return target.relativeTo(dataDir).invariantSeparatorsPath
        } catch (error: Exception) {
            // 备份失败就不许继续：宁可不导入，也不能让用户丢掉现有数据
            throw BundleException("备份现有数据失败，已中止导入：" + (error.message ?: ""))
        }
    }

    // ── 落地：整体替换 ──────────────────────────────────────

    private fun applyReplace(entries: Map<String, ByteArray>, base: BundleImportResult): BundleImportResult {
        var written = 0
        for ((name, raw) in entries) {
            var data = raw
            if (data.isEmpty()) {
                // 导出时源文件不存在（比如还没用过歌词覆盖）会写成空字节：
                // 重建一个合法的空结构，别把 0 字节留给下一次读取
                when (name) {
                    PLAYLISTS_NAME -> data = """{"version": 1, "playlists": []}""".toByteArray(Charsets.UTF_8)
                    FAVORITES_NAME, HISTORY_NAME -> data = "[]".toByteArray(Charsets.UTF_8)
                    LYRICS_OVERRIDES_NAME, SOURCE_HEALTH_NAME -> data = """{"version": 1}""".toByteArray(Charsets.UTF_8)
                    CONFIG_NAME -> continue
                }
            }
            JsonFiles.writeBytesAtomic(File(dataDir, name), data)
            written++
        }
        return base.copy(filesWritten = written, configReplaced = entries.containsKey(CONFIG_NAME))
    }

    // ── 落地：合并 ──────────────────────────────────────────

    private fun applyMerge(parsed: Map<String, JsonElement?>, base: BundleImportResult): BundleImportResult {
        val playlists = mergePlaylists(readLocalJson(PLAYLISTS_NAME), parsed[PLAYLISTS_NAME])
        JsonFiles.writeElementAtomic(File(dataDir, PLAYLISTS_NAME), playlists.json)

        val favorites = mergeTrackArray(readLocalJson(FAVORITES_NAME), parsed[FAVORITES_NAME], limit = 0)
        JsonFiles.writeElementAtomic(File(dataDir, FAVORITES_NAME), favorites.first)

        val history = mergeTrackArray(
            readLocalJson(HISTORY_NAME),
            parsed[HISTORY_NAME],
            limit = MAX_HISTORY
        )
        JsonFiles.writeElementAtomic(File(dataDir, HISTORY_NAME), history.first)

        val overrides = mergeOverrides(readLocalJson(LYRICS_OVERRIDES_NAME), parsed[LYRICS_OVERRIDES_NAME])
        JsonFiles.writeElementAtomic(File(dataDir, LYRICS_OVERRIDES_NAME), overrides.first)

        val health = mergeHealth(readLocalJson(SOURCE_HEALTH_NAME), parsed[SOURCE_HEALTH_NAME])
        JsonFiles.writeElementAtomic(File(dataDir, SOURCE_HEALTH_NAME), health.first)

        // 合并模式不动设置：两端的界面项本来就不同，硬合会把对方不认识的键带进来
        return base.copy(
            playlistsAdded = playlists.playlistsAdded,
            songsAdded = playlists.songsAdded,
            favoritesAdded = favorites.second,
            historyAdded = history.second,
            overridesMerged = overrides.second,
            healthMerged = health.second,
            configReplaced = false
        )
    }

    private fun readLocalJson(name: String): JsonElement? {
        val file = File(dataDir, name)
        if (!file.exists()) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        if (text.isBlank()) return null
        return runCatching { JsonFiles.pretty.parseToJsonElement(text) }.getOrElse {
            JsonFiles.backupCorrupt(file)
            null
        }
    }

    private data class MergedPlaylists(val json: JsonObject, val playlistsAdded: Int, val songsAdded: Int)

    /** 歌单按 id 合并；同一个 id 取并集，名字与排序方式保留本地。 */
    private fun mergePlaylists(local: JsonElement?, incoming: JsonElement?): MergedPlaylists {
        val byId = LinkedHashMap<String, JsonObject>()
        for (item in playlistItems(local)) {
            val id = text(item["id"])
            if (id.isNotBlank()) byId[id] = item
        }
        var playlistsAdded = 0
        var songsAdded = 0
        for (item in playlistItems(incoming)) {
            val id = text(item["id"])
            if (id.isBlank()) continue
            val current = byId[id]
            if (current == null) {
                byId[id] = item
                playlistsAdded++
                songsAdded += songItems(item).size
                continue
            }
            val (songs, added) = mergeTracks(songItems(current), songItems(item), limit = 0)
            val merged = LinkedHashMap<String, JsonElement>(current)
            merged["songs"] = JsonArray(songs)
            if (text(current["name"]).isBlank()) {
                merged["name"] = JsonPrimitive(text(item["name"]).ifBlank { "未命名歌单" })
            }
            // 时间戳取大：两端的 updated_at 都是秒（带小数），取较新的那个
            merged["updated_at"] = JsonPrimitive(maxOf(doubleOf(current["updated_at"]), doubleOf(item["updated_at"])))
            byId[id] = JsonObject(merged)
            songsAdded += added
        }
        val root = buildJsonObject {
            put("version", SCHEMA_VERSION)
            put("playlists", JsonArray(byId.values.toList()))
        }
        return MergedPlaylists(root, playlistsAdded, songsAdded)
    }

    private fun mergeTrackArray(local: JsonElement?, incoming: JsonElement?, limit: Int): Pair<JsonArray, Int> {
        val (merged, added) = mergeTracks(objects(local), objects(incoming), limit)
        return JsonArray(merged) to added
    }

    /** 按 uid 取并集，本地在前、导入的补在后，最后按添加时间倒序。 */
    private fun mergeTracks(
        local: List<JsonObject>,
        incoming: List<JsonObject>,
        limit: Int
    ): Pair<List<JsonObject>, Int> {
        val seen = HashSet<String>(local.size + incoming.size)
        val merged = ArrayList<JsonObject>(local.size + incoming.size)
        for (track in local) {
            if (seen.add(trackKey(track))) merged.add(track)
        }
        var added = 0
        for (track in incoming) {
            if (seen.add(trackKey(track))) {
                merged.add(track)
                added++
            }
        }
        val sorted = merged.sortedByDescending { longOf(it["added_at"]) }
        return if (limit > 0) sorted.take(limit) to added else sorted to added
    }

    private fun trackKey(track: JsonObject): String {
        val source = text(track["source"])
        val songmid = text(track["songmid"])
        if (source.isNotBlank() && songmid.isNotBlank()) return source + ":" + songmid
        return text(track["name"]) + "|" + text(track["singer"]) + "|" + intOf(track["interval"])
    }

    /** 歌词覆盖按 uid 合并，updated_at 更新的那份胜出。 */
    private fun mergeOverrides(local: JsonElement?, incoming: JsonElement?): Pair<JsonObject, Int> {
        val merged = LinkedHashMap(tracksMap(local))
        var updated = 0
        for ((uid, incomingValue) in tracksMap(incoming)) {
            val value = incomingValue as? JsonObject ?: continue
            val current = merged[uid] as? JsonObject
            if (current == null || doubleOf(value["updated_at"]) >= doubleOf(current["updated_at"])) {
                if (current != value) {
                    merged[uid] = value
                    updated++
                }
            }
        }
        val root = buildJsonObject {
            put("version", SCHEMA_VERSION)
            put("tracks", JsonObject(merged))
        }
        return root to updated
    }

    /** 健康度各计数取大：两端各自累计，不能简单相加（会重复计同一批请求）。 */
    private fun mergeHealth(local: JsonElement?, incoming: JsonElement?): Pair<JsonObject, Int> {
        val merged = LinkedHashMap(sourcesMap(local))
        var mergedCount = 0
        for ((sourceId, value) in sourcesMap(incoming)) {
            val incomingObject = value as? JsonObject ?: continue
            val current = merged[sourceId] as? JsonObject
            val out = LinkedHashMap<String, JsonElement>(current ?: emptyMap())
            for (key in HEALTH_COUNTER_KEYS) {
                out[key] = JsonPrimitive(maxOf(intOf(current?.get(key)), intOf(incomingObject[key])))
            }
            for (key in HEALTH_TIME_KEYS) {
                out[key] = JsonPrimitive(maxOf(longOf(current?.get(key)), longOf(incomingObject[key])))
            }
            if (out != current) {
                merged[sourceId] = JsonObject(out)
                mergedCount++
            }
        }
        val root = buildJsonObject {
            put("version", SCHEMA_VERSION)
            put("sources", JsonObject(merged))
        }
        return root to mergedCount
    }

    // ── 取值辅助 ────────────────────────────────────────────

    private fun playlistItems(payload: JsonElement?): List<JsonObject> {
        val array = when (payload) {
            is JsonObject -> payload["playlists"] as? JsonArray
            is JsonArray -> payload
            else -> null
        } ?: return emptyList()
        return array.filterIsInstance<JsonObject>()
    }

    private fun songItems(playlist: JsonObject): List<JsonObject> =
        (playlist["songs"] as? JsonArray)?.filterIsInstance<JsonObject>() ?: emptyList()

    private fun objects(payload: JsonElement?): List<JsonObject> =
        (payload as? JsonArray)?.filterIsInstance<JsonObject>() ?: emptyList()

    private fun tracksMap(payload: JsonElement?): Map<String, JsonElement> =
        (payload as? JsonObject)?.get("tracks") as? JsonObject ?: emptyMap()

    private fun sourcesMap(payload: JsonElement?): Map<String, JsonElement> =
        (payload as? JsonObject)?.get("sources") as? JsonObject ?: emptyMap()

    private fun text(element: JsonElement?): String = when (element) {
        null, is JsonNull -> ""
        is JsonPrimitive -> element.content
        else -> ""
    }

    private fun intOf(element: JsonElement?): Int = text(element).toDoubleOrNull()?.toInt() ?: 0

    private fun longOf(element: JsonElement?): Long = text(element).toDoubleOrNull()?.toLong() ?: 0L

    private fun doubleOf(element: JsonElement?): Double = text(element).toDoubleOrNull() ?: 0.0

    private fun boolOf(element: JsonElement?): Boolean = when (element) {
        null, is JsonNull -> false
        is JsonPrimitive -> element.content.equals("true", ignoreCase = true) || element.content == "1"
        else -> false
    }

    private fun readFileBytes(file: File): ByteArray {
        if (!file.exists()) return ByteArray(0)
        return try {
            file.readBytes()
        } catch (error: Exception) {
            throw BundleException("读取 " + file.name + " 失败：" + (error.message ?: ""))
        }
    }

    private fun countPayload(payload: Map<String, ByteArray>): BundleCounts {
        fun parse(name: String): JsonElement? {
            val data = payload[name] ?: return null
            val text = data.toString(Charsets.UTF_8)
            if (text.isBlank()) return null
            return runCatching { JsonFiles.pretty.parseToJsonElement(text) }.getOrNull()
        }
        val playlists = (parse(PLAYLISTS_NAME) as? JsonObject)?.get("playlists") as? JsonArray
        val favorites = parse(FAVORITES_NAME) as? JsonArray
        val history = parse(HISTORY_NAME) as? JsonArray
        val overrides = ((parse(LYRICS_OVERRIDES_NAME) as? JsonObject)?.get("tracks") as? JsonObject)?.size ?: 0
        return BundleCounts(
            playlists = playlists?.size ?: 0,
            favorites = favorites?.size ?: 0,
            history = history?.size ?: 0,
            lyricOverrides = overrides
        )
    }

    private fun copyLimited(input: InputStream, output: OutputStream, limit: Long) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw BundleException("数据包过大（超过 256 MB），已拒绝")
            output.write(buffer, 0, read)
        }
    }

    private fun readLimited(input: InputStream, limit: Long): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            total += read
            if (total > limit) throw BundleException("数据包条目过大，已拒绝")
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private fun sha256Hex(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    companion object {
        const val BUNDLE_FORMAT = "fmpbackup"
        const val BUNDLE_APP = "fusion-music-player"
        const val SCHEMA_VERSION = 1
        const val MANIFEST_NAME = "manifest.json"
        const val PLAYLISTS_NAME = "playlists.json"
        const val FAVORITES_NAME = "favorites.json"
        const val HISTORY_NAME = "history.json"
        const val LYRICS_OVERRIDES_NAME = "lyrics_overrides.json"
        const val SOURCE_HEALTH_NAME = "source_health.json"
        const val CONFIG_NAME = "config.json"

        private const val PLATFORM = "android"

        /** 必带的数据文件（缺一个就当包不完整）。 */
        val CORE_FILES = listOf(
            PLAYLISTS_NAME,
            FAVORITES_NAME,
            HISTORY_NAME,
            LYRICS_OVERRIDES_NAME,
            SOURCE_HEALTH_NAME
        )

        /** 可选文件。 */
        val OPTIONAL_FILES = listOf(CONFIG_NAME)

        /** 单个包的大小上限（防有人拿一个超大 zip 把内存 / 磁盘塞满）。 */
        private const val MAX_BUNDLE_BYTES = 256L * 1024L * 1024L

        /** 解压后单文件上限。 */
        private const val MAX_ENTRY_BYTES = 128L * 1024L * 1024L

        private const val MAX_MANIFEST_BYTES = 8L * 1024L * 1024L

        /** 历史条数（与 LibraryStore.MAX_HISTORY 一致）。 */
        private const val MAX_HISTORY = 300

        private val HEALTH_COUNTER_KEYS =
            listOf("search_ok", "search_fail", "url_ok", "url_fail", "latency_ms", "samples")
        private val HEALTH_TIME_KEYS = listOf("last_ok", "last_fail")
    }
}

/** 统计写出字节数（导出成功后给用户看「这一包有多大」）。 */
private class CountingOutputStream(private val target: OutputStream) : FilterOutputStream(target) {
    var count: Long = 0L
        private set

    override fun write(b: Int) {
        target.write(b)
        count++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        target.write(b, off, len)
        count += len
    }

    override fun close() {
        target.close()
    }
}

/**
 * 共享契约里容器成员的类型名写作 DataTransfer，实现类约定为 DataBundle；
 * 这里用类型别名同时满足两边，不额外造一层转发类。
 */
typealias DataTransfer = DataBundle
