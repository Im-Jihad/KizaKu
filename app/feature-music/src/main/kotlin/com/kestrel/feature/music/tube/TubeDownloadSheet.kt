// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kestrel.core.preferences.KizakuModulesStore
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
