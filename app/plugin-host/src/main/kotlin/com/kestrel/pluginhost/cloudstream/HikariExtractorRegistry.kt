// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.cloudstream

import android.util.Log
import com.kestrel.core.network.KestrelHeaderSanitizer
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.extractors.ByseSX
import com.lagradost.cloudstream3.extractors.LuluStream
import com.lagradost.cloudstream3.extractors.StreamWishExtractor
import com.lagradost.cloudstream3.extractors.VidHidePro
import com.lagradost.cloudstream3.newSubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.extractorApis
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONObject
import java.net.URI
import java.util.Collections

/**
 * Port of Hikari's `HikariExtractorRegistry`, registering missing CloudStream extractor
 * aliases (including PhisherRepo domains `bysekoze.com`, `ghbrisk.com`, and the lowercase
 * `hgcloud.to` fix for upstream CloudStream's capitalized `Hgcloudto.mainUrl` bug).
 */
object HikariExtractorRegistry {
    private const val TAG = "HikariExtractors"
    private val seen = Collections.synchronizedSet(mutableSetOf<String>())

    fun register() {
        fun add(host: String, make: () -> ExtractorApi) {
            if (!seen.add(host)) return
            runCatching { extractorApis.add(make()) }
                .onFailure { Log.w(TAG, "alias $host failed: ${it.message}") }
        }

        // --- LuluStream family ---
        add("https://luluvids.top") { HikariLuluHost("https://luluvids.top") }
        add("https://lulustream.top") { HikariLuluHost("https://lulustream.top") }
        add("https://lulustream.net") { HikariLuluHost("https://lulustream.net") }
        add("https://luluvdoo.com") { HikariLuluHost("https://luluvdoo.com") }

        // --- VidHidePro family ---
        add("https://morencius.com") { HikariVidHideHost("https://morencius.com") }
        add("https://vidhide.cc") { HikariVidHideHost("https://vidhide.cc") }
        add("https://movhide.co") { HikariVidHideHost("https://movhide.co") }
        add("https://vidhidefast.com") { HikariVidHideHost("https://vidhidefast.com") }
        add("https://ghbrisk.com") { HikariVidHideHost("https://ghbrisk.com") }

        // --- StreamWish family ---
        add("https://player.wishhd.net") { HikariWishHost("https://player.wishhd.net") }
        add("https://streamwish.app") { HikariWishHost("https://streamwish.app") }
        add("https://wishhd.co") { HikariWishHost("https://wishhd.co") }
        add("https://wishhd.top") { HikariWishHost("https://wishhd.top") }
        add("https://streamwish.site") { HikariWishHost("https://streamwish.site") }
        // Fixes upstream CloudStream bug where Hgcloudto uses capitalized "https://Hgcloud.to"
        add("https://hgcloud.to") { HikariWishHost("https://hgcloud.to") }

        // --- ByseSX family (includes PhisherRepo's bysekoze.com) ---
        add("https://bysezoxexe.com") { HikariByseHost("https://bysezoxexe.com") }
        add("https://bysezoxexe.net") { HikariByseHost("https://bysezoxexe.net") }
        add("https://bysezoxexe.org") { HikariByseHost("https://bysezoxexe.org") }
        add("https://bysekoze.com") { HikariByseHost("https://bysekoze.com") }

        // --- MegaPlay / MegaCloud / RapidCloud / VidPlay ---
        add("https://megaplay.buzz") { HikariMegaPlayHost("https://megaplay.buzz") }
        add("https://megacloud.tv") { HikariMegaPlayHost("https://megacloud.tv") }
        add("https://rapid-cloud.co") { HikariMegaPlayHost("https://rapid-cloud.co") }
        add("https://vidplay.site") { HikariMegaPlayHost("https://vidplay.site") }

        // --- Hubu ---
        add("https://hubu.cloud") { HikariHubuHost("https://hubu.cloud") }
    }
}

