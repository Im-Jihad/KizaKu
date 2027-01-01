// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.kestrel.core.preferences.KizakuModulesStore
import kotlinx.coroutines.delay
import java.io.File
import java.nio.ByteBuffer

/**
 * Multi-quality Video & Audio download sheet shared by YouTube Videos, Shorts, and Music.
 */
@Composable
internal fun TubeDownloadQualitySheet(
    video: TubeVideo,
    playback: TubeResolvedPlayback?,
    isLoading: Boolean,
    onSelectVideo: (TubeQualityStream) -> Unit,
    onSelectAudio: (TubeQualityStream) -> Unit,
    onDismiss: () -> Unit
) {
    val videoOptions = playback?.let { pb ->
        (pb.muxedStreams + pb.adaptiveVideoStreams)
            .filter { !it.isHls }
            .sortedWith(
                compareByDescending<TubeQualityStream> { it.height }
                    .thenByDescending { it.isAvc1 }
                    .thenByDescending { it.isMp4 }
                    .thenByDescending { it.isMuxed }
            )
            .distinctBy { "${it.height}p_${if (it.isMp4) "mp4" else "webm"}_${if (it.isMuxed) "mux" else "adp"}" }
    }.orEmpty()
    val audioOptions = playback?.audioStreams
        ?.filter { !it.isHls }
        ?.sortedWith(
            compareByDescending<TubeQualityStream> { it.mimeType.contains("mp4a.40.2", ignoreCase = true) }
                .thenByDescending { it.isOpus }
                .thenByDescending { it.bitrate }
        ).orEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Color(0xF512141A))
                    .border(0.85.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .clickable(enabled = false) {}
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Download Quality", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = video.title,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                when {
                    isLoading -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = TubeRed, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                            Text("Loading available qualities...", color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp)
                        }
                    }
                    videoOptions.isEmpty() && audioOptions.isEmpty() -> Text(
                        text = "No downloadable streams available for this item.",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (videoOptions.isNotEmpty()) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Movie, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                    Text("VIDEO", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            items(videoOptions, key = { "v_${it.itag}_${it.qualityLabel}_${it.isMuxed}" }) { s ->
                                val codecTag = when {
                                    s.isAvc1 -> "MP4 · H.264"
                                    s.isMp4 -> "MP4"
                                    else -> "WebM"
                                }
                                val muxTag = if (s.isMuxed) "Video+Audio" else "HD Merged"
                                val audioHint = if (!s.isMuxed) playback?.audioStream?.contentLength ?: 0L else 0L
                                val sizeHint = (s.contentLength + audioHint).takeIf { it > 0L }
                                    ?.let { KizakuModulesStore.formatBytes(it) } ?: "Auto size"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                        .clickable { onSelectVideo(s) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Outlined.HighQuality, null, tint = if (s.height >= 1080) Color(0xFFFF6D8F) else Color.White, modifier = Modifier.size(20.dp))
                                        Column {
                                            Text(s.qualityLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text("$codecTag · $muxTag", color = Color.White.copy(alpha = 0.60f), fontSize = 11.5.sp)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(sizeHint, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Icon(Icons.Outlined.Download, "Download", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (audioOptions.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Audiotrack, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                    Text("AUDIO ONLY", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            items(audioOptions, key = { "a_${it.itag}_${it.bitrate}" }) { a ->
                                val ext = if (a.isOpus) "WebM" else "M4A"
                                val sizeHint = a.contentLength.takeIf { it > 0L }
                                    ?.let { KizakuModulesStore.formatBytes(it) } ?: "Auto size"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                        .clickable { onSelectAudio(a) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Outlined.Audiotrack, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(20.dp))
                                        Column {
                                            Text(a.audioSpecLabel.ifBlank { a.qualityLabel }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Audio · $ext", color = Color.White.copy(alpha = 0.60f), fontSize = 11.5.sp)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(sizeHint, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Icon(Icons.Outlined.Download, "Download audio", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Losslessly muxes an MP4/H.264 video track and an M4A/AAC audio track into a single `.mp4`
 * using Android's built-in [MediaMuxer] (no transcoding, fast, works on all API levels).
 */
internal fun muxMp4VideoAndAudio(videoFile: File, audioFile: File, outFile: File): Boolean {
    val videoExt = MediaExtractor()
    val audioExt = MediaExtractor()
    var muxer: MediaMuxer? = null
    return try {
        videoExt.setDataSource(videoFile.absolutePath)
        audioExt.setDataSource(audioFile.absolutePath)

        var vTrack = -1
        for (i in 0 until videoExt.trackCount) {
            val mime = videoExt.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/")) {
                vTrack = i
                break
            }
        }
        var aTrack = -1
        for (i in 0 until audioExt.trackCount) {
            val mime = audioExt.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                aTrack = i
                break
            }
        }
        if (vTrack < 0 || aTrack < 0) return false

        videoExt.selectTrack(vTrack)
        audioExt.selectTrack(aTrack)

        val vFmt = videoExt.getTrackFormat(vTrack)
        val aFmt = audioExt.getTrackFormat(aTrack)
        val vMime = vFmt.getString(MediaFormat.KEY_MIME).orEmpty()
        val aMime = aFmt.getString(MediaFormat.KEY_MIME).orEmpty()
        val isWebm = vMime.contains("vp", true) || vMime.contains("av01", true) || aMime.contains("opus", true)
        val outputFormat = if (isWebm) MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM else MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4

        muxer = MediaMuxer(outFile.absolutePath, outputFormat)
        val muxV = muxer.addTrack(vFmt)
        val muxA = muxer.addTrack(aFmt)
        muxer.start()

        val buffer = ByteBuffer.allocate(1024 * 1024)
        val info = MediaCodec.BufferInfo()

        while (true) {
            val sampleSize = videoExt.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            info.offset = 0
            info.size = sampleSize
            info.presentationTimeUs = videoExt.sampleTime
            info.flags = if ((videoExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            muxer.writeSampleData(muxV, buffer, info)
            videoExt.advance()
        }

        while (true) {
            val sampleSize = audioExt.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            info.offset = 0
            info.size = sampleSize
            info.presentationTimeUs = audioExt.sampleTime
            info.flags = if ((audioExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            muxer.writeSampleData(muxA, buffer, info)
            audioExt.advance()
        }

        true
    } catch (_: Throwable) {
        false
    } finally {
        runCatching { muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { videoExt.release() }
        runCatching { audioExt.release() }
    }
}

/**
 * Offline Shorts Pack Downloader dialog allowing users to cache 20–1000 Shorts locally
 * (TikTok-style offline vertical feed).
 */
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TubeShortsPackDialog(
    progress: TubeShortsPackProgress?,
    onStartPack: (count: Int, qualityPref: String) -> Unit,
    onCancelPack: () -> Unit,
    onDismiss: () -> Unit
) {
    val countPresets = remember { listOf(20, 50, 100, 250, 500, 1000) }
    val qualityPresets = remember { listOf("360p", "480p", "720p", "Audio") }
    var selectedCount by remember { mutableStateOf(500) }
    var selectedQuality by remember { mutableStateOf("480p") }
    val running = progress?.isRunning == true

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Color(0xF512141A))
                    .border(0.85.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .clickable(enabled = false) {}
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline Shorts Pack", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Download Shorts to scroll offline like TikTok", color = Color.White.copy(alpha = 0.64f), fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                if (running && progress != null) {
                    val frac = if (progress.targetCount > 0) {
                        (progress.completedCount.toFloat() / progress.targetCount.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${progress.completedCount} / ${progress.targetCount} saved",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                KizakuModulesStore.formatBytes(progress.totalBytes),
                                color = Color(0xFF7DD3FC),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = TubeRed,
                            trackColor = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                        )
                        Text(
                            text = progress.currentTitle.ifBlank { progress.statusLabel },
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (progress.failedCount > 0) {
                            Text(
                                "${progress.failedCount} skipped (unavailable)",
                                color = Color.White.copy(alpha = 0.52f),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onDismiss)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Keep in Background", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(TubeRed)
                                .clickable(onClick = onCancelPack)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Stop & Keep Saved", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text("HOW MANY SHORTS", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        countPresets.forEach { n ->
                            val sel = n == selectedCount
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.10f))
                                    .clickable { selectedCount = n }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    "$n Shorts",
                                    color = if (sel) Color.Black else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text("QUALITY", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        qualityPresets.forEach { q ->
                            val sel = q == selectedQuality
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) TubeRed else Color.White.copy(alpha = 0.10f))
                                    .clickable { selectedQuality = q }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(q, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(TubeRed)
                            .clickable { onStartPack(selectedCount, selectedQuality) }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Download $selectedCount Shorts ($selectedQuality)",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen TikTok-style offline vertical Shorts pager — plays downloaded local Shorts
 * directly from disk with zero internet connection needed.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun TubeOfflineShortsPager(
    shorts: List<TubeSavedDownload>,
    initialIndex: Int = 0,
    onDelete: (TubeSavedDownload) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }

    var progress by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(true) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
    LaunchedEffect(player) {
        while (true) {
            val d = player.duration.coerceAtLeast(0L)
            val p = player.currentPosition.coerceAtLeast(0L)
            progress = if (d > 0L) (p.toFloat() / d.toFloat()).coerceIn(0f, 1f) else 0f
            delay(150L)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (shorts.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("No offline Shorts left", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier.clip(CircleShape).background(Color.White).clickable(onClick = onClose).padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text("Back", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            val safeStart = initialIndex.coerceIn(0, shorts.lastIndex)
            val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { shorts.size })
            val currentItem = shorts[pagerState.currentPage.coerceIn(0, shorts.lastIndex)]
            LaunchedEffect(currentItem.localPath) {
                progress = 0f
                val file = File(currentItem.localPath)
                if (file.exists()) {
                    player.setMediaItem(MediaItem.fromUri(file.toURI().toString()))
                    player.prepare()
                    player.playWhenReady = true
                }
            }

            VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val item = shorts[page]
                val isCurrent = page == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            if (isCurrent) {
                                if (player.isPlaying) player.pause() else player.play()
                            }
                        }
                ) {
                    if (isCurrent) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    this.player = player
                                }
                            },
                            update = { view -> if (view.player !== player) view.player = player },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = item.video.thumbnailUrl,
                            contentDescription = item.video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.42f),
                                    0.22f to Color.Transparent,
                                    0.62f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                    )
                    if (isCurrent && !isPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }

                    // Bottom creator & video info
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 76.dp, bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val handle = item.video.channelHandle.ifBlank { item.video.channelName }.ifBlank { "Offline Short" }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier.clip(CircleShape).background(TubeRed).padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("OFFLINE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(handle, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(item.video.title, color = Color.White, fontSize = 13.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${item.qualityLabel} · ${KizakuModulesStore.formatBytes(item.sizeBytes)}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.5.sp
                        )
                    }

                    // Right action rail
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 14.dp, bottom = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                if (player.isPlaying) player.pause() else player.play()
                            }
                        ) {
                            Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, "Toggle", tint = Color.White, modifier = Modifier.size(30.dp))
                            Text(if (isPlaying) "Pause" else "Play", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onDelete(item) }
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, "Delete", tint = Color(0xFFFF6B81), modifier = Modifier.size(28.dp))
                            Text("Delete", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (isCurrent) {
                        Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().height(2.5.dp).background(Color.White.copy(alpha = 0.22f))) {
                            Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().background(TubeRed))
                        }
                    }
                }
            }

            // Top bar
            Row(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.clickable(onClick = onClose)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(26.dp))
                    Text(
                        "Offline Shorts (${pagerState.currentPage + 1}/${shorts.size})",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
