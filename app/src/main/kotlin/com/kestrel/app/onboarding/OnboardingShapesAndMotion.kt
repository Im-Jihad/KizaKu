// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// Reference-video-matched color palettes (one signature editorial world per page)
// ─────────────────────────────────────────────────────────────────────────────

internal object OnboardingPalette {
    // Page 1 — Deep Royal Indigo Welcome (from reference 00:03–00:04)
    val IndigoBg = Color(0xFF1F114D)
    val IndigoSurface = Color(0xFF332070)
    val IndigoDeepTile = Color(0xFF150B38)
    val IndigoInk = Color(0xFFF3EEFF)
    val IndigoSubInk = Color(0xFFC9BDF2)
    val IndigoButtonBg = Color(0xFFEDE6FF)
    val IndigoButtonInk = Color(0xFF1E104A)
    val VioletBright = Color(0xFF7D49F0)
    val HotPink = Color(0xFFFF66B2)
    val CyanPop = Color(0xFF6BE3E8)
    val PeachPop = Color(0xFFFF9852)
    val Periwinkle = Color(0xFFAEB2FF)
    val CharcoalDot = Color(0xFF191926)

    // Page 2 — Pale Aqua-Mint Genres (from reference 00:06–00:12)
    val MintBg = Color(0xFFB8EAE4)
    val MintTransitionOuter = Color(0xFF6BD6CC)
    val MintCard = Color(0xFFE7FAF7)
    val MintSoftPill = Color(0xFF9CDED7)
    val MintInk = Color(0xFF0A3330)
    val MintSubInk = Color(0xFF285955)
    val MintAccent = Color(0xFF0B3532)
    val MintYellow = Color(0xFFFFD22B)
    val MintCoral = Color(0xFFFF7A64)

    // Page 3 — Vibrant Sunny Yellow Permissions & Download Path (from reference 00:14–00:26)
    val YellowBg = Color(0xFFFFD22B)
    val YellowCream = Color(0xFFFFF6D6)
    val YellowSoft = Color(0xFFFFE36B)
    val YellowEspresso = Color(0xFF2A1B00)
    val YellowSubInk = Color(0xFF573C00)
    val TerracottaTab = Color(0xFFA83B0E)
    val FolderCream = Color(0xFFFFF0DB)
    val TangerineBar = Color(0xFFFF935A)

    // Page 4 — Soft Sage Green App Style (from reference 00:48–00:51)
    val SageBg = Color(0xFFD9E9D9)
    val SageCard = Color(0xFFFFFFFF)
    val SageSoftPill = Color(0xFFC2DAC2)
    val SageInk = Color(0xFF0F2919)
    val SageSubInk = Color(0xFF3E5A47)
    val SwatchEmerald = Color(0xFF49C97B)
    val SwatchViolet = Color(0xFFA06DF2)
    val SwatchCyan = Color(0xFF4FC8E8)
    val SwatchCoral = Color(0xFFF68E80)
    val SwatchAmber = Color(0xFFFFB92E)
    val SwatchCharcoal = Color(0xFF273028)

    // Page 5 — Dusty Blush Rose Repos & Providers (from reference 00:28–00:31)
    val BlushBg = Color(0xFFF4A5BA)
    val BlushCream = Color(0xFFFFE9F0)
    val BlushTileAlt = Color(0xFFFFD2DE)
    val BlushBurgundy = Color(0xFF381621)
    val BlushSubInk = Color(0xFF6B3447)
    val BlushOnDark = Color(0xFFFFDFE8)
    val BlushLavender = Color(0xFFC7B2FA)
    val BlushAqua = Color(0xFF5CD4CC)
    val BlushPeach = Color(0xFFFFAE70)
    val BlushLime = Color(0xFFA9E07F)
}

internal val ExpressiveEase = CubicBezierEasing(0.18f, 0.90f, 0.24f, 1.0f)

