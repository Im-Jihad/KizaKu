// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.player

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.kestrel.core.diag.KestrelCrashAndLogcatManager
import com.kestrel.core.network.DisguisedHlsMediaInterceptor
import com.kestrel.core.network.KestrelGlobalInterceptors
import com.kestrel.core.network.KestrelHeaderSanitizer
import com.kestrel.core.network.VideoInterceptorRegistry
import com.kestrel.domain.model.StreamFormat
import com.kestrel.domain.model.StreamSource
import com.kestrel.pluginhost.compat.SmartTubeAudioResolver
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
object KestrelFastPlaybackHelper {
    const val DEFAULT_USER_AGENT = KestrelHeaderSanitizer.CHROME_DESKTOP_UA

    const val HEADER_MEDIA_STREAM = "X-Kestrel-Media-Stream"

    private const val MAX_PLUGIN_CLIENTS = 16

    @Volatile
    private var sharedPlayerClient: OkHttpClient? = null

    @Volatile
    private var sharedHttp1Client: OkHttpClient? = null

    private val pluginClientCache: MutableMap<Int, OkHttpClient> = Collections.synchronizedMap(
        object : LinkedHashMap<Int, OkHttpClient>(MAX_PLUGIN_CLIENTS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, OkHttpClient>?): Boolean =
                size > MAX_PLUGIN_CLIENTS
        }
    )

    private val cs3CleanClientCache: MutableMap<Long, OkHttpClient> = Collections.synchronizedMap(
        object : LinkedHashMap<Long, OkHttpClient>(MAX_PLUGIN_CLIENTS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, OkHttpClient>?): Boolean =
                size > MAX_PLUGIN_CLIENTS
        }
    )

    /**
     * Marks initial media requests with the shared zero-leak [KestrelGlobalInterceptors.MediaStreamMarker]
     * tag (never sent on the wire!) and strips any legacy `X-Kestrel-Media-Stream` header so strict
     * CDNs never reject with 403/404. Forces `Accept-Encoding: identity` so `Content-Length` / `206`
     * ranges stay intact.
     */
    private val mediaIdentityEncodingInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .removeHeader(HEADER_MEDIA_STREAM)
            .header("Accept-Encoding", "identity")
            .tag(KestrelGlobalInterceptors.MediaStreamMarker::class.java, KestrelGlobalInterceptors.MediaStreamMarker)
            .build()
        chain.proceed(req)
    }

    /**
     * Resolves CloudStream's live `app.baseClient` (matching `CS3IPlayer.kt:919`) so cookies,
     * SSL settings, and plugin interceptors set inside `.cs3` extensions apply directly during
     * playback. Falls back cleanly to KizaKu's injected [baseClient].
     */
    private fun resolveEffectiveBaseClient(baseClient: OkHttpClient, isCloudStream: Boolean): OkHttpClient {
        if (!isCloudStream) return baseClient
        return runCatching {
            val cls = Class.forName("com.lagradost.cloudstream3.MainActivityKt")
            val reqObj = cls.getMethod("getApp").invoke(null) ?: return baseClient
            val client = reqObj.javaClass.getMethod("getBaseClient").invoke(reqObj) as? OkHttpClient
            client ?: baseClient
        }.getOrDefault(baseClient)
    }

    /**
     * Network interceptor executed on EVERY redirect hop so cross-origin 302 redirects
     * (e.g. embed host -> R2/S3/GoogleVideo) drop stale Referer/Origin headers and align
     * GoogleVideo User-Agent, while preserving `Accept-Encoding: identity`.
     */
    private val redirectHeaderSanitizerNetworkInterceptor = Interceptor { chain ->
        val req = chain.request()
        val sanitized = KestrelHeaderSanitizer.sanitizeRedirectHeaders(req, req.url.toString())
        chain.proceed(sanitized)
    }

    fun getOrCreatePlayerHttpClient(baseClient: OkHttpClient): OkHttpClient {
        sharedPlayerClient?.let { return it }
        synchronized(this) {
            sharedPlayerClient?.let { return it }
            val http1Client = buildBaseStreamingClient(baseClient, listOf(Protocol.HTTP_1_1))
                .also { sharedHttp1Client = it }
            val mainClient = buildBaseStreamingClient(
                baseClient,
                listOf(Protocol.HTTP_2, Protocol.HTTP_1_1)
            ).newBuilder()
                .addInterceptor(buildHttp1ResetRetryInterceptor(http1Client))
                .build()
            return mainClient.also { sharedPlayerClient = it }
        }
    }

    fun buildResilientPlayerHttpClient(
        baseClient: OkHttpClient,
        sourceId: String?,
        sourceUrl: String?
    ): OkHttpClient {
        val pluginInterceptor = VideoInterceptorRegistry.find(sourceId, sourceUrl)
            ?: return getOrCreatePlayerHttpClient(baseClient)
        val key = System.identityHashCode(pluginInterceptor)
        pluginClientCache[key]?.let { return it }
        synchronized(this) {
            pluginClientCache[key]?.let { return it }
            getOrCreatePlayerHttpClient(baseClient)
            val rawHttp1 = sharedHttp1Client
                ?: buildBaseStreamingClient(baseClient, listOf(Protocol.HTTP_1_1))
                    .also { sharedHttp1Client = it }
            val http1WithPlugin = VideoInterceptorRegistry.wrapWithInterceptor(rawHttp1, pluginInterceptor)
            val mainBase = buildBaseStreamingClient(baseClient, listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                .newBuilder()
                .addInterceptor(buildHttp1ResetRetryInterceptor(http1WithPlugin))
                .build()
            val wrapped = VideoInterceptorRegistry.wrapWithInterceptor(mainBase, pluginInterceptor)
            pluginClientCache[key] = wrapped
            return wrapped
        }
    }

    private val sharedMediaDispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 12
    }

    private val sharedMediaPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

    private fun buildHttp1ResetRetryInterceptor(http1Client: OkHttpClient): Interceptor = Interceptor { chain ->
        val req = chain.request()
        try {
            chain.proceed(req)
        } catch (io: IOException) {
            if (chain.call().isCanceled() || !isRetryableStreamReset(io)) throw io
            val retryBuilder = req.newBuilder()
                .removeHeader(HEADER_MEDIA_STREAM)
                .header("Accept-Encoding", "identity")
                .tag(KestrelGlobalInterceptors.MediaStreamMarker::class.java, KestrelGlobalInterceptors.MediaStreamMarker)
            req.tag(DisguisedHlsMediaInterceptor.Cs3CleanPlaybackMarker::class.java)?.let { clean ->
                retryBuilder.tag(DisguisedHlsMediaInterceptor.Cs3CleanPlaybackMarker::class.java, clean)
            }
            req.tag(KestrelGlobalInterceptors.ExplicitCookieHeader::class.java)?.let { cookie ->
                retryBuilder.tag(KestrelGlobalInterceptors.ExplicitCookieHeader::class.java, cookie)
            }
            val retryCall = http1Client.newCall(retryBuilder.build())
            if (chain.call().isCanceled()) {
                retryCall.cancel()
                throw io
            }
            retryCall.execute()
        }
    }

    private fun buildBaseStreamingClient(
        baseClient: OkHttpClient,
        protocols: List<Protocol>
    ): OkHttpClient {
        val builder = baseClient.newBuilder()
            .protocols(protocols)
            .dispatcher(sharedMediaDispatcher)
            .connectionPool(sharedMediaPool)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)

        builder.interceptors().removeAll {
            it === KestrelGlobalInterceptors.acceptEncodingSanitizer ||
                it === KestrelGlobalInterceptors.preserveCookieHeaderInterceptor ||
                it === KestrelGlobalInterceptors.cloudflareBypass ||
                it === DisguisedHlsMediaInterceptor ||
                it === mediaIdentityEncodingInterceptor
        }
        builder.networkInterceptors().removeAll {
            it === redirectHeaderSanitizerNetworkInterceptor ||
                it === KestrelGlobalInterceptors.mergeCookieHeaderNetworkInterceptor
        }
        builder.addInterceptor(mediaIdentityEncodingInterceptor)
        builder.addInterceptor(KestrelGlobalInterceptors.preserveCookieHeaderInterceptor)
        builder.addInterceptor(DisguisedHlsMediaInterceptor)
        builder.addInterceptor(KestrelGlobalInterceptors.cloudflareBypass)
        builder.addNetworkInterceptor(KestrelGlobalInterceptors.mergeCookieHeaderNetworkInterceptor)
        builder.addNetworkInterceptor(redirectHeaderSanitizerNetworkInterceptor)
        return builder.build()
    }

    private fun isRetryableStreamReset(io: IOException): Boolean {
        val msg = io.message.orEmpty().lowercase(Locale.US)
        return io is EOFException ||
            io is ProtocolException ||
            io is SocketTimeoutException ||
            "unexpected end of stream" in msg ||
            "stream was reset" in msg ||
            "refused_stream" in msg ||
            "connection reset" in msg ||
            "broken pipe" in msg
    }

    /**
     * Matches official CloudStream CS3IPlayer buffering thresholds so 4–6s HLS segments
     * NEVER starve right after playback starts around 00:05, while preserving fast start
     * and generous forward (50–65s) and backward (30s) headroom.
     */
    fun buildFastLoadControl(): DefaultLoadControl {
        val is32Bit = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ if (is32Bit) 30_000 else 50_000,
                /* maxBufferMs = */ if (is32Bit) 50_000 else 65_000,
                /* bufferForPlaybackMs = */ if (is32Bit) 1_500 else 1_800,
                /* bufferForPlaybackAfterRebufferMs = */ if (is32Bit) 3_000 else 3_500
            )
            .setBackBuffer(
                /* backBufferDurationMs = */ if (is32Bit) 12_000 else 30_000,
                /* retainBackBufferFromKeyframe = */ true
            )
            .setTargetBufferBytes((if (is32Bit) 32 else 64) * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }

    fun buildTrackSelector(context: Context): DefaultTrackSelector =
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoMixedDecoderSupportAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .build()
        }

    fun buildAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

    private val cs3CleanMarkerInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .removeHeader(HEADER_MEDIA_STREAM)
            .header("Accept-Encoding", "identity")
            .tag(KestrelGlobalInterceptors.MediaStreamMarker::class.java, KestrelGlobalInterceptors.MediaStreamMarker)
            .tag(DisguisedHlsMediaInterceptor.Cs3CleanPlaybackMarker::class.java, DisguisedHlsMediaInterceptor.Cs3CleanPlaybackMarker)
            .build()
        chain.proceed(req)
    }

    private fun buildCs3CleanStreamingClient(
        effectiveBase: OkHttpClient,
        pluginInterceptor: Interceptor?
    ): OkHttpClient {
        val cacheKey = (System.identityHashCode(effectiveBase).toLong() shl 32) or
            (System.identityHashCode(pluginInterceptor).toLong() and 0xFFFF_FFFFL)
        cs3CleanClientCache[cacheKey]?.let { return it }
        synchronized(this) {
            cs3CleanClientCache[cacheKey]?.let { return it }
            // Exact official CloudStream CS3IPlayer.kt:801-843 parity:
            // start from CloudStream's live app.baseClient (cookies, SSL, DNS), attach the
            // Cs3CleanPlaybackMarker BEFORE DisguisedHlsMediaInterceptor so plugin
            // headers/Referer/Origin/User-Agent/Cookie are NEVER mutated, merge Cookie headers
            // across BridgeInterceptor, and omit headless Cloudflare WebView stalls mid-playback
            // while retaining HTTP/1.1 reset recovery.
            val http1Base = effectiveBase.newBuilder()
                .protocols(listOf(Protocol.HTTP_1_1))
                .dispatcher(sharedMediaDispatcher)
                .connectionPool(sharedMediaPool)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .apply {
                    interceptors().removeAll {
                        it === KestrelGlobalInterceptors.acceptEncodingSanitizer ||
                            it === KestrelGlobalInterceptors.preserveCookieHeaderInterceptor ||
                            it === KestrelGlobalInterceptors.cloudflareBypass ||
                            it === DisguisedHlsMediaInterceptor ||
                            it === mediaIdentityEncodingInterceptor ||
                            it === cs3CleanMarkerInterceptor
                    }
                    networkInterceptors().removeAll {
                        it === redirectHeaderSanitizerNetworkInterceptor ||
                            it === KestrelGlobalInterceptors.mergeCookieHeaderNetworkInterceptor
                    }
                    interceptors().add(0, cs3CleanMarkerInterceptor)
                    interceptors().add(1, KestrelGlobalInterceptors.preserveCookieHeaderInterceptor)
                    addInterceptor(DisguisedHlsMediaInterceptor)
                    addNetworkInterceptor(KestrelGlobalInterceptors.mergeCookieHeaderNetworkInterceptor)
                    addNetworkInterceptor(redirectHeaderSanitizerNetworkInterceptor)
                }
                .build()
            val http1Client = if (pluginInterceptor != null) {
                VideoInterceptorRegistry.wrapWithInterceptor(http1Base, pluginInterceptor)
            } else {
                http1Base
            }
            val mainBase = effectiveBase.newBuilder()
                .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                .dispatcher(sharedMediaDispatcher)
                .connectionPool(sharedMediaPool)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .apply {
                    interceptors().removeAll {
                        it === KestrelGlobalInterceptors.acceptEncodingSanitizer ||
                            it === KestrelGlobalInterceptors.preserveCookieHeaderInterceptor ||
                            it === KestrelGlobalInterceptors.cloudflareBypass ||
                            it === DisguisedHlsMediaInterceptor ||
                            it === mediaIdentityEncodingInterceptor ||
                            it === cs3CleanMarkerInterceptor
                    }
                    networkInterceptors().removeAll {
                        it === redirectHeaderSanitizerNetworkInterceptor ||
                            it === KestrelGlobalInterceptors.mergeCookieHeaderNetworkInterceptor
                    }
                    interceptors().add(0, cs3CleanMarkerInterceptor)
                    interceptors().add(1, KestrelGlobalInterceptors.preserveCookieHeaderInterceptor)
                    addInterceptor(DisguisedHlsMediaInterceptor)
                    addInterceptor(buildHttp1ResetRetryInterceptor(http1Client))
                    addNetworkInterceptor(KestrelGlobalInterceptors.mergeCookieHeaderNetworkInterceptor)
                    addNetworkInterceptor(redirectHeaderSanitizerNetworkInterceptor)
                }
                .build()
            val built = if (pluginInterceptor != null) {
                VideoInterceptorRegistry.wrapWithInterceptor(mainBase, pluginInterceptor)
            } else {
                mainBase
            }
            cs3CleanClientCache[cacheKey] = built
            return built
        }
    }

    fun createDataSourceFactoryForSource(
        baseClient: OkHttpClient,
        source: StreamSource,
        stripRefererAndOrigin: Boolean = false,
        useCleanCs3PassThrough: Boolean = false
    ): OkHttpDataSource.Factory {
        val isCs3 = VideoInterceptorRegistry.isCloudStreamProvider(source.providerId)
        val effectiveBase = resolveEffectiveBaseClient(baseClient, isCs3)
        val pluginInterceptor = VideoInterceptorRegistry.find(source.id, source.url)
        val playerClient = if (useCleanCs3PassThrough && isCs3) {
            buildCs3CleanStreamingClient(effectiveBase, pluginInterceptor)
        } else {
            buildResilientPlayerHttpClient(effectiveBase, source.id, source.url)
        }
        val rawHeaders = KestrelHeaderSanitizer.sanitizeMap(source.headers).apply {
            if (!stripRefererAndOrigin) {
                source.referer?.takeIf { it.isNotBlank() }?.let { ref ->
                    val cleanRef = KestrelHeaderSanitizer.sanitizeValue(ref)
                    if (cleanRef.isNotBlank() && keys.none { it.equals("referer", ignoreCase = true) }) {
                        put("Referer", cleanRef)
                    }
                }
            }
            if (keys.none { it.equals("accept", ignoreCase = true) }) {
                put("Accept", "*/*")
            }
        }
        val isGoogleVideo = KestrelHeaderSanitizer.isGoogleVideoUrl(source.url)
        val isStrictSigned = KestrelHeaderSanitizer.isStrictlyHeaderlessSignedUrl(source.url)
        val suppliedUa = rawHeaders.entries
            .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
            ?.value
            ?.let { KestrelHeaderSanitizer.sanitizeValue(it) }
            ?.takeIf { it.length >= 4 && it.contains('/') }
        val userAgent = suppliedUa
            ?: if (isGoogleVideo) {
                KestrelHeaderSanitizer.resolveGoogleVideoUserAgent(source.url)
            } else {
                KestrelHeaderSanitizer.cloudStreamUserAgent
            }
        val requestHeaders = rawHeaders.filterKeys { k ->
            val lk = k.lowercase(Locale.US)
            val v = rawHeaders[k].orEmpty().trim()
            val isInvalidRefOrOrigin = (lk == "referer" || lk == "origin") &&
                !v.startsWith("http://", ignoreCase = true) &&
                !v.startsWith("https://", ignoreCase = true)
            lk !in setOf(
                "user-agent", "connection", "keep-alive", "host",
                "content-length", "transfer-encoding", "range", "accept-encoding"
            ) &&
                !isInvalidRefOrOrigin &&
                !((isGoogleVideo || isStrictSigned || stripRefererAndOrigin) && (lk == "referer" || lk == "origin"))
        } + mapOf("Accept-Encoding" to "identity")

        return OkHttpDataSource.Factory(playerClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(requestHeaders)
    }

    fun createCompanionAudioDataSourceFactory(
        context: Context,
        baseClient: OkHttpClient,
        audioUrl: String,
        fallbackVideoSource: StreamSource
    ): DataSource.Factory {
        if (KestrelDecoderCompat.isLocalSource(audioUrl)) {
            return DefaultDataSource.Factory(context)
        }
        val prepared = SmartTubeAudioResolver.prepareCompanionAudioHeaders(
            audioUrl = audioUrl,
            rawHeaders = SmartTubeAudioResolver.companionHeadersFor(audioUrl) ?: fallbackVideoSource.headers,
            referer = fallbackVideoSource.referer
        )
        val isGoogleVideo = KestrelHeaderSanitizer.isGoogleVideoUrl(audioUrl)
        val isStrictSigned = KestrelHeaderSanitizer.isStrictlyHeaderlessSignedUrl(audioUrl)
        val suppliedUa = prepared.entries
            .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
            ?.value
            ?.let { KestrelHeaderSanitizer.sanitizeValue(it) }
            ?.takeIf { it.length >= 4 && it.contains('/') }
        val userAgent = suppliedUa
            ?: if (isGoogleVideo) {
                KestrelHeaderSanitizer.resolveGoogleVideoUserAgent(audioUrl)
            } else {
                KestrelHeaderSanitizer.cloudStreamUserAgent
            }
        val requestHeaders = prepared.filterKeys { k ->
            val lk = k.lowercase(Locale.US)
            lk !in setOf(
                "user-agent", "connection", "keep-alive", "host",
                "content-length", "transfer-encoding", "range", "accept-encoding"
            ) && !((isGoogleVideo || isStrictSigned) && (lk == "referer" || lk == "origin"))
        } + mapOf("Accept-Encoding" to "identity")

        // Use the SAME resilient plugin-aware client (VideoInterceptor) as video so audio never bypasses plugin auth/signing!
        val audioClient = buildResilientPlayerHttpClient(baseClient, fallbackVideoSource.id, audioUrl)
        val httpDs = OkHttpDataSource.Factory(audioClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(requestHeaders)
        return DefaultDataSource.Factory(context, httpDs)
    }

    fun inferMimeType(source: StreamSource): String? {
        val lower = source.url.lowercase(Locale.US)
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        val queryOnly = lower.substringAfter('?', "").substringBefore('#')
        val isHlsQuery = "format=hls" in queryOnly ||
            "type=hls" in queryOnly ||
            "mime=hls" in queryOnly ||
            "format=m3u8" in queryOnly ||
            "type=m3u8" in queryOnly ||
            "mpegurl" in queryOnly
        val isDashQuery = "format=dash" in queryOnly ||
            "type=dash" in queryOnly ||
            "dash+xml" in queryOnly
        return when {
            source.format == StreamFormat.HLS ||
                pathOnly.endsWith(".m3u8") || pathOnly.endsWith(".m3u") ||
                "/hls/" in pathOnly || "/hls_variant/" in pathOnly || "/hls_playlist/" in pathOnly ||
                "master.txt" in pathOnly || "playlist.txt" in pathOnly ||
                isHlsQuery -> MimeTypes.APPLICATION_M3U8
            source.format == StreamFormat.DASH ||
                pathOnly.endsWith(".mpd") || "/dash/" in pathOnly || isDashQuery -> MimeTypes.APPLICATION_MPD
            pathOnly.endsWith(".mp4") || pathOnly.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
            pathOnly.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
            pathOnly.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
            else -> null
        }
    }

    fun buildMediaSource(
        context: Context,
        baseClient: OkHttpClient,
        source: StreamSource,
        subtitleConfigs: List<MediaItem.SubtitleConfiguration>,
        mimeTypeOverride: String? = null,
        forceFallbackMode: Int = 0,
        allowChunklessPreparation: Boolean = false
    ): MediaSource {
        // Apply live JSON hotfix rules immediately (no APK reinstall needed for host/header/MIME fixes!)
        val livePatch = com.kestrel.core.network.KizakuLiveProviderPatcher.applyToStream(
            rawUrl = source.url,
            providerName = source.providerName,
            extractorName = source.extractorName,
            rawHeaders = source.headers,
            rawReferer = source.referer
        )
        val patchedSource = source.copy(
            url = livePatch.url,
            headers = livePatch.headers,
            referer = livePatch.referer
        )
        require(KestrelDecoderCompat.isPlayableMediaUrl(patchedSource.url)) {
            if (patchedSource.url.trim().startsWith("magnet:", ignoreCase = true)) {
                "Malformed URL: unresolved magnet link cannot be played directly."
            } else {
                "Malformed URL: unsupported stream scheme."
            }
        }
        val uri: Uri = KestrelDecoderCompat.normalizePlaybackUri(patchedSource.url)
        val liveMime = when (livePatch.forceMime) {
            "hls" -> MimeTypes.APPLICATION_M3U8
            "dash" -> MimeTypes.APPLICATION_MPD
            "mp4" -> MimeTypes.VIDEO_MP4
            "mkv" -> MimeTypes.VIDEO_MATROSKA
            else -> null
        }
        val mimeType = when (forceFallbackMode) {
            1, 3 -> MimeTypes.APPLICATION_M3U8
            2 -> null // Auto container sniffing with original headers (handles MKV/WebM/MP4/TS cleanly)
            4 -> null // Auto container sniffing with Referer/Origin stripped
            else -> mimeTypeOverride ?: liveMime ?: inferMimeType(patchedSource)
        }
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setSubtitleConfigurations(subtitleConfigs)
            .apply {
                if (mimeType != null) setMimeType(mimeType)
            }
            .build()
        val errorPolicy = kestrelFastLoadErrorPolicy()
        // Match official CloudStream CS3IPlayer: NEVER force constant-bitrate seeking across
        // adaptive/fragmented/VBR/MKV/TS containers. (Note: FLAG_MERGE_FRAGMENTED_SIDX requires
        // Media3 1.6+, whereas KizaKu pins Media3 1.5.1.)
        val extractorsFactory = DefaultExtractorsFactory()
        // CRITICAL: Avoid FLAG_DETECT_ACCESS_UNITS by default — it stalls non-AUD H.264/HEVC
        // HLS TS segments at ~4–6 seconds (exact regression reintroduced in 5d630d6).
        // Only opt in to FLAG_DETECT_ACCESS_UNITS on explicit fallback mode 1.
        val hlsTsFlags = if (forceFallbackMode == 1) {
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
        } else {
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
        }
        val hlsExtractorFactory = DefaultHlsExtractorFactory(hlsTsFlags, true)
        val isLocal = KestrelDecoderCompat.isLocalSource(patchedSource.url)
        val isCs3Source = VideoInterceptorRegistry.isCloudStreamProvider(patchedSource.providerId)
        val videoSource: MediaSource = if (isLocal) {
            val localDs = DefaultDataSource.Factory(context)
            when (mimeType) {
                MimeTypes.APPLICATION_M3U8 -> HlsMediaSource.Factory(localDs)
                    .setExtractorFactory(hlsExtractorFactory)
                    .setAllowChunklessPreparation(allowChunklessPreparation)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
                MimeTypes.APPLICATION_MPD -> DashMediaSource.Factory(localDs)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
                else -> ProgressiveMediaSource.Factory(localDs, extractorsFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
        } else {
            val httpDs = createDataSourceFactoryForSource(
                baseClient = baseClient,
                source = patchedSource,
                stripRefererAndOrigin = (forceFallbackMode == 3 || forceFallbackMode == 4),
                useCleanCs3PassThrough = (forceFallbackMode == 0)
            )
            val dataSourceFactory = DefaultDataSource.Factory(context, httpDs)
            when {
                forceFallbackMode == 1 -> HlsMediaSource.Factory(httpDs)
                    .setExtractorFactory(hlsExtractorFactory)
                    .setAllowChunklessPreparation(allowChunklessPreparation)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
                forceFallbackMode == 0 && isCs3Source ->
                    // Match official CloudStream CS3IPlayer.kt:1437/1503 exactly for all CS3 links.
                    DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                        .setLoadErrorHandlingPolicy(errorPolicy)
                        .createMediaSource(mediaItem)
                mimeType == MimeTypes.APPLICATION_M3U8 || mimeType == MimeTypes.APPLICATION_MPD ->
                    DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                        .setLoadErrorHandlingPolicy(errorPolicy)
                        .createMediaSource(mediaItem)
                forceFallbackMode == 2 ||
                    mimeType == MimeTypes.VIDEO_MP4 ||
                    mimeType == MimeTypes.VIDEO_MATROSKA ||
                    mimeType == MimeTypes.VIDEO_WEBM -> ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
                else -> DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
        }
        val audioUrl = patchedSource.companionAudioUrl?.trim()?.takeIf { it.isNotBlank() }
        KestrelCrashAndLogcatManager.logDiagnostic(
            component = "PlayerSource",
            provider = patchedSource.providerName,
            operation = "buildMediaSource",
            status = "PREPARED",
            details = "extractor=${patchedSource.extractorName} mime=${mimeType ?: "auto"} fallbackMode=$forceFallbackMode hasCompanionAudio=${audioUrl != null} url=${KestrelHeaderSanitizer.redactUrl(patchedSource.url)}"
        )
        return if (audioUrl != null && (audioUrl.startsWith("http", true) || KestrelDecoderCompat.isLocalSource(audioUrl))) {
            val audioDsFactory = createCompanionAudioDataSourceFactory(context, baseClient, audioUrl, patchedSource)
            val audioUri = KestrelDecoderCompat.normalizePlaybackUri(audioUrl)
            val audioLower = audioUrl.lowercase(Locale.US)
            val audioDecoded = runCatching { Uri.decode(audioLower) }.getOrDefault(audioLower)
            val audioPathOnly = audioLower.substringBefore('?').substringBefore('#')
            val audioSource: MediaSource = when {
                audioPathOnly.endsWith(".m3u8") ||
                    "/hls_variant/" in audioPathOnly ||
                    "/hls_playlist/" in audioPathOnly ||
                    "manifest/hls" in audioPathOnly ||
                    "itag=233" in audioDecoded ||
                    "itag=234" in audioDecoded -> HlsMediaSource.Factory(audioDsFactory)
                    .setAllowChunklessPreparation(false)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(
                        MediaItem.Builder().setUri(audioUri).setMimeType(MimeTypes.APPLICATION_M3U8).build()
                    )

                audioPathOnly.endsWith(".mpd") || "/dash/" in audioPathOnly -> DashMediaSource.Factory(audioDsFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(
                        MediaItem.Builder().setUri(audioUri).setMimeType(MimeTypes.APPLICATION_MPD).build()
                    )

                else -> {
                    // Match official CloudStream CS3IPlayer: never use constant-bitrate seeking
                    // for adaptive audio (itag=140/251/258/328/599/600). (FLAG_MERGE_FRAGMENTED_SIDX
                    // requires Media3 1.6+; KizaKu pins Media3 1.5.1.)
                    val audioExtractors = DefaultExtractorsFactory()
                    val audioMime = when {
                        "mime=audio/webm" in audioDecoded ||
                            "itag=249" in audioDecoded || "itag=250" in audioDecoded ||
                            "itag=251" in audioDecoded || "itag=600" in audioDecoded -> MimeTypes.AUDIO_WEBM
                        "mime=audio/mp4" in audioDecoded ||
                            "itag=139" in audioDecoded || "itag=140" in audioDecoded ||
                            "itag=141" in audioDecoded || "itag=256" in audioDecoded ||
                            "itag=258" in audioDecoded || "itag=325" in audioDecoded ||
                            "itag=327" in audioDecoded || "itag=328" in audioDecoded ||
                            "itag=380" in audioDecoded || "itag=599" in audioDecoded -> MimeTypes.AUDIO_MP4
                        audioPathOnly.endsWith(".m4a") -> MimeTypes.AUDIO_MP4
                        audioPathOnly.endsWith(".opus") || audioPathOnly.endsWith(".ogg") -> MimeTypes.AUDIO_OGG
                        audioPathOnly.endsWith(".mp3") -> MimeTypes.AUDIO_MPEG
                        audioPathOnly.endsWith(".aac") -> MimeTypes.AUDIO_AAC
                        else -> null
                    }
                    val audioItem = MediaItem.Builder()
                        .setUri(audioUri)
                        .apply { if (audioMime != null) setMimeType(audioMime) }
                        .build()
                    KestrelCrashAndLogcatManager.logDiagnostic(
                        component = "SmartTubeAudio",
                        provider = patchedSource.providerName,
                        operation = "companionAudioSource",
                        status = "ATTACHED",
                        details = "mime=${audioMime ?: "auto"} url=${KestrelHeaderSanitizer.redactUrl(audioUrl)}"
                    )
                    DefaultMediaSourceFactory(audioDsFactory, audioExtractors)
                        .setLoadErrorHandlingPolicy(errorPolicy)
                        .createMediaSource(audioItem)
                }
            }
            // Match CloudStream CS3IPlayer: do not clipDurations so slight audio/video length
            // deltas or TIME_UNSET headers never mute or truncate adaptive tracks.
            MergingMediaSource(
                /* adjustPeriodTimeOffsets = */ true,
                /* clipDurations = */ false,
                videoSource,
                audioSource
            )
        } else {
            videoSource
        }
    }

    fun hotSwapSource(
        player: ExoPlayer,
        context: Context,
        baseClient: OkHttpClient,
        source: StreamSource,
        subtitleConfigs: List<MediaItem.SubtitleConfiguration>,
        resumePositionMs: Long,
        forceFallbackMode: Int = 0
    ) {
        val mediaSource = buildMediaSource(
            context = context,
            baseClient = baseClient,
            source = source,
            subtitleConfigs = subtitleConfigs,
            forceFallbackMode = forceFallbackMode,
            allowChunklessPreparation = false
        )
        KestrelCrashAndLogcatManager.logDiagnostic(
            component = "PlayerSource",
            provider = source.providerName,
            operation = "hotSwapSource",
            status = "SWAPPING",
            details = "extractor=${source.extractorName} resumeMs=$resumePositionMs fallbackMode=$forceFallbackMode"
        )
        // Do NOT call player.stop() before setMediaSource: stopping tears down the active
        // MediaCodec surface buffer and causes a multi-second black screen flash during recovery.
        player.volume = 1f
        if (resumePositionMs > 0L) {
            player.setMediaSource(mediaSource, resumePositionMs)
        } else {
            player.setMediaSource(mediaSource, /* resetPosition = */ true)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun clearPluginClientCache() {
        pluginClientCache.clear()
        cs3CleanClientCache.clear()
    }
}

@OptIn(UnstableApi::class)
internal fun kestrelFastLoadErrorPolicy(): LoadErrorHandlingPolicy =
    object : DefaultLoadErrorHandlingPolicy(4) {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val httpErr = generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }
                .take(6)
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                .firstOrNull()
            if (httpErr != null) {
                when (httpErr.responseCode) {
                    403, 404, 410, 415, 502 -> return C.TIME_UNSET
                    429 -> {
                        if (loadErrorInfo.errorCount > 2) return C.TIME_UNSET
                        val retryAfterSec = httpErr.headerFields.entries
                            .firstOrNull { it.key.equals("Retry-After", ignoreCase = true) }
                            ?.value?.firstOrNull()?.trim()?.toLongOrNull()
                        return if (retryAfterSec != null && retryAfterSec > 0L) {
                            (retryAfterSec * 1_000L).coerceIn(1_500L, 8_000L)
                        } else {
                            (2_000L * loadErrorInfo.errorCount).coerceAtMost(6_000L)
                        }
                    }
                }
            }
            val base = super.getRetryDelayMsFor(loadErrorInfo)
            return if (base == C.TIME_UNSET) C.TIME_UNSET else base.coerceAtMost(1_500L)
        }
    }
