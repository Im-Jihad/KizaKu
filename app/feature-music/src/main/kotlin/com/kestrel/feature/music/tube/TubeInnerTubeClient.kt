// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Pure OkHttp + kotlinx.serialization InnerTube client powering Kizaku YouTube.
 * Fetches live feeds, Shorts, search suggestions, search results, related videos,
 * and ad-free direct/HLS streams without WebView or official YouTube ads.
 */
object TubeInnerTubeClient {
    private const val TAG = "TubeInnerTubeClient"
    private const val YT_API = "https://www.youtube.com/youtubei/v1"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 3, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun webContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB")
            put("clientVersion", "2.20260401.01.00")
            put("hl", Locale.getDefault().language.ifBlank { "en" })
            put("gl", Locale.getDefault().country.ifBlank { "US" })
        }
    }

    private data class PlayerClientSpec(
        val clientName: String,
        val clientVersion: String,
        val clientId: String,
        val userAgent: String,
        val androidSdk: Int? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null
    )

    private val playerClients = listOf(
        PlayerClientSpec(
            clientName = "ANDROID_VR",
            clientVersion = "1.65.10",
            clientId = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            androidSdk = 32,
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L"
        ),
        PlayerClientSpec(
            clientName = "IOS",
            clientVersion = "20.10.4",
            clientId = "5",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82"
        ),
        PlayerClientSpec(
            clientName = "ANDROID",
            clientVersion = "20.10.38",
            clientId = "3",
            userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
            androidSdk = 34,
            deviceModel = "Pixel 8 Pro",
            osName = "Android",
            osVersion = "14"
        )
    )

    suspend fun fetchHomeFeed(category: TubeCategoryChip): Pair<List<TubeVideo>, List<TubeVideo>> =
        withContext(Dispatchers.IO) {
            val videos = LinkedHashMap<String, TubeVideo>()
            val shorts = LinkedHashMap<String, TubeVideo>()
            val query = category.query.ifBlank { "trending videos" }
            val result = searchVideosInternal(query, shortsOnly = false)
            result.forEach { v ->
                if (v.isShort) shorts.putIfAbsent(v.id, v) else videos.putIfAbsent(v.id, v)
            }
            if (shorts.size < 6) {
                searchVideosInternal("$query shorts", shortsOnly = true).forEach { s ->
                    shorts.putIfAbsent(s.id, s.copy(isShort = true))
                }
            }
            videos.values.toList() to shorts.values.toList()
        }

    suspend fun fetchShortsFeed(topic: String = "viral shorts trending"): List<TubeVideo> =
        withContext(Dispatchers.IO) {
            searchVideosInternal(topic, shortsOnly = true).map { it.copy(isShort = true) }
        }

    suspend fun searchVideos(query: String, shortsOnly: Boolean = false): List<TubeVideo> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            searchVideosInternal(query.trim(), shortsOnly = shortsOnly)
        }

    suspend fun fetchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder()
                .url("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=$encoded")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val text = resp.body?.string().orEmpty()
                val arr = json.parseToJsonElement(text).jsonArray
                val list = arr.getOrNull(1)?.jsonArray ?: return@use emptyList()
                list.mapNotNull { it.jsonPrimitive.contentOrNull }.take(10)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchRelatedAndComments(videoId: String): Pair<List<TubeVideo>, List<TubeCommentItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildJsonObject {
                    put("context", webContext())
                    put("videoId", videoId)
                }
                val req = Request.Builder()
                    .url("$YT_API/next?prettyPrint=false")
                    .post(body.toString().toRequestBody(JSON_MEDIA))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                    .header("Origin", "https://www.youtube.com")
                    .header("Referer", "https://www.youtube.com/watch?v=$videoId")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<TubeVideo>() to emptyList<TubeCommentItem>()
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val related = LinkedHashMap<String, TubeVideo>()
                    collectVideos(root, related, forceShort = false)
                    related.remove(videoId)
                    related.values.take(20) to emptyList()
                }
            }.getOrDefault(emptyList<TubeVideo>() to emptyList())
        }

    suspend fun resolvePlayback(video: TubeVideo): TubeResolvedPlayback? = withContext(Dispatchers.IO) {
        for (spec in playerClients) {
            val resolved = runCatching { requestPlayer(video, spec) }.getOrNull()
            if (resolved != null && resolved.bestStream != null) {
                return@withContext resolved
            }
        }
        null
    }

    private fun requestPlayer(video: TubeVideo, spec: PlayerClientSpec): TubeResolvedPlayback? {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", spec.clientName)
                    put("clientVersion", spec.clientVersion)
                    put("hl", "en")
                    put("gl", "US")
                    spec.androidSdk?.let { put("androidSdkVersion", it) }
                    spec.deviceModel?.let { put("deviceModel", it) }
                    spec.osName?.let { put("osName", it) }
                    spec.osVersion?.let { put("osVersion", it) }
                    put("utcOffsetMinutes", 0)
                }
            }
            put("videoId", video.id)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val req = Request.Builder()
            .url("$YT_API/player?prettyPrint=false")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", spec.userAgent)
            .header("X-YouTube-Client-Name", spec.clientId)
            .header("X-YouTube-Client-Version", spec.clientVersion)
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(raw).jsonObject
            val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
            if (status != "OK") {
                Log.w(TAG, "${spec.clientName} playability=$status for ${video.id}")
                return null
            }
            val details = root["videoDetails"]?.jsonObject
            val streaming = root["streamingData"]?.jsonObject ?: return null

            val hlsUrl = streaming["hlsManifestUrl"]?.jsonPrimitive?.contentOrNull
            val muxed = mutableListOf<TubeQualityStream>()
            val audioList = mutableListOf<TubeQualityStream>()

            streaming["formats"]?.jsonArray?.forEach { elem ->
                val obj = elem.jsonObject
                val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val height = obj["height"]?.jsonPrimitive?.intOrNull ?: 360
                val qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull ?: "${height}p"
                val bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
                muxed += TubeQualityStream(
                    qualityLabel = qualityLabel,
                    height = height,
                    url = url,
                    mimeType = mime,
                    isHls = false,
                    isMuxed = true,
                    audioOnly = false,
                    bitrate = bitrate
                )
            }

            streaming["adaptiveFormats"]?.jsonArray?.forEach { elem ->
                val obj = elem.jsonObject
                val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
                if (mime.startsWith("audio/")) {
                    audioList += TubeQualityStream(
                        qualityLabel = "Audio",
                        height = 0,
                        url = url,
                        mimeType = mime,
                        isHls = false,
                        isMuxed = false,
                        audioOnly = true,
                        bitrate = bitrate
                    )
                }
            }

            val sortedMuxed = muxed
                .distinctBy { it.qualityLabel }
                .sortedByDescending { it.height }
            val bestAudio = audioList.maxByOrNull {
                val opusBonus = if (it.mimeType.contains("webm") || it.mimeType.contains("mp4a")) 1 else 0
                opusBonus * 1_000_000 + it.bitrate
            }

            if (sortedMuxed.isEmpty() && hlsUrl.isNullOrBlank() && bestAudio == null) {
                return null
            }

            val thumb = details?.get("thumbnail")?.jsonObject
                ?.get("thumbnails")?.jsonArray
                ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                ?: video.thumbnailUrl

            val viewCountRaw = details?.get("viewCount")?.jsonPrimitive?.longOrNull
            val viewLabel = viewCountRaw?.let { formatViews(it) } ?: video.viewCountLabel

            return TubeResolvedPlayback(
                videoId = video.id,
                title = details?.get("title")?.jsonPrimitive?.contentOrNull ?: video.title,
                channelName = details?.get("author")?.jsonPrimitive?.contentOrNull ?: video.channelName,
                thumbnailUrl = thumb,
                durationSeconds = details?.get("lengthSeconds")?.jsonPrimitive?.longOrNull ?: 0L,
                viewCountLabel = viewLabel,
                description = details?.get("shortDescription")?.jsonPrimitive?.contentOrNull.orEmpty(),
                hlsUrl = hlsUrl,
                videoStreams = sortedMuxed,
                audioStream = bestAudio
            )
        }
    }

    private fun searchVideosInternal(query: String, shortsOnly: Boolean): List<TubeVideo> {
        return runCatching {
            val fullQuery = if (shortsOnly && !query.contains("shorts", ignoreCase = true)) "$query #shorts" else query
            val body = buildJsonObject {
                put("context", webContext())
                put("query", fullQuery)
                if (shortsOnly) {
                    put("params", "EgIYAQ==") // Videos under 4 minutes filter
                }
            }
            val req = Request.Builder()
                .url("$YT_API/search?prettyPrint=false")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                .header("Origin", "https://www.youtube.com")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val map = LinkedHashMap<String, TubeVideo>()
                collectVideos(root, map, forceShort = shortsOnly)
                map.values.take(30)
            }
        }.onFailure {
            Log.w(TAG, "Search failed for '$query': ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun collectVideos(elem: JsonElement, out: MutableMap<String, TubeVideo>, forceShort: Boolean) {
        when (elem) {
            is JsonArray -> elem.forEach { collectVideos(it, out, forceShort) }
            is JsonObject -> {
                val videoRenderer = elem["videoRenderer"]?.jsonObject
                if (videoRenderer != null) {
                    parseVideoRenderer(videoRenderer, forceShort)?.let { out.putIfAbsent(it.id, it) }
                }
                val compact = elem["compactVideoRenderer"]?.jsonObject
                if (compact != null) {
                    parseVideoRenderer(compact, forceShort)?.let { out.putIfAbsent(it.id, it) }
                }
                val reel = elem["reelItemRenderer"]?.jsonObject
                if (reel != null) {
                    parseReelRenderer(reel)?.let { out.putIfAbsent(it.id, it) }
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) {
                        collectVideos(child, out, forceShort)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun parseVideoRenderer(obj: JsonObject, forceShort: Boolean): TubeVideo? {
        val id = obj["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 11 } ?: return null
        val title = readText(obj["title"]).ifBlank { return null }
        val channel = readText(obj["longBylineText"])
            .ifBlank { readText(obj["ownerText"]) }
            .ifBlank { readText(obj["shortBylineText"]) }
            .ifBlank { "YouTube" }
        val duration = readText(obj["lengthText"])
        val views = readText(obj["shortViewCountText"]).ifBlank { readText(obj["viewCountText"]) }
        val published = readText(obj["publishedTimeText"])
        val isLive = duration.isBlank() && (
            views.contains("watching", ignoreCase = true) ||
                obj["badges"]?.toString()?.contains("LIVE", ignoreCase = true) == true
            )
        val thumb = obj["thumbnail"]?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val avatar = obj["channelThumbnailSupportedRenderers"]?.jsonObject
            ?.get("channelThumbnailWithLinkRenderer")?.jsonObject
            ?.get("thumbnail")?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        val isShort = forceShort ||
            title.contains("#shorts", ignoreCase = true) ||
            duration.equals("SHORTS", ignoreCase = true) ||
            isShortDuration(duration)
        return TubeVideo(
            id = id,
            title = title,
            channelName = channel,
            channelAvatarUrl = avatar,
            thumbnailUrl = normalizeThumb(thumb),
            durationLabel = if (isLive) "LIVE" else duration,
            viewCountLabel = views,
            publishedLabel = published,
            isShort = isShort,
            isLive = isLive
        )
    }

    private fun parseReelRenderer(obj: JsonObject): TubeVideo? {
        val id = obj["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 11 } ?: return null
        val title = readText(obj["headline"]).ifBlank { "Short" }
        val views = readText(obj["viewCountText"])
        val thumb = obj["thumbnail"]?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        return TubeVideo(
            id = id,
            title = title,
            channelName = "Shorts",
            thumbnailUrl = normalizeThumb(thumb),
            durationLabel = "Short",
            viewCountLabel = views,
            isShort = true
        )
    }

    private fun readText(elem: JsonElement?): String {
        val obj = elem as? JsonObject ?: return (elem as? JsonPrimitive)?.contentOrNull.orEmpty()
        obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { return it }
        val runs = obj["runs"] as? JsonArray ?: return ""
        return runs.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }.joinToString("")
    }

    private fun normalizeThumb(url: String): String =
        if (url.startsWith("//")) "https:$url" else url

    private fun isShortDuration(duration: String): Boolean {
        val parts = duration.split(":").mapNotNull { it.toIntOrNull() }
        return parts.size == 2 && parts[0] == 0 && parts[1] in 1..60
    }

    private fun formatViews(count: Long): String = when {
        count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", count / 1_000_000_000.0)
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM views", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fK views", count / 1_000.0)
        else -> "$count views"
    }
}