// ─────────────────────────────────────────────────────────────────────────────
// Procedural Material 3 Expressive Path & Shape builders
// ─────────────────────────────────────────────────────────────────────────────

internal fun buildScallopPath(
    center: Offset,
    radius: Float,
    lobes: Int,
    amplitude: Float,
    rotationDeg: Float = 0f,
    samplesPerLobe: Int = 6
): Path {
    val path = Path()
    val totalSamples = (lobes * samplesPerLobe).coerceAtLeast(36)
    val rotRad = rotationDeg * PI.toFloat() / 180f
    for (i in 0 until totalSamples) {
        val theta = (2f * PI.toFloat() * i) / totalSamples
        val r = radius * (1f + amplitude * cos(lobes * theta))
        val angle = theta + rotRad
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

internal fun buildSpikyStarPath(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    points: Int,
    rotationDeg: Float = 0f
): Path {
    val path = Path()
    val total = points * 2
    val rotRad = rotationDeg * PI.toFloat() / 180f
    for (i in 0 until total) {
        val angle = rotRad + (PI.toFloat() * i) / points
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

internal fun buildOrganicBlobPath(
    center: Offset,
    radius: Float,
    phase: Float,
    wobbleA: Float = 0.14f,
    wobbleB: Float = 0.08f,
    samples: Int = 72
): Path {
    val path = Path()
    for (i in 0 until samples) {
        val theta = (2f * PI.toFloat() * i) / samples
        val r = radius * (
            1f +
                wobbleA * sin(3f * theta + phase) +
                wobbleB * cos(5f * theta - phase * 0.72f)
            )
        val x = center.x + r * cos(theta)
        val y = center.y + r * sin(theta)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

internal fun buildHeartPath(size: Size, scale: Float = 0.90f): Path {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val hw = (w / 2f) * scale
    val hh = (h / 2f) * scale
    return Path().apply {
        moveTo(cx, cy + hh * 0.86f)
        cubicTo(
            cx - hw * 1.16f, cy + hh * 0.16f,
            cx - hw * 1.10f, cy - hh * 0.82f,
            cx, cy - hh * 0.30f
        )
        cubicTo(
            cx + hw * 1.10f, cy - hh * 0.82f,
            cx + hw * 1.16f, cy + hh * 0.16f,
            cx, cy + hh * 0.86f
        )
        close()
    }
}

internal fun buildArchPillPath(size: Size, bottomRadiusFraction: Float = 0.18f): Path {
    val w = size.width
    val h = size.height
    val topR = (w / 2f).coerceAtMost(h * 0.6f)
    val botR = (min(w, h) * bottomRadiusFraction).coerceAtMost(w / 2f)
    return Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, w, h),
                topLeft = CornerRadius(topR, topR),
                topRight = CornerRadius(topR, topR),
                bottomLeft = CornerRadius(botR, botR),
                bottomRight = CornerRadius(botR, botR)
            )
        )
    }
}

internal fun buildSoftDiamondPath(size: Size, exponent: Float = 0.68f): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val rx = cx * 0.94f
    val ry = cy * 0.94f
    val steps = 64
    val path = Path()
    for (i in 0 until steps) {
        val theta = (2f * PI.toFloat() * i) / steps
        val c = cos(theta)
        val s = sin(theta)
        val x = cx + rx * (if (c >= 0f) 1f else -1f) * abs(c).pow(exponent)
        val y = cy + ry * (if (s >= 0f) 1f else -1f) * abs(s).pow(exponent)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

internal fun buildConcaveDiamondPath(
    center: Offset,
    radius: Float,
    curvePull: Float = 0.22f
): Path {
    val r = radius
    val pull = r * curvePull
    return Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + pull, center.y - pull, center.x + r, center.y)
        quadraticTo(center.x + pull, center.y + pull, center.x, center.y + r)
        quadraticTo(center.x - pull, center.y + pull, center.x - r, center.y)
        quadraticTo(center.x - pull, center.y - pull, center.x, center.y - r)
        close()
    }
}

internal class ExpressiveScallopShape(
    private val lobes: Int = 12,
    private val amplitude: Float = 0.12f,
    private val rotationDeg: Float = 0f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = min(size.width, size.height) / 2f / (1f + amplitude)
        return Outline.Generic(
            buildScallopPath(
                center = Offset(size.width / 2f, size.height / 2f),
                radius = radius,
                lobes = lobes,
                amplitude = amplitude,
                rotationDeg = rotationDeg
            )
        )
    }
}

