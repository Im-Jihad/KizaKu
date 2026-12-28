// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.wrestling

import com.kestrel.domain.model.StreamFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class WweSection(val title: String, val searchQuery: String) {
    WWE("WWE", "WWE official full match highlights"),
    RAW("RAW", "WWE Monday Night RAW highlights official"),
    SMACKDOWN("SmackDown", "WWE Friday Night SmackDown highlights official"),
    NXT("NXT", "WWE NXT highlights official"),
    HIGHLIGHTS("WWE Highlights", "WWE Top 10 moments highlights official"),
    SHOWS("WWE Shows", "WWE full episode show official")
}

data class WweVideoItem(
    val videoId: String,
    val title: String,
    val section: WweSection,
    val channelName: String,
    val thumbnailUrl: String,
    val durationLabel: String = "",
    val viewsLabel: String = "",
    val publishedLabel: String = ""
)

data class WweResolvedStream(
    val videoId: String,
    val title: String,
    val streamUrl: String,
    val format: StreamFormat,
    val qualityLabel: String,
    val headers: Map<String, String> = emptyMap()
)

private data class InnerTubeClientProfile(
    val clientName: String,
    val clientVersion: String,
    val clientId: String,
    val userAgent: String,
    val sendClientHeaders: Boolean = true
)

/**
 * Dedicated built-in WWE-only YouTube catalogue backed by live InnerTube data.
 * Rejects unrelated YouTube recommendations, non-WWE promotions, and WWE 2K game clips.
 */
@Singleton
class WweYouTubeCatalogueProvider @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val SEARCH_ENDPOINT = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false"
        private const val PLAYER_ENDPOINT = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        private val WWE_OFFICIAL_CHANNELS = listOf(
            "wwe", "wwe on fox", "wwe music", "wwe vault", "wwe evolve", "wwe hindi", "wwe network"
        )
        private val WWE_POSITIVE_TERMS = listOf(
            "wwe", "monday night raw", "friday night smackdown", "wrestlemania",
            "summerslam", "royal rumble", "survivor series", "nxt"
        )
        private val NON_WWE_REJECT_TERMS = listOf(
            "aew", "tna", "impact wrestling", "ufc", "mma", "boxing",
            "wwe 2k", "2k24", "2k25", "2k26", "gameplay", "reaction", "podcast", "nba", "nfl"
        )

        private val SEARCH_CLIENT = InnerTubeClientProfile(
            clientName = "WEB",
            clientVersion = "2.20250115.01.00",
            clientId = "1",
            userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36",
            sendClientHeaders = false
        )

        private val PLAYER_CLIENTS = listOf(
            InnerTubeClientProfile(
                clientName = "IOS",
                clientVersion = "19.29.1",
                clientId = "5",
                userAgent = "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X; en_US)"
            ),
            InnerTubeClientProfile(
                clientName = "ANDROID_VR",
                clientVersion = "1.57.29",
                clientId = "28",
                userAgent = "com.google.apps.youtube.vr.oculus/1.57.29 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
            ),
            InnerTubeClientProfile(
                clientName = "ANDROID",
                clientVersion = "19.29.37",
                clientId = "3",
                userAgent = "com.google.android.youtube/19.29.37 (Linux; U; Android 14; en_US; Pixel 8; Build/AP2A.240805.005) gzip"
            )
        )
    }

    suspend fun fetchSection(
        section: WweSection,
        customQuery: String? = null
    ): Result<List<WweVideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val effectiveQuery = if (!customQuery.isNullOrBlank()) {
                if ("wwe" in customQuery.lowercase(Locale.US)) customQuery else "WWE $customQuery"
            } else {
                section.searchQuery
            }
            val bodyJson = JSONObject()
                .put("query", effectiveQuery)
                .put(
                    "context",
                    JSONObject().put(
                        "client",
                        JSONObject()
                            .put("clientName", SEARCH_CLIENT.clientName)
                            .put("clientVersion", SEARCH_CLIENT.clientVersion)
                            .put("hl", "en")
                            .put("gl", "US")
                    )
                )
            val req = Request.Builder()
                .url(SEARCH_ENDPOINT)
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                .header("User-Agent", SEARCH_CLIENT.userAgent)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .header("Accept", "application/json")
                .build()

            val raw = okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("YouTube search returned HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            parseSearchResponse(raw, section).distinctBy { it.videoId }
        }
    }

    suspend fun resolveStream(video: WweVideoItem): Result<WweResolvedStream> = withContext(Dispatchers.IO) {
        val errors = mutableListOf<String>()
        for (client in PLAYER_CLIENTS) {
            try {
                val clientObj = JSONObject()
                    .put("clientName", client.clientName)
                    .put("clientVersion", client.clientVersion)
                    .put("hl", "en")
                    .put("gl", "US")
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
