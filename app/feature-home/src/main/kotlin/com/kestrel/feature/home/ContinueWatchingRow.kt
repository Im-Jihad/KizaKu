// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.core.designsystem.KestrelFadeImage
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.designsystem.hikariPosterGlow
import com.kestrel.core.designsystem.rememberHikariPosterGlowColor
import com.kestrel.core.designsystem.rememberKestrelFadeRequest
import com.kestrel.domain.model.LibraryEntry
import com.kestrel.domain.model.MediaSummary

private val ContinueCardShape = RoundedCornerShape(16.dp)

/**
 * Clean FlixHub-style "Continue Watching" row (wide 16:10 rounded cards, translucent circular
 * Play button bottom-left, optional X remove button top-right, title + remaining time underneath).
 */
@Composable
internal fun HomeContinueWatchingRow(
    title: String,
    entries: List<LibraryEntry>,
    onResume: (MediaSummary) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 18.dp,
    onRemove: ((LibraryEntry) -> Unit)? = null
) {
    val colors = KestrelTheme.colors
    val visible = remember(entries) { entries.distinctBy { "${it.providerId}_${it.mediaId}" }.take(15) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = visible,
                key = { "home_cw_${it.providerId}_${it.mediaId}" },
                contentType = { "home_cw_card" }
            ) { entry ->
                ContinueWatchingCard(
                    entry = entry,
                    onRemove = onRemove?.let { rm -> { rm(entry) } },
                    onClick = {
                        onResume(
                            MediaSummary(
                                id = entry.mediaId,
                                providerId = entry.providerId,
                                providerName = entry.providerName,
                                title = entry.title,
                                url = entry.url,
                                type = entry.type,
                                posterUrl = entry.posterUrl
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    entry: LibraryEntry,
    onRemove: (() -> Unit)?,
    onClick: () -> Unit
) {
    val colors = KestrelTheme.colors
    val posterDisplay = KestrelTheme.posterDisplay
    val glowColor = rememberHikariPosterGlowColor(
        imageUrl = entry.posterUrl,
        enabled = posterDisplay.hikariGlow
    ).value
    val request = rememberKestrelFadeRequest(
        url = entry.posterUrl,
        headers = emptyMap(),
        width = 640,
        height = 400
    )
    val remainingLabel = remember(entry.durationMs, entry.lastPositionMs, entry.lastEpisodeLabel) {
        val leftMs = (entry.durationMs - entry.lastPositionMs).coerceAtLeast(0L)
        when {
            entry.durationMs > 0L && leftMs > 60_000L -> {
                val totalMin = leftMs / 60_000L
                val h = totalMin / 60L
                val m = totalMin % 60L
                if (h > 0L) "${h}h ${m}m left" else "${m}m left"
            }
            !entry.lastEpisodeLabel.isNullOrBlank() -> entry.lastEpisodeLabel!!
            else -> "Resume"
        }
    }
    Column(
        modifier = Modifier
            .width(236.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(138.dp)
                .hikariPosterGlow(
                    glowColor = glowColor,
                    cornerRadius = 16.dp,
                    enabled = posterDisplay.hikariGlow
                )
                .clip(ContinueCardShape)
                .background(colors.surfaceLow)
        ) {
            KestrelFadeImage(
                model = request,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.45f)
                        )
                    )
            )
            // Circular Play badge bottom-left (matches reference screenshot)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.90f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color(0xFF101216),
                    modifier = Modifier.size(20.dp)
                )
            }
            // Optional circular X remove button top-right
            if (onRemove != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = entry.title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = remainingLabel,
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