private class HikariMegaPlayHost(override val mainUrl: String) : ExtractorApi() {
    override val name = "MegaPlay"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val clean = url.replace("\\/", "/")
        val host = runCatching { URI(clean).host }.getOrNull() ?: return
        val epId = Regex("""/stream/s-\d+/(\d+)""").find(clean)?.groupValues?.get(1)
            ?: Regex("""[?&]id=(\d+)""").find(clean)?.groupValues?.get(1)
            ?: return
        val ref = "https://$host/"
        val ua = KestrelHeaderSanitizer.CHROME_DESKTOP_UA
        val headers = mapOf(
            "X-Requested-With" to "XMLHttpRequest",
            "Referer" to ref,
            "Origin" to "https://$host",
            "Accept" to "application/json, text/javascript, */*; q=0.01",
            "User-Agent" to ua
        )
        val text = runCatching {
            app.get("https://$host/stream/getSources?id=$epId", headers = headers).text
        }.getOrNull() ?: return
        if (text.isBlank() || text.contains("Forbidden", ignoreCase = true)) return

        var found = false
        runCatching {
            val j = JSONObject(text)
            val tracks = j.optJSONArray("tracks")
            if (tracks != null) {
                for (i in 0 until tracks.length()) {
                    val t = tracks.optJSONObject(i) ?: continue
                    val subUrl = t.optString("file").replace("\\/", "/")
                    if (!subUrl.startsWith("http", ignoreCase = true)) continue
                    subtitleCallback(
                        newSubtitleFile(t.optString("label", "English"), subUrl) {
                            this.headers = mapOf("Referer" to ref, "User-Agent" to ua)
                        }
                    )
                }
            }
            val sources = j.optJSONArray("sources")
            if (sources != null) {
                for (i in 0 until sources.length()) {
                    val s = sources.optJSONObject(i) ?: continue
                    val file = s.optString("file").replace("\\/", "/")
                    if (!file.startsWith("http", ignoreCase = true)) continue
                    val label = s.optString("label").ifBlank { s.optString("quality") }.ifBlank { "HD" }
                    callback(
                        newExtractorLink(
                            source = name,
                            name = "MegaPlay $label",
                            url = file,
                            type = if (file.contains(".mp4", ignoreCase = true) && !file.contains(".m3u8", ignoreCase = true)) {
                                ExtractorLinkType.VIDEO
                            } else {
                                ExtractorLinkType.M3U8
                            }
                        ) {
                            this.quality = Qualities.Unknown.value
                            this.referer = ref
                            this.headers = mapOf("Referer" to ref, "User-Agent" to ua)
                        }
                    )
                    found = true
                }
            }
        }

        if (!found) {
            for (m in Regex("""https?://[^\s"'<>\\]+\.(?:m3u8|mp4)(?:[^\s"'<>\\]*)""").findAll(text)) {
                val u = m.value.replace("\\/", "/")
                callback(
                    newExtractorLink(
                        source = name,
                        name = "MegaPlay",
                        url = u,
                        type = if (u.contains(".m3u8", ignoreCase = true)) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                    ) {
                        this.quality = Qualities.Unknown.value
                        this.referer = ref
                        this.headers = mapOf("Referer" to ref, "User-Agent" to ua)
                    }
                )
            }
        }
    }
}

private class HikariLuluHost(override val mainUrl: String) : LuluStream()
private class HikariVidHideHost(override val mainUrl: String) : VidHidePro()
private class HikariWishHost(override val mainUrl: String) : StreamWishExtractor()
private class HikariByseHost(override val mainUrl: String) : ByseSX()

private class HikariHubuHost(override val mainUrl: String) : ExtractorApi() {
    override val name = "Hubu"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val streamUrl = runCatching { app.get(url).document.select("source").attr("src") }.getOrNull()
        if (streamUrl.isNullOrBlank()) return
        callback(
            newExtractorLink(
                source = name,
                name = name,
                url = streamUrl,
                type = if (streamUrl.contains(".m3u8", ignoreCase = true)) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
            )
        )
    }
}
