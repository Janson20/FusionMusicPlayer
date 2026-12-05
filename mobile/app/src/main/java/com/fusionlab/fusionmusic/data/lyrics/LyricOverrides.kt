package com.fusionlab.fusionmusic.data.lyrics

import android.content.Context
import com.fusionlab.fusionmusic.core.util.JsonFiles
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/**
 * 单条歌词覆盖记录。schema 与桌面端 app/core/lyric_overrides.py 完全一致：
 * 按曲目 uid（source:songmid）索引，只存「用户手动做过的事」。
 */
@Serializable
data class LyricOverride(
    @SerialName("offset_ms") val offsetMs: Int = 0,
    val text: String = "",
    val source: String = "",
    val songmid: String = "",
    val title: String = "",
    @SerialName("updated_at") val updatedAt: Long = 0L
)

@Serializable
data class LyricOverridesFile(
    val version: Int = LyricOverrides.SCHEMA_VERSION,
    val tracks: Map<String, LyricOverride> = emptyMap()
)

/**
 * 歌词覆盖：手动换源与时间轴校准。
 *
 * 在线歌词有三类不稳定：拿不到、版本对不上（换源后歌词错位）、时间轴偏了。
 * 自动兜底只能解决第一类，后两类必须让用户自己挑一份、自己拨一下，然后记住。
 * 所以这里按曲目存两样东西：
 *
 * - offsetMs：用户手动校准的偏移（毫秒，正数 = 歌词晚出来）；
 * - text / source / songmid / title：用户从别的音源挑中的那份歌词，连文本一起存，
 *   下次不必再依赖那个音源还能返回同一份。
 *
 * 只存覆盖，不存整库歌词：没有覆盖记录的曲目照旧走自动链路，缓存仍然生效。
 * 文件是 data/lyrics_overrides.json，双端同一个 schema（数据包会带上它）。
 * 播放链路已经依赖这个类，读写必须线程安全 + 原子落盘。
 */
class LyricOverrides(context: Context) {
    private val dataDir = File(context.filesDir, "data").apply { mkdirs() }
    private val file = File(dataDir, FILE_NAME)
    private val lock = Any()
    private val saveLock = Any()
    private var records: MutableMap<String, LyricOverride> = LinkedHashMap()

    init {
        load()
    }

    // ── 查询 ────────────────────────────────────────────────

    fun get(uid: String): LyricOverride? = synchronized(lock) { records[uid] }

    fun offset(uid: String): Int = get(uid)?.offsetMs ?: 0

    fun text(uid: String): String = get(uid)?.text.orEmpty()

    /** 手动歌词的音源身份（source, songmid）；没有手动歌词时返回空串对。 */
    fun identity(uid: String): Pair<String, String> {
        val record = get(uid) ?: return "" to ""
        return record.source to record.songmid
    }

    fun has(uid: String): Boolean = synchronized(lock) { records.containsKey(uid) }

    fun count(): Int = synchronized(lock) { records.size }

    fun all(): Map<String, LyricOverride> = synchronized(lock) { LinkedHashMap(records) }

    // ── 写入 ────────────────────────────────────────────────

    /**
     * 设置用户校准偏移，夹在 ±60 秒内并返回实际生效的值。
     *
     * 超出这个范围的数字已经不像「校准」而像「另一首歌」了，直接拒绝更安全。
     */
    fun setOffset(uid: String, offsetMs: Int): Int {
        val value = offsetMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
        touch(uid) { it.copy(offsetMs = value) }
        return value
    }

    fun nudgeOffset(uid: String, deltaMs: Int): Int = setOffset(uid, offset(uid) + deltaMs)

    /**
     * 保存手动挑中的歌词文本（空文本 = 清除手动歌词，保留偏移）。
     *
     * 文本上限 512KB：正常 LRC 只有几十 KB，超了多半是拿错了文件。
     */
    fun setText(uid: String, text: String, source: String = "", songmid: String = "", title: String = "") {
        val clipped = text.take(MAX_TEXT_CHARS)
        val keep = clipped.isNotEmpty()
        touch(uid) {
            it.copy(
                text = clipped,
                source = if (keep) source else "",
                songmid = if (keep) songmid else "",
                title = if (keep) title else ""
            )
        }
    }

    /** 清掉整条覆盖（手动歌词 + 偏移）。 */
    fun clear(uid: String) {
        val removed = synchronized(lock) { records.remove(uid) }
        if (removed != null) persist()
    }

    /** 数据包整体替换后重新读盘。 */
    fun reload() {
        load()
    }

    // ── 内部实现 ────────────────────────────────────────────

    private fun load() = synchronized(lock) {
        val loaded = JsonFiles.read(file, LyricOverridesFile())
        records = LinkedHashMap(loaded.tracks)
    }

    private fun touch(uid: String, transform: (LyricOverride) -> LyricOverride) {
        synchronized(lock) {
            val current = records[uid] ?: LyricOverride()
            records[uid] = transform(current).copy(updatedAt = nowSeconds())
        }
        persist()
    }

    private fun persist() {
        synchronized(saveLock) {
            val snapshot = synchronized(lock) { LyricOverridesFile(SCHEMA_VERSION, LinkedHashMap(records)) }
            try {
                JsonFiles.writeAtomic(file, snapshot)
            } catch (_: Exception) {
                // 歌词覆盖写盘失败不该让播放链路崩掉；下一次修改会重试。
            }
        }
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L

    companion object {
        const val SCHEMA_VERSION = 1

        /** 偏移的上下限（再大就不像「校准」而像「另一首歌」了）。 */
        const val MAX_OFFSET_MS = 60_000

        /** 手动歌词文本的长度上限。 */
        const val MAX_TEXT_CHARS = 512 * 1024

        const val FILE_NAME = "lyrics_overrides.json"
    }
}
