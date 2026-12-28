// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.compat

import com.kestrel.core.network.KestrelHeaderSanitizer
import com.kestrel.domain.model.StreamSource
import java.util.Locale

object SmartTubeAudioResolver {

    /**
     * Pairs video-only adaptive streams (YouTube / SmartTube / DASH) with the best
     * compatible companion audio stream so playback and downloads always include sound.
     */
    fun attachCompanionAudio(sources: List<StreamSource>): List<StreamSource> {
        if (sources.isEmpty()) return sources

        val audioStreams = sources.filter(::isAudioOnly)
        if (audioStreams.isEmpty()) return sources.map(::sanitizeGoogleVideoHeaders)

        val bestAudio = audioStreams.maxByOrNull { scoreAudio(it) } ?: return sources
        return sources.mapNotNull { src ->
            if (isAudioOnly(src)) return@mapNotNull null
            val cleaned = sanitizeGoogleVideoHeaders(src)
            if (!cleaned.companionAudioUrl.isNullOrBlank()) return@mapNotNull cleaned

            val needsAudio = isLikelyAdaptiveVideoOnly(cleaned)
            if (needsAudio) {
                cleaned.copy(
                    companionAudioUrl = bestAudio.url,
                    audioTags = (cleaned.audioTags + bestAudio.audioTags).distinct()
                )
            } else {
                cleaned
            }
        }.ifEmpty { sources }
    }

    private fun sanitizeGoogleVideoHeaders(src: StreamSource): StreamSource {
        if (!KestrelHeaderSanitizer.isGoogleVideoUrl(src.url)) return src
        val (_, safeHeaders) = KestrelHeaderSanitizer.preparePlaybackHeaders(
            url = src.url,
            rawHeaders = src.headers,
            referer = null
        )
        return src.copy(headers = safeHeaders, referer = null)
    }

    private fun isAudioOnly(src: StreamSource): Boolean {
        val raw = "${src.qualityLabel} ${src.extractorName} ${src.url}".lowercase(Locale.US)
        return "mime=audio" in raw ||
            "audio only" in raw ||
            "audio-only" in raw ||
            Regex("itag=(139|140|141|249|250|251|599|600)\\b").containsMatchIn(raw)
    }

    private fun isLikelyAdaptiveVideoOnly(src: StreamSource): Boolean {
        val raw = "${src.qualityLabel} ${src.extractorName} ${src.url}".lowercase(Locale.US)
        // YouTube adaptive video-only itags (1080p/1440p/4K/720p60/VP9/AV1)
        val adaptiveItag = Regex("itag=(133|134|135|136|137|160|242|243|244|247|248|271|298|299|302|303|308|313|315|394|395|396|397|398|399|400|401)\\b")
            .containsMatchIn(raw)
        return adaptiveItag || "video only" in raw || "video-only" in raw
    }

    private fun scoreAudio(src: StreamSource): Int {
        val raw = "${src.qualityLabel} ${src.extractorName} ${src.url}".lowercase(Locale.US)
        var score = 0
        // Prefer M4A/AAC (itag 140/141) for universal Android TV & MediaMuxer compatibility!
        when {
            "itag=141" in raw -> score += 100
            "itag=140" in raw || "mp4a" in raw || "m4a" in raw -> score += 90
            "itag=251" in raw -> score += 75
            "itag=250" in raw || "opus" in raw -> score += 65
            else -> score += 40
        }
        if ("english" in raw || "orig" in raw) score += 10
        return score
    }
}
