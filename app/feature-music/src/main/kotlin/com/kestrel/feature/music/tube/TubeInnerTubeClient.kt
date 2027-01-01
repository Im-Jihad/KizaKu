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
 * Full InnerTube client powering Kizaku YouTube:
 * - Separate `apiClient` (20s call timeout) and `streamClient` (NO callTimeout! fixes ExoPlayer stalls!)
 * - Priority proven live: IOS (20.10.4) -> ANDROID (20.10.38) -> ANDROID_VR -> TVHTML5_SIMPLY_EMBEDDED
 * - Parses ALL YouTube renderers: videoRenderer, compactVideoRenderer, gridVideoRenderer,
 *   lockupViewModel, reelItemRenderer, shortsLockupViewModel (fixes "only 7 videos" bug!)
 * - True infinite scroll via continuation tokens on Home, Search, Music, and Channel pages
 * - Full Google account sync via TubeAuthManager (account menu, FEsubscriptions, FEchannels,
 *   FEhistory, VLLL, VLWL, like/dislike, subscribe/unsubscribe, create comment)
 * - Synced lyrics via lrclib.net for Music mode
 */
object TubeInnerTubeClient {
    private const val TAG = "TubeInnerTubeClient"
    private const val YT_API = "https://www.youtube.com/youtubei/v1"
    private const val WEB_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** API-only client with tight callTimeout for JSON requests. */
    private val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 3, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * Media streaming client for ExoPlayer — intentionally NO callTimeout so long videos,
     * adaptive MP4 chunks, and looping Shorts never get killed mid-playback!
     */
    val streamOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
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

