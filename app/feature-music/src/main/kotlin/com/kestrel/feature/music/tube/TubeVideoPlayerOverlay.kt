// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.Locale

private val GlassControlBg = Color(0x78282A2F)
private val GlassControlBorder = Color(0x3EFFFFFF)

/**
 * Dedicated MeeTube-style Liquid Glass video player (completely separate from Kizaku's own movie player).
 * Matches the landscape MeeTube player screenshot:
 * - Top glass controls: collapse chevron, headphones (audio-only mode), title, cast, CC, settings
 * - Center glass controls: lock, prev, large circular play/pause, next
 * - Bottom row: time pill, speed pill (1x), quality pill (1080p), fullscreen/rotate toggle
 * - Red scrubber bar + bottom glass action capsule (like, dislike, comment, download, share, sparkle) + More videos pill
 */
@Composable
internal fun TubeVideoPlayerOverlay(
    video: TubeVideo,
    queue: List<TubeVideo>,
    exoPlayer: ExoPlayer,
    playback: TubeResolvedPlayback?,
    isResolving: Boolean,
    errorMessage: String?,
    selectedQualityLabel: String,
    playbackSpeed: Float,
    audioOnlyMode: Boolean,
    isFullscreen: Boolean,
    isLiked: Boolean,
    isDisliked: Boolean,
    relatedVideos: List<TubeVideo>,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSelectVideo: (TubeVideo) -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrev: () -> Unit,
    onSelectQuality: (TubeQualityStream) -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onDownloadClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var captionsEnabled by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showMoreVideosSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var isBuffering by remember { mutableStateOf(exoPlayer.playbackState == Player.STATE_BUFFERING) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    // Manage landscape & immersive system bars when fullscreen is active
    DisposableEffect(isFullscreen) {
        val activity = context.findTubeActivity()
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (isFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insetsController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                insetsController?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
            }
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
            delay(350L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isLocked, showQualityMenu, showSpeedMenu, showMoreVideosSheet, showSettingsSheet, showInfoSheet) {
        if (controlsVisible && isPlaying && !isLocked && !showQualityMenu && !showSpeedMenu && !showMoreVideosSheet && !showSettingsSheet && !showInfoSheet) {
            delay(4000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(850L)
            seekFeedbackText = null
        }
    }

    BackHandler {
        when {
            showMoreVideosSheet -> showMoreVideosSheet = false
            showSettingsSheet -> showSettingsSheet = false
            showInfoSheet -> showInfoSheet = false
            showQualityMenu -> showQualityMenu = false
            showSpeedMenu -> showSpeedMenu = false
            isFullscreen -> onToggleFullscreen()
            else -> onMinimize()
        }
    }

    val sliderPosition = if (scrubbing) {
        scrubValue
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isFullscreen, isLocked) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (!isLocked && dragAmount > 26f) {
                        if (isFullscreen) onToggleFullscreen() else onMinimize()
                    }
                }
            }
    ) {
        if (isFullscreen) {
            // Fullscreen landscape MeeTube player matching the uploaded screenshot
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
                                    val next = (exoPlayer.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L))
                                    exoPlayer.seekTo(next)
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
                onCollapse = { onToggleFullscreen() },
                onToggleAudioOnly = onToggleAudioOnly,
                onCast = { Toast.makeText(context, "Cast ready when device is on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                onToggleCaptions = {
                    captionsEnabled = !captionsEnabled
                    Toast.makeText(context, if (captionsEnabled) "Captions enabled" else "Captions off", Toast.LENGTH_SHORT).show()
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
                onQualityClick = { showQualityMenu = true },
                onToggleFullscreen = onToggleFullscreen,
                onToggleLike = onToggleLike,
                onToggleDislike = onToggleDislike,
                onCommentClick = { showInfoSheet = true },
                onDownloadClick = onDownloadClick,
                onShareClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${video.id}")
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, video.title)) }
                },
                onSparkleClick = { showInfoSheet = true },
                onMoreVideosClick = { showMoreVideosSheet = true },
                onRetry = onRetry
            )
        } else {
            // Portrait compact watch page: 16:9 player with MeeTube glass HUD + actions + related feed
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0B0E))
                    .statusBarsPadding()
            ) {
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
                                        val next = (exoPlayer.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L))
                                        exoPlayer.seekTo(next)
                                        seekFeedbackText = if (delta < 0) "−10s" else "+10s"
                                    }
                                }
                            )
                        }
                ) {
                    TubePlayerSurfaceBox(
                        exoPlayer = exoPlayer,
                        video = video,
                        audioOnlyMode = audioOnlyMode,
                        modifier = Modifier.fillMaxSize()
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
                        isFullscreen = false,
                        isLiked = isLiked,
                        isDisliked = isDisliked,
                        seekFeedbackText = seekFeedbackText,
                        onCollapse = onMinimize,
                        onToggleAudioOnly = onToggleAudioOnly,
                        onCast = { Toast.makeText(context, "Cast ready when device is on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                        onToggleCaptions = {
                            captionsEnabled = !captionsEnabled
                            Toast.makeText(context, if (captionsEnabled) "Captions enabled" else "Captions off", Toast.LENGTH_SHORT).show()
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
                        onQualityClick = { showQualityMenu = true },
                        onToggleFullscreen = onToggleFullscreen,
                        onToggleLike = onToggleLike,
                        onToggleDislike = onToggleDislike,
                        onCommentClick = { showInfoSheet = true },
                        onDownloadClick = onDownloadClick,
                        onShareClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${video.id}")
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, video.title)) }
                        },
                        onSparkleClick = { showInfoSheet = true },
                        onMoreVideosClick = { showMoreVideosSheet = true },
                        onRetry = onRetry
                    )
                }

                // Scrollable watch page details + glass action row + up next videos
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = playback?.title ?: video.title,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp
                            )
                            Text(
                                text = listOfNotNull(
                                    (playback?.channelName ?: video.channelName).takeIf { it.isNotBlank() },
                                    (playback?.viewCountLabel ?: video.viewCountLabel).takeIf { it.isNotBlank() },
                                    video.publishedLabel.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 12.5.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            // Glass action pill bar matching MeeTube aesthetic
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                WatchActionChip(
                                    icon = if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    label = if (isLiked) "Liked" else "Like",
                                    tint = if (isLiked) TubeRed else Color.White,
                                    onClick = onToggleLike
                                )
                                WatchActionChip(
                                    icon = if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                    label = "Dislike",
                                    tint = if (isDisliked) Color.White else Color.White.copy(alpha = 0.8f),
                                    onClick = onToggleDislike
                                )
                                WatchActionChip(
                                    icon = Icons.Outlined.Download,
                                    label = "Save",
                                    onClick = onDownloadClick
                                )
                                WatchActionChip(
                                    icon = Icons.Outlined.Share,
                                    label = "Share",
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${video.id}")
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, video.title)) }
                                    }
                                )
                                WatchActionChip(
                                    icon = Icons.Outlined.AutoAwesome,
                                    label = "Info",
                                    onClick = { showInfoSheet = true }
                                )
                                WatchActionChip(
                                    icon = Icons.Outlined.Close,
                                    label = "Close",
                                    onClick = onClose
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Up next",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    val nextList = relatedVideos.ifEmpty { queue.filter { it.id != video.id } }
                    items(nextList, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectVideo(item) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(146.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1A1C22))
                            ) {
                                AsyncImage(
                                    model = item.thumbnailUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (item.durationLabel.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color.Black.copy(alpha = 0.78f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(item.durationLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        item.channelName.takeIf { it.isNotBlank() },
                                        item.viewCountLabel.takeIf { it.isNotBlank() }
                                    ).joinToString(" · "),
                                    color = Color.White.copy(alpha = 0.62f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Glass sheets for Speed, Quality, Settings, Info, and More Videos
        if (showSpeedMenu) {
            TubeGlassOptionDialog(
                title = "Playback speed",
                options = speedOptions.map { formatSpeedLabel(it) to (it == playbackSpeed) },
                onSelect = { idx ->
                    onChangeSpeed(speedOptions[idx])
                    showSpeedMenu = false
                },
                onDismiss = { showSpeedMenu = false }
            )
        }
        if (showQualityMenu) {
            val streams = playback?.videoStreams.orEmpty()
            val qualityLabels = buildList {
                if (!playback?.hlsUrl.isNullOrBlank()) add("Auto (HLS)")
                streams.forEach { add(it.qualityLabel) }
            }.ifEmpty { listOf(selectedQualityLabel) }
            TubeGlassOptionDialog(
                title = "Video quality",
                options = qualityLabels.map { it to (it == selectedQualityLabel || it.startsWith(selectedQualityLabel)) },
                onSelect = { idx ->
                    val label = qualityLabels[idx]
                    val target = if (label.startsWith("Auto") && !playback?.hlsUrl.isNullOrBlank()) {
                        TubeQualityStream("Auto", 1080, playback!!.hlsUrl!!, MimeTypes.APPLICATION_M3U8, isHls = true, isMuxed = true)
                    } else {
                        streams.firstOrNull { it.qualityLabel == label }
                    }
                    if (target != null) onSelectQuality(target)
                    showQualityMenu = false
                },
                onDismiss = { showQualityMenu = false }
            )
        }
        if (showSettingsSheet) {
            TubeGlassOptionDialog(
                title = "Player settings",
                options = listOf(
                    "Quality: $selectedQualityLabel" to false,
                    "Speed: ${formatSpeedLabel(playbackSpeed)}" to false,
                    "Audio-only mode: ${if (audioOnlyMode) "ON" else "OFF"}" to audioOnlyMode,
                    "Captions: ${if (captionsEnabled) "ON" else "OFF"}" to captionsEnabled,
                    "Lock controls" to isLocked
                ),
                onSelect = { idx ->
                    showSettingsSheet = false
                    when (idx) {
                        0 -> showQualityMenu = true
                        1 -> showSpeedMenu = true
                        2 -> onToggleAudioOnly()
                        3 -> captionsEnabled = !captionsEnabled
                        4 -> isLocked = !isLocked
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
                description = playback?.description?.ifBlank { "Ad-free playback powered by Kizaku YouTube." }
                    ?: "Ad-free playback powered by Kizaku YouTube.",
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
                onSelect = { next ->
                    showMoreVideosSheet = false
                    onSelectVideo(next)
                },
                onDismiss = { showMoreVideosSheet = false }
            )
        }
    }
}

@Composable
private fun TubePlayerSurfaceBox(
    exoPlayer: ExoPlayer,
    video: TubeVideo,
    audioOnlyMode: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (audioOnlyMode) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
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
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) view.player = exoPlayer
                },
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
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.62f),
                            0.35f to Color.Black.copy(alpha = 0.20f),
                            0.70f to Color.Black.copy(alpha = 0.26f),
                            1.0f to Color.Black.copy(alpha = 0.72f)
                        )
                    )
                )
        ) {
            if (isLocked) {
                // Only show unlock glass pill when locked
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 24.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(GlassControlBg)
                        .border(1.dp, GlassControlBorder, CircleShape)
                        .clickable(onClick = onToggleLock),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = "Unlock", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            } else {
                // TOP ROW: Collapse chevron, Headphones, Title, Cast, CC, Settings
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = if (isFullscreen) 18.dp else 10.dp, vertical = if (isFullscreen) 14.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassCircleControl(Icons.Outlined.KeyboardArrowDown, "Collapse", onCollapse, sizeDp = if (isFullscreen) 42 else 34)
                    GlassCircleControl(
                        icon = Icons.Outlined.Headphones,
                        description = "Audio-only mode",
                        onClick = onToggleAudioOnly,
                        sizeDp = if (isFullscreen) 42 else 34,
                        highlighted = audioOnlyMode
                    )
                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = if (isFullscreen) 15.sp else 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (isFullscreen) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    GlassCircleControl(Icons.Outlined.Cast, "Cast", onCast, sizeDp = if (isFullscreen) 42 else 34)
                    GlassCircleControl(
                        icon = Icons.Outlined.ClosedCaption,
                        description = "Captions",
                        onClick = onToggleCaptions,
                        sizeDp = if (isFullscreen) 42 else 34,
                        highlighted = captionsEnabled
                    )
                    GlassCircleControl(Icons.Outlined.Settings, "Settings", onOpenSettings, sizeDp = if (isFullscreen) 42 else 34)
                }

                // LEFT LOCK BUTTON (fullscreen matches screenshot)
                if (isFullscreen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 24.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(GlassControlBg)
                            .border(1.dp, GlassControlBorder, CircleShape)
                            .clickable(onClick = onToggleLock),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = "Lock controls", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                // CENTER CONTROLS: Prev, Play/Pause, Next (or Error/Loading)
                Box(modifier = Modifier.align(Alignment.Center)) {
                    when {
                        errorMessage != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 18.dp, vertical = 12.dp)
                            ) {
                                Text(errorMessage, color = Color.White, fontSize = 12.5.sp)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(TubeRed)
                                        .clickable(onClick = onRetry)
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        isBuffering -> {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                        else -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 24.dp else 18.dp)
                            ) {
                                GlassCircleControl(Icons.Outlined.SkipPrevious, "Previous", onPrev, sizeDp = if (isFullscreen) 48 else 38)
                                Box(
                                    modifier = Modifier
                                        .size(if (isFullscreen) 68.dp else 52.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x8832343A))
                                        .border(1.2.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                                        .clickable(onClick = onTogglePlayPause),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(if (isFullscreen) 36.dp else 28.dp)
                                    )
                                }
                                GlassCircleControl(Icons.Outlined.SkipNext, "Next", onNext, sizeDp = if (isFullscreen) 48 else 38)
                            }
                        }
                    }
                }

                // Double-tap seek pill
                if (seekFeedbackText != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 66.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(seekFeedbackText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // BOTTOM CONTROLS: Time pill, Speed pill, Quality pill, Expand, Red Scrubber, Action Bar (fullscreen)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = if (isFullscreen) 18.dp else 10.dp, vertical = if (isFullscreen) 10.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isFullscreen) 4.dp else 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Time glass pill
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(GlassControlBg)
                                .border(1.dp, GlassControlBorder, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GlassPillChip(label = formatSpeedLabel(playbackSpeed), onClick = onSpeedClick)
                            GlassPillChip(label = selectedQualityLabel.substringBefore(" "), onClick = onQualityClick)
                            GlassCircleControl(
                                icon = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                description = "Toggle fullscreen",
                                onClick = onToggleFullscreen,
                                sizeDp = 34
                            )
                        }
                    }

                    // Smooth YouTube-red seekbar
                    Slider(
                        value = sliderPosition,
                        onValueChange = onScrubChange,
                        onValueChangeFinished = onScrubFinish,
                        colors = SliderDefaults.colors(
                            thumbColor = TubeRed,
                            activeTrackColor = TubeRed,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    )

                    if (isFullscreen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Bottom-left glass action capsule matching screenshot
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(GlassControlBg)
                                    .border(1.dp, GlassControlBorder, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = "Like",
                                    tint = if (isLiked) TubeRed else Color.White,
                                    modifier = Modifier.size(19.dp).clickable(onClick = onToggleLike)
                                )
                                Icon(
                                    imageVector = if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                    contentDescription = "Dislike",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp).clickable(onClick = onToggleDislike)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = "Info & comments",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp).clickable(onClick = onCommentClick)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = "Download",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp).clickable(onClick = onDownloadClick)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp).clickable(onClick = onShareClick)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = "Summary",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp).clickable(onClick = onSparkleClick)
                                )
                            }

                            // Bottom-right "^ More videos" toggle matching screenshot
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(GlassControlBg)
                                    .border(1.dp, GlassControlBorder, CircleShape)
                                    .clickable(onClick = onMoreVideosClick)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("More videos", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCircleControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    sizeDp: Int = 38,
    highlighted: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (highlighted) TubeRed.copy(alpha = 0.55f) else GlassControlBg)
            .border(1.dp, if (highlighted) Color.White.copy(alpha = 0.55f) else GlassControlBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size((sizeDp * 0.5f).dp))
    }
}

