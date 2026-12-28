// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.compat

import com.kestrel.core.network.KestrelHeaderSanitizer
import com.kestrel.domain.model.StreamSource
import java.util.Locale

/**
 * Universal adaptive video+audio pairing and header sanitizer used by CloudStream, SmartTube,
 * SkyStream, Hikari, and CatalogRepositoryImpl.
 *
 * Also tracks sanitized headers for companion audio URLs in a bounded in-memory LRU cache so
 * `PlayerScreen`, `TvPlaybackManager`, and `KestrelFastPlaybackHelper` never reuse video-track
 * `Referer`/`Origin` or mismatched YouTube client User-Agents when fetching `companionAudioUrl`.
 */
object SmartTubeAudioResolver {
    private const val MAX_HEADER_ENTRIES = 256
    private val headerLock = Any()
    private val companionHeadersByUrl = object : LinkedHashMap<String, Map<String, String>>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Map<String, String>>?
        ): Boolean = size > MAX_HEADER_ENTRIES
    }

    private val AUDIO_ONLY_ITAG = Regex("""itag=(139|140|141|249|250|251|599|600)\b""")
    private val ADAPTIVE_VIDEO_ONLY_ITAG = Regex(
        """itag=(133|134|135|136|137|160|242|243|244|247|248|271|278|298|299|302|303|308|313|315|394|395|396|397|398|399|400|401|571|694|695|696|697|698|699|700|701)\b"""
    )
    private val MUXED_VIDEO_AUDIO_ITAG = Regex("""itag=(18|22|37|38|59|78|91|92|93|94|95|96)\b""")

    /**
     * Pairs video-only adaptive streams (YouTube / SmartTube / DASH / WebM / VP9 / AV1) with the
     * best compatible companion audio stream so playback and downloads always include sound.
     */
    fun attachCompanionAudio(sources: List<StreamSource>): List<StreamSource> {
        if (sources.isEmpty()) return sources

        val audioStreams = sources.filter { isAudioOnly(it) && it.url.startsWith("http", ignoreCase = true) }
        val sanitizedSources = sources.map(::sanitizeGoogleVideoHeaders)
        if (audioStreams.isEmpty()) return sanitizedSources

        val bestAudio = audioStreams.maxByOrNull { scoreAudio(it) } ?: return sanitizedSources
        val safeAudioHeaders = prepareCompanionAudioHeaders(bestAudio.url, bestAudio.headers, bestAudio.referer)
        registerCompanionHeaders(bestAudio.url, safeAudioHeaders)

        val paired = sanitizedSources.mapNotNull { src ->
            if (isAudioOnly(src)) return@mapNotNull null
            if (!src.companionAudioUrl.isNullOrBlank()) {
                val existingAudioUrl = src.companionAudioUrl!!.trim()
                if (existingAudioUrl.startsWith("http", ignoreCase = true)) {
                    registerCompanionHeaders(
                        existingAudioUrl,
                        prepareCompanionAudioHeaders(existingAudioUrl, src.headers, src.referer)
                    )
                }
                return@mapNotNull src
            }

            if (isLikelyAdaptiveVideoOnly(src)) {
                src.copy(
                    companionAudioUrl = bestAudio.url,
                    audioTags = (src.audioTags + bestAudio.audioTags).distinct()
                )
            } else {
                src
            }
        }
        // Only drop audio-only entries when at least one video source remains.
        return paired.ifEmpty { sanitizedSources }
    }

    fun registerCompanionHeaders(audioUrl: String, headers: Map<String, String>) {
        val key = audioUrl.trim()
        if (key.isEmpty()) return
        synchronized(headerLock) {
            companionHeadersByUrl[key] = headers.toMap()
        }
    }

    fun companionHeadersFor(audioUrl: String?): Map<String, String>? {
        val key = audioUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return synchronized(headerLock) { companionHeadersByUrl[key] }
    }

    /**
     * Produces safe standalone headers for fetching a companion audio stream so video-track
     * `Referer`/`Origin` headers or wrong YouTube client UAs never cause 403 silent playback.
     */
    fun prepareCompanionAudioHeaders(
        audioUrl: String,
        rawHeaders: Map<String, String> = emptyMap(),
        referer: String? = null
    ): Map<String, String> {
        val cached = companionHeadersFor(audioUrl)
        val merged = if (cached != null && rawHeaders.isEmpty()) cached else rawHeaders
        val isGoogleVideo = KestrelHeaderSanitizer.isGoogleVideoUrl(audioUrl)
        val isSignedCloud = KestrelHeaderSanitizer.isSignedCloudUrl(audioUrl)
        val (ua, cleaned) = KestrelHeaderSanitizer.preparePlaybackHeaders(
            url = audioUrl,
            rawHeaders = merged,
            referer = if (isGoogleVideo || isSignedCloud) null else referer
        )
        return LinkedHashMap<String, String>(cleaned).apply {
            if (isGoogleVideo || isSignedCloud) {
                keys.removeAll { it.equals("referer", ignoreCase = true) || it.equals("origin", ignoreCase = true) }
            }
            if (keys.none { it.equals("user-agent", ignoreCase = true) } && ua.isNotBlank()) {
                put("User-Agent", ua)
            }
            if (keys.none { it.equals("accept", ignoreCase = true) }) {
                put("Accept", "*/*")
            }
        }
    }

    private fun sanitizeGoogleVideoHeaders(src: StreamSource): StreamSource {
        if (!KestrelHeaderSanitizer.isGoogleVideoUrl(src.url)) return src
        val (ua, safeHeaders) = KestrelHeaderSanitizer.preparePlaybackHeaders(
            url = src.url,
            rawHeaders = src.headers,
            referer = null
        )
        val withUa = LinkedHashMap<String, String>(safeHeaders).apply {
            keys.removeAll { it.equals("referer", ignoreCase = true) || it.equals("origin", ignoreCase = true) }
            if (keys.none { it.equals("user-agent", ignoreCase = true) } && ua.isNotBlank()) {
                put("User-Agent", ua)
            }
        }
        return src.copy(headers = withUa, referer = null)
    }

    fun isAudioOnly(src: StreamSource): Boolean {
        val urlLower = src.url.lowercase(Locale.US)
        val pathOnly = urlLower.substringBefore('?').substringBefore('#')
        val meta = "${src.qualityLabel} ${src.extractorName}".lowercase(Locale.US).trim()
        return "mime=audio" in urlLower ||
            "mime%3daudio" in urlLower ||
            "audio only" in meta ||
            "audio-only" in meta ||
            meta == "audio" ||
            pathOnly.endsWith(".m4a") ||
            pathOnly.endsWith(".opus") ||
            pathOnly.endsWith(".aac") ||
            pathOnly.endsWith(".mp3") ||
            pathOnly.endsWith(".ogg") ||
            AUDIO_ONLY_ITAG.containsMatchIn(urlLower)
    }

    private fun isLikelyAdaptiveVideoOnly(src: StreamSource): Boolean {
        val urlLower = src.url.lowercase(Locale.US)
        val meta = "${src.qualityLabel} ${src.extractorName}".lowercase(Locale.US)
        if (MUXED_VIDEO_AUDIO_ITAG.containsMatchIn(urlLower)) {
            return false
        }
        if (ADAPTIVE_VIDEO_ONLY_ITAG.containsMatchIn(urlLower)) {
            return true
        }
        return "video only" in meta ||
            "video-only" in meta ||
            ("mime=video" in urlLower && "audio" !in urlLower) ||
            ("mime%3dvideo" in urlLower && "audio" !in urlLower)
    }

    private fun scoreAudio(src: StreamSource): Int {
        val raw = "${src.qualityLabel} ${src.extractorName} ${src.url}".lowercase(Locale.US)
        var score = 0
        // Prefer M4A/AAC (itag 140/141) for universal Android TV, ExoPlayer & MediaMuxer compatibility.
        when {
            "itag=141" in raw -> score += 110
            "itag=140" in raw || "mp4a" in raw || "m4a" in raw -> score += 95
            "itag=139" in raw -> score += 80
            "itag=251" in raw -> score += 75
            "itag=250" in raw || "opus" in raw -> score += 65
            "itag=249" in raw -> score += 55
            else -> score += 40
        }
        if ("english" in raw || "orig" in raw || "default" in raw) score += 12
        score += (src.qualityScore.coerceIn(0, 500) / 50)
        return score
    }
}
