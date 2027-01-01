// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import androidx.compose.foundation.layout.offset
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import java.io.IOException
import java.util.Locale

private val GlassControlBg = Color(0x8A262A33)
private val GlassControlBorder = Color(0x3EFFFFFF)

/**
 * Bounded-Range DataSource for YouTube `googlevideo.com` progressive & adaptive streams.
 *
 * Google's CDN rejects open-ended requests (no Range header or `Range: bytes=0-`) and ranges
 * larger than 1 MiB with HTTP 403 Forbidden. This wrapper transparently fetches `googlevideo.com`
 * streams in bounded 512 KiB `Range: bytes=start-end` slices, reports total stream length from
 * `Content-Range` so ExoPlayer seeking and duration work seamlessly, and delegates non-GoogleVideo
 * URLs (offline files, HLS manifests) untouched to [DefaultDataSource].
 */
@OptIn(UnstableApi::class)
private class TubeChunkedGoogleVideoDataSource(
    private val context: Context,
    private val httpFactory: OkHttpDataSource.Factory,
    private val fallbackFactory: DataSource.Factory,
    private val contentLengthHint: Long = -1L,
    private val isAudioStream: Boolean = false
) : DataSource {

    class Factory(
        private val context: Context,
        private val httpFactory: OkHttpDataSource.Factory,
        private val contentLengthHint: Long = -1L,
        private val isAudioStream: Boolean = false
    ) : DataSource.Factory {
        private val fallbackFactory = DefaultDataSource.Factory(context, httpFactory)
        override fun createDataSource(): DataSource =
            TubeChunkedGoogleVideoDataSource(context, httpFactory, fallbackFactory, contentLengthHint, isAudioStream)
    }

    private val transferListeners = mutableListOf<TransferListener>()
    private var delegate: DataSource? = null
    private var currentDataSpec: DataSpec? = null
    private var chunkedMode = false
    private var chunkHttpSource: OkHttpDataSource? = null
    private var currentUri: android.net.Uri? = null
    private var nextReadPosition = 0L
    private var remainingRequested = C.LENGTH_UNSET.toLong()
    private var totalContentLength = C.LENGTH_UNSET.toLong()
    private var currentChunkRemaining = 0L
    private var currentResponseHeaders: Map<String, List<String>> = emptyMap()

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners.add(transferListener)
        delegate?.addTransferListener(transferListener)
        chunkHttpSource?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val url = dataSpec.uri.toString()
        val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true) ||
            url.contains("videoplayback?", ignoreCase = true)
        val isHls = url.contains(".m3u8", ignoreCase = true) ||
            url.contains("/hls_playlist/", ignoreCase = true) ||
            url.contains("manifest/hls", ignoreCase = true)
        if (!isGoogleVideo || isHls) {
            chunkedMode = false
            val ds = fallbackFactory.createDataSource()
            transferListeners.forEach { ds.addTransferListener(it) }
            delegate = ds
            currentUri = dataSpec.uri
            return ds.open(dataSpec)
        }

        chunkedMode = true
        currentDataSpec = dataSpec
        currentUri = dataSpec.uri
        nextReadPosition = dataSpec.position
        remainingRequested = dataSpec.length
        totalContentLength = contentLengthHint.takeIf { it > 0L } ?: run {
            runCatching { dataSpec.uri.getQueryParameter("clen")?.toLongOrNull() }.getOrNull()
                ?.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        }
        currentChunkRemaining = 0L

        val firstChunkLen = openNextChunk(dataSpec, isInitial = true)
        if (firstChunkLen == C.RESULT_END_OF_INPUT.toLong()) {
            return 0L
        }
        return when {
            remainingRequested != C.LENGTH_UNSET.toLong() -> remainingRequested
            totalContentLength != C.LENGTH_UNSET.toLong() ->
                (totalContentLength - nextReadPosition).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    private fun openNextChunk(baseSpec: DataSpec, isInitial: Boolean): Long {
        closeCurrentChunk()
        if (remainingRequested == 0L) return C.RESULT_END_OF_INPUT.toLong()
        if (totalContentLength != C.LENGTH_UNSET.toLong() && nextReadPosition >= totalContentLength) {
            return C.RESULT_END_OF_INPUT.toLong()
        }
        val maxChunk = if (isAudioStream ||
            baseSpec.uri.toString().contains("mime=audio", ignoreCase = true) ||
            baseSpec.uri.toString().contains("mime%3Daudio", ignoreCase = true)
        ) {
            TubeInnerTubeClient.GOOGLE_VIDEO_AUDIO_CHUNK_BYTES
        } else {
            TubeInnerTubeClient.GOOGLE_VIDEO_VIDEO_CHUNK_BYTES
        }
        var desired = if (remainingRequested != C.LENGTH_UNSET.toLong()) {
            minOf(maxChunk, remainingRequested)
        } else {
            maxChunk
        }
        if (totalContentLength != C.LENGTH_UNSET.toLong()) {
            val avail = totalContentLength - nextReadPosition
            if (avail <= 0L) return C.RESULT_END_OF_INPUT.toLong()
            desired = minOf(desired, avail)
        }
        if (desired <= 0L) return C.RESULT_END_OF_INPUT.toLong()

        val ds = httpFactory.createDataSource()
        if (isInitial) {
            transferListeners.forEach { ds.addTransferListener(it) }
        }
        val chunkSpec = baseSpec.buildUpon()
            .setPosition(nextReadPosition)
            .setLength(desired)
            .build()
        val openedLen = ds.open(chunkSpec)
        chunkHttpSource = ds
        currentResponseHeaders = ds.responseHeaders
        if (totalContentLength == C.LENGTH_UNSET.toLong()) {
            val crHeader = currentResponseHeaders.entries
                .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
                ?.value?.firstOrNull()
            if (!crHeader.isNullOrBlank()) {
                crHeader.substringAfter('/', "").trim().toLongOrNull()
                    ?.takeIf { it > 0L }
                    ?.let { totalContentLength = it }
            }
        }
        currentChunkRemaining = if (openedLen != C.LENGTH_UNSET.toLong()) openedLen else desired
        return openedLen
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!chunkedMode) {
            return delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }
        if (remainingRequested == 0L) return C.RESULT_END_OF_INPUT
        val baseSpec = currentDataSpec ?: return C.RESULT_END_OF_INPUT

        while (true) {
            if (chunkHttpSource == null || currentChunkRemaining == 0L) {
                if (totalContentLength != C.LENGTH_UNSET.toLong() && nextReadPosition >= totalContentLength) {
                    return C.RESULT_END_OF_INPUT
                }
                val opened = try {
                    openNextChunk(baseSpec, isInitial = false)
                } catch (e: IOException) {
                    throw e
                }
                if (opened == C.RESULT_END_OF_INPUT.toLong() || currentChunkRemaining == 0L) {
                    return C.RESULT_END_OF_INPUT
                }
            }
            val src = chunkHttpSource ?: return C.RESULT_END_OF_INPUT
            val toRead = if (remainingRequested != C.LENGTH_UNSET.toLong()) {
                minOf(length.toLong(), remainingRequested).toInt()
            } else {
                length
            }
            val bytesRead = src.read(buffer, offset, toRead)
            if (bytesRead == C.RESULT_END_OF_INPUT) {
                closeCurrentChunk()
                if (totalContentLength != C.LENGTH_UNSET.toLong() && nextReadPosition >= totalContentLength) {
                    return C.RESULT_END_OF_INPUT
                }
                continue
            }
            nextReadPosition += bytesRead
            if (remainingRequested != C.LENGTH_UNSET.toLong()) {
                remainingRequested = (remainingRequested - bytesRead).coerceAtLeast(0L)
            }
            if (currentChunkRemaining > 0L) {
                currentChunkRemaining = (currentChunkRemaining - bytesRead).coerceAtLeast(0L)
            }
            return bytesRead
        }
    }

    override fun getUri(): android.net.Uri? = if (chunkedMode) currentUri else delegate?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        if (chunkedMode) currentResponseHeaders else delegate?.responseHeaders.orEmpty()

    private fun closeCurrentChunk() {
        runCatching { chunkHttpSource?.close() }
        chunkHttpSource = null
        currentChunkRemaining = 0L
    }

    override fun close() {
        currentDataSpec = null
        if (chunkedMode) {
            closeCurrentChunk()
            chunkedMode = false
        } else {
            runCatching { delegate?.close() }
            delegate = null
        }
        currentUri = null
    }
}

