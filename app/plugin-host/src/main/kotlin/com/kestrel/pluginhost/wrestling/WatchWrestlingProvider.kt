// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.wrestling

import com.kestrel.core.network.KestrelHeaderSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

@Serializable
enum class WrestlingBrand(val label: String, val path: String) {
    ALL("All Shows", "/"),
    RAW("WWE Raw", "/category/wwe/raw/"),
    SMACKDOWN("SmackDown", "/category/wwe/smackdown/"),
    NXT("WWE NXT", "/category/wwe/nxt/"),
    AEW("AEW", "/category/aew/"),
    ROH("ROH", "/category/roh/"),
    TNA("TNA", "/category/tna-impact-wrestling/"),
    NJPW("NJPW", "/category/njpw/"),
    PPV("PPV / PLE", "/category/wwe/ppv/")
}

@Serializable
data class WrestlingShow(
    val id: String,
    val title: String,
    val brand: String,
    val dateLabel: String,
    val pageUrl: String,
    val coverImageUrl: String
)

@Serializable
data class WrestlingMirror(
    val serverGroup: String,
    val partLabel: String,
    val url: String
)

class WatchWrestlingProvider(
    private val okHttpClient: OkHttpClient,
    private val baseUrl: String = "https://watchwrestling.ae"
) {
    private val cardRegex = Regex(
        """<a\s+class="clip-link"[^>]*data-id="(\d+)"[^>]*title="([^"]+)"[^>]*href="([^"]+)"[^>]*>.*?<img[^>]+src="([^"]+)"""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val hiddenIdRegex = Regex("""jQuery\(\s*["']#([A-Za-z0-9_-]+)["']\s*\)\.val\(\)""")
    private val repeaterRegex = Regex(
        """<div\s+class=['"]episodeRepeater['"]>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val h1Regex = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val linkRegex = Regex(
        """<a[^>]+href=['"](https?://[^'"]+)['"][^>]*>([^<]+)</a>""",
        RegexOption.IGNORE_CASE
    )
    private val dateRegex = Regex("""\b(\d{1,2}/\d{1,2}/\d{2,4})\b""")

    suspend fun fetchShows(
        brand: WrestlingBrand = WrestlingBrand.ALL,
        page: Int = 1
    ): Result<List<WrestlingShow>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trimEnd('/')
            val url = if (page <= 1) "$cleanBase${brand.path}" else "$cleanBase${brand.path}page/$page/"
            val html = fetchHtml(url)
            parseShowCards(html, brand)
        }
    }

    suspend fun extractMirrors(showPageUrl: String): Result<List<WrestlingMirror>> = withContext(Dispatchers.IO) {
        runCatching {
            val html = fetchHtml(showPageUrl)
            parseMirrorsFromPage(html)
        }
    }

    fun parseShowCards(html: String, fallbackBrand: WrestlingBrand): List<WrestlingShow> {
        val out = mutableListOf<WrestlingShow>()
        for (match in cardRegex.findAll(html)) {
            val id = match.groupValues[1]
            val rawTitle = unescapeHtml(match.groupValues[2])
            val href = match.groupValues[3]
            val img = match.groupValues[4]
            val brandLabel = detectBrand(rawTitle, fallbackBrand)
            val date = dateRegex.find(rawTitle)?.value.orEmpty()
            out += WrestlingShow(
                id = id,
                title = rawTitle,
                brand = brandLabel,
                dateLabel = date,
                pageUrl = href,
                coverImageUrl = img
            )
        }
        return out.distinctBy { it.pageUrl }
    }

    fun parseMirrorsFromPage(pageHtml: String): List<WrestlingMirror> {
        val hiddenId = hiddenIdRegex.find(pageHtml)?.groupValues?.getOrNull(1)
        val decodedBlock = if (!hiddenId.isNullOrBlank()) {
            val inputRegex = Regex(
                """id=['"]${Regex.escape(hiddenId)}['"][^>]*value=['"]([^'"]*)['"]""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            val textareaRegex = Regex(
                """id=['"]${Regex.escape(hiddenId)}['"][^>]*>(.*?)</textarea>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            val raw = inputRegex.find(pageHtml)?.groupValues?.getOrNull(1)
                ?: textareaRegex.find(pageHtml)?.groupValues?.getOrNull(1)
            raw?.let(::unescapeHtml).orEmpty()
        } else {
            ""
        }

        val searchArea = decodedBlock.ifBlank { pageHtml }
        val mirrors = mutableListOf<WrestlingMirror>()
        for (rep in repeaterRegex.findAll(searchArea)) {
            val inner = rep.groupValues[1]
            val groupTitle = h1Regex.find(inner)?.groupValues?.getOrNull(1)
                ?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty().ifBlank { "HD Server" }
            for (lnk in linkRegex.findAll(inner)) {
                mirrors += WrestlingMirror(
                    serverGroup = groupTitle,
                    partLabel = unescapeHtml(lnk.groupValues[2]).trim(),
                    url = lnk.groupValues[1].trim()
                )
            }
        }
        return mirrors.distinctBy { it.url }
    }

    private fun detectBrand(title: String, fallback: WrestlingBrand): String {
        val lower = title.lowercase(Locale.US)
        return when {
            "raw" in lower -> "RAW"
            "smackdown" in lower -> "SmackDown"
            "nxt" in lower -> "NXT"
            "collision" in lower || "dynamite" in lower || "aew" in lower -> "AEW"
            "roh" in lower -> "ROH"
            "tna" in lower || "impact" in lower -> "TNA"
            "njpw" in lower -> "NJPW"
            "ppv" in lower || "wrestlemania" in lower || "summerslam" in lower -> "PPV"
            else -> fallback.label
        }
    }

    private fun fetchHtml(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
            .header("Referer", "$baseUrl/")
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("WatchWrestling HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun unescapeHtml(input: String): String =
        input
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#8211;", "–")
            .replace("&#8217;", "'")
            .replace("&amp;", "&")
}
