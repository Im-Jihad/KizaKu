// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.cloudstream

import android.util.Base64
import com.kestrel.core.diag.KestrelCrashAndLogcatManager
import com.kestrel.core.network.KestrelHeaderSanitizer
import com.kestrel.domain.model.StreamFormat
import com.kestrel.domain.model.StreamSource
import com.kestrel.domain.model.SubtitleTrack
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.loadExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Port of Hikari's CloudStream embed/cloud/fallback extraction pipeline:
 * - HTML entity decoding (`&amp;`, `&#x2F;`, etc.) so signed HLS/CDN URLs never 403/404.
 * - Google Drive / Pixeldrain direct download URL normalization.
 * - Hotlink header enrichment (`Referer: https://<apex>`, no trailing slash for Fastream,
 *   no forced `Origin` on hotlink CDNs, strips Referer/Origin on strict signed cloud URLs).
 * - Recursive HubCloud / HubCDN / HubDrive / GDFlix / GDLink / VCloud / MixDrop / MediaFire /
 *   Fastream / MegaPlay / Dood / Rumble / Dean-Edwards packed-JS / `atob` / `loadExtractor` resolver.
 */
object HikariEmbedAndFallbackResolver {

    private val PACKED_REGEX = Regex(
        """eval\s*\(\s*function\s*\(\s*p\s*,\s*a\s*,\s*c\s*,\s*k\s*,\s*e\s*,\s*[dr]\s*\)\s*\{[\s\S]*?return\s+p\s*;?\s*\}\s*\(\s*(['"])([\s\S]*?)\1\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(['"])([\s\S]*?)\5\.split\s*\(\s*'\s*\|\s*'\s*\)\s*\)\s*\)""",
        RegexOption.IGNORE_CASE
    )
    private val M3U8_RE = Regex("""https?://[^\s"'<>\\]+?\.m3u8[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)
    private val TXT_RE = Regex("""https?://[^\s"'<>\\]+?/master\.txt[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)
    private val MP4_RE = Regex("""https?://[^\s"'<>\\]+?\.(?:mp4|mkv|webm)[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)
    private val QUOTED_MEDIA_RE = Regex(
        """(?:file|src|url|source|video_url|playlist_url|hls\d?)\s*[:=]\s*["']([^"'\s<>]+\.(?:m3u8|mp4|mkv|webm|mpd|txt)[^"'\s<>]*)["']""",
        RegexOption.IGNORE_CASE
    )
    private val ATOB_RE = Regex("""atob\(\s*["']([A-Za-z0-9+/=]{16,})["']\s*\)""")
    private val SUB_RE = Regex(
        """(?:file|src|url)\s*[:=]\s*["']([^"'\s<>]+\.(?:vtt|srt|ass|ssa)[^"'\s<>]*)["']""",
        RegexOption.IGNORE_CASE
    )
    private val VIDEO_EXT = listOf(".mp4", ".mkv", ".webm", ".m4v", ".mov", ".avi", ".m3u8", ".mpd")
    private val JUNK_HINTS = listOf(
        ".js", ".css", ".png", ".jpg", ".jpeg", ".gif", ".svg", ".webp", ".ico",
        "doubleclick", "googlesyndication", "/ads/", "adserver", "vast",
        "tracker", "analytics", "javascript:", "blob:", "data:image"
    )
    private val HOTLINK_HOSTS = listOf(
        "fastream", "streamwish", "streamtape", "lulu", "dood",
        "filemoon", "mixdrop", "voe.", "vidplay", "mp4upload", "upstream",
        "streamlare", "vidmoly", "rabbitstream", "megacloud", "vidcloud",
        "filelions", "streamhub", "streamruby", "sruby", "rubystm", "stmruby",
        "streamvid", "lulustream", "wish", "vidhide", "vidstream", "vidara",
        "hsxcon", "hsx", "byse"
    )
    private val HUBCLOUD_HINTS = listOf("hubcloud", "hubdrive", "hubstream", "vcloud.")
    private val GDFLIX_HINTS = listOf("gdflix.", "gdlink.", "goflix.")
    private val MIXDROP_HINTS = listOf("mixdrop", "mxdrop", "mdy.", "mxcontent")
    private val ARCHIVE_EXT = listOf(".zip", ".rar", ".7z", ".tar", ".gz")
    private const val MAX_EMBED_HTML_BYTES = 2L * 1024L * 1024L

    private val embedCache = ConcurrentHashMap<String, Pair<Long, List<StreamSource>>>()
    private const val EMBED_CACHE_TTL_MS = 3 * 60_000L

    fun decodeHtmlEntities(s: String): String {
        if (!s.contains('&')) return s
        var out = s
        repeat(3) {
            var next = out
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&#x2F;", "/")
                .replace("&#x2f;", "/")
            next = runCatching {
                val sb = StringBuilder(next.length)
                var i = 0
                while (i < next.length) {
                    if (next[i] == '&' && i + 1 < next.length && next[i + 1] == '#') {
                        val semi = next.indexOf(';', i + 2)
                        if (semi in (i + 3)..(i + 8)) {
                            val body = next.substring(i + 2, semi)
                            val code = if (body.startsWith("x", true)) {
                                body.drop(1).toIntOrNull(16)
                            } else {
                                body.toIntOrNull()
                            }
                            if (code != null && code > 0 && code < 0x110000) {
                                sb.append(Character.toChars(code))
                                i = semi + 1
                                continue
                            }
                        }
                    }
                    sb.append(next[i])
                    i++
                }
                sb.toString()
            }.getOrDefault(next)
            if (next == out) return out
            out = next
            if (!out.contains('&')) return out
        }
        return out
    }

    fun normalizeDriveUrl(url: String): String {
        val u = decodeHtmlEntities(url).trim().trim('"', '\'')
        if (u.isBlank()) return u
        val id = Regex("""drive\.google\.com/(?:uc|open)\?(?:.*&)?id=([^&\s"']+)""")
            .find(u)?.groupValues?.get(1)
            ?: Regex("""drive\.google\.com/file/d/([^/\s"']+)""")
                .find(u)?.groupValues?.get(1)
        return if (id != null) {
            "https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t"
        } else {
            u
        }
    }

    fun isStreamableScheme(url: String): Boolean {
        val scheme = runCatching { URI(url).scheme?.lowercase(Locale.US) }.getOrNull()
            ?: return url.startsWith("http", ignoreCase = true)
        return scheme == "http" || scheme == "https" || scheme == "magnet" || scheme == "torrent"
    }

    fun isGarbageUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull() ?: return false
        return host == "w3.org" || host.endsWith(".w3.org")
    }