/**
 * Builds a Media3 [MediaSource] using the matched InnerTube User-Agent on our dedicated
 * cookie-free OkHttpClient (NO callTimeout!), bounded 512 KiB Range chunking for
 * `googlevideo.com`, explicit MIME types, and [MergingMediaSource] for separate adaptive
 * HD video + audio streams.
 */
@OptIn(UnstableApi::class)
internal fun createTubeMediaSource(
    context: Context,
    stream: TubeQualityStream,
    audioStream: TubeQualityStream? = null,
    captionTrack: TubeCaptionTrack? = null
): MediaSource {
    val ua = stream.userAgent.ifBlank {
        "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)"
    }
    val httpFactory = OkHttpDataSource.Factory(TubeInnerTubeClient.streamOkHttpClient)
        .setUserAgent(ua)
        .setDefaultRequestProperties(mapOf("Accept-Encoding" to "identity"))
    val mainFactory = DefaultMediaSourceFactory(
        TubeChunkedGoogleVideoDataSource.Factory(
            context = context,
            httpFactory = httpFactory,
            contentLengthHint = stream.contentLength,
            isAudioStream = stream.audioOnly
        )
    )

    val mainMime = when {
        stream.isHls -> MimeTypes.APPLICATION_M3U8
        stream.mimeType.contains("webm", ignoreCase = true) -> if (stream.audioOnly) MimeTypes.AUDIO_WEBM else MimeTypes.VIDEO_WEBM
        stream.mimeType.contains("mp4", ignoreCase = true) -> if (stream.audioOnly) MimeTypes.AUDIO_MP4 else MimeTypes.VIDEO_MP4
        else -> null
    }
    val subtitleConfigs = if (captionTrack != null && captionTrack.url.startsWith("http", ignoreCase = true)) {
        listOf(
            MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(captionTrack.url))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(captionTrack.languageCode.ifBlank { "en" })
                .setLabel(captionTrack.label.ifBlank { captionTrack.languageCode })
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        )
    } else {
        emptyList()
    }
    val mainItem = MediaItem.Builder()
        .setUri(stream.url)
        .apply {
            if (mainMime != null) setMimeType(mainMime)
            if (subtitleConfigs.isNotEmpty()) setSubtitleConfigurations(subtitleConfigs)
        }
        .build()
    val mainSource = mainFactory.createMediaSource(mainItem)

    if (!stream.isMuxed && !stream.isHls && !stream.audioOnly && audioStream != null) {
        val audioUa = audioStream.userAgent.ifBlank { ua }
        val audioHttpFactory = OkHttpDataSource.Factory(TubeInnerTubeClient.streamOkHttpClient)
            .setUserAgent(audioUa)
            .setDefaultRequestProperties(mapOf("Accept-Encoding" to "identity"))
        val audioFactory = DefaultMediaSourceFactory(
            TubeChunkedGoogleVideoDataSource.Factory(
                context = context,
                httpFactory = audioHttpFactory,
                contentLengthHint = audioStream.contentLength,
                isAudioStream = true
            )
        )
        val audMime = when {
            audioStream.mimeType.contains("webm", ignoreCase = true) -> MimeTypes.AUDIO_WEBM
            audioStream.mimeType.contains("mp4", ignoreCase = true) -> MimeTypes.AUDIO_MP4
            else -> null
        }
        val audioItem = MediaItem.Builder()
            .setUri(audioStream.url)
            .apply { if (audMime != null) setMimeType(audMime) }
            .build()
        val audioSource = audioFactory.createMediaSource(audioItem)
        return MergingMediaSource(true, false, mainSource, audioSource)
    }
    return mainSource
}

