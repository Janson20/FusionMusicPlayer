package com.fusionlab.fusionmusic.data.transfer

import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.util.JsonFiles
import com.fusionlab.fusionmusic.core.util.Naming
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

/**
 * 歌单文件里的一行（未必能播：在线身份可能缺失）。
 *
 * 解析层只负责把文件读干净，能不能匹配到可播放版本交给 PlaylistImportService
 * 去联网搜 —— 导入失败时才能明确区分「文件格式不对」与「音源里找不到」。
 */
data class ImportRow(
    val name: String = "",
    val singer: String = "",
    val album: String = "",
    val interval: Int = 0,
    // source / songmid 用 var：M3U8 的 fusion:// 位置行要给已经从 EXTINF/FUSION
    // 解析出来的行补身份（与桌面端 ImportRow 的可变语义一致）
    var source: String = "",
    var songmid: String = "",
    val cover: String = "",
    val path: String = "",
    /** 原始行文本（「未匹配」列表与报错里给用户看）。 */
    val raw: String = ""
) {
    val hasIdentity: Boolean get() = source.isNotBlank() && songmid.isNotBlank()

    fun toTrack(): Track = Track(
        source = source,
        songmid = songmid,
        name = name,
        singer = singer,
        album = album,
        interval = interval,
        cover = cover,
        path = path
    )
}

/** 一个解析好的歌单文件。 */
data class ParsedPlaylist(
    val name: String = "",
    val rows: List<ImportRow> = emptyList(),
    /** 识别到的格式（json / m3u8 / csv / txt）。 */
    val format: String = ""
) {
    val size: Int get() = rows.size
}

/**
 * 歌单文件的读写：M3U8 / CSV / JSON / 纯文本。
 *
 * 格式与桌面端 app/core/playlist_files.py 完全一致（双端互相导入必须无损）：
 *
 * - **M3U8**：标准 EXTINF 保留给别的播放器看，另加一行 #FUSION:{json} 携带音源
 *   身份 —— 注释行对别的播放器是透明的，对我们自己重新导入时是无损的。
 * - **CSV**：表头固定为 名称,歌手,专辑,时长(秒),音源,音源ID，UTF-8 带 BOM
 *   （没 BOM 的 Excel 会把中文读成乱码）；逗号分隔、双引号转义。
 * - **JSON**：{"format":"fusion-playlist","schema_version":1,"name":...,"tracks":[Track]}。
 *
 * 读的时候按 UTF-8(BOM) → UTF-16 → GB18030 的顺序解码：国内播放器导出的 M3U8
 * 多数写 GBK，用 UTF-8 硬解会把中文变成乱码，而乱码的歌名一条都匹配不上。
 */
object PlaylistFile {
    const val FORMAT_JSON = "json"
    const val FORMAT_M3U8 = "m3u8"
    const val FORMAT_CSV = "csv"
    const val FORMAT_TEXT = "txt"

    const val SCHEMA_VERSION = 1
    const val PLAYLIST_FORMAT = "fusion-playlist"

    /** M3U8 里携带音源身份的注释前缀。 */
    const val FUSION_TAG = "#FUSION:"

    /** 导出时的虚拟位置前缀（在线曲目没有真实文件路径）。 */
    const val VIRTUAL_SCHEME = "fusion://track"

    /** 扩展名 → 格式。 */
    val EXTENSIONS: Map<String, String> = mapOf(
        ".m3u8" to FORMAT_M3U8,
        ".m3u" to FORMAT_M3U8,
        ".csv" to FORMAT_CSV,
        ".json" to FORMAT_JSON,
        ".txt" to FORMAT_TEXT
    )

    val EXPORT_SUFFIX: Map<String, String> = mapOf(
        FORMAT_M3U8 to ".m3u8",
        FORMAT_CSV to ".csv",
        FORMAT_JSON to ".json"
    )

    private val CSV_HEADER = listOf("名称", "歌手", "专辑", "时长(秒)", "音源", "音源ID")

    /** CSV 表头别名（读），键与桌面端一致。 */
    private val CSV_ALIASES: Map<String, List<String>> = linkedMapOf(
        "name" to listOf("名称", "歌名", "标题", "歌曲", "title", "name", "song"),
        "singer" to listOf("歌手", "艺人", "artist", "singer", "artists"),
        "album" to listOf("专辑", "album"),
        "interval" to listOf("时长(秒)", "时长", "秒", "duration", "interval", "length"),
        "source" to listOf("音源", "来源", "source"),
        "songmid" to listOf("音源id", "音源 ID", "歌曲id", "id", "songmid")
    )

