// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.designsystem

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * MeeTube-matched translucent blurred liquid-glass floating dock:
 * - True pre-blurred bottom-strip backdrop (rich soft color glow behind glass, ZERO sharp text bleed!)
 * - Smoky dark translucent glass tint (never opaque black, never washed-out white)
 * - Crisp thin specular hairline border
 * - Elastic sliding & scaling luminous frosted lens capsule that tracks horizontal finger scrubbing
 *   and magnifies the active/scrubbed icon & label just like the reference video
 */
@Composable
fun PosterGlassDock(
    items: List<GlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hidden: Boolean,
    onSearch: () -> Unit,
    backdrop: GlassBackdrop?,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val hasBlurApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val effectiveBackdrop = backdrop ?: LocalGlassBackdrop.current
    val select by rememberUpdatedState(onSelect)

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(selectedIndex.coerceAtLeast(0).toFloat()) }
    var lastHapticSlot by remember { mutableStateOf(selectedIndex) }

    val activeSlot = if (isScrubbing && items.isNotEmpty()) {
        scrubFraction.roundToInt().coerceIn(0, items.lastIndex)
    } else {
        selectedIndex
    }

    val slideY by animateDpAsState(
        targetValue = if (hidden) 98.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 400f),
        label = "dockHideY"
    )
    val dockAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "dockHideAlpha"
    )
    val dockPressScale by animateFloatAsState(
        targetValue = if (isScrubbing) 1.035f else 1.0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "dockBarScale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        if (items.isNotEmpty()) {
            BoxWithConstraints(
                modifier = Modifier
                    .offset(y = slideY)
                    .graphicsLayer {
                        alpha = dockAlpha
                        scaleX = dockPressScale
                        scaleY = dockPressScale
                    }
                    .fillMaxWidth()
                    .height(60.dp)
                    .meeTubeGlassSurface(backdrop = effectiveBackdrop, hasBlurApi = hasBlurApi)
                    .padding(4.dp)
                    .pointerInput(items.size, selectedIndex) {
                        fun fractionFor(x: Float): Float {
                            val slotPx = (size.width.toFloat() / items.size.coerceAtLeast(1)).coerceAtLeast(1f)
                            return ((x - slotPx * 0.5f) / slotPx).coerceIn(0f, items.lastIndex.toFloat())
                        }
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                isScrubbing = true
                                val f = fractionFor(startOffset.x)
                                scrubFraction = f
                                val s = f.roundToInt().coerceIn(0, items.lastIndex)
                                lastHapticSlot = s
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onDragEnd = {
                                val target = scrubFraction.roundToInt().coerceIn(0, items.lastIndex)
                                isScrubbing = false
                                select(target)
                            },
                            onDragCancel = {
                                isScrubbing = false
                            }
                        ) { change, _ ->
                            val f = fractionFor(change.position.x)
                            scrubFraction = f
                            val s = f.roundToInt().coerceIn(0, items.lastIndex)
                            if (s != lastHapticSlot) {
                                lastHapticSlot = s
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
            ) {
                val slotWidth = maxWidth / items.size
                val slotWidthPx = constraints.maxWidth.toFloat() / items.size.coerceAtLeast(1)

                // Continuous animated lens position (snaps smoothly with spring when tapping, glides live while scrubbing)
                val targetPosition = if (isScrubbing) scrubFraction else selectedIndex.coerceAtLeast(0).toFloat()
                val animatedSlotPos by animateFloatAsState(
                    targetValue = targetPosition,
                    animationSpec = if (isScrubbing) {
                        spring(dampingRatio = 0.85f, stiffness = 1400f)
                    } else {
                        spring(dampingRatio = 0.68f, stiffness = 420f)
                    },
                    label = "dockLensPos"
                )
                val lensScaleX by animateFloatAsState(
                    targetValue = if (isScrubbing) 1.12f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.60f, stiffness = 440f),
                    label = "dockLensScaleX"
                )
                val lensScaleY by animateFloatAsState(
                    targetValue = if (isScrubbing) 1.18f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.60f, stiffness = 440f),
                    label = "dockLensScaleY"
                )
                val lensGlowAlpha by animateFloatAsState(
                    targetValue = if (isScrubbing) 0.42f else 0.24f,
                    animationSpec = tween(140),
                    label = "dockLensGlow"
                )

                // Luminous translucent sliding frosted lens capsule
                if (selectedIndex >= 0 || isScrubbing) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(x = (animatedSlotPos * slotWidthPx).roundToInt(), y = 0)
                            }
                            .width(slotWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = lensScaleX
                                scaleY = lensScaleY
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = lensGlowAlpha),
                                        Color.White.copy(alpha = lensGlowAlpha * 0.42f)
                                    )
                                )
                            )
                            .border(
                                width = 0.85.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isScrubbing) 0.56f else 0.30f),
                                        Color.White.copy(alpha = if (isScrubbing) 0.20f else 0.08f)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                }

                Row(Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val distance = abs(animatedSlotPos - index.toFloat()).coerceIn(0f, 1.2f)
                        val proximity = (1f - distance).coerceIn(0f, 1f)
                        val active = index == activeSlot
                        val targetScale = when {
                            isScrubbing -> 0.94f + proximity * 0.28f // Smooth MeeTube magnifying lens under finger
                            active -> 1.07f
                            else -> 0.95f
                        }
                        val iconScale by animateFloatAsState(
                            targetValue = targetScale,
                            animationSpec = spring(dampingRatio = 0.64f, stiffness = 460f),
                            label = "dockIconScale_$index"
                        )
                        val tintAlpha = (0.64f + proximity * 0.36f).coerceIn(0.64f, 1f)
                        val tint = Color.White.copy(alpha = if (active) 1f else tintAlpha)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    select(index)
                                }
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (!item.profileAvatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.profileAvatarUrl,
                                    contentDescription = item.label,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = if (active) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(21.dp),
                                    tint = tint
                                )
                            }
                            Text(
                                text = item.label,
                                color = tint,
                                fontSize = 9.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = hidden,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.78f, animationSpec = spring(0.70f, 420f)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.80f) + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .meeTubeGlassSurface(backdrop = effectiveBackdrop, hasBlurApi = hasBlurApi)
                    .clickable(onClick = onSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Search, "Search", Modifier.size(22.dp), Color.White)
            }
        }
    }
}

