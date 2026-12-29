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
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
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
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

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

    private val sharedMediaDispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 12
    }

    private val sharedMediaPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

    /**
     * Forces `Accept-Encoding: identity` on EVERY initial media request so OkHttp never
     * auto-injects `gzip`, keeping `Content-Length` / `206` ranges intact and eliminating
     * GzipSource decompression stalls on video segments.
     */
    private val mediaIdentityEncodingInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .header("Accept-Encoding", "identity")
            .header(HEADER_MEDIA_STREAM, "1")
            .build()
        chain.proceed(req)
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

    private fun buildHttp1ResetRetryInterceptor(http1Client: OkHttpClient): Interceptor = Interceptor { chain ->
        val req = chain.request()
        try {
            chain.proceed(req)
        } catch (io: IOException) {
            if (chain.call().isCanceled() || !isRetryableStreamReset(io)) throw io
            val retryReq = req.newBuilder()
                .header("Accept-Encoding", "identity")
                .header(HEADER_MEDIA_STREAM, "1")
                .build()
            val retryCall = http1Client.newCall(retryReq)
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
                it === KestrelGlobalInterceptors.cloudflareBypass ||
                it === DisguisedHlsMediaInterceptor ||
                it === mediaIdentityEncodingInterceptor
        }
        builder.addInterceptor(mediaIdentityEncodingInterceptor)
        builder.addInterceptor(DisguisedHlsMediaInterceptor)
        builder.addInterceptor(KestrelGlobalInterceptors.cloudflareBypass)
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
     * Eliminates the hardcoded 5,000ms rebuffer stall while retaining generous
     * forward (50–65s) and backward (30s) buffering for smooth HLS/MP4 playback.
     */
    fun buildFastLoadControl(): DefaultLoadControl {
        val is32Bit = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ if (is32Bit) 30_000 else 50_000,
                /* maxBufferMs = */ if (is32Bit) 50_000 else 65_000,
                /* bufferForPlaybackMs = */ 1_200,
                /* bufferForPlaybackAfterRebufferMs = */ 2_000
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

    fun createDataSourceFactoryForSource(
        baseClient: OkHttpClient,
        source: StreamSource,
        stripRefererAndOrigin: Boolean = false
    ): OkHttpDataSource.Factory {
        val playerClient = buildResilientPlayerHttpClient(baseClient, source.id, source.url)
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
        val isSignedCloud = KestrelHeaderSanitizer.isSignedCloudUrl(source.url)
        val userAgent = if (isGoogleVideo) {
            KestrelHeaderSanitizer.resolveGoogleVideoUserAgent(source.url)
        } else {
            rawHeaders.entries
                .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
                ?.value
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_USER_AGENT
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
                !((isGoogleVideo || isSignedCloud || stripRefererAndOrigin) && (lk == "referer" || lk == "origin"))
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
        val isSignedCloud = KestrelHeaderSanitizer.isSignedCloudUrl(audioUrl)
        val userAgent = if (isGoogleVideo) {
            KestrelHeaderSanitizer.resolveGoogleVideoUserAgent(audioUrl)
        } else {
            prepared.entries
                .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
                ?.value
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_USER_AGENT
        }
        val requestHeaders = prepared.filterKeys { k ->
            val lk = k.lowercase(Locale.US)
            lk !in setOf(
                "user-agent", "connection", "keep-alive", "host",
                "content-length", "transfer-encoding", "range", "accept-encoding"
            ) && !((isGoogleVideo || isSignedCloud) && (lk == "referer" || lk == "origin"))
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
        return when {
            source.format == StreamFormat.HLS ||
                ".m3u8" in pathOnly || ".m3u" in pathOnly || "/hls/" in pathOnly || "m3u8" in lower ||
                "master.txt" in pathOnly || "playlist.txt" in pathOnly ||
                "format=hls" in lower || "type=hls" in lower || "mime=hls" in lower -> MimeTypes.APPLICATION_M3U8
            source.format == StreamFormat.DASH ||
                ".mpd" in pathOnly || "/dash/" in pathOnly -> MimeTypes.APPLICATION_MPD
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
            2 -> MimeTypes.VIDEO_MP4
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
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
        val hlsExtractorFactory = DefaultHlsExtractorFactory(
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES,
            true
        )
        val isLocal = KestrelDecoderCompat.isLocalSource(patchedSource.url)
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
                stripRefererAndOrigin = (forceFallbackMode == 3 || forceFallbackMode == 4)
            )
            val dataSourceFactory = DefaultDataSource.Factory(context, httpDs)
            when {
                mimeType == MimeTypes.APPLICATION_M3U8 -> HlsMediaSource.Factory(httpDs)
                    .setExtractorFactory(hlsExtractorFactory)
                    .setAllowChunklessPreparation(allowChunklessPreparation)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
                mimeType == MimeTypes.APPLICATION_MPD -> DashMediaSource.Factory(httpDs)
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
        return if (audioUrl != null && (audioUrl.startsWith("http", true) || KestrelDecoderCompat.isLocalSource(audioUrl))) {
            val audioDsFactory = createCompanionAudioDataSourceFactory(context, baseClient, audioUrl, patchedSource)
            val audioUri = KestrelDecoderCompat.normalizePlaybackUri(audioUrl)
            val audioLower = audioUrl.lowercase(Locale.US)
            val audioSource: MediaSource = when {
                ".m3u8" in audioLower ||
                    "/hls_variant/" in audioLower ||
                    "/hls_playlist/" in audioLower ||
                    "manifest/hls" in audioLower ||
                    "itag=233" in audioLower ||
                    "itag=234" in audioLower -> HlsMediaSource.Factory(audioDsFactory)
                    .setAllowChunklessPreparation(false)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(
                        MediaItem.Builder().setUri(audioUri).setMimeType(MimeTypes.APPLICATION_M3U8).build()
                    )

                ".mpd" in audioLower || "/dash/" in audioLower -> DashMediaSource.Factory(audioDsFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(
                        MediaItem.Builder().setUri(audioUri).setMimeType(MimeTypes.APPLICATION_MPD).build()
                    )

                else -> {
                    // Do not force constant-bitrate seeking on fragmented MP4/WebM/Opus audio streams
                    // (e.g. YouTube/SmartTube itag=140/251).
                    val audioExtractors = DefaultExtractorsFactory()
                    val audioMime = when {
                        "mime=audio%2fwebm" in audioLower || "mime=audio/webm" in audioLower ||
                            "itag=249" in audioLower || "itag=250" in audioLower || "itag=251" in audioLower -> MimeTypes.AUDIO_WEBM
                        "mime=audio%2fmp4" in audioLower || "mime=audio/mp4" in audioLower ||
                            "itag=139" in audioLower || "itag=140" in audioLower || "itag=141" in audioLower -> MimeTypes.AUDIO_MP4
                        else -> null
                    }
                    val audioItem = MediaItem.Builder()
                        .setUri(audioUri)
                        .apply { if (audioMime != null) setMimeType(audioMime) }
                        .build()
                    ProgressiveMediaSource.Factory(audioDsFactory, audioExtractors)
                        .setLoadErrorHandlingPolicy(errorPolicy)
                        .createMediaSource(audioItem)
                }
            }
            MergingMediaSource(
                /* adjustPeriodTimeOffsets = */ true,
                /* clipDurations = */ true,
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
        player.stop()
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
            if (httpErr != null && httpErr.responseCode in setOf(403, 404, 410)) {
                return C.TIME_UNSET
            }
            val base = super.getRetryDelayMsFor(loadErrorInfo)
            return if (base == C.TIME_UNSET) C.TIME_UNSET else base.coerceAtMost(1_500L)
        }
    }
