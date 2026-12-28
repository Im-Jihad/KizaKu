// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.wrestling

import com.kestrel.core.network.KestrelHeaderSanitizer
import com.kestrel.domain.model.StreamFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

@Serializable
enum class WweSection(val label: String, val defaultQuery: String) {
    WWE("WWE", "WWE official latest"),
    RAW("RAW", "WWE Monday Night RAW official"),
    SMACKDOWN("SmackDown", "WWE SmackDown official"),
    NXT("NXT", "WWE NXT official"),
    HIGHLIGHTS("WWE Highlights", "WWE Top 10 highlights moments"),
    SHOWS("WWE Shows", "WWE full match show episode")
}

@Serializable
data class WweVideoItem(
    val videoId: String,
    val title: String,
    val section: WweSection,
    val channelName: String,
    val thumbnailUrl: String,
    val durationLabel: String = "",
    val viewsLabel: String = "",
    val publishedLabel: String = "",
    val watchUrl: String = "https://www.youtube.com/watch?v=$videoId"
)

@Serializable
data class WweResolvedStream(
    val videoId: String,
    val title: String,
    val streamUrl: String,
    val format: StreamFormat,
    val qualityLabel: String,
    val headers: Map<String, String> = emptyMap()
)

/**
 * Built-in YouTube-powered WWE catalogue provider using YouTube InnerTube API.
 * Strictly filters results to WWE-only content and resolves playable HLS/MP4 streams
 * for in-app ExoPlayer playback without requiring external WWE scraper websites.
 */
