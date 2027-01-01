// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.details

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.TrafficStats
import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kestrel.domain.model.Episode
import com.kestrel.domain.model.MediaDetails
import kotlinx.coroutines.delay
import java.util.Locale

private val FindingCrimson = Color(0xFFE50914)

/**
 * Full-screen "Finding sources..." screen shown while auto-selecting the best server.
 * Styled after the clean backdrop + vertical crimson divider + progress/speed layout,
 * displaying the **title poster** on the left side of the divider.
 */
@Composable
internal fun FindingSourcesOverlay(
    details: MediaDetails,
    episode: Episode?,
    completedCount: Int,
    totalCount: Int,
    foundStreamCount: Int,
    isHandingOffToPlayer: Boolean = false,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    val activity = remember(context) { context.findFindingSourcesActivity() }
    val cancelledRef = remember { booleanArrayOf(false) }
    val handingOffState = androidx.compose.runtime.rememberUpdatedState(isHandingOffToPlayer)
    val handleCancel = {
        cancelledRef[0] = true
        activity?.let { act ->
            val controller = act.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
            controller?.show(WindowInsetsCompat.Type.systemBars())
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onCancel()
    }
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            // Restore orientation & system bars whenever leaving FindingSourcesOverlay
            // unless we are directly handing off into PlayerScreen (autoPlayEvent > 0).
            if (cancelledRef[0] || !handingOffState.value) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = if (prevOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                } else {
                    prevOrientation
                }
            }
        }
    }

    var speedBytesPerSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val uid = Process.myUid()
        var prevBytes = TrafficStats.getUidRxBytes(uid)
        var prevTime = System.currentTimeMillis()
        while (true) {
            delay(650L)
            val nowBytes = TrafficStats.getUidRxBytes(uid)
            val nowTime = System.currentTimeMillis()
            val dtMs = (nowTime - prevTime).coerceAtLeast(1L)
            if (prevBytes >= 0L && nowBytes >= prevBytes) {
                speedBytesPerSec = ((nowBytes - prevBytes) * 1000L) / dtMs
            }
            prevBytes = nowBytes
            prevTime = nowTime
        }
    }

    val backdropUrl = details.backdropUrl?.takeIf { it.isNotBlank() } ?: details.posterUrl
    val posterUrl = details.posterUrl?.takeIf { it.isNotBlank() } ?: backdropUrl
    val showEyebrow = if (episode != null) details.title else (details.year?.toString() ?: details.providerName)
    val mainHeadline = when {
        episode != null && episode.name.isNotBlank() -> episode.name
        episode?.episodeNumber != null -> "Episode ${episode.episodeNumber}"
        else -> details.title
    }
    val subLine = when {
        episode?.season != null && episode.episodeNumber != null ->
            "Season ${episode.season} · Episode ${episode.episodeNumber}"
        episode?.episodeNumber != null -> "Episode ${episode.episodeNumber}"
        else -> listOfNotNull(
            details.type.name.replace('_', ' ').lowercase(Locale.US)
                .replaceFirstChar { it.uppercaseChar() },
            details.durationMinutes?.takeIf { it > 0 }?.let { "${it}m" }
        ).joinToString(" · ")
    }

    val infiniteTransition = rememberInfiniteTransition(label = "finding_sources_pulse")
    val sweepFraction by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_fraction"
    )
    val targetFraction = if (totalCount > 0 && completedCount > 0) {
        (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0.10f, 0.96f)
    } else {
        sweepFraction
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360),
        label = "progress_head"
    )

    val statusText = when {
        foundStreamCount > 0 -> "Starting best source ($foundStreamCount found)..."
        totalCount > 0 && completedCount > 0 -> "Finding sources... ($completedCount/$totalCount)"
        else -> "Finding sources..."
    }
    val speedText = formatTransferSpeed(speedBytesPerSec)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06070A))
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Dark cinematic scrim matching the clean high-contrast loading aesthetic
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xEB07080B),
                            0.45f to Color(0xD407080B),
                            1.0f to Color(0xC207080B)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xB8050608),
                            0.5f to Color(0x70050608),
                            1.0f to Color(0xCC050608)
                        )
                    )
                )
        )

        // Subtle back/cancel button
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .border(0.75.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                .clickable(onClick = handleCancel),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Cancel",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val isWide = maxWidth >= 520.dp
            val posterWidth = if (isWide) 136.dp else 104.dp
            val dividerHeight = if (isWide) 204.dp else 156.dp
            val headlineSize = if (isWide) 32.sp else 23.sp
            val contentGap = if (isWide) 30.dp else 18.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(contentGap)
            ) {
                // Title poster (replaces the giant episode number from the reference layout)
                Box(
                    modifier = Modifier
                        .width(posterWidth)
                        .aspectRatio(2f / 3f)
                        .shadow(16.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF151820))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!posterUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = details.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = details.title.take(2).uppercase(Locale.US),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Vertical crimson accent divider line
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(dividerHeight)
                        .clip(CircleShape)
                        .background(FindingCrimson)
                )

                // Right column: show title, bold episode/movie title, Episode N, progress bar, status + speed
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    if (showEyebrow.isNotBlank()) {
                        Text(
                            text = showEyebrow,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = if (isWide) 15.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = mainHeadline,
                        color = Color.White,
                        fontSize = headlineSize,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = if (isWide) 36.sp else 26.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subLine.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = subLine,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = if (isWide) 14.5.sp else 12.5.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(if (isWide) 24.dp else 18.dp))

                    // Sleek thin progress bar with bright leading dot
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val trackW = maxWidth
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.20f))
                        )
                        Box(
                            modifier = Modifier
                                .width(trackW * animatedProgress.coerceIn(0.02f, 1f))
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .padding(start = (trackW * animatedProgress.coerceIn(0.02f, 0.985f) - 4.dp).coerceAtLeast(0.dp))
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusText,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = if (isWide) 13.5.sp else 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = speedText,
                            color = Color.White,
                            fontSize = if (isWide) 13.5.sp else 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findFindingSourcesActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findFindingSourcesActivity()
    else -> null
}

private fun formatTransferSpeed(bytesPerSec: Long): String = when {
    bytesPerSec >= 1024L * 1024L ->
        String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
    bytesPerSec >= 1024L -> "${bytesPerSec / 1024L} KB/s"
    bytesPerSec > 0L -> "$bytesPerSec B/s"
    else -> "0 KB/s"
}
