// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.designsystem

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Elastic rubber-band scroll-jump overscroll modifier matching the reference motion language:
 * keeps pinned headers/top bars completely motionless while ONLY the scrolling list content
 * stretches playfully past top/bottom edges and rebounds on a damped spring.
 */
fun Modifier.expressiveRubberBandScroll(
    maxStretchPx: Float = 150f,
    resistance: Float = 0.42f
): Modifier = composed {
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val connection = remember(maxStretchPx, resistance) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = offsetY.value
                if (source == NestedScrollSource.UserInput && current != 0f) {
                    val sameDir = (current > 0f && available.y > 0f) || (current < 0f && available.y < 0f)
                    if (!sameDir) {
                        val next = current + available.y * resistance
                        val clamped = if (current > 0f) next.coerceAtLeast(0f) else next.coerceAtMost(0f)
                        val consumed = (clamped - current) / resistance
                        scope.launch { offsetY.snapTo(clamped) }
                        return Offset(0f, consumed)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    val next = (offsetY.value + available.y * resistance)
                        .coerceIn(-maxStretchPx, maxStretchPx)
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (abs(available.y) > 120f && abs(offsetY.value) < 4f) {
                    val kick = (available.y * 0.025f).coerceIn(-maxStretchPx * 0.45f, maxStretchPx * 0.45f)
                    offsetY.snapTo(kick)
                }
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.58f,
                        stiffness = 340f
                    )
                )
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer {
            translationY = offsetY.value
            val stretch = abs(offsetY.value) / maxStretchPx
            scaleY = 1f + stretch * 0.028f
        }
}

/**
 * Silky 120fps GPU-only poster card arrival animation for Home rows and grids:
 * subtle slide-up + scale-pop + fade-in with zero layout thrashing.
 */
fun Modifier.posterScrollEntrance(
    entranceKey: Any?,
    staggerIndex: Int = 0
): Modifier = composed {
    val progress = remember(entranceKey) { Animatable(0f) }
    LaunchedEffect(entranceKey) {
        val delayMs = (staggerIndex.coerceIn(0, 6) * 24L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.74f,
                stiffness = 380f
            )
        )
    }
    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1.06f)
        val clampedAlpha = p.coerceIn(0f, 1f)
        alpha = 0.25f + 0.75f * clampedAlpha
        val scale = 0.90f + 0.10f * p
        scaleX = scale
        scaleY = scale
        translationY = (1f - clampedAlpha) * 28f
    }
}

/**
 * Shared expressive screen-to-screen transition for Settings, Profile, and Music subpages.
 */
fun expressiveScreenTransition(forward: Boolean = true): ContentTransform {
    val dir = if (forward) 1 else -1
    val enter = slideInHorizontally(
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
    ) { width -> (width * 0.18f * dir).toInt() } +
        scaleIn(
            initialScale = 0.96f,
            animationSpec = tween(durationMillis = 220)
        ) +
        fadeIn(animationSpec = tween(durationMillis = 190))

    val exit = slideOutHorizontally(
        animationSpec = tween(durationMillis = 200)
    ) { width -> (-width * 0.12f * dir).toInt() } +
        scaleOut(
            targetScale = 0.97f,
            animationSpec = tween(durationMillis = 180)
        ) +
        fadeOut(animationSpec = tween(durationMillis = 150))

    return enter togetherWith exit
}