@Composable
internal fun TubeVideoPlayerOverlay(
    video: TubeVideo,
    queue: List<TubeVideo>,
    exoPlayer: ExoPlayer,
    playback: TubeResolvedPlayback?,
    comments: List<TubeCommentItem>,
    commentsTotalLabel: String? = null,
    hasMoreComments: Boolean = false,
    isLoadingComments: Boolean,
    isLoadingMoreComments: Boolean = false,
    isResolving: Boolean,
    errorMessage: String?,
    selectedQualityLabel: String,
    selectedAudioLabel: String,
    extraAudioTracks: List<TubeQualityStream> = emptyList(),
    captionTracks: List<TubeCaptionTrack> = emptyList(),
    selectedCaptionTrack: TubeCaptionTrack? = null,
    playbackSpeed: Float,
    audioOnlyMode: Boolean,
    isFullscreen: Boolean,
    isLiked: Boolean,
    isDisliked: Boolean,
    isSubscribed: Boolean,
    isSignedIn: Boolean,
    relatedVideos: List<TubeVideo>,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    onOpenChannel: (channelId: String, name: String, avatar: String?) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSelectVideo: (TubeVideo) -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrev: () -> Unit,
    onSelectQuality: (TubeQualityStream) -> Unit,
    onSelectAudioQuality: (TubeQualityStream) -> Unit,
    onSelectCaptionTrack: (TubeCaptionTrack?) -> Unit = {},
    onChangeSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onRequestComments: () -> Unit,
    onLoadMoreComments: () -> Unit = {},
    onPostComment: (String) -> Unit,
    onDownloadClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var captionsEnabled by remember { mutableStateOf(false) }
    var ambientGlow by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioQualitySheet by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showMoreVideosSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCaptionSheet by remember { mutableStateOf(false) }
    var relatedFilter by remember { mutableStateOf("All") }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var isBuffering by remember { mutableStateOf(exoPlayer.playbackState == Player.STATE_BUFFERING) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    DisposableEffect(isFullscreen) {
        val activity = context.findTubeActivity()
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (isFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                insetsController?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            override fun onPlayerError(error: PlaybackException) { isBuffering = false }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            if (!scrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(300L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isLocked, showQualitySheet, showAudioQualitySheet, showSpeedMenu, showMoreVideosSheet, showSettingsSheet, showInfoSheet, showCommentsSheet) {
        if (controlsVisible && isPlaying && !isLocked && !showQualitySheet && !showAudioQualitySheet && !showSpeedMenu && !showMoreVideosSheet && !showSettingsSheet && !showInfoSheet && !showCommentsSheet) {
            delay(4000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) { delay(850L); seekFeedbackText = null }
    }

    BackHandler {
        when {
            showCommentsSheet -> showCommentsSheet = false
            showMoreVideosSheet -> showMoreVideosSheet = false
            showCaptionSheet -> showCaptionSheet = false
            showSettingsSheet -> showSettingsSheet = false
            showQualitySheet -> showQualitySheet = false
            showAudioQualitySheet -> showAudioQualitySheet = false
            showInfoSheet -> showInfoSheet = false
            showSpeedMenu -> showSpeedMenu = false
            isFullscreen -> onToggleFullscreen()
            else -> onMinimize()
        }
    }

    val sliderPosition = if (scrubbing) scrubValue else if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060709))
            .pointerInput(isFullscreen, isLocked) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (!isLocked && dragAmount > 28f && !showCommentsSheet && !showMoreVideosSheet) {
                        if (isFullscreen) onToggleFullscreen() else onMinimize()
                    }
                }
            }
    ) {
        // Blurry ambient background matching MeeTube!
        if (ambientGlow) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(64.dp) else Modifier)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x55060709),
                                0.35f to Color(0x8C0A0C10),
                                1.0f to Color(0xD9050608)
                            )
                        )
                    )
            )
        }

        if (isFullscreen) {
            TubePlayerSurfaceBox(
                exoPlayer = exoPlayer,
                video = video,
                audioOnlyMode = audioOnlyMode,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (!isLocked) {
                                    val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                    exoPlayer.seekTo((exoPlayer.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L)))
                                    seekFeedbackText = if (delta < 0) "−10s" else "+10s"
                                }
                            }
                        )
                    }
            )

            TubeMeeTubeHudOverlay(
                visible = controlsVisible || isResolving || errorMessage != null,
                video = video,
                isLocked = isLocked,
                isPlaying = isPlaying,
                isBuffering = isBuffering || isResolving,
                errorMessage = errorMessage,
                positionMs = positionMs,
                durationMs = durationMs,
                sliderPosition = sliderPosition,
                selectedQualityLabel = selectedQualityLabel,
                playbackSpeed = playbackSpeed,
                audioOnlyMode = audioOnlyMode,
                captionsEnabled = captionsEnabled,
                isFullscreen = true,
                isLiked = isLiked,
                isDisliked = isDisliked,
                seekFeedbackText = seekFeedbackText,
                onCollapse = onToggleFullscreen,
                onToggleAudioOnly = onToggleAudioOnly,
                onCast = { Toast.makeText(context, "Cast ready on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                onToggleCaptions = {
                    if (captionTracks.isNotEmpty()) showCaptionSheet = true else captionsEnabled = !captionsEnabled
                },
                onOpenSettings = { showSettingsSheet = true },
                onToggleLock = { isLocked = !isLocked },
                onPrev = onPlayPrev,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onPlayNext,
                onScrubChange = { v -> scrubbing = true; scrubValue = v },
                onScrubFinish = {
                    if (durationMs > 0L) exoPlayer.seekTo((scrubValue * durationMs).toLong())
                    scrubbing = false
                },
                onSpeedClick = { showSpeedMenu = true },
                onQualityClick = { showQualitySheet = true },
                onToggleFullscreen = onToggleFullscreen,
                onToggleLike = onToggleLike,
                onToggleDislike = onToggleDislike,
                onCommentClick = { onRequestComments(); showCommentsSheet = true },
                onDownloadClick = onDownloadClick,
                onShareClick = { shareTubeVideo(context, video) },
                onSparkleClick = { showInfoSheet = true },
                onMoreVideosClick = { showMoreVideosSheet = true },
                onRetry = onRetry
            )

            // Landscape side-by-side blurry glass Comments drawer (matches MeeTube!)
            AnimatedVisibility(
                visible = showCommentsSheet,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Box(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xD814161D))
                        .border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                ) {
                    TubeCommentsContent(
                        comments = comments,
                        totalCountLabel = commentsTotalLabel,
                        hasMore = hasMoreComments,
                        isLoading = isLoadingComments,
                        isLoadingMore = isLoadingMoreComments,
                        isSignedIn = isSignedIn,
                        onLoadMore = onLoadMoreComments,
                        onPostComment = onPostComment,
                        onDismiss = { showCommentsSheet = false }
                    )
                }
            }
        } else {
            // Redesigned MeeTube-style Portrait Watch Page with blurry ambient background!
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                        .pointerInput(isLocked) {
                            detectTapGestures(
                                onTap = { controlsVisible = !controlsVisible },
                                onDoubleTap = { offset ->
                                    if (!isLocked) {
                                        val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                        exoPlayer.seekTo((exoPlayer.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L)))
                                        seekFeedbackText = if (delta < 0) "−10s" else "+10s"
                                    }
                                }
                            )
                        }
                ) {
                    TubePlayerSurfaceBox(exoPlayer = exoPlayer, video = video, audioOnlyMode = audioOnlyMode, modifier = Modifier.fillMaxSize())
                    TubeMeeTubeHudOverlay(
                        visible = controlsVisible || isResolving || errorMessage != null,
                        video = video,
                        isLocked = isLocked,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering || isResolving,
                        errorMessage = errorMessage,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        sliderPosition = sliderPosition,
                        selectedQualityLabel = selectedQualityLabel,
                        playbackSpeed = playbackSpeed,
                        audioOnlyMode = audioOnlyMode,
                        captionsEnabled = captionsEnabled,
                        isFullscreen = false,
                        isLiked = isLiked,
                        isDisliked = isDisliked,
                        seekFeedbackText = seekFeedbackText,
                        onCollapse = onMinimize,
                        onToggleAudioOnly = onToggleAudioOnly,
                        onCast = { Toast.makeText(context, "Cast ready", Toast.LENGTH_SHORT).show() },
                        onToggleCaptions = {
                            if (captionTracks.isNotEmpty()) showCaptionSheet = true else captionsEnabled = !captionsEnabled
                        },
                        onOpenSettings = { showSettingsSheet = true },
                        onToggleLock = { isLocked = !isLocked },
                        onPrev = onPlayPrev,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onPlayNext,
                        onScrubChange = { v -> scrubbing = true; scrubValue = v },
                        onScrubFinish = {
                            if (durationMs > 0L) exoPlayer.seekTo((scrubValue * durationMs).toLong())
                            scrubbing = false
                        },
                        onSpeedClick = { showSpeedMenu = true },
                        onQualityClick = { showQualitySheet = true },
                        onToggleFullscreen = onToggleFullscreen,
                        onToggleLike = onToggleLike,
                        onToggleDislike = onToggleDislike,
                        onCommentClick = { onRequestComments(); showCommentsSheet = true },
                        onDownloadClick = onDownloadClick,
                        onShareClick = { shareTubeVideo(context, video) },
                        onSparkleClick = { showInfoSheet = true },
                        onMoreVideosClick = { showMoreVideosSheet = true },
                        onRetry = onRetry
                    )
                }

                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 36.dp)) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = playback?.title ?: video.title,
                                color = Color.White,
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp,
                                modifier = Modifier.clickable { showInfoSheet = true }
                            )
                            Text(
                                text = listOfNotNull(
                                    (playback?.viewCountLabel ?: video.viewCountLabel).takeIf { it.isNotBlank() },
                                    video.publishedLabel.takeIf { it.isNotBlank() },
                                    "…more"
                                ).joinToString(" · "),
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { showInfoSheet = true }
                            )

                            // Tappable Channel row (opens REAL channel page!) + Subscribe pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            val chId = playback?.channelId?.ifBlank { video.channelId } ?: video.channelId
                                            val chName = playback?.channelName ?: video.channelName
                                            onOpenChannel(chId, chName, video.channelAvatarUrl)
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF23262E)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!video.channelAvatarUrl.isNullOrBlank()) {
                                            AsyncImage(model = video.channelAvatarUrl, contentDescription = video.channelName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Text((playback?.channelName ?: video.channelName).take(1).uppercase(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column {
                                        Text(playback?.channelName ?: video.channelName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Tap to open channel", color = Color.White.copy(alpha = 0.52f), fontSize = 11.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isSubscribed) Color.White.copy(alpha = 0.16f) else Color.White)
                                        .border(0.8.dp, if (isSubscribed) Color.White.copy(alpha = 0.25f) else Color.Transparent, CircleShape)
                                        .clickable(onClick = onToggleSubscribe)
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(if (isSubscribed) "Subscribed" else "Subscribe", color = if (isSubscribed) Color.White else Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Blurry glass scrollable action pills (Like/Dislike, Quality, Audio Quality, Download, Share, Comments, Audio-only)
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                WatchGlassPill(
                                    icon = if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    label = if (isLiked) "Liked" else "Like",
                                    tint = if (isLiked) TubeRed else Color.White,
                                    onClick = onToggleLike
                                )
                            }
                            item { WatchGlassPill(if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown, "Dislike", onToggleDislike) }
                            item { WatchGlassPill(Icons.Outlined.Settings, selectedQualityLabel, { showQualitySheet = true }) }
                            item { WatchGlassPill(Icons.Outlined.GraphicEq, selectedAudioLabel.ifBlank { "Audio" }, { showAudioQualitySheet = true }) }
                            item { WatchGlassPill(Icons.Outlined.ChatBubbleOutline, if (comments.isNotEmpty()) "${comments.size}" else "Comments", { onRequestComments(); showCommentsSheet = true }) }
                            item { WatchGlassPill(Icons.Outlined.Download, "Save", onDownloadClick) }
                            item { WatchGlassPill(Icons.Outlined.Share, "Share", { shareTubeVideo(context, video) }) }
                            item { WatchGlassPill(Icons.Outlined.Headphones, if (audioOnlyMode) "Audio ON" else "Audio-only", onToggleAudioOnly, tint = if (audioOnlyMode) TubeRed else Color.White) }
                        }
                    }

                    // MeeTube-style Comments preview card (blurry glass!)
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                .clickable { onRequestComments(); showCommentsSheet = true }
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Comments", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = commentsTotalLabel?.takeIf { it.isNotBlank() }
                                        ?: if (comments.isNotEmpty()) "${comments.size}${if (hasMoreComments) "+" else ""} comments" else "Open",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 14.sp
                                )
                            }
                            val top = comments.firstOrNull()
                            if (top != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF282C35)), contentAlignment = Alignment.Center) {
                                        if (!top.avatarUrl.isNullOrBlank()) AsyncImage(model = top.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        else Text(top.author.take(1).uppercase(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(top.text, color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            } else {
                                Text(if (isLoadingComments) "Loading live YouTube comments…" else "Tap to read & post comments.", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            }
                        }
                    }

                    // Related filter chips
                    item {
                        Text("Up next", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        TubeUpNextSwitch(playback?.channelName ?: video.channelName, relatedFilter == "From") { relatedFilter = if (it) "From" else "All" }
                    }

                    val baseList = relatedVideos.ifEmpty { queue.filter { it.id != video.id } }
                    val nextList = when (relatedFilter) {
                        "From" -> baseList.filter { it.channelName.equals(playback?.channelName ?: video.channelName, ignoreCase = true) }.ifEmpty { baseList }
                        else -> baseList
                    }
                    items(nextList, key = { it.id }) { item ->
                        Box(Modifier.padding(vertical = 8.dp)) { TubeVideoFeedCard(item, { onSelectVideo(item) }) }
                    }
                }
            }

            if (showCommentsSheet) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)).clickable { showCommentsSheet = false },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 320.dp, max = 560.dp)
                            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                            .background(Color(0xEA14161D))
                            .border(0.9.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                            .navigationBarsPadding()
                            .clickable(enabled = false) {}
                    ) {
                        TubeCommentsContent(
                            comments = comments,
                            totalCountLabel = commentsTotalLabel,
                            hasMore = hasMoreComments,
                            isLoading = isLoadingComments,
                            isLoadingMore = isLoadingMoreComments,
                            isSignedIn = isSignedIn,
                            onLoadMore = onLoadMoreComments,
                            onPostComment = onPostComment,
                            onDismiss = { showCommentsSheet = false }
                        )
                    }
                }
            }
        }

        // Blurry frosted glass dialogs (Quality, Audio Quality, Speed, Settings, Info)
        if (showQualitySheet) {
            val streams = playback?.videoStreams.orEmpty()
            val itemsList = buildList {
                if (!playback?.hlsUrl.isNullOrBlank()) add("Auto (Adaptive HLS)" to null)
                streams.forEach { s ->
                    val codecTag = if (s.isAvc1) "H.264" else if (s.mimeType.contains("vp09")) "VP9" else if (s.mimeType.contains("av01")) "AV1" else "MP4"
                    add("${s.qualityLabel} · $codecTag" to s)
                }
            }
            TubeGlassOptionDialog(
                title = "Video quality",
                options = itemsList.map { (lbl, s) -> lbl to (lbl.startsWith(selectedQualityLabel) || (s == null && selectedQualityLabel == "Auto")) },
                onSelect = { idx ->
                    val pair = itemsList[idx]
                    val target = pair.second ?: TubeQualityStream(qualityLabel = "Auto", height = 720, url = playback!!.hlsUrl!!, mimeType = "application/x-mpegURL", userAgent = playback.clientUserAgent, isHls = true, isMuxed = true)
                    onSelectQuality(target)
                    showQualitySheet = false
                },
                onDismiss = { showQualitySheet = false }
            )
        }
        if (showAudioQualitySheet) {
            val mergedAudios = (extraAudioTracks + playback?.audioLanguages.orEmpty() + playback?.audioStreams.orEmpty())
                .distinctBy { it.audioTrackId.ifBlank { it.audioTrackName.ifBlank { "${it.itag}_${it.bitrate / 20_000}" } } }
            if (mergedAudios.isEmpty()) {
                Toast.makeText(context, "Using muxed audio track", Toast.LENGTH_SHORT).show()
                showAudioQualitySheet = false
            } else {
                TubeGlassOptionDialog(
                    title = if (mergedAudios.any { it.audioTrackName.isNotBlank() }) "Audio track (Dub / Language)" else "Audio quality",
                    options = mergedAudios.map { a ->
                        val label = when {
                            a.audioTrackName.isNotBlank() -> a.audioTrackName
                            else -> a.audioSpecLabel.ifBlank { a.qualityLabel }
                        }
                        val active = (a.audioTrackName.isNotBlank() && selectedAudioLabel.contains(a.audioTrackName, true)) ||
                            a.audioSpecLabel == selectedAudioLabel
                        label to active
                    },
                    onSelect = { idx ->
                        onSelectAudioQuality(mergedAudios[idx])
                        showAudioQualitySheet = false
                    },
                    onDismiss = { showAudioQualitySheet = false }
                )
            }
        }
        if (showSpeedMenu) {
            TubeGlassOptionDialog(
                title = "Playback speed",
                options = speedOptions.map { formatSpeedLabel(it) to (it == playbackSpeed) },
                onSelect = { idx -> onChangeSpeed(speedOptions[idx]); showSpeedMenu = false },
                onDismiss = { showSpeedMenu = false }
            )
        }
        if (showCaptionSheet) {
            val mergedCaps = (captionTracks + playback?.captionTracks.orEmpty())
                .distinctBy { it.languageCode.ifBlank { it.label } }
            if (mergedCaps.isEmpty()) {
                TubeGlassOptionDialog(
                    title = "Captions",
                    options = listOf("Turn off captions" to !captionsEnabled, "No captions available" to false),
                    onSelect = {
                        captionsEnabled = false
                        onSelectCaptionTrack(null)
                        showCaptionSheet = false
                    },
                    onDismiss = { showCaptionSheet = false }
                )
            } else {
                val capOptions = listOf("Turn off captions" to (selectedCaptionTrack == null && !captionsEnabled)) +
                    mergedCaps.map { c -> c.label to (selectedCaptionTrack?.languageCode == c.languageCode) }
                TubeGlassOptionDialog(
                    title = "Captions",
                    options = capOptions,
                    onSelect = { idx ->
                        if (idx == 0) {
                            captionsEnabled = false
                            onSelectCaptionTrack(null)
                        } else {
                            captionsEnabled = true
                            onSelectCaptionTrack(mergedCaps[idx - 1])
                        }
                        showCaptionSheet = false
                    },
                    onDismiss = { showCaptionSheet = false }
                )
            }
        }

        if (showSettingsSheet) {
            TubeSettingsSheet(
                thumbnailUrl = video.thumbnailUrl,
                options = listOf(
                    "Video quality: $selectedQualityLabel" to false,
                    "Audio quality: ${selectedAudioLabel.ifBlank { "Auto" }}" to false,
                    "Speed: ${formatSpeedLabel(playbackSpeed)}" to false,
                    "Ambient blurry BG: ${if (ambientGlow) "ON" else "OFF"}" to ambientGlow,
                    "Audio-only mode: ${if (audioOnlyMode) "ON" else "OFF"}" to audioOnlyMode,
                    "Captions: ${if (captionsEnabled) "ON" else "OFF"}" to captionsEnabled,
                    "Lock controls" to isLocked
                ),
                onSelect = { idx ->
                    showSettingsSheet = false
                    when (idx) {
                        0 -> showQualitySheet = true
                        1 -> showAudioQualitySheet = true
                        2 -> showSpeedMenu = true
                        3 -> ambientGlow = !ambientGlow
                        4 -> onToggleAudioOnly()
                        5 -> showCaptionSheet = true
                        6 -> isLocked = !isLocked
                    }
                },
                onDismiss = { showSettingsSheet = false }
            )
        }
        if (showInfoSheet) {
            TubeInfoBottomSheet(
                title = playback?.title ?: video.title,
                channel = playback?.channelName ?: video.channelName,
                views = playback?.viewCountLabel ?: video.viewCountLabel,
                description = playback?.description?.ifBlank { "Ad-free playback powered by Kizaku YouTube." } ?: "Ad-free playback powered by Kizaku YouTube.",
                onDismiss = { showInfoSheet = false }
            )
        }
        AnimatedVisibility(
            visible = showMoreVideosSheet,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            TubeMoreVideosDrawer(
                videos = relatedVideos.ifEmpty { queue.filter { it.id != video.id } },
                onSelect = { next -> showMoreVideosSheet = false; onSelectVideo(next) },
                onDismiss = { showMoreVideosSheet = false }
            )
        }
    }
}