@Composable
private fun GlassPillChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(GlassControlBg)
            .border(1.dp, GlassControlBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WatchActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun TubeGlassOptionDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(268.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xEE181B21))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
            options.forEachIndexed { idx, (label, selected) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) TubeRed.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                        .border(1.dp, if (selected) TubeRed.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, color = Color.White, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    if (selected) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(TubeRed))
                    }
                }
            }
        }
    }
}

@Composable
private fun TubeInfoBottomSheet(
    title: String,
    channel: String,
    views: String,
    description: String,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color(0xF514161B))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .navigationBarsPadding()
                .clickable(enabled = false) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Video details", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(22.dp).clickable(onClick = onDismiss))
            }
            Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(listOf(channel, views).filter { it.isNotBlank() }.joinToString(" · "), color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            Text(description.take(900), color = Color.White.copy(alpha = 0.8f), fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun TubeMoreVideosDrawer(
    videos: List<TubeVideo>,
    onSelect: (TubeVideo) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(Color(0xF0121418))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("More videos", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(20.dp).clickable(onClick = onDismiss))
        }
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(videos, key = { it.id }) { item ->
                Column(
                    modifier = Modifier
                        .width(176.dp)
                        .clickable { onSelect(item) },
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E2128))
                    )
                    Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

internal fun createTubeMediaItem(stream: TubeQualityStream): MediaItem {
    val builder = MediaItem.Builder().setUri(stream.url)
    if (stream.isHls) {
        builder.setMimeType(MimeTypes.APPLICATION_M3U8)
    }
    return builder.build()
}

internal fun formatSpeedLabel(speed: Float): String =
    if (speed == 1.0f) "1x" else "${speed.toString().trimEnd('0').trimEnd('.')}x"

internal fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

private tailrec fun Context.findTubeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findTubeActivity()
    else -> null
}