    /** 纯数字时长（h:mm:ss / m:ss）。 */
    private val TIME_RE = Regex("^(?:(\\d+):)?(\\d{1,2}):(\\d{1,2})$")

    /** 单个文件读入上限：歌单是文本，超过这个尺寸多半是选错了文件。 */
    private const val MAX_FILE_BYTES = 64L * 1024L * 1024L

    // ── 读取 ────────────────────────────────────────────────

    /** 从输入流读一个歌单文件；fileName 用于判断格式与默认歌单名。 */
    fun load(stream: InputStream, fileName: String): ParsedPlaylist {
        val data = readAllBytes(stream, MAX_FILE_BYTES)
        if (data.isEmpty()) throw IllegalArgumentException("文件是空的")
        val format = detectFormat(fileName, data)
        val text = decodeText(data)
        val stem = fileName.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
        return parse(text, format, stem.ifBlank { "导入的歌单" })
    }

    /** 按格式解析文本；没有解析出任何歌曲时抛出带中文原因的异常。 */
    fun parse(text: String, format: String = FORMAT_TEXT, name: String = ""): ParsedPlaylist {
        val fmt = format.ifBlank { FORMAT_TEXT }
        // 调用方可能已经把 BOM 留在了字符串里：CSV 的第一列表头会因此认不出来
        val cleaned = if (text.startsWith("\uFEFF")) text.substring(1) else text
        val rows = when (fmt) {
            FORMAT_JSON -> parseJsonRows(cleaned)
            FORMAT_M3U8 -> parseM3u8Rows(cleaned)
            FORMAT_CSV -> parseCsvRows(cleaned)
            else -> parseTextRows(cleaned)
        }.filter { it.name.isNotBlank() || it.hasIdentity }
        if (rows.isEmpty()) throw IllegalArgumentException("没有解析出任何歌曲")
        return ParsedPlaylist(name = name, rows = rows, format = fmt)
    }

    /** 按扩展名判断；扩展名不认识时按内容嗅探。 */
    fun detectFormat(fileName: String, data: ByteArray): String {
        val suffix = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        EXTENSIONS["." + suffix]?.let { return it }
        val head = data.copyOfRange(0, minOf(data.size, 4096))
        var start = 0
        while (start < head.size && isSpaceByte(head[start])) start++
        if (start < head.size) {
            val first = head[start].toInt().toChar()
            if (first == '{' || first == '[') return FORMAT_JSON
        }
        if (startsWithAscii(head, start, "#EXTM3U")) return FORMAT_M3U8
        val hasComma = head.any { it == ','.code.toByte() }
        val hasNewline = head.any { it == '\n'.code.toByte() }
        if (hasComma && hasNewline) return FORMAT_CSV
        return FORMAT_TEXT
    }

    /** 字节 → 文本：UTF-8(BOM) → UTF-16(BOM) → GB18030，BOM 一律剥掉。 */
    fun decodeText(data: ByteArray): String {
        if (data.isEmpty()) return ""
        if (data.size >= 3 && data[0] == 0xEF.toByte() && data[1] == 0xBB.toByte() && data[2] == 0xBF.toByte()) {
            return strictDecode(data, 3, Charsets.UTF_8) ?: String(data, 3, data.size - 3, Charsets.UTF_8)
        }
        if (data.size >= 2 && data[0] == 0xFE.toByte() && data[1] == 0xFF.toByte()) {
            return strictDecode(data, 2, Charsets.UTF_16BE) ?: String(data, 2, data.size - 2, Charsets.UTF_16BE)
        }
        if (data.size >= 2 && data[0] == 0xFF.toByte() && data[1] == 0xFE.toByte()) {
            return strictDecode(data, 2, Charsets.UTF_16LE) ?: String(data, 2, data.size - 2, Charsets.UTF_16LE)
        }
        // 没有 BOM 的 UTF-16 不猜：Python 的 utf-16 解码器同样要求 BOM，
        // 猜错会把 GBK 文本解成一堆 NUL。
        strictDecode(data, 0, Charsets.UTF_8)?.let { return it }
        // GB18030 在国内播放器导出的 M3U8 里很常见；个别精简系统可能没有这个字符集，
        // 拿不到就退到「UTF-8 + 替换字符」，至少不会因为解码而崩
        val gb18030 = runCatching { Charset.forName("GB18030") }.getOrNull()
        if (gb18030 != null) strictDecode(data, 0, gb18030)?.let { return it }
        return String(data, Charsets.UTF_8)
    }