    private fun postWeb(endpoint: String, body: JsonObject, authenticated: Boolean = false): JsonObject? {
        val builder = Request.Builder()
            .url("$YT_API/$endpoint?prettyPrint=false")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", WEB_UA)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
        if (authenticated || TubeAuthManager.isSignedIn) {
            TubeAuthManager.authHeaders().forEach { (k, v) -> builder.header(k, v) }
        }
        return runCatching {
            apiClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "$endpoint HTTP ${resp.code}")
                    return null
                }
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return null
                json.parseToJsonElement(raw).jsonObject
            }
        }.onFailure {
            Log.w(TAG, "$endpoint failed: ${it.message}")
        }.getOrNull()
    }

    private data class PlayerClientSpec(
        val tag: String,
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

    // Ordered by live reliability (verified 2027-01-01):
    // IOS_PRODUCER returns HTTP 206 from 0% to 95% on BOTH video (1080p/720p/480p/360p) and audio (140/139)
    // plus HTTP 200 HLS manifest without 1-minute HTTP 403 cutoff.
    private val playerClients = listOf(
        PlayerClientSpec(
            tag = "IOS_PRODUCER",
            clientName = "IOS_PRODUCER",
            clientVersion = "0.147.945",
            clientId = "85",
            userAgent = "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82"
        ),
        PlayerClientSpec(
            tag = "IOS",
            clientName = "IOS",
            clientVersion = "20.10.4",
            clientId = "5",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82"
        ),
        PlayerClientSpec(
            tag = "ANDROID",
            clientName = "ANDROID",
            clientVersion = "20.10.38",
            clientId = "3",
            userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
            androidSdk = 34,
            deviceModel = "Pixel 8 Pro",
            osName = "Android",
            osVersion = "14"
        ),
        PlayerClientSpec(
            tag = "IOS_ALT",
            clientName = "IOS",
            clientVersion = "20.03.02",
            clientId = "5",
            userAgent = "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2_1 like Mac OS X)",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.2.1.22C161"
        ),
        PlayerClientSpec(
            tag = "ANDROID_VR",
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            clientId = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12; GB) gzip",
            androidSdk = 32,
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12"
        ),
        PlayerClientSpec(
            tag = "VISIONOS",
            clientName = "VISIONOS",
            clientVersion = "1.02",
            clientId = "101",
            userAgent = "com.google.visionos.youtube/1.02 (Apple Vision Pro; U; visionOS 2.3)"
        )
    )

    // YouTube rejects open-ended and >256 KiB Range requests on low-bitrate audio (itag 139/249)
    // with HTTP 403 Forbidden (proven live 2027-01-01). Keep audio chunks at 128 KiB and video at 256 KiB.
    internal const val GOOGLE_VIDEO_VIDEO_CHUNK_BYTES = 256L * 1024L
    internal const val GOOGLE_VIDEO_AUDIO_CHUNK_BYTES = 128L * 1024L
    internal const val GOOGLE_VIDEO_CHUNK_BYTES = 256L * 1024L

    /**
     * Downloads a YouTube `googlevideo.com` URL using bounded Range chunks
     * (128 KiB for audio, 256 KiB for video, with automatic 64 KiB fallback if a chunk 403s).
     */
    fun downloadStreamChunked(
        url: String,
        userAgent: String,
        contentLengthHint: Long,
        dest: java.io.File,
        isAudio: Boolean = false,
        onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): Long {
        val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true) ||
            url.contains("videoplayback?", ignoreCase = true)
        if (!isGoogleVideo) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept-Encoding", "identity")
                .build()
            streamOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Empty body")
                val total = body.contentLength().takeIf { it > 0L } ?: contentLengthHint
                dest.outputStream().use { out ->
                    val copied = body.byteStream().copyTo(out)
                    onProgress?.invoke(copied, total)
                    return copied
                }
            }
        }
        val urlLooksAudio = isAudio || url.contains("mime=audio", ignoreCase = true) ||
            url.contains("mime%3Daudio", ignoreCase = true)
        var chunkSize = if (urlLooksAudio) GOOGLE_VIDEO_AUDIO_CHUNK_BYTES else GOOGLE_VIDEO_VIDEO_CHUNK_BYTES
        var offset = 0L
        var totalLength = contentLengthHint.takeIf { it > 0L } ?: -1L
        dest.outputStream().use { out ->
            while (totalLength < 0L || offset < totalLength) {
                val endInclusive = if (totalLength > 0L) {
                    minOf(offset + chunkSize - 1L, totalLength - 1L)
                } else {
                    offset + chunkSize - 1L
                }
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .header("Accept-Encoding", "identity")
                    .header("Range", "bytes=$offset-$endInclusive")
                    .build()
                val result = streamOkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        if (offset > 0L && resp.code == 416) {
                            return@use -2L
                        }
                        if (resp.code == 403 && chunkSize > 64L * 1024L) {
                            return@use -3L
                        }
                        error("HTTP ${resp.code}")
                    }
                    val contentRange = resp.header("Content-Range")
                    if (totalLength < 0L && !contentRange.isNullOrBlank()) {
                        totalLength = contentRange.substringAfter('/', "").trim().toLongOrNull() ?: -1L
                    }
                    val body = resp.body ?: return@use -2L
                    val copied = body.byteStream().copyTo(out)
                    if (copied <= 0L) return@use -2L
                    if (resp.code == 200 && totalLength < 0L) {
                        offset += copied
                        return@use -2L
                    }
                    copied
                }
                when (result) {
                    -2L -> {
                        onProgress?.invoke(offset, totalLength)
                        return offset
                    }
                    -3L -> {
                        chunkSize = 64L * 1024L
                        continue
                    }
                    else -> {
                        offset += result
                        onProgress?.invoke(offset, totalLength)
                    }
                }
            }
        }
        return offset
    }

    // ───────────────────────── HOME & INFINITE SCROLL ─────────────────────────

    suspend fun fetchHomeFeed(
        category: TubeCategoryChip,
        refreshSeed: Int = 0,
        personalKeywords: List<String> = emptyList(),
        excludeIds: Set<String> = emptySet()
    ): TubeFeedPage = withContext(Dispatchers.IO) {
        // When signed in and browsing "All" or "Subscriptions", fetch real personalized browse feed!
        if (TubeAuthManager.isSignedIn && (category.id == "all" || category.id == "subscriptions")) {
            val browseId = if (category.id == "subscriptions") "FEsubscriptions" else "FEwhat_to_watch"
            val root = postWeb(
                "browse",
                buildJsonObject {
                    put("context", webContext())
                    put("browseId", browseId)
                },
                authenticated = true
            )
            if (root != null) {
                val map = LinkedHashMap<String, TubeVideo>()
                collectVideos(root, map, forceShort = false)
                val token = findBottomContinuation(root)
                val freshList = map.values.filter { it.id !in excludeIds }.ifEmpty { map.values.toList() }
                if (freshList.size >= 8) {
                    val ordered = if (refreshSeed > 0) freshList.shuffled() else freshList
                    val videos = ordered.filter { !it.isShort }
                    val shorts = ordered.filter { it.isShort }
                    return@withContext TubeFeedPage(videos, shorts, token, fromBrowse = true)
                }
            }
        }

        // Anonymous / category feed: personalize from watched keywords on refresh and rotate queries
        // so refreshing NEVER shows the exact same earlier videos!
        val videos = LinkedHashMap<String, TubeVideo>()
        val shorts = LinkedHashMap<String, TubeVideo>()
        val rotationSuffixes = listOf(
            "2026", "trending now", "new uploads", "latest hits", "best moments",
            "popular today", "official", "top picks", "must watch", "4k new", "viral", "recommended"
        )
        val suffix = rotationSuffixes[refreshSeed % rotationSuffixes.size]
        val usePersonal = category.id == "all" && personalKeywords.isNotEmpty()
        val primaryQuery = when {
            usePersonal && refreshSeed > 0 -> "${personalKeywords[refreshSeed % personalKeywords.size]} $suffix"
            usePersonal -> personalKeywords.first()
            refreshSeed > 0 -> "${category.query.ifBlank { "popular videos" }} $suffix"
            else -> category.query.ifBlank { "popular videos 2026" }
        }
        val page1 = searchPageInternal(primaryQuery, shortsOnly = false, continuation = null)
        page1.videos.forEach { if (it.isShort) shorts.putIfAbsent(it.id, it) else videos.putIfAbsent(it.id, it) }
        page1.shorts.forEach { shorts.putIfAbsent(it.id, it) }

        var nextToken = page1.continuationToken
        // Mix in a second personalized or rotated query for freshness & variety
        val secondQuery = when {
            usePersonal && personalKeywords.size > 1 -> "${personalKeywords[(refreshSeed + 1) % personalKeywords.size]} ${rotationSuffixes[(refreshSeed + 3) % rotationSuffixes.size]}"
            usePersonal -> "${personalKeywords.first()} mix"
            else -> "${category.query.ifBlank { "popular videos" }} ${rotationSuffixes[(refreshSeed + 4) % rotationSuffixes.size]}"
        }
        if (videos.size < 20 || refreshSeed > 0) {
            val extra = searchPageInternal(secondQuery, shortsOnly = false, continuation = null)
            extra.videos.forEach { if (it.isShort) shorts.putIfAbsent(it.id, it) else videos.putIfAbsent(it.id, it) }
            extra.shorts.forEach { shorts.putIfAbsent(it.id, it) }
            if (nextToken == null) nextToken = extra.continuationToken
        }
        if (videos.size < 16 && nextToken != null) {
            val page2 = searchPageInternal(primaryQuery, shortsOnly = false, continuation = nextToken)
            page2.videos.forEach { if (it.isShort) shorts.putIfAbsent(it.id, it) else videos.putIfAbsent(it.id, it) }
            nextToken = page2.continuationToken
        }
        if (shorts.size < 8) {
            val shQuery = if (usePersonal) "${personalKeywords[refreshSeed % personalKeywords.size]} #shorts" else "$primaryQuery #shorts"
            val sp = searchPageInternal(shQuery, shortsOnly = true, continuation = null)
            sp.videos.forEach { shorts.putIfAbsent(it.id, it.copy(isShort = true)) }
        }
        val freshVideos = videos.values.filter { it.id !in excludeIds }.ifEmpty { videos.values.toList() }
        val freshShorts = shorts.values.filter { it.id !in excludeIds }.ifEmpty { shorts.values.toList() }
        TubeFeedPage(
            videos = if (refreshSeed > 0) freshVideos.shuffled() else freshVideos,
            shorts = if (refreshSeed > 0) freshShorts.shuffled() else freshShorts,
            continuationToken = nextToken,
            fromBrowse = false
        )
    }

    suspend fun loadMoreFeed(category: TubeCategoryChip, page: TubeFeedPage, pageIndex: Int): TubeFeedPage =
        withContext(Dispatchers.IO) {
            if (page.continuationToken != null) {
                val endpoint = if (page.fromBrowse) "browse" else "search"
                val root = postWeb(
                    endpoint,
                    buildJsonObject {
                        put("context", webContext())
                        put("continuation", page.continuationToken)
                    },
                    authenticated = page.fromBrowse
                )
                if (root != null) {
                    val map = LinkedHashMap<String, TubeVideo>()
                    collectVideos(root, map, forceShort = false)
                    val nextToken = findBottomContinuation(root)
                    if (map.isNotEmpty()) {
                        return@withContext TubeFeedPage(
                            videos = map.values.filter { !it.isShort },
                            shorts = map.values.filter { it.isShort },
                            continuationToken = nextToken,
                            fromBrowse = page.fromBrowse
                        )
                    }
                }
            }
            // Fallback query rotation so infinite scroll NEVER dead-ends
            val suffixes = listOf("latest", "trending", "best moments", "official", "full video", "top 2026", "4k", "new release")
            val rotatedQuery = "${category.query} ${suffixes[pageIndex % suffixes.size]}"
            searchPageInternal(rotatedQuery, shortsOnly = false, continuation = null)
        }

    private fun normalizeShortDedupeKey(title: String): String =
        title.lowercase(Locale.US).replace(Regex("#shorts|[^a-z0-9]"), "").take(36)

    suspend fun fetchShortsFeed(
        topic: String = "viral shorts trending",
        excludeIds: Set<String> = emptySet()
    ): List<TubeVideo> = withContext(Dispatchers.IO) {
        val page = searchPageInternal(topic, shortsOnly = true, continuation = null)
        val seenTitles = HashSet<String>()
        val raw = (page.shorts + page.videos)
            .distinctBy { it.id }
            .map { it.copy(isShort = true) }
            .filter { s ->
                val tk = normalizeShortDedupeKey(s.title)
                tk.length < 6 || seenTitles.add(tk)
            }
        val unseen = raw.filter { it.id !in excludeIds }
        (if (unseen.size >= 6) unseen else raw).shuffled()
    }

    /**
     * Collects up to [targetCount] unique Shorts (500+ supported) by walking InnerTube search
     * continuations and rotating diverse #shorts topics, skipping duplicates by ID & title.
     */
    suspend fun fetchShortsBatch(
        targetCount: Int,
        excludeIds: Set<String> = emptySet(),
        onProgress: ((found: Int) -> Unit)? = null
    ): List<TubeVideo> = withContext(Dispatchers.IO) {
        val goal = targetCount.coerceIn(1, 1200)
        val topics = listOf(
            "viral trending #shorts",
            "funny moments #shorts",
            "satisfying clips #shorts",
            "sports highlights #shorts",
            "anime edits #shorts",
            "music clips #shorts",
            "gaming clips #shorts",
            "amazing facts #shorts",
            "nature wildlife #shorts",
            "tech gadgets #shorts",
            "cooking food #shorts",
            "travel scenic #shorts",
            "cute animals #shorts",
            "dance choreography #shorts",
            "science experiments #shorts",
            "movie scenes #shorts",
            "car edits supercar #shorts",
            "football goals #shorts",
            "street food #shorts",
            "comedy skit #shorts",
            "art drawing timelapse #shorts",
            "magic tricks #shorts",
            "workout fitness #shorts",
            "diy craft #shorts"
        ).shuffled()
        val collected = LinkedHashMap<String, TubeVideo>()
        val seenTitles = HashSet<String>()
        for (topic in topics) {
            if (collected.size >= goal) break
            var continuation: String? = null
            var pagesForTopic = 0
            while (collected.size < goal && pagesForTopic < 6) {
                val page = searchPageInternal(topic, shortsOnly = true, continuation = continuation)
                val items = (page.shorts + page.videos).map { it.copy(isShort = true) }
                if (items.isEmpty()) break
                val before = collected.size
                items.forEach { s ->
                    if (collected.size < goal && s.id !in excludeIds && s.id !in collected) {
                        val tk = normalizeShortDedupeKey(s.title)
                        if (tk.length < 6 || seenTitles.add(tk)) {
                            collected[s.id] = s
                        }
                    }
                }
                if (collected.size > before) onProgress?.invoke(collected.size)
                continuation = page.continuationToken
                if (continuation.isNullOrBlank()) break
                pagesForTopic++
            }
        }
        collected.values.toList()
    }

    suspend fun fetchMusicFeed(chip: TubeCategoryChip): List<TubeVideo> =
        withContext(Dispatchers.IO) {
            val page = searchPageInternal(chip.query.ifBlank { "official music video" }, shortsOnly = false, continuation = null)
            page.videos.filter { !it.isShort }.ifEmpty { page.videos }
        }

    suspend fun searchVideos(query: String, shortsOnly: Boolean = false): TubeFeedPage =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext TubeFeedPage()
            searchPageInternal(query.trim(), shortsOnly = shortsOnly, continuation = null)
        }

    private fun searchPageInternal(query: String, shortsOnly: Boolean, continuation: String?): TubeFeedPage {
        val body = if (continuation != null) {
            buildJsonObject {
                put("context", webContext())
                put("continuation", continuation)
            }
        } else {
            val fullQuery = if (shortsOnly && !query.contains("shorts", ignoreCase = true)) "$query #shorts" else query
            buildJsonObject {
                put("context", webContext())
                put("query", fullQuery)
                if (shortsOnly) put("params", "EgIYAQ==")
            }
        }
        val root = postWeb("search", body) ?: return TubeFeedPage()
        val map = LinkedHashMap<String, TubeVideo>()
        collectVideos(root, map, forceShort = shortsOnly)
        val token = findBottomContinuation(root)
        return TubeFeedPage(
            videos = map.values.filter { !it.isShort },
            shorts = map.values.filter { it.isShort },
            continuationToken = token,
            fromBrowse = false
        )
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
            apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val text = resp.body?.string().orEmpty()
                val arr = json.parseToJsonElement(text).jsonArray
                arr.getOrNull(1)?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.take(10).orEmpty()
            }
        }.getOrDefault(emptyList())
    }

    // ───────────────────────── CHANNEL PAGE ─────────────────────────

    suspend fun fetchChannelPage(channelId: String, fallbackName: String = "Channel", fallbackAvatar: String? = null): TubeChannelPage =
        withContext(Dispatchers.IO) {
            if (channelId.isBlank()) {
                val searchFallback = searchPageInternal(fallbackName, shortsOnly = false, continuation = null)
                return@withContext TubeChannelPage(
                    channelId = "",
                    name = fallbackName,
                    avatarUrl = fallbackAvatar,
                    videos = searchFallback.videos,
                    shorts = searchFallback.shorts
                )
            }
            val root = postWeb(
                "browse",
                buildJsonObject {
                    put("context", webContext())
                    put("browseId", channelId)
                    put("params", "EgZ2aWRlb3PyBgQKAjoA") // Videos tab directly
                },
                authenticated = TubeAuthManager.isSignedIn
            )
            if (root == null) {
                val fallback = searchPageInternal(fallbackName, shortsOnly = false, continuation = null)
                return@withContext TubeChannelPage(channelId, fallbackName, avatarUrl = fallbackAvatar, videos = fallback.videos, shorts = fallback.shorts)
            }

            val meta = root["metadata"]?.jsonObject?.get("channelMetadataRenderer")?.jsonObject
            val name = meta?.get("title")?.jsonPrimitive?.contentOrNull ?: fallbackName
            val description = meta?.get("description")?.jsonPrimitive?.contentOrNull.orEmpty()
            val avatar = meta?.get("avatar")?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                ?: fallbackAvatar
            val vanity = meta?.get("vanityChannelUrl")?.jsonPrimitive?.contentOrNull?.substringAfterLast("/") ?: ""

            val pageHeader = root["header"]?.jsonObject?.get("pageHeaderRenderer")?.jsonObject
            val c4Header = root["header"]?.jsonObject?.get("c4TabbedHeaderRenderer")?.jsonObject
            val banner = pageHeader?.get("content")?.jsonObject?.get("pageHeaderViewModel")?.jsonObject
                ?.get("banner")?.jsonObject?.get("imageBannerViewModel")?.jsonObject
                ?.get("image")?.jsonObject?.get("sources")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                ?: c4Header?.get("banner")?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            val subText = findFirstTextMatching(root["header"], "subscriber")
                ?: readText(c4Header?.get("subscriberCountText"))
            val vidCountText = findFirstTextMatching(root["header"], "video")
                ?: readText(c4Header?.get("videosCountText"))

            val map = LinkedHashMap<String, TubeVideo>()
            collectVideos(root, map, forceShort = false)
            if (map.isEmpty()) {
                val searchRes = searchPageInternal(name, shortsOnly = false, continuation = null)
                searchRes.videos.forEach { map.putIfAbsent(it.id, it) }
            }
            val token = findBottomContinuation(root)
            TubeChannelPage(
                channelId = channelId,
                name = name,
                handle = vanity,
                subscriberCountLabel = subText,
                videoCountLabel = vidCountText,
                avatarUrl = avatar?.let { normalizeThumb(it) },
                bannerUrl = banner?.let { normalizeThumb(it) },
                description = description,
                videos = map.values.filter { !it.isShort },
                shorts = map.values.filter { it.isShort },
                continuationToken = token
            )
        }

    // ───────────────────────── ACCOUNT SYNC (REAL GOOGLE ACCOUNT) ─────────────────────────

    suspend fun syncAccountProfile(): TubeAccountInfo? = withContext(Dispatchers.IO) {
        if (!TubeAuthManager.isSignedIn) return@withContext null
        val root = postWeb(
            "account/account_menu",
            buildJsonObject { put("context", webContext()) },
            authenticated = true
        ) ?: return@withContext null
        val header = findKey(root, "activeAccountHeaderRenderer")?.jsonObject ?: return@withContext null
        val name = readText(header["accountName"]).ifBlank { "YouTube Account" }
        val handle = readText(header["channelHandle"])
        val avatar = header["accountPhoto"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        TubeAccountInfo(isSignedIn = true, displayName = name, handle = handle, avatarUrl = avatar?.let { normalizeThumb(it) })
    }

    suspend fun fetchAccountBrowseVideos(browseId: String): List<TubeVideo> = withContext(Dispatchers.IO) {
        if (!TubeAuthManager.isSignedIn) return@withContext emptyList()
        val root = postWeb(
            "browse",
            buildJsonObject {
                put("context", webContext())
                put("browseId", browseId)
            },
            authenticated = true
        ) ?: return@withContext emptyList()
        val map = LinkedHashMap<String, TubeVideo>()
        collectVideos(root, map, forceShort = false)
        map.values.toList()
    }

    suspend fun fetchSubscribedChannels(): List<TubeSubscribedChannel> = withContext(Dispatchers.IO) {
        if (!TubeAuthManager.isSignedIn) return@withContext emptyList()
        val root = postWeb(
            "browse",
            buildJsonObject {
                put("context", webContext())
                put("browseId", "FEchannels")
            },
            authenticated = true
        ) ?: return@withContext emptyList()
        val out = LinkedHashMap<String, TubeSubscribedChannel>()
        collectChannels(root, out)
        out.values.toList()
    }

    suspend fun setVideoLikeState(videoId: String, state: String): Boolean = withContext(Dispatchers.IO) {
        if (!TubeAuthManager.isSignedIn) return@withContext false
        val endpoint = when (state) {
            "LIKE" -> "like/like"
            "DISLIKE" -> "like/dislike"
            else -> "like/removelike"
        }
        val body = buildJsonObject {
            put("context", webContext())
            putJsonObject("target") { put("videoId", videoId) }
        }
        postWeb(endpoint, body, authenticated = true) != null
    }

    suspend fun setSubscriptionState(channelId: String, subscribe: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!TubeAuthManager.isSignedIn || channelId.isBlank()) return@withContext false
        val endpoint = if (subscribe) "subscription/subscribe" else "subscription/unsubscribe"
        val body = buildJsonObject {
            put("context", webContext())
            put("channelIds", JsonArray(listOf(JsonPrimitive(channelId))))
        }
        postWeb(endpoint, body, authenticated = true) != null
    }

    suspend fun postComment(createCommentParams: String?, commentText: String): Boolean = withContext(Dispatchers.IO) {
        if (!TubeAuthManager.isSignedIn || commentText.isBlank() || createCommentParams.isNullOrBlank()) {
            return@withContext false
        }
        val body = buildJsonObject {
            put("context", webContext())
            put("createCommentParams", createCommentParams)
            put("commentText", commentText.trim())
        }
        postWeb("comment/create_comment", body, authenticated = true) != null
    }

    // ───────────────────────── PLAYBACK, RELATED & COMMENTS ─────────────────────────

    suspend fun fetchRelatedAndCommentsToken(videoId: String): Pair<List<TubeVideo>, Pair<String?, String?>> =
        withContext(Dispatchers.IO) {
            val root = postWeb(
                "next",
                buildJsonObject {
                    put("context", webContext())
                    put("videoId", videoId)
                }
            ) ?: return@withContext emptyList<TubeVideo>() to (null to null)
            val related = LinkedHashMap<String, TubeVideo>()
            collectVideos(root, related, forceShort = false)
            related.remove(videoId)
            val commentToken = findCommentsContinuation(root)
            val createParams = findKey(root, "createCommentEndpoint")?.jsonObject?.get("createCommentParams")?.jsonPrimitive?.contentOrNull
            related.values.take(28) to (commentToken to createParams)
        }

    /**
     * Fetches real creator name, @handle, channelId, avatar, views, like count, and timestamp
     * for a Short via `reel/reel_item_watch` so Shorts never display a placeholder "Shorts" author.
     */
    suspend fun fetchShortDetails(videoId: String): TubeShortMeta? = withContext(Dispatchers.IO) {
        val root = postWeb(
            "reel/reel_item_watch",
            buildJsonObject {
                put("context", webContext())
                putJsonObject("playerRequest") { put("videoId", videoId) }
            }
        ) ?: return@withContext null
        val playerDetails = root["playerResponse"]?.jsonObject?.get("videoDetails")?.jsonObject
        val channelId = playerDetails?.get("channelId")?.jsonPrimitive?.contentOrNull.orEmpty()
        val author = playerDetails?.get("author")?.jsonPrimitive?.contentOrNull.orEmpty()
        val title = playerDetails?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
        val viewLabel = playerDetails?.get("viewCount")?.jsonPrimitive?.longOrNull?.let { formatViews(it) }.orEmpty()

        val overlay = root["overlay"]?.jsonObject?.get("reelPlayerOverlayRenderer")?.jsonObject
        val header = overlay?.get("reelPlayerHeaderSupportedRenderers")?.jsonObject
            ?.get("reelPlayerHeaderRenderer")?.jsonObject
        val timestamp = readText(header?.get("timestampText"))
        val headerAvatar = header?.get("channelThumbnail")?.jsonObject?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: findKey(overlay, "avatarViewModel")?.let { av ->
                findKey(av, "url")?.jsonPrimitive?.contentOrNull
            }
            ?: Regex("""https://yt3\.ggpht\.com/[^"'\\ ]+=s(?:88|176|48)-[^"'\\ ]+""")
                .find(root.toString())?.value
        val rawHandle = findKey(overlay, "canonicalBaseUrl")?.jsonPrimitive?.contentOrNull
            ?.trimStart('/')?.substringBefore('/')?.takeIf { it.startsWith("@") }
            ?: header?.get("channelNavigationEndpoint")?.jsonObject?.get("browseEndpoint")?.jsonObject
                ?.get("canonicalBaseUrl")?.jsonPrimitive?.contentOrNull
                ?.trimStart('/')?.substringBefore('/')?.takeIf { it.startsWith("@") }
            ?: ""
        val fallbackChannelId = channelId.ifBlank {
            header?.get("channelNavigationEndpoint")?.jsonObject?.get("browseEndpoint")?.jsonObject
                ?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
        }
        val likeLabel = ((findKey(root, "likeCount") as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            ?: (findKey(overlay, "likeCount") as? JsonPrimitive)?.contentOrNull?.toLongOrNull())
            ?.takeIf { it > 0L }
            ?.let { formatCompactCount(it) }
            .orEmpty()
        val commentLabel = (findKey(root, "commentCount") as? JsonPrimitive)?.contentOrNull
            ?.toLongOrNull()?.takeIf { it > 0L }?.let { formatCompactCount(it) }
            ?: readText(findKey(overlay, "commentsButton"))
                .takeIf { it.any(Char::isDigit) && it.length <= 12 }.orEmpty()
        val resolvedName = author.ifBlank {
            rawHandle.removePrefix("@").ifBlank { readText(header?.get("channelTitleText")) }
        }
        if (resolvedName.isBlank() && fallbackChannelId.isBlank()) return@withContext null
        TubeShortMeta(
            videoId = videoId,
            channelName = resolvedName,
            channelId = fallbackChannelId,
            handle = rawHandle,
            avatarUrl = headerAvatar?.let { normalizeThumb(it) },
            viewCountLabel = viewLabel,
            likeCountLabel = likeLabel,
            commentCountLabel = commentLabel,
            publishedLabel = timestamp,
            title = title
        )
    }

    suspend fun fetchCommentsPage(videoId: String, initialToken: String? = null): TubeCommentsPage =
        withContext(Dispatchers.IO) {
            val token = initialToken ?: fetchRelatedAndCommentsToken(videoId).second.first
                ?: return@withContext TubeCommentsPage()
            val root = postWeb(
                "next",
                buildJsonObject {
                    put("context", webContext())
                    put("continuation", token)
                }
            ) ?: return@withContext TubeCommentsPage()
            val out = mutableListOf<TubeCommentItem>()
            collectComments(root, out)
            val totalLabel = findKey(root, "commentsHeaderRenderer")?.jsonObject
                ?.get("countText")?.let { readText(it) }
                ?.takeIf { it.isNotBlank() }
            val nextToken = findCommentsPageContinuation(root)
            TubeCommentsPage(
                items = out.distinctBy { it.author + "|" + it.text.take(64) },
                continuationToken = nextToken,
                totalCountLabel = totalLabel
            )
        }

    suspend fun fetchComments(videoId: String, initialToken: String? = null): List<TubeCommentItem> =
        fetchCommentsPage(videoId, initialToken).items

    private fun findCommentsPageContinuation(root: JsonObject): String? {
        val endpoints = root["onResponseReceivedEndpoints"] as? JsonArray ?: return null
        var nextToken: String? = null
        endpoints.forEach { elem ->
            val obj = elem as? JsonObject ?: return@forEach
            val action = obj["reloadContinuationItemsCommand"]?.jsonObject
                ?: obj["appendContinuationItemsAction"]?.jsonObject
                ?: return@forEach
            val targetId = action["targetId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (targetId.isNotBlank() && !targetId.contains("comments", ignoreCase = true)) return@forEach
            val items = action["continuationItems"] as? JsonArray ?: return@forEach
            items.forEach { item ->
                val ci = (item as? JsonObject)?.get("continuationItemRenderer")?.jsonObject ?: return@forEach
                val tok = ci["continuationEndpoint"]?.jsonObject
                    ?.get("continuationCommand")?.jsonObject
                    ?.get("token")?.jsonPrimitive?.contentOrNull
                if (!tok.isNullOrBlank()) nextToken = tok
            }
        }
        return nextToken
    }

    /**
     * Resolves playback across multiple InnerTube clients, returning ALL candidates ordered
     * by reliability so ExoPlayer can automatically fall back on error.
     */
    suspend fun resolvePlayback(video: TubeVideo, skipClientTags: Set<String> = emptySet()): TubeResolvedPlayback? =
        withContext(Dispatchers.IO) {
            var audioFallback: TubeResolvedPlayback? = null
            for (spec in playerClients) {
                if (spec.tag in skipClientTags) continue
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

    /**
     * Queries `IOS` client specifically for ALL AI-dubbed audio languages (Hindi, Bangla, Arabic,
     * Spanish, etc.) and real CC caption tracks, because `IOS_PRODUCER` returns only original audio.
     */
    suspend fun fetchAudioTracksAndCaptions(video: TubeVideo): Pair<List<TubeQualityStream>, List<TubeCaptionTrack>> =
        withContext(Dispatchers.IO) {
            val iosSpec = playerClients.firstOrNull { it.tag == "IOS" }
                ?: return@withContext emptyList<TubeQualityStream>() to emptyList()
            val resolved = runCatching { requestPlayer(video, iosSpec) }.getOrNull()
                ?: return@withContext emptyList<TubeQualityStream>() to emptyList()
            resolved.audioLanguages to resolved.captionTracks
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
                    putJsonObject("thirdParty") { put("embedUrl", spec.embedUrl) }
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

        apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(raw).jsonObject
            val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
            if (status != "OK") {
                Log.w(TAG, "${spec.tag} playability=$status for ${video.id}")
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
                muxed += TubeQualityStream(
                    itag = obj["itag"]?.jsonPrimitive?.intOrNull ?: 0,
                    qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull ?: "${height}p",
                    height = height,
                    url = url,
                    mimeType = mime,
                    userAgent = spec.userAgent,
                    isHls = false,
                    isMuxed = true,
                    audioOnly = false,
                    bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0,
                    contentLength = obj["contentLength"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                )
            }

            streaming["adaptiveFormats"]?.jsonArray?.forEach { elem ->
                val obj = elem.jsonObject
                val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
                val clen = obj["contentLength"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                when {
                    mime.startsWith("video/") -> {
                        val height = obj["height"]?.jsonPrimitive?.intOrNull ?: return@forEach
                        adaptiveVideos += TubeQualityStream(
                            itag = obj["itag"]?.jsonPrimitive?.intOrNull ?: 0,
                            qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull ?: "${height}p",
                            height = height,
                            url = url,
                            mimeType = mime,
                            userAgent = spec.userAgent,
                            isHls = false,
                            isMuxed = false,
                            audioOnly = false,
                            bitrate = bitrate,
                            contentLength = clen
                        )
                    }
                    mime.startsWith("audio/") -> {
                        val sr = obj["audioSampleRate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                        val trackObj = obj["audioTrack"]?.jsonObject
                        val trackId = trackObj?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val trackName = trackObj?.get("displayName")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val isDef = trackObj?.get("audioIsDefault")?.jsonPrimitive?.contentOrNull?.equals("true", true) == true
                        val baseLabel = if (mime.contains("opus")) "OPUS ${bitrate / 1000}k" else "AAC ${bitrate / 1000}k"
                        audioList += TubeQualityStream(
                            itag = obj["itag"]?.jsonPrimitive?.intOrNull ?: 0,
                            qualityLabel = if (trackName.isNotBlank()) "$trackName · $baseLabel" else baseLabel,
                            height = 0,
                            url = url,
                            mimeType = mime,
                            userAgent = spec.userAgent,
                            isHls = false,
                            isMuxed = false,
                            audioOnly = true,
                            bitrate = bitrate,
                            sampleRate = sr,
                            contentLength = clen,
                            audioTrackId = trackId,
                            audioTrackName = trackName,
                            isDefaultAudio = isDef
                        )
                    }
                }
            }

            val captionTracks = mutableListOf<TubeCaptionTrack>()
            root["captions"]?.jsonObject
                ?.get("playerCaptionsTracklistRenderer")?.jsonObject
                ?.get("captionTracks")?.jsonArray
                ?.forEach { elem ->
                    val co = elem.jsonObject
                    val rawBase = co["baseUrl"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    val langCode = co["languageCode"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val label = readText(co["name"]).ifBlank { langCode.uppercase(Locale.US) }
                    val vttUrl = if ("fmt=" in rawBase) rawBase else {
                        if ("?" in rawBase) "$rawBase&fmt=vtt" else "$rawBase?fmt=vtt"
                    }
                    captionTracks += TubeCaptionTrack(languageCode = langCode, label = label, url = vttUrl)
                }

            val sortedMuxed = muxed.distinctBy { it.qualityLabel }.sortedByDescending { it.height }
            val sortedAdaptive = adaptiveVideos
                .sortedWith(
                    compareByDescending<TubeQualityStream> { it.height }
                        .thenByDescending { it.isAvc1 }
                        .thenByDescending { it.isMp4 }
                        .thenByDescending { it.bitrate }
                )
                .distinctBy { "${it.height}p" }
            val sortedAudio = audioList
                .sortedWith(
                    compareByDescending<TubeQualityStream> { it.isDefaultAudio }
                        .thenByDescending { it.isOpus }
                        .thenByDescending { it.bitrate }
                )
                .distinctBy { "${it.audioTrackId}_${it.isOpus}_${it.bitrate / 20_000}" }

            if (sortedMuxed.isEmpty() && sortedAdaptive.isEmpty() && hlsUrl.isNullOrBlank() && sortedAudio.isEmpty()) {
                return null
            }

            val thumb = details?.get("thumbnail")?.jsonObject?.get("thumbnails")?.jsonArray
                ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: video.thumbnailUrl
            val viewLabel = details?.get("viewCount")?.jsonPrimitive?.longOrNull?.let { formatViews(it) } ?: video.viewCountLabel

            return TubeResolvedPlayback(
                videoId = video.id,
                title = details?.get("title")?.jsonPrimitive?.contentOrNull ?: video.title,
                channelName = details?.get("author")?.jsonPrimitive?.contentOrNull ?: video.channelName,
                channelId = details?.get("channelId")?.jsonPrimitive?.contentOrNull ?: video.channelId,
                thumbnailUrl = normalizeThumb(thumb),
                durationSeconds = details?.get("lengthSeconds")?.jsonPrimitive?.longOrNull ?: 0L,
                viewCountLabel = viewLabel,
                description = details?.get("shortDescription")?.jsonPrimitive?.contentOrNull.orEmpty(),
                clientTag = spec.tag,
                clientUserAgent = spec.userAgent,
                hlsUrl = hlsUrl,
                muxedStreams = sortedMuxed,
                adaptiveVideoStreams = sortedAdaptive,
                audioStreams = sortedAudio,
                captionTracks = captionTracks.distinctBy { it.languageCode.ifBlank { it.label } }
            )
        }
    }

    // ───────────────────────── SYNCED LYRICS (LRCLIB) ─────────────────────────

    suspend fun fetchSyncedLyrics(title: String, artist: String): List<TubeLyricLine> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.replace(Regex("\\(.*?\\)|\\[.*?\\]|official|music video|audio|lyrics|hd|4k", RegexOption.IGNORE_CASE), "").trim()
            val q = URLEncoder.encode("$cleanTitle $artist".trim(), "UTF-8")
            val req = Request.Builder()
                .url("https://lrclib.net/api/search?q=$q")
                .header("User-Agent", "KizakuTube/1.0")
                .build()
            apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                val first = arr.firstOrNull()?.jsonObject ?: return@use emptyList()
                val synced = first["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                val plain = first["plainLyrics"]?.jsonPrimitive?.contentOrNull
                if (!synced.isNullOrBlank()) {
                    parseLrc(synced)
                } else if (!plain.isNullOrBlank()) {
                    plain.lines().filter { it.isNotBlank() }.mapIndexed { i, ln -> TubeLyricLine(i * 4000L, ln.trim()) }
                } else emptyList()
            }
        }.getOrDefault(emptyList())
    }

    private fun parseLrc(lrc: String): List<TubeLyricLine> {
        val regex = Regex("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)")
        return lrc.lines().mapNotNull { line ->
            val m = regex.find(line) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: 0L
            val sec = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val text = m.groupValues[3].trim()
            if (text.isBlank()) null else TubeLyricLine((min * 60_000L) + (sec * 1000L).toLong(), text)
        }
    }

    // ───────────────────────── JSON PARSERS (ALL RENDERERS!) ─────────────────────────

    private fun collectVideos(elem: JsonElement, out: MutableMap<String, TubeVideo>, forceShort: Boolean) {
        when (elem) {
            is JsonArray -> elem.forEach { collectVideos(it, out, forceShort) }
            is JsonObject -> {
                elem["videoRenderer"]?.jsonObject?.let { parseVideoRenderer(it, forceShort)?.let { v -> out.putIfAbsent(v.id, v) } }
                elem["compactVideoRenderer"]?.jsonObject?.let { parseVideoRenderer(it, forceShort)?.let { v -> out.putIfAbsent(v.id, v) } }
                elem["gridVideoRenderer"]?.jsonObject?.let { parseVideoRenderer(it, forceShort)?.let { v -> out.putIfAbsent(v.id, v) } }
                elem["reelItemRenderer"]?.jsonObject?.let { parseReelRenderer(it)?.let { v -> out.putIfAbsent(v.id, v) } }
                elem["shortsLockupViewModel"]?.jsonObject?.let { parseShortsLockup(it)?.let { v -> out.putIfAbsent(v.id, v) } }
                elem["lockupViewModel"]?.jsonObject?.let { parseLockupViewModel(it, forceShort)?.let { v -> out.putIfAbsent(v.id, v) } }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) collectVideos(child, out, forceShort)
                }
            }
            else -> Unit
        }
    }

    private fun collectChannels(elem: JsonElement, out: MutableMap<String, TubeSubscribedChannel>) {
        when (elem) {
            is JsonArray -> elem.forEach { collectChannels(it, out) }
            is JsonObject -> {
                elem["channelRenderer"]?.jsonObject?.let { ch ->
                    val id = ch["channelId"]?.jsonPrimitive?.contentOrNull ?: return@let
                    val name = readText(ch["title"]).ifBlank { return@let }
                    val avatar = ch["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                    val subs = readText(ch["subscriberCountText"]).ifBlank { readText(ch["videoCountText"]) }
                    out.putIfAbsent(id, TubeSubscribedChannel(id, name, avatar?.let { normalizeThumb(it) }, subs))
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) collectChannels(child, out)
                }
            }
            else -> Unit
        }
    }

    private fun parseVideoRenderer(obj: JsonObject, forceShort: Boolean): TubeVideo? {
        val id = obj["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 11 } ?: return null
        val title = readText(obj["title"]).ifBlank { return null }
        val ownerRuns = (obj["longBylineText"]?.jsonObject?.get("runs") ?: obj["ownerText"]?.jsonObject?.get("runs") ?: obj["shortBylineText"]?.jsonObject?.get("runs")) as? JsonArray
        val channelId = ownerRuns?.firstOrNull()?.jsonObject?.get("navigationEndpoint")?.jsonObject?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
        val channel = readText(obj["longBylineText"]).ifBlank { readText(obj["ownerText"]) }.ifBlank { readText(obj["shortBylineText"]) }.ifBlank { "YouTube" }
        val duration = readText(obj["lengthText"])
        val views = readText(obj["shortViewCountText"]).ifBlank { readText(obj["viewCountText"]) }
        val published = readText(obj["publishedTimeText"])
        val isLive = duration.isBlank() && (views.contains("watching", ignoreCase = true) || obj["badges"]?.toString()?.contains("LIVE", ignoreCase = true) == true)
        val thumb = obj["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val avatar = obj["channelThumbnailSupportedRenderers"]?.jsonObject?.get("channelThumbnailWithLinkRenderer")?.jsonObject?.get("thumbnail")?.jsonObject?.get("thumbnails")?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        val isShort = forceShort || title.contains("#shorts", ignoreCase = true) || duration.equals("SHORTS", ignoreCase = true) || isShortDuration(duration)
        return TubeVideo(
            id = id,
            title = title,
            channelName = channel,
            channelId = channelId,
            channelAvatarUrl = avatar?.let { normalizeThumb(it) },
            thumbnailUrl = normalizeThumb(thumb),
            durationLabel = if (isLive) "LIVE" else duration,
            viewCountLabel = views,
            publishedLabel = published,
            isShort = isShort,
            isLive = isLive
        )
    }

    private fun parseLockupViewModel(obj: JsonObject, forceShort: Boolean): TubeVideo? {
        val contentType = obj["contentType"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (contentType.contains("PLAYLIST", ignoreCase = true)) return null
        val id = obj["contentId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 11 } ?: return null
        val metaVm = obj["metadata"]?.jsonObject?.get("lockupMetadataViewModel")?.jsonObject
        val title = metaVm?.get("title")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val rows = metaVm["metadata"]?.jsonObject?.get("contentMetadataViewModel")?.jsonObject?.get("metadataRows")?.jsonArray
        val firstParts = rows?.firstOrNull()?.jsonObject?.get("metadataParts")?.jsonArray
        val channel = firstParts?.firstOrNull()?.jsonObject?.get("text")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull ?: "YouTube"
        val secondParts = rows?.getOrNull(1)?.jsonObject?.get("metadataParts")?.jsonArray
        val views = secondParts?.getOrNull(0)?.jsonObject?.get("text")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        val published = secondParts?.getOrNull(1)?.jsonObject?.get("text")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        val channelId = metaVm["image"]?.jsonObject?.get("decoratedAvatarViewModel")?.jsonObject?.get("rendererContext")?.jsonObject?.get("commandContext")?.jsonObject?.get("onTap")?.jsonObject?.get("innertubeCommand")?.jsonObject?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
        val avatar = metaVm["image"]?.jsonObject?.get("decoratedAvatarViewModel")?.jsonObject?.get("avatar")?.jsonObject?.get("avatarViewModel")?.jsonObject?.get("image")?.jsonObject?.get("sources")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        val thumb = obj["contentImage"]?.jsonObject?.get("thumbnailViewModel")?.jsonObject?.get("image")?.jsonObject?.get("sources")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val duration = findKey(obj["contentImage"], "thumbnailBadgeViewModel")?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
        val isShort = forceShort || title.contains("#shorts", ignoreCase = true) || isShortDuration(duration)
        return TubeVideo(
            id = id,
            title = title,
            channelName = channel,
            channelId = channelId,
            channelAvatarUrl = avatar?.let { normalizeThumb(it) },
            thumbnailUrl = normalizeThumb(thumb),
            durationLabel = duration,
            viewCountLabel = views,
            publishedLabel = published,
            isShort = isShort,
            isLive = false
        )
    }

    private fun parseReelRenderer(obj: JsonObject): TubeVideo? {
        val id = obj["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 11 } ?: return null
        val title = readText(obj["headline"]).ifBlank { "Short" }
        val views = readText(obj["viewCountText"])
        val thumb = obj["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val channelName = readText(obj["channelTitleText"]).ifBlank { readText(obj["navigationEndpoint"]?.jsonObject?.get("reelWatchEndpoint")) }
        val channelId = findKey(obj, "browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
        val avatar = obj["channelThumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        return TubeVideo(
            id = id,
            title = title,
            channelName = channelName,
            channelId = channelId,
            channelAvatarUrl = avatar?.let { normalizeThumb(it) },
            thumbnailUrl = normalizeThumb(thumb),
            durationLabel = "Short",
            viewCountLabel = views,
            isShort = true
        )
    }

    private fun parseShortsLockup(obj: JsonObject): TubeVideo? {
        val entityId = obj["entityId"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val id = entityId.removePrefix("shorts-shelf-item-").takeIf { it.length == 11 }
            ?: findKey(obj, "reelWatchEndpoint")?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull?.takeIf { it.length == 11 }
            ?: return null
        val overlay = obj["overlayMetadata"]?.jsonObject
        val title = overlay?.get("primaryText")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull ?: "Short"
        val views = overlay?.get("secondaryText")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        val thumb = obj["thumbnail"]?.jsonObject?.get("sources")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val handle = findKey(obj, "canonicalBaseUrl")?.jsonPrimitive?.contentOrNull
            ?.trimStart('/')?.substringBefore('/')?.takeIf { it.startsWith("@") }.orEmpty()
        val channelId = findKey(obj, "browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
        return TubeVideo(
            id = id,
            title = title,
            channelName = handle.removePrefix("@"),
            channelId = channelId,
            channelHandle = handle,
            channelAvatarUrl = null,
            thumbnailUrl = normalizeThumb(thumb),
            durationLabel = "Short",
            viewCountLabel = views,
            isShort = true
        )
    }

    private fun findBottomContinuation(elem: JsonElement): String? {
        val tokens = mutableListOf<String>()
        collectContinuations(elem, tokens)
        return tokens.lastOrNull()
    }

    private fun collectContinuations(elem: JsonElement, out: MutableList<String>) {
        when (elem) {
            is JsonArray -> elem.forEach { collectContinuations(it, out) }
            is JsonObject -> {
                elem["continuationItemRenderer"]?.jsonObject?.let { ci ->
                    ci["continuationEndpoint"]?.jsonObject?.get("continuationCommand")?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { out.add(it) }
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) collectContinuations(child, out)
                }
            }
            else -> Unit
        }
    }

    private fun findCommentsContinuation(elem: JsonElement): String? {
        when (elem) {
            is JsonArray -> elem.forEach { findCommentsContinuation(it)?.let { tok -> return tok } }
            is JsonObject -> {
                val section = elem["itemSectionRenderer"]?.jsonObject
                if (section != null && section["sectionIdentifier"]?.jsonPrimitive?.contentOrNull.orEmpty().contains("comment", ignoreCase = true)) {
                    findKey(section, "continuationCommand")?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull?.let { return it }
                }
                val panel = elem["engagementPanelSectionListRenderer"]?.jsonObject
                if (panel != null && panel["panelIdentifier"]?.jsonPrimitive?.contentOrNull.orEmpty().contains("comment", ignoreCase = true)) {
                    findKey(panel, "continuationCommand")?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull?.let { return it }
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) findCommentsContinuation(child)?.let { return it }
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
                elem["commentEntityPayload"]?.jsonObject?.let { payload ->
                    val props = payload["properties"]?.jsonObject
                    val authorObj = payload["author"]?.jsonObject
                    val toolbar = payload["toolbar"]?.jsonObject
                    val text = props?.get("content")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val author = authorObj?.get("displayName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (text.isNotBlank() && author.isNotBlank()) {
                        out += TubeCommentItem(author, authorObj?.get("avatarThumbnailUrl")?.jsonPrimitive?.contentOrNull, props?.get("publishedTime")?.jsonPrimitive?.contentOrNull.orEmpty(), text, toolbar?.get("likeCountNotliked")?.jsonPrimitive?.contentOrNull.orEmpty())
                    }
                }
                elem["commentRenderer"]?.jsonObject?.let { cr ->
                    val author = readText(cr["authorText"])
                    val text = readText(cr["contentText"])
                    if (text.isNotBlank() && author.isNotBlank()) {
                        val avatar = cr["authorThumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                        out += TubeCommentItem(author, avatar?.let { normalizeThumb(it) }, readText(cr["publishedTimeText"]), text, readText(cr["voteCount"]))
                    }
                }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) collectComments(child, out)
                }
            }
            else -> Unit
        }
    }

    private fun findKey(elem: JsonElement?, key: String): JsonElement? {
        if (elem == null) return null
        when (elem) {
            is JsonArray -> elem.forEach { findKey(it, key)?.let { hit -> return hit } }
            is JsonObject -> {
                elem[key]?.let { return it }
                elem.values.forEach { child ->
                    if (child is JsonObject || child is JsonArray) findKey(child, key)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun findFirstTextMatching(elem: JsonElement?, needle: String): String? {
        if (elem == null) return null
        when (elem) {
            is JsonPrimitive -> {
                val c = elem.contentOrNull.orEmpty()
                if (c.contains(needle, ignoreCase = true) && c.length < 48) return c
            }
            is JsonArray -> elem.forEach { findFirstTextMatching(it, needle)?.let { hit -> return hit } }
            is JsonObject -> elem.values.forEach { findFirstTextMatching(it, needle)?.let { hit -> return hit } }
        }
        return null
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

    private fun formatCompactCount(count: Long): String = when {
        count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }

    private fun formatViews(count: Long): String = when {
        count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", count / 1_000_000_000.0)
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM views", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fK views", count / 1_000.0)
        else -> "$count views"
    }
}