@Composable
internal fun TubeCommentsBottomSheet(
    comments: List<TubeCommentItem>,
    totalCountLabel: String? = null,
    hasMore: Boolean = false,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    isSignedIn: Boolean = false,
    onLoadMore: () -> Unit = {},
    onPostComment: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 280.dp, max = 540.dp)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(Color(0xEC14161D))
                .border(0.9.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .navigationBarsPadding()
                .clickable(enabled = false) {}
        ) {
            TubeCommentsContent(comments, totalCountLabel, hasMore, isLoading, isLoadingMore, isSignedIn, onLoadMore, onPostComment, onDismiss)
        }
    }
}

@Composable
private fun TubeCommentsContent(
    comments: List<TubeCommentItem>,
    totalCountLabel: String? = null,
    hasMore: Boolean = false,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    isSignedIn: Boolean,
    onLoadMore: () -> Unit,
    onPostComment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(listState, comments.size, hasMore, isLoadingMore) {
        if (!hasMore || isLoadingMore) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 5 && last >= info.totalItemsCount - 4
        }.collect { nearEnd ->
            if (nearEnd && hasMore && !isLoadingMore) onLoadMore()
        }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Comments", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val badge = totalCountLabel?.takeIf { it.isNotBlank() }
                    ?: if (comments.isNotEmpty()) "${comments.size}${if (hasMore) "+" else ""}" else ""
                if (badge.isNotBlank()) {
                    Text(badge, color = Color.White.copy(alpha = 0.58f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(22.dp).clickable(onClick = onDismiss))
        }

        // MeeTube-style comment composer box (posts directly when signed in!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(TubeRed),
                    decorationBox = { inner ->
                        if (draft.isEmpty()) {
                            Text(if (isSignedIn) "Add a comment…" else "Sign in in You tab to comment", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                        }
                        inner()
                    }
                )
            }
            if (draft.isNotBlank()) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Post comment",
                    tint = TubeRed,
                    modifier = Modifier.size(20.dp).clickable {
                        onPostComment(draft)
                        draft = ""
                    }
                )
            }
        }

        when {
            isLoading && comments.isEmpty() -> {
                Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TubeRed, strokeWidth = 2.5.dp)
                }
            }
            comments.isEmpty() -> {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    Text("No comments loaded for this video.", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    itemsIndexed(comments, key = { idx, c -> "${idx}_${c.author}_${c.text.take(20)}" }) { _, c ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF252932)), contentAlignment = Alignment.Center) {
                                if (!c.avatarUrl.isNullOrBlank()) AsyncImage(model = c.avatarUrl, contentDescription = c.author, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                else Text(c.author.take(1).uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(listOfNotNull(c.author, c.timeLabel.takeIf { it.isNotBlank() }).joinToString(" · "), color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                                Text(c.text, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                                if (c.likeLabel.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.ThumbUp, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(13.dp))
                                        Text(c.likeLabel, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (isLoadingMore) {
                        item(key = "comments_loading_more") {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = TubeRed, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            }
                        }
                    } else if (hasMore) {
                        item(key = "comments_load_more_btn") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .clickable(onClick = onLoadMore)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Load more comments", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TubePlayerSurfaceBox(exoPlayer: ExoPlayer, video: TubeVideo, audioOnlyMode: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (audioOnlyMode) {
            AsyncImage(model = video.thumbnailUrl, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.52f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Headphones, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Text("Audio-only mode", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        player = exoPlayer
                    }
                },
                update = { view -> if (view.player !== exoPlayer) view.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun TubeMeeTubeHudOverlay(
    visible: Boolean,
    video: TubeVideo,
    isLocked: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    errorMessage: String?,
    positionMs: Long,
    durationMs: Long,
    sliderPosition: Float,
    selectedQualityLabel: String,
    playbackSpeed: Float,
    audioOnlyMode: Boolean,
    captionsEnabled: Boolean,
    isFullscreen: Boolean,
    isLiked: Boolean,
    isDisliked: Boolean,
    seekFeedbackText: String?,
    onCollapse: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onCast: () -> Unit,
    onToggleCaptions: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleLock: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onSpeedClick: () -> Unit,
    onQualityClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onCommentClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onShareClick: () -> Unit,
    onSparkleClick: () -> Unit,
    onMoreVideosClick: () -> Unit,
    onRetry: () -> Unit
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(colorStops = arrayOf(0.0f to Color.Black.copy(alpha = 0.62f), 0.35f to Color.Black.copy(alpha = 0.14f), 0.70f to Color.Black.copy(alpha = 0.22f), 1.0f to Color.Black.copy(alpha = 0.72f)))
            )
        ) {
            if (isLocked) {
                Box(modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp).size(44.dp).clip(CircleShape).background(GlassControlBg).border(1.dp, GlassControlBorder, CircleShape).clickable(onClick = onToggleLock), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Lock, "Unlock", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            } else {
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = if (isFullscreen) 22.dp else 10.dp, vertical = if (isFullscreen) 16.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 10.dp else 8.dp)
                ) {
                    GlassCircleControl(Icons.Outlined.KeyboardArrowDown, "Collapse", onCollapse, if (isFullscreen) 46 else 34)
                    GlassCircleControl(Icons.Outlined.Headphones, "Audio-only", onToggleAudioOnly, if (isFullscreen) 46 else 34, audioOnlyMode)
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(video.title, color = Color.White, fontSize = if (isFullscreen) 16.sp else 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (isFullscreen && (video.channelHandle.isNotBlank() || video.channelName.isNotBlank())) {
                            Text(
                                text = video.channelHandle.ifBlank { video.channelName },
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    GlassCircleControl(Icons.Outlined.Cast, "Cast", onCast, if (isFullscreen) 46 else 34)
                    GlassCircleControl(Icons.Outlined.ClosedCaption, "Captions", onToggleCaptions, if (isFullscreen) 46 else 34, captionsEnabled)
                    GlassCircleControl(Icons.Outlined.Settings, "Settings", onOpenSettings, if (isFullscreen) 46 else 34)
                }

                if (isFullscreen) {
                    Box(modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp).size(48.dp).clip(CircleShape).background(GlassControlBg).border(1.dp, GlassControlBorder, CircleShape).clickable(onClick = onToggleLock), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.LockOpen, "Lock", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }

                Box(modifier = Modifier.align(Alignment.Center)) {
                    when {
                        errorMessage != null -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.78f)).border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Text(errorMessage, color = Color.White, fontSize = 12.5.sp)
                            Box(modifier = Modifier.clip(CircleShape).background(TubeRed).clickable(onClick = onRetry).padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        isBuffering -> CircularProgressIndicator(color = Color.White, strokeWidth = 3.5.dp, modifier = Modifier.size(if (isFullscreen) 56.dp else 44.dp))
                        else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 32.dp else 18.dp)) {
                            GlassCircleControl(Icons.Outlined.SkipPrevious, "Prev", onPrev, if (isFullscreen) 60 else 38)
                            Box(modifier = Modifier.size(if (isFullscreen) 84.dp else 52.dp).clip(CircleShape).background(Color(0x9932343A)).border(1.4.dp, Color.White.copy(alpha = 0.50f), CircleShape).clickable(onClick = onTogglePlayPause), contentAlignment = Alignment.Center) {
                                Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (isPlaying) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(if (isFullscreen) 48.dp else 28.dp))
                            }
                            GlassCircleControl(Icons.Outlined.SkipNext, "Next", onNext, if (isFullscreen) 60 else 38)
                        }
                    }
                }

                if (seekFeedbackText != null) {
                    Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.72f)).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape).padding(horizontal = 14.dp, vertical = 5.dp)) {
                        Text(seekFeedbackText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = if (isFullscreen) 22.dp else 10.dp, vertical = if (isFullscreen) 12.dp else 4.dp), verticalArrangement = Arrangement.spacedBy(if (isFullscreen) 6.dp else 2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.clip(CircleShape).background(GlassControlBg).border(1.dp, GlassControlBorder, CircleShape).padding(horizontal = if (isFullscreen) 14.dp else 12.dp, vertical = if (isFullscreen) 6.dp else 5.dp)) {
                            Text("${formatTime(positionMs)} / ${formatTime(durationMs)}", color = Color.White, fontSize = if (isFullscreen) 13.sp else 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 8.dp else 6.dp)) {
                            GlassPillChip(formatSpeedLabel(playbackSpeed), onSpeedClick)
                            GlassPillChip(selectedQualityLabel.substringBefore(" "), onQualityClick)
                            GlassCircleControl(if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen, "Fullscreen", onToggleFullscreen, if (isFullscreen) 42 else 34)
                        }
                    }
                    Slider(
                        value = sliderPosition,
                        onValueChange = onScrubChange,
                        onValueChangeFinished = onScrubFinish,
                        colors = SliderDefaults.colors(thumbColor = TubeRed, activeTrackColor = TubeRed, inactiveTrackColor = Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth().height(if (isFullscreen) 28.dp else 24.dp)
                    )
                    if (isFullscreen) {
                        Row(modifier = Modifier.fillMaxWidth().navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(modifier = Modifier.clip(CircleShape).background(GlassControlBg).border(1.dp, GlassControlBorder, CircleShape).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                Icon(if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp, "Like", tint = if (isLiked) TubeRed else Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onToggleLike))
                                Icon(if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown, "Dislike", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onToggleDislike))
                                Icon(Icons.Outlined.ChatBubbleOutline, "Comments", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onCommentClick))
                                Icon(Icons.Outlined.Download, "Download", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onDownloadClick))
                                Icon(Icons.Outlined.Share, "Share", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onShareClick))
                                Icon(Icons.Outlined.AutoAwesome, "Info", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onSparkleClick))
                            }
                            Row(modifier = Modifier.clip(CircleShape).background(GlassControlBg).border(1.dp, GlassControlBorder, CircleShape).clickable(onClick = onMoreVideosClick).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Text("More videos", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCircleControl(icon: ImageVector, description: String, onClick: () -> Unit, sizeDp: Int = 38, highlighted: Boolean = false) {
    Box(
        modifier = Modifier.size(sizeDp.dp).clip(CircleShape).background(if (highlighted) TubeRed.copy(alpha = 0.55f) else GlassControlBg).border(1.dp, if (highlighted) Color.White.copy(alpha = 0.55f) else GlassControlBorder, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size((sizeDp * 0.5f).dp))
    }
}

@Composable
private fun GlassPillChip(label: String, onClick: () -> Unit) {
    Box(modifier = Modifier.clip(CircleShape).background(GlassControlBg).border(1.dp, GlassControlBorder, CircleShape).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 5.dp)) {
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WatchGlassPill(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = Color.White) {
    Row(
        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.11f)).border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun TubeGlassOptionDialog(title: String, options: List<Pair<String, Boolean>>, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    TubeSettingsSheet(null, options, onSelect, onDismiss, title)
}

@Composable
private fun TubeInfoBottomSheet(title: String, channel: String, views: String, description: String, onDismiss: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)).clickable(onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color(0xCC14161D)).border(0.9.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).navigationBarsPadding().clickable(enabled = false) {}.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Description", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(22.dp).clickable(onClick = onDismiss))
            }
            Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(listOf(channel, views).filter { it.isNotBlank() }.joinToString(" · "), color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            Text(description.take(1400), color = Color.White.copy(alpha = 0.84f), fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun TubeMoreVideosDrawer(videos: List<TubeVideo>, onSelect: (TubeVideo) -> Unit, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color(0xCC12141A)).border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("More videos", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(20.dp).clickable(onClick = onDismiss))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(videos, key = { it.id }) { item ->
                Column(modifier = Modifier.width(176.dp).clickable { onSelect(item) }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    AsyncImage(model = item.thumbnailUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color(0xCC1E2128)))
                    Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

internal fun shareTubeVideo(context: Context, video: TubeVideo) {
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${video.id}")
    }
    runCatching { context.startActivity(Intent.createChooser(share, video.title)) }
}

internal fun formatSpeedLabel(speed: Float): String =
    if (speed == 1.0f) "1x" else "${speed.toString().trimEnd('0').trimEnd('.')}x"

internal fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

private tailrec fun Context.findTubeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findTubeActivity()
    else -> null
}

@Composable
private fun TubeUpNextSwitch(channel: String, fromChannel: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().height(50.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f)).border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape).padding(4.dp)
    ) {
        val half = maxWidth / 2
        val x by androidx.compose.animation.core.animateDpAsState(if (fromChannel) half else 0.dp, label = "upNext")
        Box(Modifier.offset(x = x).width(half).fillMaxHeight().clip(CircleShape).background(Color.White))
        Row(Modifier.fillMaxSize()) {
            listOf("All" to false, "From $channel" to true).forEach { (label, value) ->
                Box(Modifier.weight(1f).fillMaxHeight().clickable { onChange(value) }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (value == fromChannel) Color.Black else Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
