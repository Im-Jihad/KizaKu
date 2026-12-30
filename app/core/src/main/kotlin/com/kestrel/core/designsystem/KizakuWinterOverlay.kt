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
 * Draws a sculpted snow cap drifting across the top edge of any pill, button, poster card,
 * or floating dock, with optional translucent hanging icicles (Winter Special UI).
 */
fun Modifier.winterSnowCap(
    enabled: Boolean = true,
    withIcicles: Boolean = false,
    capHeight: Dp = 8.dp
): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val capH = capHeight.toPx()
        val w = size.width
        val h = size.height
        val snowPath = Path().apply {
            moveTo(0f, capH * 0.55f)
            cubicTo(w * 0.14f, -capH * 0.55f, w * 0.30f, -capH * 0.22f, w * 0.44f, -capH * 0.45f)
            cubicTo(w * 0.62f, -capH * 0.72f, w * 0.80f, -capH * 0.15f, w, capH * 0.50f)
            cubicTo(w * 0.92f, capH * 1.15f, w * 0.74f, capH * 0.55f, w * 0.58f, capH * 0.95f)
            cubicTo(w * 0.40f, capH * 1.20f, w * 0.22f, capH * 0.48f, 0f, capH * 0.92f)
            close()
        }
        val snowBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFE9F6FF), Color(0xFFCCE7F8)),
            startY = -capH * 0.6f,
            endY = capH * 1.2f
        )
        val icicleBrush = Brush.verticalGradient(
            colors = listOf(Color(0xE6EAF7FF), Color(0x99B6E0FA), Color(0x18FFFFFF)),
            startY = h * 0.65f,
            endY = h + capH * 1.9f
        )
        val iciclePaths = if (withIcicles) {
            listOf(
                Triple(0.20f, 0.06f, 1.45f),
                Triple(0.42f, 0.075f, 1.95f),
                Triple(0.68f, 0.055f, 1.25f),
                Triple(0.84f, 0.065f, 1.65f)
            ).map { (cxFrac, hwFrac, lenMult) ->
                val cx = w * cxFrac
                val hw = (w * hwFrac).coerceAtLeast(3.5f)
                val tipY = h + capH * lenMult
                Path().apply {
                    moveTo(cx - hw, h * 0.84f)
                    lineTo(cx, tipY)
                    lineTo(cx + hw, h * 0.84f)
                    close()
                }
            }
        } else {
            emptyList()
        }

        onDrawWithContent {
            drawContent()
            drawPath(path = snowPath, brush = snowBrush)
            for (icicle in iciclePaths) {
                drawPath(path = icicle, brush = icicleBrush)
            }
        }
    }
}