class WweYouTubeCatalogueProvider(
    private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val SEARCH_ENDPOINT = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false"
        private const val PLAYER_ENDPOINT = "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        private val WWE_POSITIVE_TERMS = listOf(
            "wwe", "monday night raw", "wwe raw", "smackdown", "friday night smackdown",
            "wwe nxt", "wrestlemania", "summerslam", "royal rumble", "survivor series",
            "elimination chamber", "money in the bank", "backlash", "bad blood",
            "clash at the castle", "crown jewel", "night of champions", "payback",
            "fastlane", "hell in a cell", "world wrestling entertainment", "nxt heatwave",
            "nxt halloween havoc", "saturday night's main event", "snme"
        )

        private val WWE_OFFICIAL_CHANNELS = listOf(
            "wwe", "wwe vault", "wwe nxt", "wwe on fox", "wwe on usa", "wwe deutsch", "wwe español", "wwe india"
        )

        private val NON_WWE_REJECT_TERMS = listOf(
            "aew", "all elite wrestling", "tna", "impact wrestling", "roh", "ring of honor",
            "njpw", "new japan", "ufc", "bellator", "pfl", "boxing", "nba", "nfl", "fifa",
            "cricket", "ipl", "minecraft", "roblox", "fortnite", "gta 5", "gta5", "wwe 2k"
        )
    }

    private data class InnerPlayerClient(
        val clientName: String,
        val clientVersion: String,
        val clientId: String,
        val userAgent: String,
        val osName: String,
        val osVersion: String,
        val deviceMake: String,
        val deviceModel: String,
        val androidSdkVersion: String? = null,
        val sendClientHeaders: Boolean = true
    )

    private val playerClients = listOf(
        InnerPlayerClient(
            clientName = "IOS_PRODUCER",
            clientVersion = "0.147.945",
            clientId = "92",
            userAgent = "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            sendClientHeaders = true
        ),
        InnerPlayerClient(
            clientName = "ANDROID_VR",
            clientVersion = "1.65.10",
            clientId = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            osName = "Android",
            osVersion = "12L",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            androidSdkVersion = "32",
            sendClientHeaders = true
        ),
        InnerPlayerClient(
            clientName = "IOS",
            clientVersion = "21.26.4",
            clientId = "5",
            userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            sendClientHeaders = true
        )
    )

    suspend fun fetchSection(
        section: WweSection,
        customQuery: String = ""
    ): Result<List<WweVideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCustom = customQuery.trim()
            val finalQuery = when {
                cleanCustom.isEmpty() -> section.defaultQuery
                cleanCustom.lowercase(Locale.US).contains("wwe") -> cleanCustom
                else -> "WWE ${section.label} $cleanCustom"
            }

            val payload = JSONObject()
                .put(
                    "context",
                    JSONObject().put(
                        "client",
                        JSONObject()
                            .put("clientName", "WEB")
                            .put("clientVersion", "2.20250312.01.00")
                            .put("hl", "en")
                            .put("gl", "US")
                    )
                )
                .put("query", finalQuery)

            val req = Request.Builder()
                .url(SEARCH_ENDPOINT)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .header("Accept", "application/json")
                .build()

            val raw = okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("YouTube search failed with HTTP ${resp.code}")
                }
                resp.body?.string().orEmpty()
            }

            val parsed = parseSearchResponse(raw, section)
            parsed.distinctBy { it.videoId }
        }
    }

    /**
     * Resolves a YouTube videoId into a direct playable HLS or muxed MP4 stream URL
     * suitable for in-app ExoPlayer playback.
     */
    suspend fun resolvePlayableStream(video: WweVideoItem): Result<WweResolvedStream> = withContext(Dispatchers.IO) {
        val errors = mutableListOf<String>()
        for (client in playerClients) {
            try {
                val clientObj = JSONObject()
                    .put("clientName", client.clientName)
                    .put("clientVersion", client.clientVersion)
                    .put("hl", "en")
                    .put("gl", "US")
                    .put("osName", client.osName)
                    .put("osVersion", client.osVersion)
                    .put("deviceMake", client.deviceMake)
                    .put("deviceModel", client.deviceModel)
                if (client.androidSdkVersion != null) {
                    clientObj.put("androidSdkVersion", client.androidSdkVersion.toInt())
                }

                val bodyJson = JSONObject()
                    .put("videoId", video.videoId)
                    .put("contentCheckOk", true)
                    .put("racyCheckOk", true)
                    .put("context", JSONObject().put("client", clientObj))

                val rb = Request.Builder()
                    .url(PLAYER_ENDPOINT)
                    .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                    .header("User-Agent", client.userAgent)
                    .header("Origin", "https://www.youtube.com")
                    .header("Accept", "application/json")
                if (client.sendClientHeaders) {
                    rb.header("X-YouTube-Client-Name", client.clientId)
                    rb.header("X-YouTube-Client-Version", client.clientVersion)
                }

                val raw = okHttpClient.newCall(rb.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        errors += "${client.clientName}: HTTP ${resp.code}"
                        continue
                    }
                    resp.body?.string().orEmpty()
                }

                val root = JSONObject(raw)
                val playability = root.optJSONObject("playabilityStatus")
                val status = playability?.optString("status").orEmpty()
                if (status.isNotBlank() && !status.equals("OK", ignoreCase = true)) {
                    val reason = playability?.optString("reason").orEmpty().ifBlank { status }
                    errors += "${client.clientName}: $reason"
                    continue
                }

                val streamingData = root.optJSONObject("streamingData") ?: continue
                val hlsUrl = streamingData.optString("hlsManifestUrl").trim()
                val headers = mapOf(
                    "User-Agent" to client.userAgent,
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/"
                )

                // Prefer direct muxed MP4 with both audio & video (reliable audio sync + instant seek)
                val formats = streamingData.optJSONArray("formats")
                var bestMp4Url = ""
                var bestHeight = 0
                if (formats != null) {
                    for (i in 0 until formats.length()) {
                        val f = formats.optJSONObject(i) ?: continue
                        val url = f.optString("url").trim()
                        val mime = f.optString("mimeType").lowercase(Locale.US)
                        val height = f.optInt("height", 0)
                        if (url.startsWith("http", ignoreCase = true) && mime.contains("video/mp4") && height >= bestHeight) {
                            bestHeight = height
                            bestMp4Url = url
                        }
                    }
                }

                if (hlsUrl.startsWith("http", ignoreCase = true)) {
                    return@withContext Result.success(
                        WweResolvedStream(
                            videoId = video.videoId,
                            title = video.title,
                            streamUrl = hlsUrl,
                            format = StreamFormat.HLS,
                            qualityLabel = "Auto HD (HLS)",
                            headers = headers
                        )
                    )
                }

                if (bestMp4Url.isNotBlank()) {
                    return@withContext Result.success(
                        WweResolvedStream(
                            videoId = video.videoId,
                            title = video.title,
                            streamUrl = bestMp4Url,
                            format = StreamFormat.MP4,
                            qualityLabel = if (bestHeight > 0) "${bestHeight}p" else "HD MP4",
                            headers = headers
                        )
                    )
                }

                errors += "${client.clientName}: no direct playable URL returned"
            } catch (err: Throwable) {
                errors += "${client.clientName}: ${err.message?.take(80) ?: err.javaClass.simpleName}"
            }
        }
        Result.failure(
            IOException(
                "Unable to resolve playable YouTube stream for this WWE video. " +
                    (errors.firstOrNull() ?: "Video may be age- or region-restricted.")
            )
        )
    }

    internal fun parseSearchResponse(rawJson: String, section: WweSection): List<WweVideoItem> {
        val out = mutableListOf<WweVideoItem>()
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return out
        val sections = root.optJSONObject("contents")
            ?.optJSONObject("twoColumnSearchResultsRenderer")
            ?.optJSONObject("primaryContents")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents") ?: return out

        for (i in 0 until sections.length()) {
            val items = sections.optJSONObject(i)
                ?.optJSONObject("itemSectionRenderer")
                ?.optJSONArray("contents") ?: continue
            for (j in 0 until items.length()) {
                val vr = items.optJSONObject(j)?.optJSONObject("videoRenderer") ?: continue
                val videoId = vr.optString("videoId").trim()
                if (videoId.isBlank()) continue
                val title = readText(vr.optJSONObject("title")).trim()
                if (title.isBlank()) continue
                val channel = readText(vr.optJSONObject("ownerText"))
                    .ifBlank { readText(vr.optJSONObject("shortBylineText")) }
                    .trim()
                if (!isStrictlyWwe(title, channel)) continue

                val duration = readText(vr.optJSONObject("lengthText")).trim()
                val views = readText(vr.optJSONObject("shortViewCountText"))
                    .ifBlank { readText(vr.optJSONObject("viewCountText")) }
                    .trim()
                val published = readText(vr.optJSONObject("publishedTimeText")).trim()
                val thumb = pickBestThumbnail(vr.optJSONObject("thumbnail")?.optJSONArray("thumbnails"), videoId)

                out += WweVideoItem(
                    videoId = videoId,
                    title = title,
                    section = section,
                    channelName = channel.ifBlank { "WWE" },
                    thumbnailUrl = thumb,
                    durationLabel = duration,
                    viewsLabel = views,
                    publishedLabel = published
                )
            }
        }
        return out
    }

    internal fun isStrictlyWwe(title: String, channel: String): Boolean {
        val tLower = title.lowercase(Locale.US)
        val cLower = channel.lowercase(Locale.US)
        // Always reject non-WWE promotions/games/sports unless it's genuinely official WWE channel footage
        val isOfficialChannel = WWE_OFFICIAL_CHANNELS.any { cLower == it || cLower.startsWith("$it ") }
        if (NON_WWE_REJECT_TERMS.any { term -> term in tLower }) {
            if (!isOfficialChannel || "wwe 2k" in tLower) return false
        }
        return isOfficialChannel || WWE_POSITIVE_TERMS.any { term -> term in tLower || term in cLower }
    }

    private fun readText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun pickBestThumbnail(arr: JSONArray?, videoId: String): String {
        var bestUrl = ""
        var bestWidth = -1
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                val w = obj.optInt("width", 0)
                if (url.startsWith("http") && w >= bestWidth) {
                    bestWidth = w
                    bestUrl = url
                }
            }
        }
        return bestUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
    }
}