internal class ExpressiveHeartShape(private val scale: Float = 0.90f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(buildHeartPath(size, scale))
}

internal class ExpressiveArchShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(buildArchPillPath(size))
}

internal class ExpressiveSoftDiamondShape(private val exponent: Float = 0.72f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(buildSoftDiamondPath(size, exponent))
}

// Cached shared shape instances to avoid per-chip / per-frame allocations during wipes & scrolling
internal val SharedScallop12: Shape = ExpressiveScallopShape(lobes = 12, amplitude = 0.10f)
internal val SharedScallop10: Shape = ExpressiveScallopShape(lobes = 10, amplitude = 0.14f)
internal val SharedScallop8: Shape = ExpressiveScallopShape(lobes = 8, amplitude = 0.14f)
internal val SharedClover4: Shape = ExpressiveScallopShape(lobes = 4, amplitude = 0.22f, rotationDeg = 45f)
internal val SharedHeart: Shape = ExpressiveHeartShape(scale = 0.92f)
internal val SharedDiamond: Shape = ExpressiveSoftDiamondShape(exponent = 0.68f)
internal val SharedArch: Shape = ExpressiveArchShape()

internal class PerforatedTicketShape(
    private val cornerRadiusDp: Dp = 26.dp,
    private val splitFraction: Float = 0.30f,
    private val notchRadiusDp: Dp = 11.dp
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cr = with(density) { cornerRadiusDp.toPx() }
        val nr = with(density) { notchRadiusDp.toPx() }
        val splitX = size.width * splitFraction
        val base = Path().apply {
            addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(cr, cr)))
        }
        val notches = Path().apply {
            addOval(Rect(splitX - nr, -nr, splitX + nr, nr))
            addOval(Rect(splitX - nr, size.height - nr, splitX + nr, size.height + nr))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, base, notches))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Motion primitives: floating motion, spring entrance, masked headlines
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun rememberFloatingPhase(durationMs: Int = 5200): Float {
    val transition = rememberInfiniteTransition(label = "onboardingFloat")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floatPhase"
    )
    return phase
}

@Composable
internal fun rememberContinuousRotation(durationMs: Int = 18000, reverse: Boolean = false): Float {
    val transition = rememberInfiniteTransition(label = "onboardingSpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reverse) -360f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinAngle"
    )
    return angle
}

@Composable
internal fun SpringEntrance(
    key: Any?,
    delayMs: Int = 0,
    initialScale: Float = 0.72f,
    initialOffsetY: Float = 36f,
    initialRotation: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.64f,
                stiffness = 280f
            )
        )
    }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            scaleX = initialScale + (1f - initialScale) * p
            scaleY = initialScale + (1f - initialScale) * p
            translationY = (1f - p) * initialOffsetY
            rotationZ = (1f - p) * initialRotation
        },
        content = content
    )
}

@Composable
internal fun MaskedDisplayHeadline(
    lines: List<String>,
    color: Color,
    pageKey: Any?,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 44f,
    lineHeightSp: Float = 46f
) {
    Column(modifier = modifier) {
        lines.forEachIndexed { idx, line ->
            val reveal = remember(pageKey, idx) { Animatable(0f) }
            LaunchedEffect(pageKey, idx) {
                delay((idx * 85L) + 60L)
                reveal.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 520, easing = ExpressiveEase)
                )
            }
            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp))) {
                Text(
                    text = line,
                    color = color,
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeightSp.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.4).sp,
                    modifier = Modifier.graphicsLayer {
                        val p = reveal.value
                        translationY = (1f - p) * size.height * 1.15f
                        alpha = (p * 1.3f).coerceIn(0f, 1f)
                    }
                )
            }
        }
    }
}