private fun Modifier.meeTubeGlassSurface(
    backdrop: GlassBackdrop?,
    hasBlurApi: Boolean
): Modifier = composed {
    var myOrigin by remember { mutableStateOf(Offset.Zero) }
    val blurReady = backdrop?.dockBlurReady == true && backdrop.dockBlurred != null && hasBlurApi
    this
        .shadow(
            elevation = 22.dp,
            shape = CircleShape,
            ambientColor = Color.Black.copy(alpha = 0.60f),
            spotColor = Color.Black.copy(alpha = 0.72f)
        )
        .clip(CircleShape)
        .onGloballyPositioned { myOrigin = it.positionInRoot() }
        .drawWithContent {
            val dockLayer = backdrop?.dockBlurred
            if (blurReady && dockLayer != null) {
                val ox = myOrigin.x - backdrop.origin.x
                val oy = myOrigin.y - (backdrop.origin.y + backdrop.dockStripTopPx)
                drawContext.canvas.save()
                drawContext.canvas.translate(-ox, -oy)
                drawLayer(dockLayer)
                drawContext.canvas.restore()
            }
            drawContent()
        }
        .background(
            Brush.verticalGradient(
                if (blurReady) {
                    listOf(
                        Color(0x6612141A),
                        Color(0x7E0C0E13),
                        Color(0x9607080B)
                    )
                } else {
                    listOf(
                        Color(0xD615171E),
                        Color(0xE80A0B0F)
                    )
                }
            )
        )
        .border(
            width = 0.85.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.16f)
                )
            ),
            shape = CircleShape
        )
}
