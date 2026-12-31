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
 * - Preserves matched User-Agent per InnerTube client so googlevideo.com never rejects streams with 403.
 * - Parses muxed formats, adaptive video formats (for MergingMediaSource HD 1080p/720p/480p), HLS, and audio-only.
 * - Fetches live Shorts, search suggestions, related videos, and real YouTube comments.
 */
object TubeInnerTubeClient {
    private const val TAG = "TubeInnerTubeClient"
    private const val YT_API = "https://www.youtube.com/youtubei/v1"
    private const val WEB_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Shared clean cookie-free OkHttpClient used by both InnerTube API calls and ExoPlayer streaming. */
    val streamOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 3, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun webContext() = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB")
            put("clientVersion", "2.20260401.01.00")
            put("hl", "en")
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
        val osVersion: String? = null,
        val clientScreen: String? = null,
        val embedUrl: String? = null
    )

    private val playerClients = listOf(
        // ANDROID_VR returns clean direct muxed + adaptive URLs without PO token / JS cipher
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
        // IOS returns HLS manifests + direct progressive streams
        PlayerClientSpec(
            clientName = "IOS",
            clientVersion = "20.10.4",
            clientId = "5",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82"
        ),
        // TVHTML5_SIMPLY_EMBEDDED_PLAYER handles age-gated/restricted & Shorts videos smoothly
        PlayerClientSpec(
            clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientVersion = "2.0",
            clientId = "85",
            userAgent = WEB_UA,
            clientScreen = "EMBED",
            embedUrl = "https://www.youtube.com"
        ),
        // ANDROID fallback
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
            if (shorts.size < 8) {
                searchVideosInternal("$query #shorts", shortsOnly = true).forEach { s ->
                    shorts.putIfAbsent(s.id, s.copy(isShort = true))
                }
            }
            videos.values.toList() to shorts.values.toList()
        }

    suspend fun fetchShortsFeed(topic: String = "trending shorts viral"): List<TubeVideo> =
        withContext(Dispatchers.IO) {
            searchVideosInternal(topic, shortsOnly = true).map { it.copy(isShort = true) }
        }

    suspend fun fetchMusicFeed(chip: TubeCategoryChip): List<TubeVideo> =
        withContext(Dispatchers.IO) {
            searchVideosInternal(chip.query.ifBlank { "official music video" }, shortsOnly = false)
                .filter { !it.isShort }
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
                .header("User-Agent", WEB_UA)
                .build()
            streamOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val text = resp.body?.string().orEmpty()
                val arr = json.parseToJsonElement(text).jsonArray
                val list = arr.getOrNull(1)?.jsonArray ?: return@use emptyList()
                list.mapNotNull { it.jsonPrimitive.contentOrNull }.take(10)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchRelatedAndCommentsToken(videoId: String): Pair<List<TubeVideo>, String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildJsonObject {
                    put("context", webContext())
                    put("videoId", videoId)
                }
                val req = Request.Builder()
                    .url("$YT_API/next?prettyPrint=false")
                    .post(body.toString().toRequestBody(JSON_MEDIA))
                    .header("User-Agent", WEB_UA)
                    .header("Origin", "https://www.youtube.com")
                    .header("Referer", "https://www.youtube.com/watch?v=$videoId")
                    .build()
                streamOkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<TubeVideo>() to null
                    val raw = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(raw).jsonObject
                    val related = LinkedHashMap<String, TubeVideo>()
                    collectVideos(root, related, forceShort = false)
                    related.remove(videoId)
                    val token = findCommentsContinuation(root)
                    related.values.take(24) to token
                }
            }.getOrDefault(emptyList<TubeVideo>() to null)
        }

    suspend fun fetchComments(videoId: String, initialToken: String? = null): List<TubeCommentItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = initialToken ?: fetchRelatedAndCommentsToken(videoId).second ?: return@withContext emptyList()
                val body = buildJsonObject {
                    put("context", webContext())
                    put("continuation", token)
                }
                val req = Request.Builder()
                    .url("$YT_API/next?prettyPrint=false")
                    .post(body.toString().toRequestBody(JSON_MEDIA))
                    .header("User-Agent", WEB_UA)
                    .header("Origin", "https://www.youtube.com")
                    .header("Referer", "https://www.youtube.com/watch?v=$videoId")
                    .build()
                streamOkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val out = mutableListOf<TubeCommentItem>()
                    collectComments(root, out)
                    out.distinctBy { it.author + it.text.take(40) }.take(40)
                }
            }.getOrDefault(emptyList())
        }

    suspend fun resolvePlayback(video: TubeVideo): TubeResolvedPlayback? = withContext(Dispatchers.IO) {
        var audioFallback: TubeResolvedPlayback? = null
        for (spec in playerClients) {
            val resolved = runCatching { requestPlayer(video, spec) }.getOrNull() ?: continue
            if (resolved.bestVideoStream != null) {
                return@withContext resolved
            }
            if (audioFallback == null && resolved.audioStream != null) {
                audioFallback = resolved
            }
        }
        audioFallback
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
                    spec.clientScreen?.let { put("clientScreen", it) }
                    put("utcOffsetMinutes", 0)
                }
                if (spec.embedUrl != null) {
                    putJsonObject("thirdParty") {
                        put("embedUrl", spec.embedUrl)
                    }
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

        streamOkHttpClient.newCall(req).execute().use { resp ->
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
            val adaptiveVideos = mutableListOf<TubeQualityStream>()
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
                    userAgent = spec.userAgent,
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
                when {
                    mime.startsWith("video/") -> {
                        val height = obj["height"]?.jsonPrimitive?.intOrNull ?: return@forEach
                        val qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull ?: "${height}p"
                        adaptiveVideos += TubeQualityStream(
                            qualityLabel = qualityLabel,
                            height = height,
                            url = url,
                            mimeType = mime,
                            userAgent = spec.userAgent,
                            isHls = false,
                            isMuxed = false,
                            audioOnly = false,
                            bitrate = bitrate
                        )
                    }
                    mime.startsWith("audio/") -> {
                        audioList += TubeQualityStream(
                            qualityLabel = "Audio",
                            height = 0,
                            url = url,
                            mimeType = mime,
                            userAgent = spec.userAgent,
                            isHls = false,
                            isMuxed = false,
                            audioOnly = true,
                            bitrate = bitrate
                        )
                    }
                }
            }

            val sortedMuxed = muxed.distinctBy { it.qualityLabel }.sortedByDescending { it.height }
            val sortedAdaptive = adaptiveVideos
                .sortedWith(
                    compareByDescending<TubeQualityStream> { it.height }
                        .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) && it.mimeType.contains("avc1", ignoreCase = true) }
                        .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                        .thenByDescending { it.bitrate }
                )
                .distinctBy { "${it.height}p" }
            val bestAudio = audioList.maxByOrNull {
                val mp4Bonus = if (it.mimeType.contains("mp4a")) 2_000_000 else if (it.mimeType.contains("webm")) 1_000_000 else 0
                mp4Bonus + it.bitrate
            }

            if (sortedMuxed.isEmpty() && sortedAdaptive.isEmpty() && hlsUrl.isNullOrBlank() && bestAudio == null) {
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
                clientUserAgent = spec.userAgent,
                hlsUrl = hlsUrl,
                muxedStreams = sortedMuxed,
                adaptiveVideoStreams = sortedAdaptive,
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
                    put("params", "EgIYAQ==") // Short duration filter (<4 min)
                }
            }
            val req = Request.Builder()
                .url("$YT_API/search?prettyPrint=false")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .header("User-Agent", WEB_UA)
                .header("Origin", "https://www.youtube.com")
                .build()
            streamOkHttpClient.newCall(req).execute().use { resp ->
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

    private fun findCommentsContinuation(elem: JsonElement): String? {
        when (elem) {
            is JsonArray -> elem.forEach { child ->
                findCommentsContinuation(child)?.let { return it }
            }
            is JsonObject -> {
                val section = elem["itemSectionRenderer"]?.jsonObject
                if (section != null) {
                    val id = section["sectionIdentifier"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (id.contains("comment", ignoreCase = true)) {
                        findContinuationToken(section)?.let { return it }
                    }
                }
                val panel = elem["engagementPanelSectionListRenderer"]?.jsonObject
                if (panel != null) {
                    val id = panel["panelIdentifier"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (id.contains("comment", ignoreCase = true)) {
                        findContinuationToken(panel)?.let { return it }
                    }
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) {
                        findCommentsContinuation(child)?.let { return it }
                    }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun findContinuationToken(elem: JsonElement): String? {
        when (elem) {
            is JsonArray -> elem.forEach { child ->
                findContinuationToken(child)?.let { return it }
            }
            is JsonObject -> {
                elem["continuationCommand"]?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }?.let { return it }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) {
                        findContinuationToken(child)?.let { return it }
                    }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun collectComments(elem: JsonElement, out: MutableList<TubeCommentItem>) {
        when (elem) {
            is JsonArray -> elem.forEach { collectComments(it, out) }
            is JsonObject -> {
                // Newer YouTube entity payload format
                elem["commentEntityPayload"]?.jsonObject?.let { payload ->
                    val props = payload["properties"]?.jsonObject
                    val authorObj = payload["author"]?.jsonObject
                    val toolbar = payload["toolbar"]?.jsonObject
                    val text = props?.get("content")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val author = authorObj?.get("displayName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (text.isNotBlank() && author.isNotBlank()) {
                        out += TubeCommentItem(
                            author = author,
                            avatarUrl = authorObj?.get("avatarThumbnailUrl")?.jsonPrimitive?.contentOrNull,
                            timeLabel = props?.get("publishedTime")?.jsonPrimitive?.contentOrNull.orEmpty(),
                            text = text,
                            likeLabel = toolbar?.get("likeCountNotliked")?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                    }
                }
                // Classic commentRenderer format
                elem["commentRenderer"]?.jsonObject?.let { cr ->
                    val author = readText(cr["authorText"])
                    val text = readText(cr["contentText"])
                    if (text.isNotBlank() && author.isNotBlank()) {
                        val avatar = cr["authorThumbnail"]?.jsonObject
                            ?.get("thumbnails")?.jsonArray
                            ?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                        out += TubeCommentItem(
                            author = author,
                            avatarUrl = avatar?.let { normalizeThumb(it) },
                            timeLabel = readText(cr["publishedTimeText"]),
                            text = text,
                            likeLabel = readText(cr["voteCount"])
                        )
                    }
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) {
                        collectComments(child, out)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun collectVideos(elem: JsonElement, out: MutableMap<String, TubeVideo>, forceShort: Boolean) {
        when (elem) {
            is JsonArray -> elem.forEach { collectVideos(it, out, forceShort) }
            is JsonObject -> {
                elem["videoRenderer"]?.jsonObject?.let {
                    parseVideoRenderer(it, forceShort)?.let { v -> out.putIfAbsent(v.id, v) }
                }
                elem["compactVideoRenderer"]?.jsonObject?.let {
                    parseVideoRenderer(it, forceShort)?.let { v -> out.putIfAbsent(v.id, v) }
                }
                elem["reelItemRenderer"]?.jsonObject?.let {
                    parseReelRenderer(it)?.let { v -> out.putIfAbsent(v.id, v) }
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
            channelAvatarUrl = avatar?.let { normalizeThumb(it) },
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