    // ── 各格式解析 ──────────────────────────────────────────

    private fun parseJsonRows(text: String): List<ImportRow> {
        val root = try {
            JsonFiles.pretty.parseToJsonElement(text)
        } catch (error: Exception) {
            throw IllegalArgumentException("JSON 解析失败：" + (error.message ?: ""))
        }
        val items: List<JsonElement> = when (root) {
            is JsonObject -> {
                val candidate = firstNonEmptyArray(root["tracks"], root["songs"], root["playlist"])
                candidate ?: JsonArray(emptyList())
            }
            is JsonArray -> root
            else -> JsonArray(emptyList())
        }
        return items.mapNotNull { item -> (item as? JsonObject)?.let { rowFromObject(it) } }
    }

    private fun firstNonEmptyArray(vararg values: JsonElement?): JsonArray? {
        for (value in values) {
            if (value is JsonArray && value.isNotEmpty()) return value
        }
        for (value in values) {
            if (value is JsonArray) return value
        }
        return null
    }

    private fun rowFromObject(data: JsonObject, raw: String = ""): ImportRow? {
        val row = ImportRow(
            name = plainText(data["name"]).trim(),
            singer = plainText(data["singer"]).trim(),
            album = plainText(data["album"]).trim(),
            interval = toSeconds(data["interval"]),
            source = plainText(data["source"]).trim(),
            songmid = plainText(data["songmid"]).trim(),
            cover = plainText(data["cover"]).trim(),
            path = plainText(data["path"]).trim(),
            raw = raw
        )
        return row.takeIf { it.name.isNotBlank() || it.hasIdentity }
    }

