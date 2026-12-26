package com.fusionlab.fusionmusic.data.legal

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant

data class LegalDocument(
    val version: String,
    val effectiveDate: String,
    val content: String
)

/**
 * 读取与桌面端共用的协议资产（仓库根目录 legal/），并在 SharedPreferences 中记录同意版本。
 * 同意记录独立于数据包与配置重置，不进入 .fmpbackup。
 */
class LegalRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val terms: LegalDocument?
    val privacy: LegalDocument?
    val loadError: String

    var acceptError: String = ""
        private set

    init {
        var termsDoc: LegalDocument? = null
        var privacyDoc: LegalDocument? = null
        var error = ""
        try {
            termsDoc = loadDocument(TERMS_FILE)
            privacyDoc = loadDocument(PRIVACY_FILE)
        } catch (failure: Exception) {
            error = failure.message ?: "无法读取协议文件"
        }
        terms = termsDoc
        privacy = privacyDoc
        loadError = error
    }

    val available: Boolean
        get() = terms != null && privacy != null

    val acceptanceKey: String
        get() {
            val currentTerms = terms ?: return ""
            val currentPrivacy = privacy ?: return ""
            return currentTerms.version + "/" + currentPrivacy.version
        }

    val accepted: Boolean
        get() = available && prefs.getString(KEY_ACCEPTED_VERSION, "") == acceptanceKey

    fun accept(): Boolean {
        if (!available) {
            acceptError = "协议文件不可用，无法继续。"
            return false
        }
        val key = acceptanceKey
        val saved = prefs.edit()
            .putString(KEY_ACCEPTED_VERSION, key)
            .putString(KEY_ACCEPTED_AT, Instant.now().toString())
            .commit()
        if (!saved) {
            acceptError = "无法保存同意记录，请检查设备存储空间后重试。"
            return false
        }
        acceptError = ""
        return true
    }

    private fun loadDocument(name: String): LegalDocument {
        val content = try {
            appContext.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (failure: Exception) {
            throw IllegalStateException("无法读取 " + name + "：" + (failure.message ?: "未知错误"))
        }
        if (content.isBlank()) throw IllegalStateException(name + " 内容为空")
        val version = VERSION_RE.find(content)?.groupValues?.getOrNull(1)
            ?: throw IllegalStateException(name + " 缺少版本号")
        val effective = EFFECTIVE_RE.find(content)?.groupValues?.getOrNull(1)
            ?: throw IllegalStateException(name + " 缺少生效日期")
        return LegalDocument(version, effective, content)
    }

    private companion object {
        const val PREFS_NAME = "legal"
        const val KEY_ACCEPTED_VERSION = "accepted_version"
        const val KEY_ACCEPTED_AT = "accepted_at"
        const val TERMS_FILE = "terms_of_use.md"
        const val PRIVACY_FILE = "privacy_statement.md"
        val VERSION_RE = Regex("版本[：:]\\s*\\**\\s*(\\d+(?:\\.\\d+)+)")
        val EFFECTIVE_RE = Regex("生效日期[：:]\\s*\\**\\s*(\\d{4}-\\d{2}-\\d{2})")
    }
}