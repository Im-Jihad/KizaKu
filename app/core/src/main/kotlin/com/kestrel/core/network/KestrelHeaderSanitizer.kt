// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.network

import android.net.Uri
import java.util.Locale

/**
 * Sanitizes HTTP header names and values coming from untrusted/third-party plugins
 * (e.g. Cyrillic homoglyph `е` U+0435 inside `User-Agent: ... (KHTML, likе Gecko) ...`
 * which causes OkHttp `headersCheckValue()` to throw `IllegalArgumentException`).
 *
 * Also centralizes YouTube / `googlevideo.com` client User-Agent matching so SmartTube
 * and NewPipe streams don't fail with HTTP 403 due to spoofed Referer/Origin or mismatched UA.
 */
object KestrelHeaderSanitizer {

    private const val CHROME_DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
    private const val CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val YT_ANDROID_UA =
        "com.google.android.youtube/19.29.37 (Linux; U; Android 14; en_US; Pixel 8; Build/AP2A.240805.005) gzip"
    private const val YT_IOS_UA =
        "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X; en_US)"
    private const val YT_ANDROID_VR_UA =
        "com.google.android.apps.youtube.vr.oculus/1.57.29 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private const val YT_TV_UA =
        "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"

    fun sanitizeName(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            // RFC 7230 token chars (printable ASCII excluding separators)
            if (ch.code in 0x21..0x7E && ch !in "()<>@,;:\\\"/[]?={}") {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun sanitizeValue(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val mapped = mapHomoglyph(ch)
            if (mapped != null) {
                sb.append(mapped)
            } else if (ch == '\t' || ch.code in 0x20..0x7E) {
                sb.append(ch)
            }
            // Control chars (\r, \n, \u0000..\u001F, \u007F) and remaining non-ASCII are dropped cleanly.
        }
        return sb.toString().trim()
    }

    fun sanitizeMap(headers: Map<String, String>): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>(headers.size)
        for ((k, v) in headers) {
            val cleanName = sanitizeName(k)
            val cleanValue = sanitizeValue(v)
            if (cleanName.isNotEmpty() && cleanValue.isNotEmpty()) {
                out[cleanName] = cleanValue
            }
        }
        return out
    }

    fun isGoogleVideoUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase(Locale.US)
        return "googlevideo.com" in lower || "videoplayback?" in lower
    }

    fun isSignedCloudUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase(Locale.US)
        return isGoogleVideoUrl(lower) ||
            "r2.cloudflarestorage.com" in lower ||
            "pixeldrain." in lower ||
            "x-amz-signature=" in lower
    }

    /**
     * Picks a matching User-Agent for `googlevideo.com` URLs based on the `c=` client query param
     * so YouTube's CDN doesn't return HTTP 403 Forbidden for mismatched client headers.
     */
    fun resolveGoogleVideoUserAgent(url: String): String {
        val client = runCatching {
            Uri.parse(url).getQueryParameter("c")?.uppercase(Locale.US)
        }.getOrNull().orEmpty()
        return when {
            client.startsWith("IOS") -> YT_IOS_UA
            client.startsWith("ANDROID_VR") -> YT_ANDROID_VR_UA
            client.startsWith("ANDROID") -> YT_ANDROID_UA
            client.startsWith("TVHTML5") || client == "TV" -> YT_TV_UA
            client == "MWEB" -> CHROME_MOBILE_UA
            else -> CHROME_DESKTOP_UA
        }
    }

    private fun mapHomoglyph(ch: Char): Char? = when (ch) {
        // Cyrillic lowercase homoglyphs (e.g. U+0435 in "likе Gecko")
        '\u0430' -> 'a'
        '\u0435' -> 'e'
        '\u043E' -> 'o'
        '\u0440' -> 'p'
        '\u0441' -> 'c'
        '\u0443' -> 'y'
        '\u0445' -> 'x'
        '\u0456' -> 'i'
        '\u0458' -> 'j'
        '\u0455' -> 's'
        '\u04BB' -> 'h'
        // Cyrillic uppercase homoglyphs
        '\u0410' -> 'A'
        '\u0412' -> 'B'
        '\u0415' -> 'E'
        '\u041A' -> 'K'
        '\u041C' -> 'M'
        '\u041D' -> 'H'
        '\u041E' -> 'O'
        '\u0420' -> 'P'
        '\u0421' -> 'C'
        '\u0422' -> 'T'
        '\u0425' -> 'X'
        '\u0406' -> 'I'
        // Common typographic spaces/dashes
        '\u00A0', '\u2007', '\u202F' -> ' '
        '\u2013', '\u2014' -> '-'
        else -> null
    }
}