@Composable
internal fun ExpressiveSubtitle(
    text: String,
    color: Color,
    pageKey: Any?,
    modifier: Modifier = Modifier,
    delayMs: Int = 220
) {
    val reveal = remember(pageKey) { Animatable(0f) }
    LaunchedEffect(pageKey) {
        delay(delayMs.toLong())
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = ExpressiveEase)
        )
    }
    Text(
        text = text,
        color = color,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier.graphicsLayer {
            val p = reveal.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 20f
            rotationZ = (1f - p) * -1.8f
        }
    )
}

@Composable
internal fun PressableExpressiveBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.94f,
    content: @Composable BoxScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "pressScale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        content = content
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Signature Top Bar, Squiggly Sine Progress Bar & Bottom Next Pill
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun OnboardingTopRow(
    inkColor: Color,
    showBack: Boolean,
    showSkip: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (showBack) {
            PressableExpressiveBox(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = inkColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.size(44.dp))
        }

        if (showSkip) {
            PressableExpressiveBox(
                onClick = onSkip,
                modifier = Modifier
                    .clip(CircleShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Skip",
                    color = inkColor.copy(alpha = 0.85f),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Spacer(modifier = Modifier.width(12.dp))
        }
    }
}

@Composable
internal fun SquigglyProgressBar(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 200f),
        label = "squigglyProgress"
    )
    val phase = rememberFloatingPhase(durationMs = 2600)

    Canvas(modifier = modifier.height(height)) {
        val midY = size.height / 2f
        val strokePx = 3.6.dp.toPx()
        val pad = strokePx / 2f
        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
        val splitX = pad + usableW * animatedProgress
        val waveAmp = (size.height * 0.25f).coerceAtMost(4.5.dp.toPx())
        val waveLength = 22.dp.toPx()

        // Remaining flat track
        if (splitX < size.width - pad - 4.dp.toPx()) {
            drawLine(
                color = trackColor,
                start = Offset((splitX + 8.dp.toPx()).coerceAtMost(size.width - pad), midY),
                end = Offset(size.width - pad, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Active traveling sine wave
        if (splitX > pad + 2.dp.toPx()) {
            val wavePath = Path()
            val steps = ((splitX - pad) / 3f).toInt().coerceAtLeast(8)
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = pad + (splitX - pad) * t
                val envelope = (t * 8f).coerceAtMost(1f) * (((1f - t) * 8f).coerceAtMost(1f))
                val y = midY + sin((x / waveLength) * 2f * PI.toFloat() - phase) * waveAmp * (0.45f + 0.55f * envelope)
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
internal fun ExpressiveBottomBar(
    stepProgress: Float,
    accentColor: Color,
    onAccentColor: Color,
    trackColor: Color,
    ctaLabel: String = "Next",
    ctaEnabled: Boolean = true,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (ctaEnabled) accentColor else accentColor.copy(alpha = 0.45f),
        animationSpec = tween(220),
        label = "ctaBg"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SquigglyProgressBar(
            progress = stepProgress,
            activeColor = accentColor,
            trackColor = trackColor,
            modifier = Modifier
                .weight(1f)
                .padding(end = 22.dp)
        )

        PressableExpressiveBox(
            onClick = { if (ctaEnabled) onCtaClick() },
            modifier = Modifier
                .clip(CircleShape)
                .background(bg)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = ctaLabel,
                    color = onAccentColor,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = onAccentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Perforated paper ticket helper drawing dashed vertical seam
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawVerticalPerforation(
    splitFraction: Float,
    dashColor: Color,
    insetDp: Dp = 14.dp
) {
    val x = size.width * splitFraction
    val inset = insetDp.toPx()
    drawLine(
        color = dashColor,
        start = Offset(x, inset),
        end = Offset(x, size.height - inset),
        strokeWidth = 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
        cap = StrokeCap.Round
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 5 Unique Reference-Video Screen-to-Screen Motion Graphic Wipe Overlays
// ─────────────────────────────────────────────────────────────────────────────

internal enum class OnboardingTransitionKind {
    SCALLOPED_MINT_WAVE,       // 0 -> 1: Layered scalloped aqua/mint curtain + floating clovers
    SUNBURST_EXPLOSION,        // 1 -> 2: Giant cream + yellow rotating 12-lobe starburst wipe
    RISING_PILL_BARS,          // 2 -> 3: Staggered organ-pipe rounded capsules rising upward
    CONCAVE_DIAMOND_APERTURE,  // 3 -> 4: Giant concave 4-point sparkle bloom into blush rose
    SCALLOPED_BLUSH_DROP       // Fallback/reverse curtain
}

@Composable
internal fun OnboardingTransitionOverlay(
    kind: OnboardingTransitionKind,
    progress: Float, // 0f -> 0.5f covers screen, 0.5f -> 1f uncovers new screen
    isForward: Boolean,
    modifier: Modifier = Modifier
) {
    if (progress <= 0.001f || progress >= 0.999f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val diag = hypot(w, h)
        // cover = 0 -> 1 in first half, 1 -> 0 in second half
        val cover = if (progress <= 0.5f) {
            ExpressiveEase.transform((progress * 2f).coerceIn(0f, 1f))
        } else {
            ExpressiveEase.transform(((1f - progress) * 2f).coerceIn(0f, 1f))
        }
        val sweep = if (isForward) progress else 1f - progress

        when (kind) {
            OnboardingTransitionKind.SCALLOPED_MINT_WAVE -> {
                // Layered teal + pale mint scalloped vertical curtain sweeping across screen
                val edgeBase = if (progress <= 0.5f) {
                    val t = ExpressiveEase.transform(progress * 2f)
                    if (isForward) w * (1.28f - 1.56f * t) else w * (-0.28f + 1.56f * t)
                } else {
                    val t = ExpressiveEase.transform((progress - 0.5f) * 2f)
                    if (isForward) w * (-0.28f - 1.2f * t) else w * (1.28f + 1.2f * t)
                }
                val bandWidth = w * 1.32f
                val scallopAmp = 34.dp.toPx()
                val waves = 6.5f

                // Outer bright mint-teal wave
                val outerPath = Path().apply {
                    moveTo(edgeBase + bandWidth, -40f)
                    lineTo(edgeBase + bandWidth, h + 40f)
                    val steps = 64
                    for (i in steps downTo 0) {
                        val fy = i.toFloat() / steps
                        val y = fy * (h + 80f) - 40f
                        val x = edgeBase - scallopAmp * sin(fy * waves * PI.toFloat() * 2f + sweep * 4f)
                        lineTo(x, y)
                    }
                    close()
                }
                drawPath(outerPath, color = OnboardingPalette.MintTransitionOuter)

                // Inner pale mint wave trailing slightly
                val innerShift = if (isForward) 44.dp.toPx() else -44.dp.toPx()
                val innerPath = Path().apply {
                    moveTo(edgeBase + innerShift + bandWidth, -40f)
                    lineTo(edgeBase + innerShift + bandWidth, h + 40f)
                    val steps = 64
                    for (i in steps downTo 0) {
                        val fy = i.toFloat() / steps
                        val y = fy * (h + 80f) - 40f
                        val x = edgeBase + innerShift - scallopAmp * 0.8f * sin(fy * waves * PI.toFloat() * 2f + 0.9f + sweep * 4f)
                        lineTo(x, y)
                    }
                    close()
                }
                drawPath(innerPath, color = OnboardingPalette.MintBg)

                // Floating playful quatrefoils trailing the wave
                for (i in 0 until 4) {
                    val qy = h * (0.16f + i * 0.22f)
                    val qx = edgeBase + (if (i % 2 == 0) 68.dp.toPx() else -24.dp.toPx())
                    rotate(degrees = sweep * 180f + i * 45f, pivot = Offset(qx, qy)) {
                        drawPath(
                            path = buildScallopPath(Offset(qx, qy), 22.dp.toPx(), lobes = 4, amplitude = 0.24f),
                            color = if (i % 2 == 0) OnboardingPalette.MintYellow else OnboardingPalette.VioletBright
                        )
                    }
                }
            }

            OnboardingTransitionKind.SUNBURST_EXPLOSION -> {
                val origin = Offset(w * (if (isForward) 0.78f else 0.22f), h * 0.78f)
                val outerR = diag * 1.15f * cover
                val innerR = diag * 0.96f * (cover * 1.05f).coerceAtMost(1f)
                val spin = sweep * 95f

                rotate(degrees = spin, pivot = origin) {
                    drawPath(
                        path = buildScallopPath(origin, outerR, lobes = 12, amplitude = 0.14f),
                        color = OnboardingPalette.YellowCream
                    )
                }
                rotate(degrees = -spin * 0.6f, pivot = origin) {
                    drawPath(
                        path = buildScallopPath(origin, innerR, lobes = 12, amplitude = 0.11f),
                        color = OnboardingPalette.YellowBg
                    )
                }
            }

            OnboardingTransitionKind.RISING_PILL_BARS -> {
                val cols = 6
                val colW = w / cols
                val barColors = listOf(
                    OnboardingPalette.TangerineBar,
                    OnboardingPalette.SageBg,
                    OnboardingPalette.MintYellow,
                    OnboardingPalette.TerracottaTab,
                    OnboardingPalette.SageSoftPill,
                    OnboardingPalette.SageBg
                )
                for (c in 0 until cols) {
                    val idx = if (isForward) c else (cols - 1 - c)
                    val stagger = idx * 0.045f
                    val localCover = if (progress <= 0.5f) {
                        val t = ((progress * 2f - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                        ExpressiveEase.transform(t)
                    } else {
                        val t = (((progress - 0.5f) * 2f - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                        1f - ExpressiveEase.transform(t)
                    }
                    if (localCover > 0.01f) {
                        val barH = (h + colW * 1.1f) * localCover
                        val topY = if (progress <= 0.5f) h - barH else -colW * 0.55f
                        drawRoundRect(
                            color = barColors[c % barColors.size],
                            topLeft = Offset(c * colW - 2f, topY),
                            size = Size(colW + 4f, barH + colW * 0.6f),
                            cornerRadius = CornerRadius(colW * 0.52f, colW * 0.52f)
                        )
                    }
                }
            }

            OnboardingTransitionKind.CONCAVE_DIAMOND_APERTURE -> {
                val center = Offset(w * 0.5f, h * 0.48f)
                val maxR = diag * 1.38f
                rotate(degrees = (sweep - 0.5f) * 44f, pivot = center) {
                    drawPath(
                        path = buildConcaveDiamondPath(center, maxR * (cover * 1.06f).coerceAtMost(1.06f), curvePull = 0.24f),
                        color = OnboardingPalette.YellowBg
                    )
                    drawPath(
                        path = buildConcaveDiamondPath(center, maxR * cover * 0.90f, curvePull = 0.22f),
                        color = OnboardingPalette.BlushBg
                    )
                }
            }

            OnboardingTransitionKind.SCALLOPED_BLUSH_DROP -> {
                val center = Offset(w * 0.5f, h * 0.5f)
                drawPath(
                    path = buildScallopPath(center, diag * cover * 1.15f, lobes = 10, amplitude = 0.14f, rotationDeg = sweep * 70f),
                    color = OnboardingPalette.BlushBg
                )
            }
        }
    }
}
