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
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.util.concurrent.TimeUnit

/**
 * Shared CloudStream-aligned Media3 playback helper used by both `PlayerScreen` and
 * `TvPlaybackManager`:
 * 1. Reuses ONE pooled resilient OkHttpClient whose HTTP/1.1 retry path **preserves the
 *    exact per-stream plugin `VideoInterceptor`** (e.g. Gotaku's decryption interceptor)
 *    so a transient HTTP/2 `RST_STREAM` / `EOFException` at 5-6 seconds NEVER bypasses
 *    manifest/segment decryption or stalls playback permanently.
 * 2. Enables HLS chunkless preparation by default (matching CloudStream's
 *    `DefaultMediaSourceFactory`), falling back to `false` only on format retry.
 * 3. Always builds a **separate sanitized DataSource** for companion audio URLs (both
 *    local `file://` and remote `http://`/`https://`) so `googlevideo.com` audio tracks
 *    never inherit video-track `Referer`/`Origin` headers or wrong YouTube client UAs.
 */
@OptIn(UnstableApi::class)
object KestrelFastPlaybackHelper {

    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

    @Volatile
    private var sharedPlayerClient: OkHttpClient? = null

    @Volatile
    private var sharedHttp1Client: OkHttpClient? = null

    private val sharedMediaDispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 12
    }

    private val sharedMediaPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

    /**
     * Builds or reuses a dedicated streaming OkHttpClient with HTTP/2 + HTTP/1.1 multiplexing
     * and an automatic HTTP/1.1 fallback on transient `EOFException` / `ProtocolException` /
     * HTTP/2 `RST_STREAM` resets.
     */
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
                .addInterceptor { chain ->
                    val req = chain.request()
                    try {
                        chain.proceed(req)
                    } catch (io: IOException) {
                        if (chain.call().isCanceled()) throw io
                        if (!isRetryableStreamReset(io)) throw io
                        val retryReq = req.newBuilder()
                            .removeHeader("Accept-Encoding")
                            .build()
                        val retryCall = http1Client.newCall(retryReq)
                        if (chain.call().isCanceled()) {
                            retryCall.cancel()
                            throw io
                        }
                        retryCall.execute()
                    }
                }
                .build()
            return mainClient.also { sharedPlayerClient = it }
        }
    }

    /**
     * Returns a client for a specific [sourceId]/[sourceUrl] whose HTTP/2 primary path **AND**
     * HTTP/1.1 `RST_STREAM` retry path BOTH keep the plugin's [VideoInterceptorRegistry]
     * interceptor at index 0.
     */
    fun buildResilientPlayerHttpClient(
        baseClient: OkHttpClient,
        sourceId: String?,
        sourceUrl: String?
    ): OkHttpClient {
        val pluginInterceptor = VideoInterceptorRegistry.find(sourceId, sourceUrl)
        if (pluginInterceptor == null) {
            return getOrCreatePlayerHttpClient(baseClient)
        }
        // Ensure shared base HTTP/1.1 client exists
        getOrCreatePlayerHttpClient(baseClient)
        val rawHttp1 = sharedHttp1Client
            ?: buildBaseStreamingClient(baseClient, listOf(Protocol.HTTP_1_1)).also { sharedHttp1Client = it }
        val http1WithPlugin = VideoInterceptorRegistry.wrapWithInterceptor(rawHttp1, pluginInterceptor)
        val mainBase = buildBaseStreamingClient(baseClient, listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .newBuilder()
            .addInterceptor { chain ->
                val req = chain.request()
                try {
                    chain.proceed(req)
                } catch (io: IOException) {
                    if (chain.call().isCanceled()) throw io
                    if (!isRetryableStreamReset(io)) throw io
                    val retryReq = req.newBuilder()
                        .removeHeader("Accept-Encoding")
                        .build()
                    val retryCall = http1WithPlugin.newCall(retryReq)
                    if (chain.call().isCanceled()) {
                        retryCall.cancel()
                        throw io
                    }
                    retryCall.execute()
                }
            }
            .build()
        return VideoInterceptorRegistry.wrapWithInterceptor(mainBase, pluginInterceptor)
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
        builder.interceptors().removeAll {
            it === KestrelGlobalInterceptors.cloudflareBypass || it === DisguisedHlsMediaInterceptor
        }
        builder.addInterceptor(DisguisedHlsMediaInterceptor)
        builder.addInterceptor(KestrelGlobalInterceptors.cloudflareBypass)
        return builder.build()
    }

    private fun isRetryableStreamReset(io: IOException): Boolean {
        val msg = io.message.orEmpty().lowercase()
        return io is EOFException ||
            io is ProtocolException ||
            "unexpected end of stream" in msg ||
            "stream was reset" in msg ||
            "connection reset" in msg ||
            "broken pipe" in msg
    }

    fun buildFastLoadControl(): DefaultLoadControl {
        val is32Bit = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ if (is32Bit) 30_000 else 50_000,
                /* maxBufferMs = */ if (is32Bit) 50_000 else 60_000,
                /* bufferForPlaybackMs = */ 2_500,
                /* bufferForPlaybackAfterRebufferMs = */ 5_000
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
        val userAgent = rawHeaders.entries
            .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: if (isGoogleVideo) KestrelHeaderSanitizer.resolveGoogleVideoUserAgent(source.url) else DEFAULT_USER_AGENT

        val requestHeaders = rawHeaders.filterKeys { k ->
            val lk = k.lowercase()
            val v = rawHeaders[k].orEmpty().trim()
            val isInvalidRefOrOrigin = (lk == "referer" || lk == "origin") &&
                !v.startsWith("http://", ignoreCase = true) &&
                !v.startsWith("https://", ignoreCase = true)
            lk !in setOf(
                "user-agent", "connection", "keep-alive", "host",
                "content-length", "transfer-encoding", "range", "accept-encoding"
            ) &&
                !isInvalidRefOrOrigin &&
                !((isSignedCloud || stripRefererAndOrigin) && (lk == "referer" || lk == "origin"))
        }

        return OkHttpDataSource.Factory(playerClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(requestHeaders)
    }

    /**
     * Dedicated DataSource factory for companion audio tracks (`googlevideo.com`, `.m4a`, `.opus`,
     * or local offline audio files). Never inherits video-track `Referer`/`Origin` headers.
     */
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
        val userAgent = prepared.entries
            .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: if (isGoogleVideo) KestrelHeaderSanitizer.resolveGoogleVideoUserAgent(audioUrl) else DEFAULT_USER_AGENT
        val requestHeaders = prepared.filterKeys { k ->
            val lk = k.lowercase()
            lk !in setOf(
                "user-agent", "connection", "keep-alive", "host",
                "content-length", "transfer-encoding", "range", "accept-encoding"
            ) && !((isGoogleVideo || isSignedCloud) && (lk == "referer" || lk == "origin"))
        }
        val audioClient = getOrCreatePlayerHttpClient(baseClient)
        val httpDs = OkHttpDataSource.Factory(audioClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(requestHeaders)
        return DefaultDataSource.Factory(context, httpDs)
    }

    fun inferMimeType(source: StreamSource): String? {
        val lower = source.url.lowercase()
        return when {
            source.format == StreamFormat.HLS ||
                ".m3u8" in lower || ".m3u" in lower || "/hls/" in lower || "m3u8" in lower ||
                "master.txt" in lower || "playlist.txt" in lower ||
                "format=hls" in lower || "type=hls" in lower || "mime=hls" in lower -> MimeTypes.APPLICATION_M3U8
            source.format == StreamFormat.DASH ||
                ".mpd" in lower || "/dash/" in lower -> MimeTypes.APPLICATION_MPD
            ".mp4" in lower || ".m4v" in lower -> MimeTypes.VIDEO_MP4
            ".mkv" in lower -> MimeTypes.VIDEO_MATROSKA
            ".webm" in lower -> MimeTypes.VIDEO_WEBM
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
        allowChunklessPreparation: Boolean = true
    ): MediaSource {
        require(KestrelDecoderCompat.isPlayableMediaUrl(source.url)) {
            if (source.url.trim().startsWith("magnet:", ignoreCase = true)) {
                "Malformed URL: unresolved magnet link cannot be played directly."
            } else {
                "Malformed URL: unsupported stream scheme."
            }
        }
        val uri: Uri = KestrelDecoderCompat.normalizePlaybackUri(source.url)
        val mimeType = when {
            mimeTypeOverride != null -> mimeTypeOverride
            forceFallbackMode == 1 || forceFallbackMode == 3 -> MimeTypes.APPLICATION_M3U8
            forceFallbackMode == 2 -> null
            else -> inferMimeType(source)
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
        val hlsExtractorFactory = if (forceFallbackMode == 3) {
            DefaultHlsExtractorFactory(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES,
                true
            )
        } else {
            DefaultHlsExtractorFactory(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
                true
            )
        }

        val isLocal = KestrelDecoderCompat.isLocalSource(source.url)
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
                source = source,
                stripRefererAndOrigin = (forceFallbackMode == 3)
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

        // Merge BOTH local offline AND remote companion audio tracks with their own sanitized headers.
        val audioUrl = source.companionAudioUrl?.trim()?.takeIf { it.isNotBlank() }
        return if (audioUrl != null && (audioUrl.startsWith("http", true) || KestrelDecoderCompat.isLocalSource(audioUrl))) {
            val audioDsFactory = createCompanionAudioDataSourceFactory(context, baseClient, audioUrl, source)
            val audioSource = ProgressiveMediaSource.Factory(audioDsFactory, extractorsFactory)
                .setLoadErrorHandlingPolicy(errorPolicy)
                .createMediaSource(MediaItem.fromUri(KestrelDecoderCompat.normalizePlaybackUri(audioUrl)))
            MergingMediaSource(videoSource, audioSource)
        } else {
            videoSource
        }
    }

    /**
     * Hot-swaps to a new [StreamSource] on an EXISTING [ExoPlayer] instance without tearing down
     * MediaCodec decoders, audio session, or OkHttp connection pool.
     */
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
            allowChunklessPreparation = (forceFallbackMode == 0)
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
}

/**
 * Fast, fail-clean LoadErrorHandlingPolicy shared across phone & TV players:
 * - Zero retries on dead/forbidden HTTP 403/404/410 responses (avoids 32s+ frozen spinners).
 * - Up to 4 rapid retries (capped at 2s backoff) on transient 5xx/network hiccups.
 */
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
            return if (base == C.TIME_UNSET) C.TIME_UNSET else base.coerceAtMost(2_000L)
        }
    }

