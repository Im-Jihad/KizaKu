// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import com.kestrel.core.designsystem.GlassDockItem
import com.kestrel.core.designsystem.PosterGlassDock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kestrel.core.designsystem.GlassBackdrop
import com.kestrel.core.designsystem.LiquidGlassUiConfig
import com.kestrel.core.designsystem.liquidGlassSurface
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal val TubeRed = Color(0xFFFF0033)
internal val TubeGlassFillTop = Color(0x7A8B93A1)
internal val TubeGlassFillBottom = Color(0x9A343942)
internal val TubeGlassRimTop = Color(0x66FFFFFF)
internal val TubeGlassRimMid = Color(0x20FFFFFF)
internal val TubeGlassRimBottom = Color(0x36FFFFFF)

/**
 * Official-style YouTube rounded rectangle emblem with centered white play triangle.
 */
@Composable
internal fun TubeYouTubeLogoMark(
    modifier: Modifier = Modifier,
    tint: Color = TubeRed
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val rectH = h * 0.72f
        val top = (h - rectH) / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(0f, top),
            size = Size(w, rectH),
            cornerRadius = CornerRadius(rectH * 0.28f, rectH * 0.28f)
        )
        val tri = Path().apply {
            moveTo(w * 0.40f, top + rectH * 0.26f)
            lineTo(w * 0.40f, top + rectH * 0.74f)
            lineTo(w * 0.70f, top + rectH * 0.50f)
            close()
        }
        drawPath(tri, color = Color.White)
    }
}

/**
 * Floating MeeTube-style top bar with REAL frosted glass backdrop blur, real YouTube logo pill
 * (tap to toggle Video <-> Music), right glass action pill (Music/Cast/Bell), and Cross (X) exit button.
 */
@Composable
internal fun TubeFloatingTopBar(
    visible: Boolean,
    mode: TubeAppMode,
    backdrop: GlassBackdrop? = null,
    onToggleMode: () -> Unit,
    onCastClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onExitToKizaku: () -> Unit,
    modifier: Modifier = Modifier,
    below: @Composable () -> Unit = {}
) {
    val glassCfg = remember { LiquidGlassUiConfig(enabled = true, blurPercent = 76) }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
        ) { -it },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(160)) { -it },
        modifier = modifier
    ) {
        androidx.compose.foundation.layout.Column(Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left floating frosted pill matching the MeeTube/MeeTune reference (44dp sleek capsule)
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                        .clip(CircleShape)
                        .then(
                            if (backdrop != null) {
                                Modifier.liquidGlassSurface(22.dp, true, Color(0xFF0E0E12), backdrop, glassCfg, bar = true)
                                    .background(Brush.verticalGradient(listOf(Color(0x6E16161C), Color(0x940A0A0E))))
                                    .border(0.85.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            } else {
                                Modifier
                                    .background(Brush.verticalGradient(listOf(Color(0xCC141418), Color(0xE008080C))))
                                    .border(0.85.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            }
                        )
                        .clickable(onClick = onToggleMode)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TubeYouTubeLogoMark(
                        modifier = Modifier.size(width = 24.dp, height = 20.dp),
                        tint = if (mode == TubeAppMode.MUSIC) Color(0xFFFF2D55) else TubeRed
                    )
                    Text(
                        text = if (mode == TubeAppMode.MUSIC) "YT Music" else "YouTube",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                            .clip(CircleShape)
                            .then(
                                if (backdrop != null) {
                                    Modifier.liquidGlassSurface(22.dp, true, Color(0xFF0E0E12), backdrop, glassCfg, bar = true)
                                        .background(Brush.verticalGradient(listOf(Color(0x6E16161C), Color(0x940A0A0E))))
                                        .border(0.85.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                } else {
                                    Modifier
                                        .background(Brush.verticalGradient(listOf(Color(0xCC141418), Color(0xE008080C))))
                                        .border(0.85.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                }
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (mode == TubeAppMode.MUSIC) TubeRed.copy(alpha = 0.28f) else Color.Transparent)
                                .clickable(onClick = onToggleMode),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (mode == TubeAppMode.MUSIC) Icons.Outlined.SmartDisplay else Icons.Outlined.MusicNote,
                                contentDescription = "Switch Video / Music",
                                tint = if (mode == TubeAppMode.MUSIC) Color(0xFFFF6D8F) else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onCastClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Cast, "Cast", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onNotificationsClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Notifications, "Notifications", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(0xC82E181E), Color(0xDC160C0F))))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClick = onExitToKizaku),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, "Exit to Kizaku", tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                }
            }
            below()
        }
    }
}

/**
 * Exact MeeTube frosted liquid-glass bottom bar (`Screenrecording_20261231_124839.mp4`):
 * - Uses REAL RenderEffect backdrop blur (`liquidGlassSurface`) so video/poster colors glow right through!
 * - Collapses smoothly on scroll down, leaving ONLY the floating frosted Search circle at bottom-right!
 * - Side-by-side circular Search orb when visible (never overlapping tabs or cards!).
 */
@Composable
internal fun TubeLiquidGlassBottomBar(
    selectedTab: TubeTab,
    onSelectTab: (TubeTab) -> Unit,
    backdrop: GlassBackdrop? = null,
    barHiddenByScroll: Boolean = false,
    showSearchOrb: Boolean = false,
    onSearchOrbClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tabs = TubeTab.entries
    PosterGlassDock(
        items = tabs.map { GlassDockItem(it.name, it.label, when (it) {
            TubeTab.HOME -> Icons.Outlined.Home
            TubeTab.SHORTS -> Icons.Outlined.SmartDisplay
            TubeTab.SEARCH -> Icons.Outlined.Search
            TubeTab.DOWNLOADS -> Icons.Outlined.Download
            TubeTab.YOU -> Icons.Outlined.Person
        }) },
        selectedIndex = tabs.indexOf(selectedTab),
        onSelect = { onSelectTab(tabs[it]) },
        hidden = barHiddenByScroll,
        onSearch = { onSearchOrbClick?.invoke() ?: onSelectTab(TubeTab.SEARCH) },
        backdrop = backdrop,
        modifier = modifier.navigationBarsPadding()
    )
}

/**
 * Compact frosted glass mini-player pill docked above the bottom bar when a video is minimized.
 */
@Composable
internal fun TubeMiniPlayerPill(
    title: String,
    channelName: String,
    isPlaying: Boolean,
    progressFraction: Float,
    backdrop: GlassBackdrop? = null,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassCfg = remember { LiquidGlassUiConfig(enabled = true, blurPercent = 72) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .shadow(16.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
            .clip(CircleShape)
            .then(
                if (backdrop != null) {
                    Modifier.liquidGlassSurface(30.dp, true, Color(0xFF1F232C), backdrop, glassCfg, bar = true)
                } else {
                    Modifier
                        .background(Brush.verticalGradient(listOf(Color(0xE81C1E23), Color(0xF20D0E12))))
                        .border(0.85.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                }
            )
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TubeYouTubeLogoMark(modifier = Modifier.size(width = 20.dp, height = 16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(channelName, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.size(width = 3.dp, height = 12.dp).background(Color.White, CircleShape))
                        Box(Modifier.size(width = 3.dp, height = 12.dp).background(Color.White, CircleShape))
                    }
                } else {
                    Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Close, "Close mini player", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.12f))) {
            Box(modifier = Modifier.fillMaxWidth(progressFraction.coerceIn(0f, 1f)).fillMaxHeight().background(TubeRed))
        }
    }
}
