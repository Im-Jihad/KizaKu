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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Retained shape class for compatibility with existing callers (smooth rounded badge).
 */
class MornyeScallopShape(
    private val lobes: Int = 10,
    private val depth: Float = 0.085f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(cx, cy)
        val path = Path()
        val steps = 120
        for (i in 0..steps) {
            val angle = (2.0 * PI * i) / steps
            val r = radius * (1f - depth * 0.45f + (depth * 0.45f) * cos(lobes * angle).toFloat())
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

enum class KizakuIllustrationKind {
    THEME_HILLS,
    APPEARANCE_PHONE,
    LAYOUT_GRID,
    PLAYER_ART,
    PLAYBACK_WAVEFORM,
    EQUALIZER_BARS,
    LYRICS_LINES,
    DEVICES_WIREFRAME,
    PODCASTS_STACK,
    DOWNLOADS_STACK,
    FILES_PILL,
    EXTENSIONS_BADGES,
    GENERAL_NAV_PILL,
    STORAGE_SEAL,
    BACKUP_SEAL,
    ACCOUNTS_BADGES,
    ABOUT_SEAL,
    AI_CURATOR_VINYL,
    CLOUD_DEBRID,
    CONTENT_CATALOG,
    NET_SHIELD,
    APP_UI_STYLE,
    NAV_BAR_PREVIEW,
    CUSTOM_LOGO,
    GLASS_MOTION,
    CHROMA_WAVE,
    DOCK_FORGE,
    POSTER_FRAMES,
    DETAIL_STAGE,
    LANGUAGE_GLOBE
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.24f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawCleanCloud(
    cx: Float,
    cy: Float,
    scale: Float,
    fillBrush: Brush,
    strokeColor: Color
) {
    val path = Path().apply {
        moveTo(cx - 26f * scale, cy + 12f * scale)
        cubicTo(cx - 34f * scale, cy + 12f * scale, cx - 35f * scale, cy - 2f * scale, cx - 22f * scale, cy - 3f * scale)
        cubicTo(cx - 20f * scale, cy - 19f * scale, cx + 2f * scale, cy - 23f * scale, cx + 10f * scale, cy - 9f * scale)
        cubicTo(cx + 22f * scale, cy - 11f * scale, cx + 31f * scale, cy - 2f * scale, cx + 28f * scale, cy + 7f * scale)
        cubicTo(cx + 27f * scale, cy + 11f * scale, cx + 23f * scale, cy + 12f * scale, cx + 19f * scale, cy + 12f * scale)
        close()
    }
    drawPath(path, brush = fillBrush)
    drawPath(path, color = strokeColor, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
}

@Composable
fun KizakuMintIllustration(
    kind: KizakuIllustrationKind,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    animated: Boolean = true
) {
    val forest = if (isLight) Color(0xFF3E5649) else Color(0xFF9AC9AC)
    val deep = if (isLight) Color(0xFF223029) else Color(0xFFD5E9DC)
    val sage = if (isLight) Color(0xFFB5CCBD) else Color(0xFF395043)
    val softSage = if (isLight) Color(0xFFDDEAE1) else Color(0xFF23322A)
    val cardFill = if (isLight) Color(0xFFFDFEFE) else Color(0xFF1B2720)
    val mintHighlight = if (isLight) Color(0xFF8EB19B) else Color(0xFF628C72)
    val lineCol = forest.copy(alpha = if (isLight) 0.45f else 0.55f)

    val phase = if (animated && (kind == KizakuIllustrationKind.PLAYBACK_WAVEFORM ||
            kind == KizakuIllustrationKind.EQUALIZER_BARS ||
            kind == KizakuIllustrationKind.CHROMA_WAVE ||
            kind == KizakuIllustrationKind.AI_CURATOR_VINYL)
    ) {
        val inf = rememberInfiniteTransition(label = "kizaku_mint_art")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
        p
    } else {
        0f
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (kind) {
                KizakuIllustrationKind.THEME_HILLS -> {
                    val backWave = Path().apply {
                        moveTo(w * 0.08f, h)
                        cubicTo(w * 0.30f, h * 0.48f, w * 0.54f, h * 0.78f, w * 0.78f, h * 0.22f)
                        lineTo(w, h * 0.08f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        backWave,
                        brush = Brush.verticalGradient(listOf(forest.copy(alpha = 0.62f), sage.copy(alpha = 0.25f)))
                    )
                    val frontWave = Path().apply {
                        moveTo(w * 0.28f, h)
                        cubicTo(w * 0.48f, h * 0.56f, w * 0.70f, h * 0.88f, w, h * 0.38f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        frontWave,
                        brush = Brush.linearGradient(listOf(deep.copy(alpha = 0.68f), forest.copy(alpha = 0.40f)))
                    )
                    drawSparkle(Offset(w * 0.56f, h * 0.24f), 6.dp.toPx(), Color.White.copy(alpha = 0.85f))
                    drawSparkle(Offset(w * 0.72f, h * 0.16f), 4.dp.toPx(), forest.copy(alpha = 0.85f))
                    drawSparkle(Offset(w * 0.46f, h * 0.56f), 3.5.dp.toPx(), Color.White.copy(alpha = 0.72f))
                }

                KizakuIllustrationKind.APPEARANCE_PHONE -> {
                    // Fanned color swatch cards left + clean phone mockup right (no scalloped blobs!)
                    val swatchColors = listOf(softSage, sage, mintHighlight, forest)
                    swatchColors.forEachIndexed { idx, col ->
                        rotate(degrees = -34f + idx * 14f, pivot = Offset(w * 0.36f, h * 0.82f)) {
                            drawRoundRect(
                                color = col,
                                topLeft = Offset(w * 0.20f, h * 0.20f),
                                size = Size(w * 0.19f, h * 0.66f),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                            drawRoundRect(
                                color = cardFill.copy(alpha = 0.7f),
                                topLeft = Offset(w * 0.20f, h * 0.20f),
                                size = Size(w * 0.19f, h * 0.66f),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                style = Stroke(1.dp.toPx())
                            )
                        }
                    }
                    // Phone frame right
                    val pw = w * 0.48f
                    val ph = h * 0.90f
                    val px = w * 0.44f
                    val py = h * 0.06f
                    drawRoundRect(cardFill, Offset(px, py), Size(pw, ph), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(forest.copy(0.6f), Offset(px, py), Size(pw, ph), CornerRadius(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.6.dp.toPx()))
                    drawRoundRect(softSage, Offset(px + 4.dp.toPx(), py + 10.dp.toPx()), Size(pw - 8.dp.toPx(), ph * 0.44f), CornerRadius(6.dp.toPx(), 6.dp.toPx()))
                    drawRoundRect(forest, Offset(px + 7.dp.toPx(), py + ph * 0.62f), Size(pw - 14.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                    drawRoundRect(sage, Offset(px + 7.dp.toPx(), py + ph * 0.74f), Size((pw - 14.dp.toPx()) * 0.68f, 5.dp.toPx()), CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()))
                }

                KizakuIllustrationKind.LAYOUT_GRID -> {
                    // Clean stacked layout preview window with sleek tiles
                    drawRoundRect(softSage, Offset(w * 0.06f, h * 0.12f), Size(w * 0.34f, h * 0.72f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(forest.copy(0.75f), Offset(w * 0.10f, h * 0.18f), Size(w * 0.26f, h * 0.34f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawRoundRect(sage, Offset(w * 0.10f, h * 0.58f), Size(w * 0.12f, h * 0.20f), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                    drawRoundRect(mintHighlight, Offset(w * 0.24f, h * 0.58f), Size(w * 0.12f, h * 0.20f), CornerRadius(4.dp.toPx(), 4.dp.toPx()))

                    val wx = w * 0.34f
                    val wy = h * 0.08f
                    val ww = w * 0.60f
                    val wh = h * 0.84f
                    drawRoundRect(cardFill, Offset(wx, wy), Size(ww, wh), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(forest.copy(0.45f), Offset(wx, wy), Size(ww, wh), CornerRadius(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.3.dp.toPx()))
                    val cw = (ww - 16.dp.toPx()) / 2f
                    val ch = (wh - 22.dp.toPx()) / 2f
                    val fills = listOf(forest.copy(0.85f), sage, mintHighlight, deep.copy(0.7f))
                    var i = 0
                    for (r in 0..1) {
                        for (c in 0..1) {
                            drawRoundRect(
                                color = fills[i++],
                                topLeft = Offset(wx + 5.dp.toPx() + c * (cw + 6.dp.toPx()), wy + 8.dp.toPx() + r * (ch + 6.dp.toPx())),
                                size = Size(cw, ch),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }
                    }
                }

                KizakuIllustrationKind.PLAYER_ART -> {
                    val rx = w * 0.12f
                    val ry = h * 0.14f
                    val rw = w * 0.76f
                    val rh = h * 0.72f
                    drawRoundRect(softSage, Offset(rx, ry), Size(rw, rh), CornerRadius(12.dp.toPx(), 12.dp.toPx()))
                    drawRoundRect(forest.copy(0.55f), Offset(rx, ry), Size(rw, rh), CornerRadius(12.dp.toPx(), 12.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                    val playPath = Path().apply {
                        moveTo(w * 0.43f, h * 0.34f)
                        lineTo(w * 0.63f, h * 0.50f)
                        lineTo(w * 0.43f, h * 0.66f)
                        close()
                    }
                    drawPath(playPath, color = forest)
                }

                KizakuIllustrationKind.PLAYBACK_WAVEFORM -> {
                    val bars = listOf(0.24f, 0.48f, 0.74f, 0.38f, 0.86f, 0.56f, 0.94f, 0.42f, 0.78f, 0.64f, 0.36f, 0.68f, 0.30f, 0.52f, 0.22f)
                    val gap = w / bars.size
                    bars.forEachIndexed { idx, frac ->
                        val pulse = if (animated) 0.86f + 0.14f * sin(phase + idx * 0.55f) else 1f
                        val bh = (h * 0.74f * frac * pulse).coerceAtLeast(6.dp.toPx())
                        val barX = idx * gap + gap * 0.25f
                        drawRoundRect(
                            color = if (idx == bars.size / 2) deep else forest.copy(alpha = 0.82f),
                            topLeft = Offset(barX, (h - bh) / 2f),
                            size = Size((gap * 0.44f).coerceAtLeast(3.dp.toPx()), bh),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    val cx = w * 0.5f
                    drawLine(deep, Offset(cx, h * 0.06f), Offset(cx, h * 0.94f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(deep, 3.6.dp.toPx(), Offset(cx, h * 0.08f))
                }

                KizakuIllustrationKind.EQUALIZER_BARS -> {
                    // Flowing wave behind glossy vertical EQ slider bars + slider knob
                    val wave = Path().apply {
                        moveTo(0f, h * 0.52f)
                        cubicTo(w * 0.22f, h * 0.18f, w * 0.44f, h * 0.88f, w * 0.68f, h * 0.34f)
                        cubicTo(w * 0.82f, h * 0.12f, w * 0.94f, h * 0.62f, w, h * 0.44f)
                    }
                    drawPath(wave, color = sage, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
                    val heights = listOf(0.46f, 0.80f, 0.62f, 0.90f, 0.54f, 0.74f, 0.42f)
                    val gap = (w * 0.86f) / heights.size
                    heights.forEachIndexed { i, frac ->
                        val pulse = if (animated) 0.86f + 0.14f * sin(phase + i * 0.75f) else 1f
                        val bx = w * 0.07f + i * gap + gap * 0.2f
                        val bw = (gap * 0.52f).coerceAtLeast(4.dp.toPx())
                        val trackH = h * 0.76f
                        val fillH = (trackH * frac * pulse).coerceAtLeast(8.dp.toPx())
                        drawRoundRect(softSage, Offset(bx, h * 0.14f), Size(bw, trackH), CornerRadius(bw / 2f, bw / 2f))
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(deep, forest)),
                            topLeft = Offset(bx, h * 0.90f - fillH),
                            size = Size(bw, fillH),
                            cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                        )
                        if (i == heights.lastIndex - 1) {
                            drawCircle(cardFill, bw * 0.85f, Offset(bx + bw / 2f, h * 0.90f - fillH))
                            drawCircle(forest, bw * 0.85f, Offset(bx + bw / 2f, h * 0.90f - fillH), style = Stroke(1.8.dp.toPx()))
                        }
                    }
                }

                KizakuIllustrationKind.LYRICS_LINES -> {
                    listOf(0.78f to forest, 0.58f to mintHighlight, 0.84f to sage, 0.46f to softSage).forEachIndexed { i, (frac, c) ->
                        drawRoundRect(c, Offset(w * 0.08f, h * (0.20f + i * 0.18f)), Size(w * 0.82f * frac, 5.dp.toPx()), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                    }
                }

                KizakuIllustrationKind.DEVICES_WIREFRAME -> {
                    drawRoundRect(cardFill, Offset(w * 0.04f, h * 0.20f), Size(w * 0.54f, h * 0.62f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(forest.copy(0.55f), Offset(w * 0.04f, h * 0.20f), Size(w * 0.54f, h * 0.62f), CornerRadius(8.dp.toPx(), 8.dp.toPx()), style = Stroke(1.3.dp.toPx()))
                    drawRoundRect(sage, Offset(w * 0.10f, h * 0.30f), Size(w * 0.18f, h * 0.40f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawRoundRect(cardFill, Offset(w * 0.64f, h * 0.12f), Size(w * 0.30f, h * 0.76f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(forest.copy(0.65f), Offset(w * 0.64f, h * 0.12f), Size(w * 0.30f, h * 0.76f), CornerRadius(8.dp.toPx(), 8.dp.toPx()), style = Stroke(1.3.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.69f, h * 0.22f), Size(w * 0.20f, h * 0.32f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                }

                KizakuIllustrationKind.PODCASTS_STACK -> {
                    drawRoundRect(sage, Offset(w * 0.12f, h * 0.24f), Size(w * 0.34f, h * 0.54f), CornerRadius(9.dp.toPx(), 9.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.32f, h * 0.14f), Size(w * 0.38f, h * 0.68f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(mintHighlight, Offset(w * 0.58f, h * 0.22f), Size(w * 0.30f, h * 0.56f), CornerRadius(9.dp.toPx(), 9.dp.toPx()))
                }

                KizakuIllustrationKind.DOWNLOADS_STACK -> {
                    // Flowing wave lines + bold crisp curved downward arrow
                    val w1 = Path().apply {
                        moveTo(w * 0.06f, h * 0.78f)
                        cubicTo(w * 0.30f, h * 0.58f, w * 0.62f, h * 0.92f, w * 0.94f, h * 0.70f)
                    }
                    drawPath(w1, color = sage, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    drawRoundRect(softSage, Offset(w * 0.16f, h * 0.74f), Size(w * 0.68f, 10.dp.toPx()), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawLine(forest, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.62f), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                    val head = Path().apply {
                        moveTo(w * 0.34f, h * 0.46f)
                        lineTo(w * 0.50f, h * 0.64f)
                        lineTo(w * 0.66f, h * 0.46f)
                    }
                    drawPath(head, color = deep, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawSparkle(Offset(w * 0.74f, h * 0.26f), 4.5.dp.toPx(), forest)
                }

                KizakuIllustrationKind.FILES_PILL -> {
                    drawRoundRect(cardFill, Offset(w * 0.08f, h * 0.18f), Size(w * 0.56f, 22.dp.toPx()), CornerRadius(7.dp.toPx(), 7.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.14f, h * 0.29f), Size(14.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.18f, h * 0.56f), Size(w * 0.74f, 22.dp.toPx()), CornerRadius(11.dp.toPx(), 11.dp.toPx()))
                    drawRoundRect(cardFill.copy(0.85f), Offset(w * 0.30f, h * 0.67f), Size(w * 0.46f, 4.dp.toPx()), CornerRadius(2.dp.toPx(), 2.dp.toPx()))
                }

                KizakuIllustrationKind.EXTENSIONS_BADGES -> {
                    // Clean interlocking 2x2 puzzle pieces matching reference image!
                    val s = min(w, h) * 0.34f
                    val ox = w * 0.5f - s * 0.96f
                    val oy = h * 0.5f - s * 0.94f
                    val gap = 4.dp.toPx()
                    val r = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    // Top-left
                    drawRoundRect(forest.copy(0.82f), Offset(ox, oy), Size(s, s), r)
                    // Bottom-left
                    drawRoundRect(sage, Offset(ox, oy + s + gap), Size(s, s), r)
                    // Bottom-right
                    drawRoundRect(mintHighlight, Offset(ox + s + gap, oy + s + gap), Size(s, s), r)
                    // Top-right elevated slightly
                    drawRoundRect(deep.copy(0.92f), Offset(ox + s + gap + 3.dp.toPx(), oy - 3.dp.toPx()), Size(s, s), r)
                    drawSparkle(Offset(ox - 6.dp.toPx(), oy + s * 1.4f), 4.5.dp.toPx(), forest)
                    drawSparkle(Offset(ox + s * 2.15f, oy + s * 0.6f), 4.dp.toPx(), mintHighlight)
                }

                KizakuIllustrationKind.GENERAL_NAV_PILL -> {
                    val py = h * 0.24f
                    val ph = h * 0.52f
                    drawRoundRect(cardFill, Offset(w * 0.04f, py), Size(w * 0.92f, ph), CornerRadius(ph / 2f, ph / 2f))
                    drawRoundRect(forest.copy(0.45f), Offset(w * 0.04f, py), Size(w * 0.92f, ph), CornerRadius(ph / 2f, ph / 2f), style = Stroke(1.3.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.08f, py + 4.dp.toPx()), Size(w * 0.28f, ph - 8.dp.toPx()), CornerRadius(ph / 2f, ph / 2f))
                    listOf(0.48f, 0.64f, 0.80f).forEach { xf ->
                        drawCircle(sage, 4.dp.toPx(), Offset(w * xf, py + ph / 2f))
                    }
                }

                KizakuIllustrationKind.STORAGE_SEAL -> {
                    val rx = w * 0.20f
                    val ry = h * 0.16f
                    val rw = w * 0.60f
                    val rh = h * 0.68f
                    drawRoundRect(softSage, Offset(rx, ry), Size(rw, rh), CornerRadius(12.dp.toPx(), 12.dp.toPx()))
                    drawRoundRect(forest, Offset(rx + 8.dp.toPx(), ry + rh * 0.28f), Size(rw - 16.dp.toPx(), 8.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                    drawRoundRect(mintHighlight, Offset(rx + 8.dp.toPx(), ry + rh * 0.54f), Size((rw - 16.dp.toPx()) * 0.68f, 8.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                }

                KizakuIllustrationKind.BACKUP_SEAL -> {
                    drawCleanCloud(
                        cx = w * 0.50f,
                        cy = h * 0.50f,
                        scale = min(w, h) / 72f,
                        fillBrush = Brush.verticalGradient(listOf(cardFill, sage.copy(0.65f))),
                        strokeColor = forest
                    )
                    drawLine(forest, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.50f, h * 0.36f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                }

                KizakuIllustrationKind.ACCOUNTS_BADGES -> {
                    // Clean connected user network nodes (matches reference image!)
                    val center = Offset(w * 0.48f, h * 0.56f)
                    val left = Offset(w * 0.20f, h * 0.36f)
                    val right = Offset(w * 0.78f, h * 0.30f)
                    val low = Offset(w * 0.80f, h * 0.74f)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    listOf(left, right, low).forEach { pt ->
                        drawLine(lineCol, center, pt, strokeWidth = 1.6.dp.toPx(), pathEffect = dash)
                    }
                    // Nodes
                    listOf(left to 9.dp.toPx(), right to 10.dp.toPx(), low to 8.dp.toPx()).forEach { (pt, r) ->
                        drawCircle(softSage, r, pt)
                        drawCircle(forest, r, pt, style = Stroke(1.5.dp.toPx()))
                        drawCircle(forest, r * 0.38f, Offset(pt.x, pt.y - r * 0.14f))
                    }
                    // Main central user node
                    drawCircle(cardFill, 15.dp.toPx(), center)
                    drawCircle(forest, 15.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                    drawCircle(forest, 5.dp.toPx(), Offset(center.x, center.y - 3.dp.toPx()))
                    drawArc(
                        color = forest,
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(center.x - 8.dp.toPx(), center.y + 3.dp.toPx()),
                        size = Size(16.dp.toPx(), 10.dp.toPx()),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                KizakuIllustrationKind.ABOUT_SEAL -> {
                    drawRoundRect(softSage, Offset(w * 0.22f, h * 0.14f), Size(w * 0.56f, h * 0.72f), CornerRadius(14.dp.toPx(), 14.dp.toPx()))
                    drawCircle(forest, 4.dp.toPx(), Offset(w * 0.50f, h * 0.34f))
                    drawLine(deep, Offset(w * 0.50f, h * 0.46f), Offset(w * 0.50f, h * 0.68f), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                }

                KizakuIllustrationKind.AI_CURATOR_VINYL -> {
                    // Flowing wave ribbon + tilted mini vinyl discs + crisp 4-point sparkles
                    val ribbon = Path().apply {
                        moveTo(0f, h * 0.78f)
                        cubicTo(w * 0.28f, h * 0.32f, w * 0.58f, h * 0.84f, w, h * 0.24f)
                    }
                    drawPath(ribbon, color = sage, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    rotate(degrees = if (animated) phase * 14f else 18f, pivot = Offset(w * 0.70f, h * 0.52f)) {
                        drawCircle(deep, min(w, h) * 0.26f, Offset(w * 0.70f, h * 0.52f))
                        drawCircle(forest, min(w, h) * 0.18f, Offset(w * 0.70f, h * 0.52f), style = Stroke(1.2.dp.toPx()))
                        drawCircle(cardFill, 4.dp.toPx(), Offset(w * 0.70f, h * 0.52f))
                    }
                    rotate(degrees = if (animated) -phase * 10f else -12f, pivot = Offset(w * 0.34f, h * 0.62f)) {
                        drawCircle(forest, min(w, h) * 0.17f, Offset(w * 0.34f, h * 0.62f))
                        drawCircle(cardFill, 3.dp.toPx(), Offset(w * 0.34f, h * 0.62f))
                    }
                    drawSparkle(Offset(w * 0.28f, h * 0.26f), 6.dp.toPx(), forest)
                    drawSparkle(Offset(w * 0.50f, h * 0.34f), 4.5.dp.toPx(), deep)
                }

                KizakuIllustrationKind.CLOUD_DEBRID -> {
                    // Clean speed lines + crisp layered cloud matching reference image!
                    listOf(0.38f, 0.52f, 0.66f).forEachIndexed { i, yf ->
                        drawLine(
                            color = sage,
                            start = Offset(w * (0.06f + i * 0.04f), h * yf),
                            end = Offset(w * 0.94f, h * (yf - 0.05f)),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    drawCleanCloud(
                        cx = w * 0.54f,
                        cy = h * 0.52f,
                        scale = min(w, h) / 62f,
                        fillBrush = Brush.verticalGradient(listOf(cardFill, sage.copy(alpha = 0.85f))),
                        strokeColor = forest
                    )
                }

                KizakuIllustrationKind.CONTENT_CATALOG -> {
                    // Angled mini poster cards grid
                    for (r in 0..1) {
                        for (c in 0..2) {
                            val px = w * (0.06f + c * 0.30f)
                            val py = h * (0.14f + r * 0.38f)
                            drawRoundRect(
                                color = if ((r + c) % 2 == 0) forest.copy(0.82f) else softSage,
                                topLeft = Offset(px, py),
                                size = Size(w * 0.24f, h * 0.30f),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                            drawRoundRect(
                                color = forest.copy(0.35f),
                                topLeft = Offset(px, py),
                                size = Size(w * 0.24f, h * 0.30f),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                style = Stroke(1.dp.toPx())
                            )
                        }
                    }
                }

                KizakuIllustrationKind.NET_SHIELD -> {
                    // Concentric radar rings + crisp faceted shield badge
                    drawCircle(sage.copy(0.45f), min(w, h) * 0.44f, Offset(w * 0.5f, h * 0.5f), style = Stroke(1.2.dp.toPx()))
                    drawCircle(sage.copy(0.65f), min(w, h) * 0.34f, Offset(w * 0.5f, h * 0.5f), style = Stroke(1.2.dp.toPx()))
                    val shield = Path().apply {
                        moveTo(w * 0.5f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.26f)
                        lineTo(w * 0.72f, h * 0.64f)
                        lineTo(w * 0.5f, h * 0.86f)
                        lineTo(w * 0.28f, h * 0.64f)
                        lineTo(w * 0.22f, h * 0.26f)
                        close()
                    }
                    drawPath(
                        shield,
                        brush = Brush.verticalGradient(listOf(cardFill, sage.copy(0.75f)))
                    )
                    drawPath(shield, color = forest, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
                    drawLine(forest, Offset(w * 0.5f, h * 0.20f), Offset(w * 0.5f, h * 0.80f), strokeWidth = 1.4.dp.toPx())
                }

                KizakuIllustrationKind.APP_UI_STYLE -> {
                    drawRoundRect(cardFill, Offset(w * 0.24f, h * 0.08f), Size(w * 0.58f, h * 0.84f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(forest.copy(0.5f), Offset(w * 0.24f, h * 0.08f), Size(w * 0.58f, h * 0.84f), CornerRadius(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.3.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.30f, h * 0.20f), Size(w * 0.46f, h * 0.22f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawRoundRect(sage, Offset(w * 0.30f, h * 0.50f), Size(w * 0.22f, h * 0.24f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawRoundRect(mintHighlight, Offset(w * 0.56f, h * 0.50f), Size(w * 0.20f, h * 0.24f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.06f, h * 0.28f), Size(28.dp.toPx(), 14.dp.toPx()), CornerRadius(7.dp.toPx(), 7.dp.toPx()))
                    drawCircle(cardFill, 5.dp.toPx(), Offset(w * 0.06f + 21.dp.toPx(), h * 0.28f + 7.dp.toPx()))
                }

                KizakuIllustrationKind.NAV_BAR_PREVIEW -> {
                    drawRoundRect(cardFill, Offset(w * 0.06f, h * 0.14f), Size(w * 0.88f, h * 0.72f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(softSage, Offset(w * 0.12f, h * 0.56f), Size(w * 0.76f, h * 0.22f), CornerRadius(14.dp.toPx(), 14.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.15f, h * 0.59f), Size(w * 0.20f, h * 0.16f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    listOf(0.46f, 0.62f, 0.78f).forEach { drawCircle(sage, 3.5.dp.toPx(), Offset(w * it, h * 0.67f)) }
                }

                KizakuIllustrationKind.CUSTOM_LOGO -> {
                    drawRoundRect(softSage, Offset(w * 0.14f, h * 0.14f), Size(w * 0.34f, h * 0.34f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(sage, Offset(w * 0.54f, h * 0.14f), Size(w * 0.32f, h * 0.34f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(mintHighlight, Offset(w * 0.14f, h * 0.54f), Size(w * 0.34f, h * 0.32f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.54f, h * 0.54f), Size(w * 0.32f, h * 0.32f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawSparkle(Offset(w * 0.70f, h * 0.31f), 5.dp.toPx(), deep)
                }

                KizakuIllustrationKind.GLASS_MOTION -> {
                    drawRoundRect(sage.copy(0.55f), Offset(w * 0.16f, h * 0.26f), Size(w * 0.44f, h * 0.48f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(cardFill.copy(0.82f), Offset(w * 0.34f, h * 0.16f), Size(w * 0.48f, h * 0.56f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(forest.copy(0.55f), Offset(w * 0.34f, h * 0.16f), Size(w * 0.48f, h * 0.56f), CornerRadius(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                }

                KizakuIllustrationKind.CHROMA_WAVE -> {
                    val path = Path().apply {
                        moveTo(0f, h * 0.65f)
                        cubicTo(w * 0.25f, h * (0.28f + 0.08f * sin(phase)), w * 0.55f, h * (0.85f - 0.08f * sin(phase)), w, h * 0.36f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(path, color = sage.copy(alpha = 0.75f))
                    drawSparkle(Offset(w * 0.76f, h * 0.28f), 5.dp.toPx(), forest)
                }

                KizakuIllustrationKind.DOCK_FORGE -> {
                    drawRoundRect(sage, Offset(w * 0.14f, h * 0.22f), Size(w * 0.72f, h * 0.52f), CornerRadius(14.dp.toPx(), 14.dp.toPx()))
                    drawRoundRect(cardFill, Offset(w * 0.08f, h * 0.42f), Size(w * 0.68f, h * 0.34f), CornerRadius(12.dp.toPx(), 12.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.14f, h * 0.49f), Size(w * 0.22f, h * 0.20f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                }

                KizakuIllustrationKind.POSTER_FRAMES -> {
                    drawRoundRect(softSage, Offset(w * 0.08f, h * 0.26f), Size(w * 0.22f, h * 0.48f), CornerRadius(6.dp.toPx(), 6.dp.toPx()))
                    drawRoundRect(forest.copy(0.88f), Offset(w * 0.34f, h * 0.14f), Size(w * 0.32f, h * 0.72f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                    drawRoundRect(sage, Offset(w * 0.70f, h * 0.26f), Size(w * 0.22f, h * 0.48f), CornerRadius(6.dp.toPx(), 6.dp.toPx()))
                }

                KizakuIllustrationKind.DETAIL_STAGE -> {
                    drawRoundRect(cardFill, Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.68f), CornerRadius(10.dp.toPx(), 10.dp.toPx()))
                    drawRoundRect(forest.copy(0.45f), Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.68f), CornerRadius(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.2.dp.toPx()))
                    drawRoundRect(forest, Offset(w * 0.18f, h * 0.28f), Size(w * 0.24f, h * 0.44f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    drawRoundRect(sage, Offset(w * 0.48f, h * 0.34f), Size(w * 0.34f, 6.dp.toPx()), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                    drawRoundRect(mintHighlight, Offset(w * 0.48f, h * 0.50f), Size(w * 0.22f, 5.dp.toPx()), CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()))
                }

                KizakuIllustrationKind.LANGUAGE_GLOBE -> {
                    drawCircle(softSage, min(w, h) * 0.36f, Offset(w * 0.5f, h * 0.5f))
                    drawCircle(forest, min(w, h) * 0.36f, Offset(w * 0.5f, h * 0.5f), style = Stroke(1.8.dp.toPx()))
                    drawLine(forest, Offset(w * 0.16f, h * 0.5f), Offset(w * 0.84f, h * 0.5f), strokeWidth = 1.4.dp.toPx())
                    drawLine(forest, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), strokeWidth = 1.4.dp.toPx())
                    drawRoundRect(cardFill, Offset(w * 0.64f, h * 0.62f), Size(18.dp.toPx(), 12.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                }
            }
        }
    }
}
