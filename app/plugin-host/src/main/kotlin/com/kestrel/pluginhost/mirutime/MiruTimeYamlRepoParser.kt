// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.mirutime

import com.kestrel.core.network.KestrelHeaderSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

data class MiruTimeLanguageIndex(
    val code: String,
    val name: String,
    val url: String
)

data class MiruTimeLibrary(
    val id: String,
    val url: String,
    val sha256: String
)

data class MiruTimePlugin(
    val id: String,
    val name: String,
    val version: String,
    val url: String,
    val iconUrl: String?,
    val language: String,
    val contentType: String,
    val requires: List<String>
)

data class MiruTimeRootManifest(
    val languages: List<MiruTimeLanguageIndex>,
    val libraries: List<MiruTimeLibrary>
)

class MiruTimeYamlRepoParser(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchRootManifest(
        urls: List<String> = listOf(
            "https://raw.githubusercontent.com/HnDK0/external-sources/refs/heads/v2/index.yaml",
            "https://cdn.jsdelivr.net/gh/HnDK0/external-sources@jsdelivr-v2/index.yaml",
            "https://codeberg.org/HnDK0/external-sources/raw/branch/v2/index.yaml"
        )
    ): Result<MiruTimeRootManifest> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (url in urls) {
            runCatching {
                val yaml = fetchText(url)
                parseRootYaml(yaml)
            }.onSuccess { manifest ->
                if (manifest.languages.isNotEmpty()) return@withContext Result.success(manifest)
            }.onFailure { lastError = it }
        }
        Result.failure(lastError ?: IOException("Unable to reach any MiruTime mirror"))
    }

    suspend fun fetchLanguagePlugins(index: MiruTimeLanguageIndex): Result<List<MiruTimePlugin>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val yaml = fetchText(index.url)
                parseLanguageYaml(yaml, index.code)
            }
        }

    fun parseRootYaml(yaml: String): MiruTimeRootManifest {
        val languages = mutableListOf<MiruTimeLanguageIndex>()
        val libraries = mutableListOf<MiruTimeLibrary>()

        var section = ""
        var curLangCode = ""
        var curLangName = ""
        var curLangUrl = ""

        var curLibId = ""
        var curLibUrl = ""
        var curLibSha = ""

        fun flushLang() {
            if (curLangCode.isNotBlank() && curLangUrl.isNotBlank()) {
                languages += MiruTimeLanguageIndex(
                    code = curLangCode,
                    name = curLangName.ifBlank { curLangCode.uppercase() },
                    url = curLangUrl
                )
            }
            curLangCode = ""; curLangName = ""; curLangUrl = ""
        }

        fun flushLib() {
            if (curLibId.isNotBlank() && curLibUrl.isNotBlank()) {
                libraries += MiruTimeLibrary(curLibId, curLibUrl, curLibSha)
            }
            curLibId = ""; curLibUrl = ""; curLibSha = ""
        }

        for (raw in yaml.lines()) {
            val line = raw.trimEnd()
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

            if (!line.startsWith(" ")) {
                if (section == "languages") flushLang()
                if (section == "libraries") flushLib()
                section = trimmed.substringBefore(':').lowercase()
                continue
            }

            if (section == "languages") {
                val indent = line.indexOfFirst { !it.isWhitespace() }
                if (indent == 2 && trimmed.endsWith(":")) {
                    flushLang()
                    curLangCode = trimmed.removeSuffix(":").trim().trim('"')
                } else if (trimmed.startsWith("name:")) {
                    curLangName = unquote(trimmed.substringAfter(':'))
                } else if (trimmed.startsWith("url:")) {
                    curLangUrl = unquote(trimmed.substringAfter(':'))
                }
            } else if (section == "libraries") {
                if (trimmed.startsWith("- id:")) {
                    flushLib()
                    curLibId = unquote(trimmed.substringAfter(':'))
                } else if (trimmed.startsWith("url:")) {
                    curLibUrl = unquote(trimmed.substringAfter(':'))
                } else if (trimmed.startsWith("sha256:")) {
                    curLibSha = unquote(trimmed.substringAfter(':'))
                }
            }
        }
        if (section == "languages") flushLang()
        if (section == "libraries") flushLib()

        return MiruTimeRootManifest(languages, libraries)
    }

    fun parseLanguageYaml(yaml: String, defaultLanguage: String): List<MiruTimePlugin> {
        val plugins = mutableListOf<MiruTimePlugin>()
        var id = ""; var name = ""; var version = "1.0.0"; var url = ""
        var icon: String? = null; var lang = defaultLanguage; var contentType = "novel"
        var requires = emptyList<String>()

        fun flush() {
            if (id.isNotBlank() && url.isNotBlank()) {
                plugins += MiruTimePlugin(
                    id = id,
                    name = name.ifBlank { id },
                    version = version,
                    url = url,
                    iconUrl = icon,
                    language = lang,
                    contentType = contentType,
                    requires = requires
                )
            }
            id = ""; name = ""; version = "1.0.0"; url = ""
            icon = null; lang = defaultLanguage; contentType = "novel"; requires = emptyList()
        }

        for (raw in yaml.lines()) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            when {
                trimmed.startsWith("- id:") -> {
                    flush()
                    id = unquote(trimmed.substringAfter(':'))
                }
                trimmed.startsWith("name:") -> name = unquote(trimmed.substringAfter(':'))
                trimmed.startsWith("version:") -> version = unquote(trimmed.substringAfter(':'))
                trimmed.startsWith("url:") -> url = unquote(trimmed.substringAfter(':'))
                trimmed.startsWith("icon:") -> icon = unquote(trimmed.substringAfter(':')).ifBlank { null }
                trimmed.startsWith("language:") -> lang = unquote(trimmed.substringAfter(':'))
                trimmed.startsWith("content_type:") -> contentType = unquote(trimmed.substringAfter(':'))
                trimmed.startsWith("requires:") -> {
                    val inside = trimmed.substringAfter('[').substringBefore(']')
                    requires = inside.split(',')
                        .map { unquote(it) }
                        .filter { it.isNotBlank() }
                }
            }
        }
        flush()
        return plugins
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", KestrelHeaderSanitizer.CHROME_MOBILE_UA)
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} fetching $url")
            return resp.body?.string() ?: throw IOException("Empty MiruTime response")
        }
    }

    private fun unquote(raw: String): String =
        raw.trim().removeSurrounding("\"").removeSurrounding("'")
}