    /**
     * Exact parity with Hikari's `Cs3MainApiProvider.enrichHotlinkHeaders`:
     * populates missing `Referer: https://<apex>` (NO trailing slash for Fastream, NO forced
     * `Origin` / `Sec-Fetch-*`) on hotlink-checked CDNs and signed expiring URLs, while
     * leaving strictly headerless signed cloud storage (`r2.cloudflarestorage.com`, S3 presigned,
     * GoogleVideo, Pixeldrain `/api/file/`) cleanly stripped.
     */
    fun enrichHotlinkHeaders(url: String, headers: MutableMap<String, String>) {
        if (KestrelHeaderSanitizer.isStrictlyHeaderlessSignedUrl(url)) {
            headers.keys.removeAll { it.equals("Referer", true) || it.equals("Origin", true) }
            headers.putIfAbsent("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
            return
        }
        val host = runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull()
            ?: url.substringAfter("://").substringBefore('/').substringBefore('?').lowercase(Locale.US)
        if (host.isBlank()) return

        fun apexOf(h: String): String {
            val parts = h.split('.')
            return if (parts.size >= 3) parts.takeLast(2).joinToString(".") else h
        }

        if (HOTLINK_HOSTS.none { host.contains(it) }) {
            // Match official CloudStream CS3IPlayer.kt: NEVER invent a fake Referer for generic
            // signed CDN / Worker URLs when the plugin deliberately left `link.referer` blank.
            if (headers.keys.none { it.equals("User-Agent", true) }) {
                headers["User-Agent"] = KestrelHeaderSanitizer.cloudStreamUserAgent
            }
            return
        }
        if (host.contains("fastream")) {
            // Fastream exact-match hotlink check expects no trailing slash and no Origin.
            if (headers.keys.none { it.equals("Referer", true) }) {
                headers["Referer"] = "https://fastream.to"
            }
            headers.keys.removeAll { it.equals("Origin", true) }
            if (headers.keys.none { it.equals("User-Agent", true) }) {
                headers["User-Agent"] = KestrelHeaderSanitizer.cloudStreamUserAgent
            }
            return
        }
        if (headers.keys.none { it.equals("Referer", true) }) {
            headers["Referer"] = "https://${apexOf(host)}"
        }
        if (headers.keys.none { it.equals("User-Agent", true) }) {
            headers["User-Agent"] = KestrelHeaderSanitizer.cloudStreamUserAgent
        }
    }

    fun isHubCloudLink(url: String): Boolean {
        val h = hostOf(url) ?: return false
        val path = pathOf(url)
        if (VIDEO_EXT.any { path.endsWith(it) } || ARCHIVE_EXT.any { path.endsWith(it) } || "/api/file/" in path) {
            return false
        }
        if (path.contains("hubcloud.php") && (h.contains("hubcdn.") || HUBCLOUD_HINTS.any { h.contains(it) })) {
            return true
        }
        if (h.startsWith("gpdl.") || h.contains(".workers.dev") || h.contains("r2.dev") || h.contains("r2.cloudflarestorage.com")) {
            return false
        }
        return HUBCLOUD_HINTS.any { h.contains(it) }
    }

    fun isGdFlixLink(url: String): Boolean {
        val h = hostOf(url) ?: return false
        if (GDFLIX_HINTS.none { h.contains(it) }) return false
        val path = pathOf(url)
        if (VIDEO_EXT.any { path.endsWith(it) } || ARCHIVE_EXT.any { path.endsWith(it) } || "/api/file/" in path) {
            return false
        }
        return true
    }

    private suspend fun fetchHtmlIfNotBinary(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null
    ): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val reqBuilder = okhttp3.Request.Builder().url(url).get()
            var hasUa = false
            headers.forEach { (k, v) ->
                val cleanK = KestrelHeaderSanitizer.sanitizeName(k)
                val cleanV = KestrelHeaderSanitizer.sanitizeValue(v)
                if (cleanK.isNotEmpty() && cleanV.isNotEmpty()) {
                    if (cleanK.equals("user-agent", ignoreCase = true)) hasUa = true
                    reqBuilder.header(cleanK, cleanV)
                }
            }
            if (!hasUa) {
                reqBuilder.header("User-Agent", KestrelHeaderSanitizer.cloudStreamUserAgent)
            }
            if (!referer.isNullOrBlank() && headers.keys.none { it.equals("referer", ignoreCase = true) }) {
                val cleanRef = KestrelHeaderSanitizer.sanitizeValue(referer)
                if (cleanRef.isNotBlank()) reqBuilder.header("Referer", cleanRef)
            }
            app.baseClient.newCall(reqBuilder.build()).execute().use { r ->
                val ct = r.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (ct.startsWith("video/") ||
                    ct.startsWith("audio/") ||
                    ct.contains("application/octet-stream") ||
                    ct.contains("application/zip") ||
                    ct.contains("application/x-zip") ||
                    ct.contains("application/x-rar") ||
                    ct.contains("application/x-7z") ||
                    ct.contains("mpegurl") ||
                    ct.contains("dash+xml")
                ) {
                    return@use null
                }
                val contentLen = r.header("Content-Length")?.toLongOrNull() ?: -1L
                if (contentLen > MAX_EMBED_HTML_BYTES) {
                    return@use null
                }
                val src = r.body?.source() ?: return@use null
                src.request(MAX_EMBED_HTML_BYTES + 1L)
                val available = minOf(src.buffer.size, MAX_EMBED_HTML_BYTES)
                src.buffer.readUtf8(available)
            }
        }.getOrNull()
    }

    fun isMixDropPage(url: String): Boolean {
        val h = hostOf(url) ?: return false
        if (h.contains("mxcontent")) return false
        return MIXDROP_HINTS.any { h.contains(it) } && VIDEO_EXT.none { pathOf(url).endsWith(it) }
    }

    fun isEmbedOrFileHostPage(url: String): Boolean {
        if (!url.startsWith("http", ignoreCase = true)) return false
        val path = pathOf(url)
        if (VIDEO_EXT.any { path.endsWith(it) }) return false
        if (url.contains(".m3u8", true) || url.contains(".mpd", true)) return false
        return isHubCloudLink(url) || isGdFlixLink(url) || isMixDropPage(url) ||
            (hostOf(url)?.contains("pixeldrain.") == true && !path.contains("/api/file/"))
    }

    suspend fun resolveEmbedPage(
        url: String,
        referer: String?,
        providerId: String,
        providerName: String
    ): List<StreamSource> {
        val clean = decodeHtmlEntities(url).trim()
        if (!clean.startsWith("http", ignoreCase = true)) return emptyList()
        embedCache[clean]?.let { (at, list) ->
            if (System.currentTimeMillis() - at < EMBED_CACHE_TTL_MS && list.isNotEmpty()) {
                return list.map { it.copy(providerId = providerId, providerName = providerName) }
            }
        }
        val out = runCatching {
            when {
                isHubCloudLink(clean) -> resolveHubCloud(clean, referer, providerId, providerName)
                isGdFlixLink(clean) -> resolveGdFlix(clean, referer, providerId, providerName, 0)
                isMixDropPage(clean) -> resolveMixDrop(clean, referer, providerId, providerName)
                hostOf(clean)?.contains("pixeldrain.") == true -> {
                    val direct = normalizePixeldrain(clean)
                    if (direct != clean) {
                        listOf(
                            makeStreamSource(
                                providerId = providerId,
                                providerName = providerName,
                                extractorName = "PixelDrain Direct",
                                url = direct,
                                headers = mapOf("User-Agent" to KestrelHeaderSanitizer.CHROME_DESKTOP_UA),
                                referer = null
                            )
                        )
                    } else emptyList()
                }
                else -> emptyList()
            }
        }.getOrDefault(emptyList()).distinctBy { it.url }

        if (out.isNotEmpty()) {
            embedCache[clean] = System.currentTimeMillis() to out
            if (embedCache.size > 160) embedCache.clear()
            KestrelCrashAndLogcatManager.logDiagnostic(
                component = "HikariEmbed",
                provider = providerName,
                operation = "resolveEmbedPage",
                status = "OK",
                details = "host=${hostOf(clean)} found=${out.size}"
            )
        }
        return out
    }

    /**
     * Fallback scraper invoked when a CloudStream plugin returns 0 links for an `http(s)` page:
     * inspects iframes, HubCloud/GDFlix/MixDrop links, packed JS, `atob(...)`, Fastream/Dood/
     * Rumble/MegaPlay/MediaFire, and CloudStream's registered `extractorApis` via `loadExtractor`.
     */
    suspend fun resolveFallback(
        pageUrl: String,
        providerId: String,
        providerName: String
    ): Pair<List<StreamSource>, List<SubtitleTrack>> {
        val clean = decodeHtmlEntities(pageUrl).trim()
        if (!clean.startsWith("http", ignoreCase = true)) return emptyList<StreamSource>() to emptyList()

        val foundStreams = Collections.synchronizedList(mutableListOf<StreamSource>())
        val foundSubs = Collections.synchronizedList(mutableListOf<SubtitleTrack>())
        val seenUrls = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

        fun addStream(src: StreamSource) {
            if (src.url.isNotBlank() && isStreamableScheme(src.url) && !isGarbageUrl(src.url) && seenUrls.add(src.url)) {
                foundStreams.add(src)
            }
        }

        if (isEmbedOrFileHostPage(clean)) {
            resolveEmbedPage(clean, clean, providerId, providerName).forEach(::addStream)
            if (foundStreams.isNotEmpty()) {
                return foundStreams.toList() to foundSubs.toList()
            }
        }

        val html = fetchHtmlIfNotBinary(clean, referer = clean).orEmpty()
        if (html.isBlank()) return emptyList<StreamSource>() to emptyList()

        val embeds = collectEmbedUrls(html, clean).take(12)
        if (embeds.isNotEmpty()) {
            withTimeoutOrNull(18_000L) {
                coroutineScope {
                    val jobs = embeds.map { embed ->
                        async {
                            runCatching {
                                withTimeoutOrNull(12_000L) {
                                    resolveSingleEmbed(embed, clean, providerId, providerName, ::addStream) { sub ->
                                        foundSubs.add(sub)
                                    }
                                }
                            }
                        }
                    }
                    var waited = 0L
                    while (waited < 14_000L && foundStreams.isEmpty() && jobs.any { it.isActive }) {
                        delay(120L)
                        waited += 120L
                    }
                    // Give active fast mirrors a short grace period to finish arriving together.
                    if (foundStreams.isNotEmpty()) {
                        delay(900L)
                    }
                    jobs.forEach { it.cancel() }
                }
            }
        }

        if (foundStreams.isEmpty()) {
            mineAndEmitFromHtml(html, clean, clean, providerId, providerName, ::addStream) { sub ->
                foundSubs.add(sub)
            }
        }
        if (foundStreams.isEmpty()) {
            runCatching {
                withTimeoutOrNull(7_000L) {
                    loadExtractor(
                        url = clean,
                        referer = clean,
                        subtitleCallback = { s ->
                            foundSubs.add(CloudStreamMappers.mapSubtitleFile(s))
                        },
                        callback = { l ->
                            addStream(CloudStreamMappers.mapExtractorLink(l, providerId, providerName))
                        }
                    )
                }
            }
        }
        return foundStreams.distinctBy { it.url } to foundSubs.distinctBy { it.url }
    }

    private suspend fun resolveSingleEmbed(
        embedUrl: String,
        pageUrl: String,
        providerId: String,
        providerName: String,
        onStream: (StreamSource) -> Unit,
        onSubtitle: (SubtitleTrack) -> Unit
    ) {
        val clean = decodeHtmlEntities(embedUrl).trim()
        if (!clean.startsWith("http", ignoreCase = true) || isGarbageUrl(clean)) return

        if (isEmbedOrFileHostPage(clean)) {
            resolveEmbedPage(clean, pageUrl, providerId, providerName).forEach(onStream)
            return
        }

        if (clean.contains("fastream", ignoreCase = true)) {
            runCatching { fastreamExtract(clean, providerId, providerName, onStream) }
        }
        if (clean.contains("megaplay", true) || clean.contains("megacloud", true) ||
            clean.contains("rapid-cloud", true) || clean.contains("vidplay", true)
        ) {
            runCatching {
                loadExtractor(
                    url = clean,
                    referer = pageUrl,
                    subtitleCallback = { s -> onSubtitle(CloudStreamMappers.mapSubtitleFile(s)) },
                    callback = { l -> onStream(CloudStreamMappers.mapExtractorLink(l, providerId, providerName)) }
                )
            }
        } else {
            runCatching {
                withTimeoutOrNull(6_000L) {
                    loadExtractor(
                        url = clean,
                        referer = pageUrl,
                        subtitleCallback = { s -> onSubtitle(CloudStreamMappers.mapSubtitleFile(s)) },
                        callback = { l -> onStream(CloudStreamMappers.mapExtractorLink(l, providerId, providerName)) }
                    )
                }
            }
        }

        val html = try {
            fetchHtmlIfNotBinary(clean, referer = pageUrl)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } ?: return

        val ref = if (clean.contains("lulu", true)) "${originOf(clean).orEmpty()}/" else clean
        mineAndEmitFromHtml(html, clean, ref, providerId, providerName, onStream, onSubtitle)
    }

    private suspend fun resolveHubCloud(
        url: String,
        referer: String?,
        providerId: String,
        providerName: String
    ): List<StreamSource> {
        val headers = LinkedHashMap<String, String>().apply {
            put("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
            put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            put("Accept-Language", "en-US,en;q=0.9")
            if (!referer.isNullOrBlank()) put("Referer", referer)
        }
        val first = fetchHtmlIfNotBinary(url, headers = headers) ?: return emptyList()
        val base = originOf(url).orEmpty()

        val hops = LinkedHashSet<String>()
        if (url.contains("hubcloud.php", true)) hops += url
        Regex("""id=["']download["'][^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(first).forEach { hops += it.groupValues[1] }
        Regex("""href=["']([^"']+)["'][^>]*id=["']download["']""", RegexOption.IGNORE_CASE)
            .findAll(first).forEach { hops += it.groupValues[1] }
        Regex("""var\s+url\s*=\s*['"]([^'"]+)['"]""")
            .findAll(first).forEach { hops += it.groupValues[1] }

        val candidates = LinkedHashMap<String, String>()
        fun collectFromHtml(html: String) {
            val unpacked = unpackAndUnescape(html)
            val combined = "$html\n$unpacked"
            val doc = runCatching { Jsoup.parse(html, url) }.getOrNull()
            doc?.select("a[href]")?.forEach { a ->
                val raw = absolutize(decodeHtmlEntities(a.attr("href")), base) ?: return@forEach
                val label = a.text().trim()
                if (isCloudFileCandidate(raw) && !label.contains("telegram", true)) {
                    candidates.putIfAbsent(normalizePixeldrain(raw), label)
                }
            }
            Regex("""(?:data-(?:href|link|url|src)|href)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .findAll(combined).forEach { m ->
                    val raw = absolutize(decodeHtmlEntities(m.groupValues[1]), base) ?: return@forEach
                    if (isCloudFileCandidate(raw)) {
                        candidates.putIfAbsent(normalizePixeldrain(raw), "")
                    }
                }
            for (u in mineMediaUrls(combined, url)) {
                candidates.putIfAbsent(normalizePixeldrain(u), "")
            }
        }

        collectFromHtml(first)
        if (candidates.isEmpty()) {
            // Submit token POST forms when mirrors are hidden behind a form action.
            val formRx = Regex("""<form([^>]*)>(.*?)</form>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            val inRx1 = Regex("""<input[^>]*name\s*=\s*["']([^"']+)["'][^>]*value\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
            val inRx2 = Regex("""<input[^>]*value\s*=\s*["']([^"']*)["'][^>]*name\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            for (fm in formRx.findAll(first).take(2)) {
                if (candidates.isNotEmpty()) break
                val rawAct = Regex("""action\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(fm.groupValues[1])?.groupValues?.get(1).orEmpty()
                val action = absolutize(rawAct, base) ?: url
                val params = LinkedHashMap<String, String>()
                inRx1.findAll(fm.groupValues[2]).forEach { params[it.groupValues[1]] = it.groupValues[2] }
                inRx2.findAll(fm.groupValues[2]).forEach { params[it.groupValues[2]] = it.groupValues[1] }
                if (params.isEmpty()) continue
                val posted = runCatching {
                    app.post(action, data = params, referer = url, headers = headers).text
                }.getOrNull().orEmpty()
                if (posted.isNotBlank()) collectFromHtml(posted)
            }
        }

        for (h in hops.take(2)) {
            val nextUrl = absolutize(decodeHtmlEntities(h), base) ?: continue
            if (nextUrl == url) continue
            val body = fetchHtmlIfNotBinary(nextUrl, headers = headers, referer = url) ?: continue
            collectFromHtml(body)
            if (candidates.isEmpty()) {
                Regex("""id=["']download["'][^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .findAll(body).forEach { m ->
                        val secondHop = absolutize(decodeHtmlEntities(m.groupValues[1]), base) ?: return@forEach
                        fetchHtmlIfNotBinary(secondHop, headers = headers, referer = nextUrl)
                            ?.let(::collectFromHtml)
                    }
            }
        }

        return candidates.entries.take(8).map { (directUrl, label) ->
            val h = LinkedHashMap<String, String>()
            h["User-Agent"] = KestrelHeaderSanitizer.CHROME_DESKTOP_UA
            if (!KestrelHeaderSanitizer.isStrictlyHeaderlessSignedUrl(directUrl)) {
                h["Referer"] = url
            }
            makeStreamSource(
                providerId = providerId,
                providerName = providerName,
                extractorName = buildCloudLabel("HubCloud", directUrl, label),
                url = directUrl,
                headers = h,
                referer = h["Referer"]
            )
        }
    }

    private suspend fun resolveGdFlix(
        url: String,
        referer: String?,
        providerId: String,
        providerName: String,
        depth: Int
    ): List<StreamSource> {
        if (depth > 2) return emptyList()
        val headers = mapOf(
            "User-Agent" to KestrelHeaderSanitizer.CHROME_DESKTOP_UA,
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Referer" to (referer ?: "${originOf(url).orEmpty()}/")
        )
        val html = fetchHtmlIfNotBinary(url, headers = headers) ?: return emptyList()
        val base = originOf(url).orEmpty()
        val doc = runCatching { Jsoup.parse(html, url) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<StreamSource>()
        val visited = HashSet<String>()

        for (a in doc.select("a[href]")) {
            val href = absolutize(decodeHtmlEntities(a.attr("href")), base) ?: continue
            val low = href.lowercase(Locale.US)
            val label = a.text().trim()
            when {
                depth < 2 && ("/cloud/" in low || "/cflare/" in low || "/zfile/" in low || "/wfile/" in low) && GDFLIX_HINTS.any { it in low } -> {
                    if (visited.add(href)) {
                        out += resolveGdFlix(href, url, providerId, providerName, depth + 1)
                    }
                }
                isHubCloudLink(href) -> {
                    if (visited.add(href)) {
                        out += resolveHubCloud(href, url, providerId, providerName)
                    }
                }
                "pixeldrain." in low -> {
                    val direct = normalizePixeldrain(href)
                    out += makeStreamSource(
                        providerId = providerId,
                        providerName = providerName,
                        extractorName = buildCloudLabel("GDFlix [Pixeldrain]", direct, label),
                        url = direct,
                        headers = mapOf("User-Agent" to KestrelHeaderSanitizer.CHROME_DESKTOP_UA),
                        referer = null
                    )
                }
                isCloudFileCandidate(href) && !low.endsWith(".zip") && ".zip?" !in low -> {
                    val h = LinkedHashMap<String, String>()
                    h["User-Agent"] = KestrelHeaderSanitizer.CHROME_DESKTOP_UA
                    if (!KestrelHeaderSanitizer.isStrictlyHeaderlessSignedUrl(href)) {
                        h["Referer"] = url
                    }
                    out += makeStreamSource(
                        providerId = providerId,
                        providerName = providerName,
                        extractorName = buildCloudLabel("GDFlix [FAST CLOUD]", href, label),
                        url = href,
                        headers = h,
                        referer = h["Referer"]
                    )
                }
            }
            if (out.size >= 10) break
        }
        return out.distinctBy { it.url }.sortedBy { src ->
            val low = src.url.lowercase(Locale.US)
            when {
                "pixeldrain." in low -> 0
                "cloudpaglu." in low -> 1
                VIDEO_EXT.any { pathOf(low).endsWith(it) } -> 2
                "workers.dev" in low -> 4
                else -> 3
            }
        }
    }

    private suspend fun resolveMixDrop(
        url: String,
        referer: String?,
        providerId: String,
        providerName: String
    ): List<StreamSource> {
        val origin = originOf(url)
        val headers = LinkedHashMap<String, String>().apply {
            put("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
            put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            put("Accept-Language", "en-US,en;q=0.9")
            val r = origin?.let { "$it/" } ?: referer
            if (!r.isNullOrBlank()) put("Referer", r)
        }
        val html = fetchHtmlIfNotBinary(url, headers = headers) ?: return emptyList()
        val unpacked = unpackAndUnescape(html)
        val urls = LinkedHashSet<String>()
        Regex("""MDCore\.wurl\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(unpacked).forEach { urls += it.groupValues[1] }
        Regex("""wurl\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(unpacked).forEach { urls += it.groupValues[1] }
        Regex("""https?://[^\s"'<>\\]+mxcontent\.net[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)
            .findAll(unpacked).forEach { urls += it.value }

        val refRoot = origin?.let { "$it/" }
        return urls.mapNotNull { raw ->
            val u = absolutize(decodeHtmlEntities(raw), origin.orEmpty()) ?: return@mapNotNull null
            val h = LinkedHashMap<String, String>()
            h["User-Agent"] = KestrelHeaderSanitizer.CHROME_DESKTOP_UA
            if (!refRoot.isNullOrBlank()) h["Referer"] = refRoot
            makeStreamSource(
                providerId = providerId,
                providerName = providerName,
                extractorName = "MixDrop",
                url = u,
                headers = h,
                referer = refRoot
            )
        }
    }

    private suspend fun fastreamExtract(
        embedUrl: String,
        providerId: String,
        providerName: String,
        onStream: (StreamSource) -> Unit
    ) {
        val code = (Regex("""embedapp-([^/?#&.]+)""").find(embedUrl)?.groupValues?.getOrNull(1)
            ?: Regex("""/e/([^/?#&.]+)""").find(embedUrl)?.groupValues?.getOrNull(1)
            ?: Regex("""embed-([^/?#&.]+?)(?:\.html)?(?:[?#]|$)""").find(embedUrl)?.groupValues?.getOrNull(1)
            ?: Regex("""[?&](?:id|file_code|file)=([^&#]+)""").find(embedUrl)?.groupValues?.getOrNull(1))
            ?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val resp = runCatching {
            app.post(
                "https://fastream.to/dl",
                data = mapOf("op" to "embed", "file_code" to URLEncoder.encode(code, "UTF-8"), "auto" to "1"),
                referer = embedUrl
            ).text
        }.getOrNull().orEmpty()
        if (resp.isBlank()) return
        val text = unpackAndUnescape(resp)
        for (u in mineMediaUrls(text, embedUrl)) {
            onStream(
                makeStreamSource(
                    providerId = providerId,
                    providerName = providerName,
                    extractorName = "Fastream",
                    url = u,
                    headers = mapOf(
                        "Referer" to "https://fastream.to",
                        "User-Agent" to KestrelHeaderSanitizer.CHROME_DESKTOP_UA
                    ),
                    referer = "https://fastream.to"
                )
            )
        }
    }

    private fun collectEmbedUrls(html: String, baseUrl: String): List<String> {
        val doc = runCatching { Jsoup.parse(html, baseUrl) }.getOrNull() ?: return emptyList()
        val out = LinkedHashSet<String>()
        val base = originOf(baseUrl).orEmpty()
        doc.select("iframe[src], iframe[data-src]").forEach { el ->
            val raw = el.attr("src").ifBlank { el.attr("data-src") }
            absolutize(decodeHtmlEntities(raw), base)?.let { out += it }
        }
        // HDMovie2 / DooPlay-clone pages store server embeds on data-source / data-embed / data-url attributes.
        doc.select("[data-source], [data-embed], [data-player-url], [data-url]").forEach { el ->
            val raw = el.attr("data-source")
                .ifBlank { el.attr("data-embed") }
                .ifBlank { el.attr("data-player-url") }
                .ifBlank { el.attr("data-url") }
            val abs = absolutize(decodeHtmlEntities(raw), base) ?: return@forEach
            val low = abs.lowercase(Locale.US)
            if (!low.endsWith(".jpg") && !low.endsWith(".png") && !low.endsWith(".webp") && !low.endsWith(".css") && !low.endsWith(".js")) {
                out += abs
            }
        }
        doc.select("a[href]").forEach { el ->
            val raw = absolutize(decodeHtmlEntities(el.attr("href")), base) ?: return@forEach
            if (isEmbedOrFileHostPage(raw) || raw.contains("ok.ru/videoembed", true)) out += raw
        }
        return out.filter { it.startsWith("http", true) && !isGarbageUrl(it) }.toList()
    }

    private fun mineAndEmitFromHtml(
        html: String,
        pageUrl: String,
        referer: String,
        providerId: String,
        providerName: String,
        onStream: (StreamSource) -> Unit,
        onSubtitle: (SubtitleTrack) -> Unit
    ) {
        val text = unpackAndUnescape(html)
        for (u in mineMediaUrls(text, pageUrl)) {
            val headers = LinkedHashMap<String, String>()
            headers["User-Agent"] = KestrelHeaderSanitizer.CHROME_DESKTOP_UA
            headers["Referer"] = referer
            enrichHotlinkHeaders(u, headers)
            onStream(
                makeStreamSource(
                    providerId = providerId,
                    providerName = providerName,
                    extractorName = streamNameFor(u),
                    url = u,
                    headers = headers,
                    referer = headers["Referer"]
                )
            )
        }
        SUB_RE.findAll(text).forEach { m ->
            val subUrl = absolutize(decodeHtmlEntities(m.groupValues[1]), originOf(pageUrl).orEmpty())
                ?: return@forEach
            if (!isGarbageUrl(subUrl)) {
                onSubtitle(SubtitleTrack(url = subUrl, language = "Sub", label = "Sub"))
            }
        }
    }

    private fun mineMediaUrls(rawText: String, pageUrl: String): List<String> {
        val text = rawText.replace("\\/", "/").replace("\\u002F", "/")
        val base = originOf(pageUrl).orEmpty()
        val out = LinkedHashSet<String>()

        fun consider(raw: String) {
            val u = absolutize(decodeHtmlEntities(raw), base)
                ?.trimEnd('"', '\'', ',', ';', ')', '}', ']')
                ?: return
            if (!u.startsWith("http", true) || isGarbageUrl(u)) return
            if (JUNK_HINTS.any { u.contains(it, ignoreCase = true) }) return
            out += u
        }

        M3U8_RE.findAll(text).forEach { consider(it.value) }
        TXT_RE.findAll(text).forEach { consider(it.value) }
        MP4_RE.findAll(text).forEach { consider(it.value) }
        QUOTED_MEDIA_RE.findAll(text).forEach { consider(it.groupValues[1]) }
        ATOB_RE.findAll(text).forEach { m ->
            val decoded = runCatching {
                String(Base64.decode(m.groupValues[1], Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull().orEmpty().replace("\\/", "/").replace("\\u002F", "/")
            if (decoded.contains(".m3u8", true) || decoded.contains(".mp4", true) || decoded.contains(".mkv", true)) {
                M3U8_RE.findAll(decoded).forEach { consider(it.value) }
                MP4_RE.findAll(decoded).forEach { consider(it.value) }
                if (!decoded.trim().startsWith("{")) consider(decoded)
            }
        }
        // Extract ok.ru / okcdn adaptive HLS playlists escaped inside data-options JSON on videoembed pages.
        if (pageUrl.contains("ok.ru", ignoreCase = true) || text.contains("okcdn.ru", ignoreCase = true)) {
            Regex("""https?://[^\s"'<>\\]*okcdn\.ru/[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)
                .findAll(text.replace("\\u0026", "&").replace("\\/", "/"))
                .forEach { m ->
                    val u = decodeHtmlEntities(m.value)
                    if (u.contains("video.m3u8", true) || u.contains("cmd=videoPlayerCdn", true) || u.contains("type=", true)) {
                        consider(u)
                    }
                }
        }
        return out.toList()
    }

    private fun unpackAndUnescape(input: String): String {
        val sb = StringBuilder(input)
        PACKED_REGEX.findAll(input).take(6).forEach { m ->
            runCatching {
                val p = m.groupValues[2]
                val a = m.groupValues[3].toIntOrNull() ?: 36
                val k = m.groupValues[6].split("|")
                if (k.isEmpty() || a < 2) return@runCatching
                fun encodeRadix(c: Int): String {
                    val div = c / a
                    val rem = c % a
                    val ch = if (rem > 35) (rem + 29).toChar().toString() else rem.toString(36)
                    return (if (div == 0) "" else encodeRadix(div)) + ch
                }
                var out = p
                for (i in k.indices.reversed()) {
                    val word = k[i]
                    if (word.isNotEmpty()) {
                        out = out.replace(Regex("\\b" + Regex.escape(encodeRadix(i)) + "\\b"), word)
                    }
                }
                sb.append('\n').append(out)
            }
        }
        return sb.toString().replace("\\/", "/").replace("\\u002F", "/")
    }

    private fun isCloudFileCandidate(url: String): Boolean {
        val l = url.lowercase(Locale.US)
        if (!l.startsWith("http")) return false
        val path = l.substringBefore('?').substringBefore('#')
        if (ARCHIVE_EXT.any { path.endsWith(it) }) return false
        return l.contains("pixeldrain") || l.contains("r2.cloudflarestorage.com") ||
            l.contains("r2.dev") || l.contains("workers.dev") ||
            l.contains("hubcdn") || l.contains("cloudpaglu") ||
            l.contains("googleusercontent") || l.contains("fsl") ||
            l.contains("amazonaws") || l.contains("googlevideo") ||
            l.contains("mxcontent") || VIDEO_EXT.any { path.endsWith(it) }
    }

    private fun normalizePixeldrain(url: String): String {
        val m = Regex("""^https?://(?:www\.)?pixeldrain\.([a-z0-9.-]+)/(?:u|l|file)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
            .find(url) ?: return url
        return "https://pixeldrain.${m.groupValues[1]}/api/file/${m.groupValues[2]}?download"
    }

    private fun buildCloudLabel(prefix: String, url: String, rawLabel: String): String {
        val lower = url.lowercase(Locale.US)
        val hostTag = when {
            "pixeldrain" in lower -> "Pixeldrain"
            "r2.cloudflarestorage" in lower || "fsl" in lower -> "FSL"
            "cloudpaglu" in lower -> "Fast Cloud"
            "workers.dev" in lower || "r2.dev" in lower -> "Cloud"
            "hubcdn" in lower -> "HubCDN"
            else -> ""
        }
        val clean = rawLabel.replace(Regex("\\s+"), " ").trim().take(42)
        return when {
            clean.isNotBlank() && !clean.equals("download", true) -> "$prefix · $clean"
            hostTag.isNotBlank() && !prefix.contains(hostTag, true) -> "$prefix [$hostTag]"
            else -> prefix
        }
    }

    private fun makeStreamSource(
        providerId: String,
        providerName: String,
        extractorName: String,
        url: String,
        headers: Map<String, String>,
        referer: String?
    ): StreamSource {
        val normalized = normalizeDriveUrl(url)
        val path = pathOf(normalized)
        val fmt = when {
            path.endsWith(".m3u8") || path.endsWith(".m3u") || "/hls/" in path || "master.txt" in path -> StreamFormat.HLS
            path.endsWith(".mpd") || "/dash/" in path -> StreamFormat.DASH
            path.endsWith(".mp4") || path.endsWith(".m4v") -> StreamFormat.MP4
            else -> StreamFormat.OTHER
        }
        val qMatch = Regex("""\b(2160|1440|1080|720|540|480|360)p\b""", RegexOption.IGNORE_CASE)
            .find("$extractorName $normalized")?.groupValues?.get(1)?.toIntOrNull()
        val safeHeaders = KestrelHeaderSanitizer.sanitizeMap(headers)
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$providerId:$normalized:$extractorName".toByteArray())
        val id = bytes.take(12).joinToString("") { "%02x".format(it) }
        return StreamSource(
            id = id,
            providerId = providerId,
            providerName = providerName,
            extractorName = extractorName,
            url = normalized,
            qualityLabel = if (qMatch != null) "${qMatch}p" else "Auto",
            qualityScore = qMatch ?: 720,
            format = fmt,
            headers = safeHeaders,
            referer = referer?.let(KestrelHeaderSanitizer::sanitizeValue)?.takeIf { it.isNotBlank() }
        )
    }

    private fun streamNameFor(url: String): String {
        val h = url.lowercase(Locale.US)
        return when {
            "fastream" in h -> "Fastream"
            "rumble" in h || "rmbl.ws" in h -> "Rumble"
            "ok.ru" in h || "okcdn" in h -> "OkRuSSL"
            "dailymotion" in h || "dai.ly" in h -> "Dailymotion"
            "dood" in h || "ds2play" in h || "dsvplay" in h || "myvidplay" in h -> "Dood"
            "streamhg" in h || "hgcloud" in h || "vidhide" in h -> "StreamHG"
            "lulu" in h || "kinoger" in h -> "LuluStream"
            "streamruby" in h || "sruby" in h -> "SRuby"
            "pixeldrain" in h -> "PixelDrain"
            "mxcontent" in h || "mixdrop" in h -> "MixDrop"
            else -> hostOf(url)?.substringBefore('.')?.replaceFirstChar { it.uppercaseChar() } ?: "Stream"
        }
    }

    private fun absolutize(raw: String, baseOrigin: String): String? {
        val t = raw.trim()
        if (t.isBlank() || t.startsWith("javascript:", true) || t.startsWith("#")) return null
        return when {
            t.startsWith("http://", true) || t.startsWith("https://", true) -> t
            t.startsWith("//") -> "https:$t"
            t.startsWith("/") && baseOrigin.isNotBlank() -> "${baseOrigin.trimEnd('/')}$t"
            else -> null
        }
    }

    private fun hostOf(url: String): String? =
        runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull()

    private fun pathOf(url: String): String =
        runCatching { URI(url).path.orEmpty().lowercase(Locale.US) }
            .getOrDefault(url.substringBefore('?').substringBefore('#').lowercase(Locale.US))

    private fun originOf(url: String): String? = runCatching {
        val u = URI(url)
        if (u.scheme.isNullOrBlank() || u.authority.isNullOrBlank()) null else "${u.scheme}://${u.authority}"
    }.getOrNull()
}