    private fun parseM3u8Rows(text: String): List<ImportRow> {
        val rows = ArrayList<ImportRow>()
        val pending = LinkedHashMap<String, JsonElement>()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith(FUSION_TAG)) {
                val payload = runCatching {
                    JsonFiles.pretty.parseToJsonElement(trimmed.substring(FUSION_TAG.length))
                }.getOrNull()
                if (payload is JsonObject) {
                    pending.clear()
                    pending.putAll(payload)
                }
                continue
            }
            if (trimmed.length > 8 && trimmed.uppercase(Locale.ROOT).startsWith("#EXTINF:")) {
                val body = trimmed.substring(8)
                val comma = body.indexOf(',')
                val duration: Int
                var title = body
                if (comma >= 0) {
                    duration = toSeconds(body.substring(0, comma))
                    title = body.substring(comma + 1)
                } else {
                    duration = toSeconds(body)
                }
                if ((pending["interval"]?.let { toSeconds(it) } ?: 0) == 0 && duration > 0) {
                    pending["interval"] = JsonPrimitive(duration)
                }
                title = title.trim()
                if (title.isNotEmpty() && plainText(pending["name"]).isBlank()) {
                    val dash = title.indexOf(" - ")
                    if (dash >= 0) {
                        if (!pending.containsKey("singer")) {
                            pending["singer"] = JsonPrimitive(title.substring(0, dash).trim())
                        }
                        if (!pending.containsKey("name")) {
                            pending["name"] = JsonPrimitive(title.substring(dash + 3).trim())
                        }
                    } else if (!pending.containsKey("name")) {
                        pending["name"] = JsonPrimitive(title)
                    }
                }
                continue
            }
            if (trimmed.startsWith("#")) continue
            // 位置行：fusion:// 里带身份，本地文件路径也能反推
            var row = rowFromObject(JsonObject(pending), raw = trimmed)
            if (row == null) {
                row = ImportRow(name = File(trimmed).nameWithoutExtension, path = trimmed, raw = trimmed)
                fillFromVirtualUrl(row, trimmed)
            } else {
                fillFromVirtualUrl(row, trimmed)
                if (row.path.isBlank() && !trimmed.startsWith(VIRTUAL_SCHEME)) {
                    row = row.copy(path = trimmed)
                }
            }
            rows.add(row)
            pending.clear()
        }
        return rows
    }

    private fun fillFromVirtualUrl(row: ImportRow, line: String) {
        if (!line.startsWith(VIRTUAL_SCHEME)) return
        val query = if (line.contains('?')) line.substringAfter('?') else ""
        for (part in query.split('&')) {
            val eq = part.indexOf('=')
            if (eq < 0) continue
            val key = part.substring(0, eq)
            val value = part.substring(eq + 1)
            when (key) {
                "source" -> if (row.source.isBlank()) row.source = value
                "id", "songmid" -> if (row.songmid.isBlank()) row.songmid = value
            }
        }
    }

    private fun parseTextRows(text: String): List<ImportRow> {
        val rows = ArrayList<ImportRow>()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            var singer = ""
            var name = trimmed
            val dash = trimmed.indexOf(" - ")
            if (dash >= 0) {
                singer = trimmed.substring(0, dash).trim()
                name = trimmed.substring(dash + 3).trim()
            }
            if (name.isNotBlank()) rows.add(ImportRow(name = name, singer = singer, raw = trimmed))
        }
        return rows
    }

    // ── CSV ────────────────────────────────────────────────

    /** 最小 RFC4180 解析：双引号包裹、"" 转义、字段内换行。 */
    private fun readCsvTable(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            if (quoted) {
                if (ch == '"') {
                    if (index + 1 < text.length && text[index + 1] == '"') {
                        field.append('"')
                        index += 2
                    } else {
                        quoted = false
                        index++
                    }
                } else {
                    field.append(ch)
                    index++
                }
                continue
            }
            when (ch) {
                '"' -> {
                    quoted = true
                    index++
                }
                ',' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    index++
                }
                '\r' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    rows.add(row)
                    row = ArrayList()
                    index++
                    if (index < text.length && text[index] == '\n') index++
                }
                '\n' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    rows.add(row)
                    row = ArrayList()
                    index++
                }
                else -> {
                    field.append(ch)
                    index++
                }
            }
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }

    private fun parseCsvRows(text: String): List<ImportRow> {
        val table = readCsvTable(text)
        if (table.isEmpty()) return emptyList()
        var mapping = mapCsvHeader(table[0])
        var start = 1
        if (mapping.isEmpty()) {
            // 没有表头（第一行就是数据）时按固定列序兜底，第一行也要当数据解析
            mapping = mapOf(
                "name" to 0,
                "singer" to 1,
                "album" to 2,
                "interval" to 3,
                "source" to 4,
                "songmid" to 5
            )
            start = 0
        }
        val rows = ArrayList<ImportRow>()
        for (index in start until table.size) {
            val cells = table[index]
            if (cells.all { it.isBlank() }) continue
            val row = buildCsvRow(cells, mapping) ?: continue
            rows.add(row)
        }
        return rows
    }

    private fun mapCsvHeader(header: List<String>): Map<String, Int> {
        val lowered = header.map { it.trim().lowercase(Locale.ROOT) }
        val mapping = LinkedHashMap<String, Int>()
        for ((key, aliases) in CSV_ALIASES) {
            for (alias in aliases) {
                val index = lowered.indexOf(alias.lowercase(Locale.ROOT))
                if (index >= 0) {
                    mapping[key] = index
                    break
                }
            }
        }
        // 至少要认出「名称」这一列，否则当作没有表头（与桌面端一致）
        return if (mapping.containsKey("name")) mapping else emptyMap()
    }

    private fun buildCsvRow(cells: List<String>, mapping: Map<String, Int>): ImportRow? {
        fun at(key: String): String {
            val index = mapping[key] ?: return ""
            return cells.getOrNull(index)?.trim().orEmpty()
        }
        val row = ImportRow(
            name = at("name"),
            singer = at("singer"),
            album = at("album"),
            interval = toSeconds(at("interval")),
            source = at("source"),
            songmid = at("songmid"),
            raw = cells.joinToString(",")
        )
        return row.takeIf { it.name.isNotBlank() || it.hasIdentity }
    }

    // ── 通用工具 ────────────────────────────────────────────

    private fun plainText(element: JsonElement?): String = when (element) {
        null, is JsonNull -> ""
        is JsonPrimitive -> element.content
        else -> ""
    }

    /** 秒数解析：接受数字、数字字符串、m:ss / h:mm:ss、「253.4s」这类。 */
    private fun toSeconds(value: Any?): Int {
        val raw: String = when (value) {
            null, is JsonNull -> return 0
            is Int -> return value.coerceAtLeast(0)
            is Long -> return value.coerceAtLeast(0).toInt()
            is Double -> return value.toInt().coerceAtLeast(0)
            is JsonPrimitive -> value.content
            else -> value.toString()
        }
        val text = raw.trim()
        if (text.isEmpty()) return 0
        val match = TIME_RE.find(text)
        if (match != null) {
            val hours = match.groupValues[1].toIntOrNull() ?: 0
            val minutes = match.groupValues[2].toIntOrNull() ?: 0
            val seconds = match.groupValues[3].toIntOrNull() ?: 0
            return hours * 3600 + minutes * 60 + seconds
        }
        return Regex("^\\d+").find(text)?.value?.toIntOrNull() ?: 0
    }

    private fun readAllBytes(stream: InputStream, limit: Long): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(chunk)
            if (read < 0) break
            total += read
            if (total > limit) throw IllegalArgumentException("歌单文件过大（超过 64 MB），已拒绝")
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private fun strictDecode(data: ByteArray, offset: Int, charset: Charset): String? {
        if (offset > data.size) return null
        return try {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(data, offset, data.size - offset)).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun isSpaceByte(value: Byte): Boolean {
        val code = value.toInt() and 0xFF
        return code == 0x20 || code == 0x09 || code == 0x0A || code == 0x0D || code == 0x0B || code == 0x0C
    }

    private fun startsWithAscii(data: ByteArray, offset: Int, text: String): Boolean {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        if (offset + bytes.size > data.size) return false
        for (index in bytes.indices) {
            if (data[offset + index] != bytes[index]) return false
        }
        return true
    }

    // ── 写出 ────────────────────────────────────────────────

    /** 按格式生成文件文本；UI 拿到字节后自己写进 SAF。 */
    fun writeText(name: String, format: String, tracks: List<Track>): String {
        val fmt = format.lowercase(Locale.ROOT)
        return when (fmt) {
            FORMAT_M3U8 -> dumpM3u8(name, tracks)
            FORMAT_CSV -> dumpCsv(tracks)
            FORMAT_JSON -> dumpJson(name, tracks)
            else -> throw IllegalArgumentException("不支持的导出格式：" + format)
        }
    }

    /** 另存为对话框的默认文件名（带正确的扩展名）。 */
    fun suggestFilename(name: String, format: String): String {
        val suffix = EXPORT_SUFFIX[format.lowercase(Locale.ROOT)] ?: ".m3u8"
        return Naming.sanitizeFilename(name, "歌单") + suffix
    }

    private fun dumpM3u8(name: String, tracks: List<Track>): String {
        val lines = ArrayList<String>(tracks.size * 4 + 2)
        lines.add("#EXTM3U")
        lines.add("#PLAYLIST:" + name.ifBlank { "歌单" })
        for (track in tracks) {
            val seconds = track.interval
            val title = if (track.singer.isNotBlank()) track.singer + " - " + track.name else track.name
            lines.add("#EXTINF:" + seconds + "," + title)
            // 键顺序与桌面端一致：人可读，也方便 diff 两份导出
            val payload = buildJsonObject {
                put("source", track.source)
                put("songmid", track.songmid)
                put("name", track.name)
                put("singer", track.singer)
                put("album", track.album)
                put("interval", seconds)
                if (track.cover.isNotBlank()) put("cover", track.cover)
            }
            lines.add(FUSION_TAG + payload.toString())
            val location = locationOf(track)
            if (location.isNotEmpty()) lines.add(location)
            lines.add("")
        }
        return lines.joinToString("\n")
    }

    private fun dumpCsv(tracks: List<Track>): String {
        val builder = StringBuilder("\uFEFF")
        builder.append(csvLine(CSV_HEADER))
        for (track in tracks) {
            builder.append(
                csvLine(
                    listOf(
                        track.name,
                        track.singer,
                        track.album,
                        track.interval.toString(),
                        track.source,
                        track.songmid
                    )
                )
            )
        }
        return builder.toString()
    }

    private fun csvLine(cells: List<String>): String =
        cells.joinToString(",") { csvField(it) } + "\r\n"

    private fun csvField(raw: String): String {
        val needsQuote = raw.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        if (!needsQuote) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }

    private fun dumpJson(name: String, tracks: List<Track>): String {
        val root = buildJsonObject {
            put("format", PLAYLIST_FORMAT)
            put("schema_version", SCHEMA_VERSION)
            put("name", name.ifBlank { "歌单" })
            put("exported_at", System.currentTimeMillis() / 1000L)
            put("tracks", JsonArray(tracks.map { track -> JsonFiles.pretty.encodeToJsonElement(track) }))
        }
        return JsonFiles.pretty.encodeToString(JsonObject.serializer(), root)
    }

    private fun locationOf(track: Track): String {
        if (track.isLocal && track.path.isNotBlank()) return track.path
        if (track.source.isNotBlank() && track.songmid.isNotBlank()) {
            return VIRTUAL_SCHEME + "?source=" + track.source + "&id=" + track.songmid
        }
        return ""
    }
}

