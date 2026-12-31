// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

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
    modifier: Modifier = Modifier
) {
    val glassCfg = remember { LiquidGlassUiConfig(enabled = true, blurPercent = 68) }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        ) { -it },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(160)) { -it },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left floating frosted pill: Real YouTube logo + "YouTube" / "YT Music"
            Row(
                modifier = Modifier
                    .height(42.dp)
                    .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                    .clip(CircleShape)
                    .then(
                        if (backdrop != null) {
                            Modifier.liquidGlassSurface(24.dp, true, Color(0xFFB5BCCB), backdrop, glassCfg, bar = true)
                        } else {
                            Modifier
                                .background(Brush.verticalGradient(listOf(Color(0xD822242A), Color(0xE8101114))))
                                .border(0.85.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        }
                    )
                    .clickable(onClick = onToggleMode)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TubeYouTubeLogoMark(
                    modifier = Modifier.size(width = 24.dp, height = 20.dp),
                    tint = if (mode == TubeAppMode.MUSIC) Color(0xFFFF2D55) else TubeRed
                )
                Text(
                    text = if (mode == TubeAppMode.MUSIC) "YT Music" else "YouTube",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                        .clip(CircleShape)
                        .then(
                            if (backdrop != null) {
                                Modifier.liquidGlassSurface(24.dp, true, Color(0xFFB5BCCB), backdrop, glassCfg, bar = true)
                            } else {
                                Modifier
                                    .background(Brush.verticalGradient(listOf(Color(0xD822242A), Color(0xE8101114))))
                                    .border(0.85.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            }
                        )
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (mode == TubeAppMode.MUSIC) TubeRed.copy(alpha = 0.28f) else Color.Transparent)
                            .clickable(onClick = onToggleMode),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (mode == TubeAppMode.MUSIC) Icons.Outlined.SmartDisplay else Icons.Outlined.MusicNote,
                            contentDescription = "Switch Video / Music",
                            tint = if (mode == TubeAppMode.MUSIC) Color(0xFFFF6D8F) else Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onCastClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Cast, "Cast", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onNotificationsClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Notifications, "Notifications", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.5f))
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xD8351C22), Color(0xEB170D10))))
                        .border(0.85.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .clickable(onClick = onExitToKizaku),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, "Exit to Kizaku", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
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
    val tabs = remember { TubeTab.entries }
    val safeCount = tabs.size
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val glassCfg = remember { LiquidGlassUiConfig(enabled = true, blurPercent = 72) }

    val leftEdge = remember { Animatable(selectedIndex.toFloat()) }
    val rightEdge = remember { Animatable((selectedIndex + 1).toFloat()) }
    val lensExpand = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var lastHovered by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            val targetLeft = selectedIndex.toFloat()
            val targetRight = (selectedIndex + 1).toFloat()
            val movingRight = targetLeft >= leftEdge.value
            val fast = spring<Float>(dampingRatio = 0.62f, stiffness = 480f)
            val lag = spring<Float>(dampingRatio = 0.56f, stiffness = 260f)
            if (movingRight) {
                launch { rightEdge.animateTo(targetRight, fast) }
                launch { leftEdge.animateTo(targetLeft, lag) }
            } else {
                launch { leftEdge.animateTo(targetLeft, fast) }
                launch { rightEdge.animateTo(targetRight, lag) }
            }
            if (abs(targetLeft - leftEdge.value) > 0.08f) {
                launch {
                    lensExpand.animateTo(0.45f, spring(dampingRatio = 0.64f, stiffness = 620f))
                    lensExpand.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 360f))
                }
            } else {
                launch { lensExpand.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 360f)) }
            }
        }
    }

    val barScale by animateFloatAsState(
        targetValue = if (isDragging) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "tube_bar_scale"
    )
    val hideY by animateDpAsState(
        targetValue = if (barHiddenByScroll) 110.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
        label = "tube_bar_hide_y"
    )
    val hideAlpha by animateFloatAsState(
        targetValue = if (barHiddenByScroll) 0f else 1f,
        animationSpec = tween(200),
        label = "tube_bar_hide_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .graphicsLayer {
                        translationY = hideY.toPx()
                        alpha = hideAlpha
                        scaleX = barScale
                        scaleY = barScale
                    }
            ) {
                // REAL frosted translucent acrylic glass capsule (colors behind glow through!)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .shadow(16.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.48f))
                        .clip(CircleShape)
                        .then(
                            if (backdrop != null) {
                                Modifier.liquidGlassSurface(32.dp, true, Color(0xFFC2CAD8), backdrop, glassCfg, bar = true)
                            } else {
                                Modifier
                                    .background(Brush.verticalGradient(listOf(TubeGlassFillTop, TubeGlassFillBottom)))
                                    .border(0.9.dp, Brush.verticalGradient(listOf(TubeGlassRimTop, TubeGlassRimMid, TubeGlassRimBottom)), CircleShape)
                            }
                        )
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .pointerInput(safeCount) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isDragging = true
                                    val slotPx = (size.width.toFloat() / safeCount).coerceAtLeast(1f)
                                    val idxFloat = (offset.x / slotPx - 0.5f).coerceIn(0f, (safeCount - 1).toFloat())
                                    dragFraction = idxFloat
                                    lastHovered = (idxFloat + 0.5f).toInt().coerceIn(0, safeCount - 1)
                                    scope.launch {
                                        launch { lensExpand.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 480f)) }
                                        launch { leftEdge.animateTo(idxFloat, spring(dampingRatio = 0.68f, stiffness = 700f)) }
                                        launch { rightEdge.animateTo(idxFloat + 1f, spring(dampingRatio = 0.68f, stiffness = 700f)) }
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val slotPx = (size.width.toFloat() / safeCount).coerceAtLeast(1f)
                                    val idxFloat = (change.position.x / slotPx - 0.5f).coerceIn(0f, (safeCount - 1).toFloat())
                                    dragFraction = idxFloat
                                    val hovered = (idxFloat + 0.5f).toInt().coerceIn(0, safeCount - 1)
                                    if (hovered != lastHovered) {
                                        lastHovered = hovered
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val stretch = (dragAmount / slotPx).coerceIn(-0.16f, 0.16f)
                                    scope.launch {
                                        leftEdge.snapTo((idxFloat + min(0f, stretch)).coerceIn(0f, (safeCount - 1).toFloat()))
                                        rightEdge.snapTo((idxFloat + 1f + max(0f, stretch)).coerceIn(0.85f, safeCount.toFloat()))
                                    }
                                },
                                onDragEnd = {
                                    val target = (dragFraction + 0.5f).toInt().coerceIn(0, safeCount - 1)
                                    isDragging = false
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tabs[target])
                                },
                                onDragCancel = { isDragging = false }
                            )
                        }
                ) {
                    val slotWidth: Dp = maxWidth / safeCount
                    val visualLeft = min(leftEdge.value, rightEdge.value - 0.5f).coerceIn(0f, (safeCount - 1).toFloat())
                    val visualRight = max(rightEdge.value, visualLeft + 0.88f).coerceIn(0.88f, safeCount.toFloat())
                    val pillStartDp = slotWidth * visualLeft
                    val pillWidthDp = slotWidth * (visualRight - visualLeft)
                    val expand = lensExpand.value.coerceIn(0f, 1.0f)

                    // Bright milky frosted sliding bubble matching MeeTube active tab indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .zIndex(1f)
                            .offset(x = pillStartDp + 2.dp)
                            .width((pillWidthDp - 4.dp).coerceAtLeast(36.dp))
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .graphicsLayer {
                                scaleX = 1f + 0.08f * expand
                                scaleY = 1f + 0.10f * expand
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.34f + 0.10f * expand),
                                        Color.White.copy(alpha = 0.18f + 0.06f * expand),
                                        Color.White.copy(alpha = 0.24f + 0.08f * expand)
                                    )
                                )
                            )
                            .border(
                                width = 0.85.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.56f + 0.16f * expand),
                                        Color.White.copy(alpha = 0.16f),
                                        Color.White.copy(alpha = 0.28f)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )

                    Row(
                        modifier = Modifier.fillMaxSize().zIndex(3f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeIdx = if (isDragging) lastHovered else selectedIndex
                        tabs.forEachIndexed { idx, tab ->
                            val selected = idx == activeIdx
                            val iconScale by animateFloatAsState(
                                targetValue = when {
                                    selected && isDragging -> 1.18f
                                    selected -> 1.08f
                                    else -> 0.94f
                                },
                                animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
                                label = "tube_tab_scale_$idx"
                            )
                            val icon = when (tab) {
                                TubeTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                TubeTab.SHORTS -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.SmartDisplay
                                TubeTab.SEARCH -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
                                TubeTab.DOWNLOADS -> if (selected) Icons.Filled.Download else Icons.Outlined.Download
                                TubeTab.YOU -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.74f),
                                        fontSize = 9.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showSearchOrb && onSearchOrbClick != null) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .shadow(16.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.48f))
                        .clip(CircleShape)
                        .then(
                            if (backdrop != null) {
                                Modifier.liquidGlassSurface(32.dp, true, Color(0xFFC2CAD8), backdrop, glassCfg, bar = true)
                            } else {
                                Modifier
                                    .background(Brush.verticalGradient(listOf(TubeGlassFillTop, TubeGlassFillBottom)))
                                    .border(0.9.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                            }
                        )
                        .clickable(onClick = onSearchOrbClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Search, "Search videos", tint = Color.White, modifier = Modifier.size(23.dp))
                }
            }
        }
    }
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
