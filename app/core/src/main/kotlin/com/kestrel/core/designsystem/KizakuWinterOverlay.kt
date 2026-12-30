// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class WinterFlakeSpec(
    val xFraction: Float,
    val yOffset: Float,
    val speedFactor: Float,
    val swayAmpPx: Float,
    val swayFreq: Float,
    val radiusPx: Float,
    val alpha: Float,
    val isCrystal: Boolean
)

/**
 * Winter Special atmospheric snowfall overlay for Home & Detail screens.
 * - Reads animation state ONLY inside the GPU Canvas draw lambda (zero Compose recompositions/frame).
 * - Renders soft bokeh snow dust, crisp 6-point ice crystals, and delicate frosted corner blooms.
 * - Safe to layer over interactive screens: never consumes touch or D-pad focus events.
 */
@Composable
fun KizakuWinterSnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 44,
    showFrostCorners: Boolean = true,
    enabled: Boolean = true
) {
    if (!enabled) return

    val flakes = remember(flakeCount) {
        val rng = Random(20261230)
        List(flakeCount) { idx ->
            WinterFlakeSpec(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speedFactor = 0.45f + rng.nextFloat() * 0.95f,
                swayAmpPx = 10f + rng.nextFloat() * 28f,
                swayFreq = 0.8f + rng.nextFloat() * 1.4f,
                radiusPx = if (idx % 6 == 0) 4.5f + rng.nextFloat() * 4.5f else 1.8f + rng.nextFloat() * 3.4f,
                alpha = if (idx % 6 == 0) 0.55f + rng.nextFloat() * 0.35f else 0.25f + rng.nextFloat() * 0.45f,
                isCrystal = idx % 6 == 0
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "kizaku_winter_snow")
    val fallProgress = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snow_fall_progress"
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (showFrostCorners) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer()
                    .drawWithCache {
                        val topLeftFrost = Brush.radialGradient(
                            colors = listOf(Color(0x52DDF2FF), Color(0x18B8E1FF), Color.Transparent),
                            center = Offset(0f, 0f),
                            radius = size.minDimension * 0.52f
                        )
                        val topRightFrost = Brush.radialGradient(
                            colors = listOf(Color(0x48E8F6FF), Color(0x14BFE6FF), Color.Transparent),
                            center = Offset(size.width, 0f),
                            radius = size.minDimension * 0.48f
                        )
                        val bottomLeftFrost = Brush.radialGradient(
                            colors = listOf(Color(0x3CDCF0FF), Color.Transparent),
                            center = Offset(0f, size.height),
                            radius = size.minDimension * 0.42f
                        )
                        val bottomRightFrost = Brush.radialGradient(
                            colors = listOf(Color(0x38DCF0FF), Color.Transparent),
                            center = Offset(size.width, size.height),
                            radius = size.minDimension * 0.42f
                        )
                        onDrawBehind {
                            drawRect(brush = topLeftFrost)
                            drawRect(brush = topRightFrost)
                            drawRect(brush = bottomLeftFrost)
                            drawRect(brush = bottomRightFrost)
                        }
                    }
            )
        }

        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { }) {
            val p = fallProgress.value
            val w = size.width
            val h = size.height
            val snowWhite = Color(0xFFF6FBFF)
            val iceTint = Color(0xFFCDEEFF)

            for (i in flakes.indices) {
                val f = flakes[i]
                val yFrac = (f.yOffset + p * f.speedFactor) % 1f
                val sway = sin((yFrac * 2.0 * PI * f.swayFreq) + i * 0.7).toFloat() * f.swayAmpPx
                val x = (f.xFraction * w + sway + w) % w
                val y = yFrac * (h + 80f) - 40f

                if (f.isCrystal) {
                    val c = iceTint.copy(alpha = f.alpha)
                    val r = f.radiusPx
                    drawCircle(
                        color = snowWhite.copy(alpha = f.alpha * 0.24f),
                        radius = r * 1.9f,
                        center = Offset(x, y)
                    )
                    for (arm in 0 until 3) {
                        val angle = (arm * 60.0 + p * 110.0) * PI / 180.0
                        val dx = cos(angle).toFloat() * r
                        val dy = sin(angle).toFloat() * r
                        drawLine(
                            color = c,
                            start = Offset(x - dx, y - dy),
                            end = Offset(x + dx, y + dy),
                            strokeWidth = 1.4f,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(
                        color = snowWhite.copy(alpha = f.alpha),
                        radius = r * 0.28f,
                        center = Offset(x, y)
                    )
                } else {
                    drawCircle(
                        color = snowWhite.copy(alpha = f.alpha),
                        radius = f.radiusPx,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

/**
 * Draws a rich, sculpted glossy snow cap drifting across the top edge of any pill, button,
 * poster card, or floating dock, with optional translucent hanging icicles (matching the
 * Winter Special reference UI).
 *
 * IMPORTANT: Apply this modifier **BEFORE** `.clip(shape)` so the puffy snow drift sits
 * slightly above the top border and hanging icicles extend cleanly below the bottom edge.
 */
fun Modifier.winterSnowCap(
    enabled: Boolean = true,
    withIcicles: Boolean = false,
    capHeight: Dp = 9.dp
): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val capH = capHeight.toPx()
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val padX = (w * 0.04f).coerceAtMost(8f)
        val snowPath = Path().apply {
            moveTo(-padX * 0.4f, capH * 0.58f)
            cubicTo(w * 0.12f, -capH * 0.62f, w * 0.28f, -capH * 0.30f, w * 0.45f, -capH * 0.58f)
            cubicTo(w * 0.64f, -capH * 0.85f, w * 0.82f, -capH * 0.28f, w + padX * 0.4f, capH * 0.52f)
            cubicTo(w * 0.94f, capH * 1.18f, w * 0.78f, capH * 0.62f, w * 0.62f, capH * 1.05f)
            cubicTo(w * 0.44f, capH * 1.32f, w * 0.24f, capH * 0.54f, -padX * 0.4f, capH * 0.96f)
            close()
        }
        val snowShadowBrush = Brush.verticalGradient(
            colors = listOf(Color(0x660B1E30), Color.Transparent),
            startY = capH * 0.55f,
            endY = capH * 1.65f
        )
        val snowBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFF0FAFF), Color(0xFFC2E3F9)),
            startY = -capH * 0.85f,
            endY = capH * 1.30f
        )
        val icicleBrush = Brush.verticalGradient(
            colors = listOf(Color(0xF0EAF7FF), Color(0xB89ED8FB), Color(0x38FFFFFF)),
            startY = h * 0.78f,
            endY = h + capH * 2.1f
        )
        val icicleHighlight = Color(0xD9FFFFFF)
        val icicleSpecs = if (withIcicles) {
            if (w >= 180f) {
                listOf(
                    Triple(0.12f, 0.032f, 1.35f),
                    Triple(0.24f, 0.042f, 2.05f),
                    Triple(0.39f, 0.028f, 1.15f),
                    Triple(0.55f, 0.045f, 2.25f),
                    Triple(0.71f, 0.030f, 1.45f),
                    Triple(0.84f, 0.038f, 1.85f)
                )
            } else {
                listOf(
                    Triple(0.22f, 0.068f, 1.55f),
                    Triple(0.46f, 0.088f, 2.20f),
                    Triple(0.74f, 0.068f, 1.65f)
                )
            }
        } else {
            emptyList()
        }
        val iciclePaths = icicleSpecs.map { (cxFrac, hwFrac, lenMult) ->
            val cx = w * cxFrac
            val hw = (w * hwFrac).coerceIn(3.5f, 11f)
            val tipY = h + capH * lenMult
            Triple(
                cx,
                tipY,
                Path().apply {
                    moveTo(cx - hw, h * 0.82f)
                    quadraticTo(cx - hw * 0.35f, h + (tipY - h) * 0.45f, cx, tipY)
                    quadraticTo(cx + hw * 0.35f, h + (tipY - h) * 0.45f, cx + hw, h * 0.82f)
                    close()
                }
            )
        }

        onDrawWithContent {
            drawContent()
            drawPath(path = snowPath, brush = snowShadowBrush)
            drawPath(path = snowPath, brush = snowBrush)
            for ((cx, tipY, icicle) in iciclePaths) {
                drawPath(path = icicle, brush = icicleBrush)
                drawLine(
                    color = icicleHighlight,
                    start = Offset(cx - 1f, h * 0.88f),
                    end = Offset(cx, tipY - 2f),
                    strokeWidth = 1.1f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
