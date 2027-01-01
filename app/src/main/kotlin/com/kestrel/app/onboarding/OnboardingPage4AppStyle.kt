// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.core.preferences.KizakuHomeStyle
import com.kestrel.domain.model.AnisuColorSwatch
import com.kestrel.domain.model.AppThemeMode
import kotlin.math.sin

internal data class ExpressiveSwatchChoice(
    val swatch: AnisuColorSwatch,
    val displayColor: Color,
    val shapeKind: Int // 0=10-lobe scallop, 1=4-lobe clover, 2=heart, 3=8-point burst, 4=pill oval, 5=soft diamond
)

internal val OnboardingStyleSwatches: List<ExpressiveSwatchChoice> = listOf(
    ExpressiveSwatchChoice(AnisuColorSwatch.WHITE, OnboardingPalette.SwatchCharcoal, 0),
    ExpressiveSwatchChoice(AnisuColorSwatch.EMERALD, OnboardingPalette.SwatchEmerald, 1),
    ExpressiveSwatchChoice(AnisuColorSwatch.VIOLET, OnboardingPalette.SwatchViolet, 2),
    ExpressiveSwatchChoice(AnisuColorSwatch.SKY_BLUE, OnboardingPalette.SwatchCyan, 3),
    ExpressiveSwatchChoice(AnisuColorSwatch.CORAL, OnboardingPalette.SwatchCoral, 4),
    ExpressiveSwatchChoice(AnisuColorSwatch.AMBER, OnboardingPalette.SwatchAmber, 5)
)

internal data class PosterSizePreset(
    val label: String,
    val scale: Float
)

internal val OnboardingPosterSizes: List<PosterSizePreset> = listOf(
    PosterSizePreset("Compact", 0.85f),
    PosterSizePreset("Standard", 1.00f),
    PosterSizePreset("Large", 1.22f)
)

@Composable
internal fun OnboardingPage4AppStyle(
    pageKey: Int,
    selectedHomeStyle: KizakuHomeStyle,
    selectedPosterScale: Float,
    selectedSwatch: AnisuColorSwatch,
    selectedThemeMode: AppThemeMode,
    onSelectHomeStyle: (KizakuHomeStyle) -> Unit,
    onSelectPosterScale: (Float) -> Unit,
    onSelectSwatch: (AnisuColorSwatch) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val floatPhase = rememberFloatingPhase(durationMs = 5800)
    val spinSlow = rememberContinuousRotation(durationMs = 24000)
    val activeAccentColor = remember(selectedSwatch) {
        OnboardingStyleSwatches.firstOrNull { it.swatch == selectedSwatch }?.displayColor
            ?: OnboardingPalette.SwatchEmerald
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingPalette.SageBg)
    ) {
        // Signature soft sage bleeding 10-lobe scallop corner shapes (reference 00:48–00:49)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            rotate(degrees = spinSlow * 0.28f, pivot = Offset(w * 0.90f, h * 0.08f)) {
                drawPath(
                    path = buildScallopPath(
                        center = Offset(w * 0.90f, h * 0.08f + sin(floatPhase) * 8f),
                        radius = w * 0.20f,
                        lobes = 10,
                        amplitude = 0.14f
                    ),
                    color = OnboardingPalette.SageSoftPill
                )
            }
            rotate(degrees = -spinSlow * 0.22f, pivot = Offset(w * 0.96f, h * 0.56f)) {
                drawPath(
                    path = buildScallopPath(
                        center = Offset(w * 0.96f, h * 0.56f),
                        radius = w * 0.24f,
                        lobes = 8,
                        amplitude = 0.12f
                    ),
                    color = activeAccentColor.copy(alpha = 0.16f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
        ) {
            OnboardingTopRow(
                inkColor = OnboardingPalette.SageInk,
                showBack = true,
                showSkip = true,
                onBack = onBack,
                onSkip = onSkip
            )

            Spacer(modifier = Modifier.height(4.dp))

            MaskedDisplayHeadline(
                lines = listOf("Make it", "yours"),
                color = OnboardingPalette.SageInk,
                pageKey = pageKey,
                fontSizeSp = 42f,
                lineHeightSp = 44f
            )

            Spacer(modifier = Modifier.height(6.dp))

            ExpressiveSubtitle(
                text = "Pick your home style, poster size & accent. The whole app follows.",
                color = OnboardingPalette.SageSubInk,
                pageKey = pageKey
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live interactive mock preview card (reference 00:49 white rounded card)
                SpringEntrance(key = pageKey, delayMs = 120, initialRotation = -2.2f) {
                    LiveHomeStylePreviewCard(
                        homeStyle = selectedHomeStyle,
                        posterScale = selectedPosterScale,
                        accentColor = activeAccentColor,
                        themeMode = selectedThemeMode,
                        floatPhase = floatPhase
                    )
                }

                // 1. 6 Expressive Shaped Color Swatches (exact layout from reference 00:49)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OnboardingStyleSwatches.forEach { choice ->
                        ExpressiveSwatchButton(
                            choice = choice,
                            selected = choice.swatch == selectedSwatch,
                            onClick = { onSelectSwatch(choice.swatch) }
                        )
                    }
                }

                // 2. Theme mode segmented pill (System | Light | Dark)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(OnboardingPalette.SageSoftPill.copy(alpha = 0.72f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeModeSegment(
                        label = "System",
                        icon = Icons.Rounded.BrightnessAuto,
                        selected = selectedThemeMode == AppThemeMode.SYSTEM,
                        onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeModeSegment(
                        label = "Light",
                        icon = Icons.Rounded.LightMode,
                        selected = selectedThemeMode == AppThemeMode.WHITE,
                        onClick = { onSelectThemeMode(AppThemeMode.WHITE) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeModeSegment(
                        label = "Dark",
                        icon = Icons.Rounded.DarkMode,
                        selected = selectedThemeMode == AppThemeMode.BLACK,
                        onClick = { onSelectThemeMode(AppThemeMode.BLACK) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 3. Home Layout Style pills
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Home layout",
                        color = OnboardingPalette.SageSubInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.3.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val items = listOf(
                            KizakuHomeStyle.CLASSIC_KIZAKU to "Classic",
                            KizakuHomeStyle.EDITORIAL_SAGE to "Editorial",
                            KizakuHomeStyle.CINEMA_BANNER to "Cinema",
                            KizakuHomeStyle.COMPACT_SPLIT to "Split"
                        )
                        items.forEach { (style, shortLabel) ->
                            val selected = selectedHomeStyle == style
                            val bg by animateColorAsState(
                                if (selected) OnboardingPalette.SageInk else OnboardingPalette.SageCard.copy(alpha = 0.8f),
                                tween(200),
                                label = "hsBg"
                            )
                            val fg by animateColorAsState(
                                if (selected) OnboardingPalette.SageCard else OnboardingPalette.SageInk,
                                tween(200),
                                label = "hsFg"
                            )
                            PressableExpressiveBox(
                                onClick = { onSelectHomeStyle(style) },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(bg)
                                    .padding(vertical = 10.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = shortLabel,
                                        color = fg,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Poster Size selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Poster size",
                        color = OnboardingPalette.SageSubInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.3.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(OnboardingPalette.SageSoftPill.copy(alpha = 0.72f))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OnboardingPosterSizes.forEach { preset ->
                            val selected = kotlin.math.abs(selectedPosterScale - preset.scale) < 0.08f
                            val bg by animateColorAsState(
                                if (selected) OnboardingPalette.SageCard else Color.Transparent,
                                tween(200),
                                label = "psBg"
                            )
                            PressableExpressiveBox(
                                onClick = { onSelectPosterScale(preset.scale) },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .padding(vertical = 9.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = preset.label,
                                        color = OnboardingPalette.SageInk,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ExpressiveBottomBar(
                stepProgress = 0.80f,
                accentColor = OnboardingPalette.SageInk,
                onAccentColor = OnboardingPalette.SageCard,
                trackColor = OnboardingPalette.SageInk.copy(alpha = 0.20f),
                ctaLabel = "Next",
                onCtaClick = onNext
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun LiveHomeStylePreviewCard(
    homeStyle: KizakuHomeStyle,
    posterScale: Float,
    accentColor: Color,
    themeMode: AppThemeMode,
    floatPhase: Float
) {
    val isDarkPreview = themeMode == AppThemeMode.BLACK
    val cardBg by animateColorAsState(
        targetValue = if (isDarkPreview) Color(0xFF141816) else OnboardingPalette.SageCard,
        animationSpec = tween(260),
        label = "prevCardBg"
    )
    val ink by animateColorAsState(
        targetValue = if (isDarkPreview) Color(0xFFF3F7F4) else OnboardingPalette.SageInk,
        animationSpec = tween(260),
        label = "prevInk"
    )
    val tileSoft by animateColorAsState(
        targetValue = if (isDarkPreview) Color(0xFF232C27) else Color(0xFFEFF4F0),
        animationSpec = tween(260),
        label = "prevTile"
    )
    val posterWidth by animateDpAsState(
        targetValue = when {
            posterScale <= 0.90f -> 46.dp
            posterScale >= 1.15f -> 72.dp
            else -> 58.dp
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "posterPreviewW"
    )
    val posterHeight by animateDpAsState(
        targetValue = when {
            posterScale <= 0.90f -> 64.dp
            posterScale >= 1.15f -> 88.dp
            else -> 76.dp
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "posterPreviewH"
    )
    val tileColors = listOf(
        accentColor.copy(alpha = 0.85f),
        OnboardingPalette.SwatchViolet.copy(alpha = 0.78f),
        OnboardingPalette.SwatchCoral.copy(alpha = 0.78f),
        OnboardingPalette.SwatchCyan.copy(alpha = 0.78f)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(cardBg)
            .border(1.dp, ink.copy(alpha = 0.08f), RoundedCornerShape(30.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top preview header reflecting selected Home style
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(ExpressiveScallopShape(lobes = 10, amplitude = 0.14f))
                        .background(accentColor)
                )
                Text(
                    text = homeStyle.displayName,
                    color = ink,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tileSoft)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = when {
                        posterScale <= 0.90f -> "Compact"
                        posterScale >= 1.15f -> "Large"
                        else -> "Standard"
                    },
                    color = ink.copy(alpha = 0.75f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Dynamic Hero block adapts to the 4 Home styles
        when (homeStyle) {
            KizakuHomeStyle.CINEMA_BANNER -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(accentColor.copy(alpha = if (isDarkPreview) 0.28f else 0.20f))
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.align(Alignment.BottomStart)) {
                        Box(
                            modifier = Modifier
                                .size(width = 96.dp, height = 10.dp)
                                .clip(CircleShape)
                                .background(ink.copy(alpha = 0.85f))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 62.dp, height = 7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(Modifier.size(14.dp, 5.dp).clip(CircleShape).background(accentColor))
                        Box(Modifier.size(5.dp).clip(CircleShape).background(ink.copy(alpha = 0.35f)))
                        Box(Modifier.size(5.dp).clip(CircleShape).background(ink.copy(alpha = 0.35f)))
                    }
                }
            }
            KizakuHomeStyle.COMPACT_SPLIT -> {
                Row(
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(accentColor.copy(alpha = 0.26f))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                                .size(width = 68.dp, height = 9.dp)
                                .clip(CircleShape)
                                .background(ink.copy(alpha = 0.8f))
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(tileSoft))
                        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(tileSoft))
                    }
                }
            }
            KizakuHomeStyle.EDITORIAL_SAGE -> {
                Row(
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(width = 50.dp, height = 14.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.26f)))
                        Box(Modifier.size(width = 110.dp, height = 11.dp).clip(CircleShape).background(ink.copy(alpha = 0.85f)))
                        Box(Modifier.size(width = 76.dp, height = 7.dp).clip(CircleShape).background(ink.copy(alpha = 0.35f)))
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp, 72.dp)
                            .graphicsLayer { rotationZ = 4f + sin(floatPhase) * 2f }
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentColor)
                    )
                }
            }
            KizakuHomeStyle.CLASSIC_KIZAKU -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(tileSoft)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(ExpressiveScallopShape(lobes = 12, amplitude = 0.11f))
                            .background(accentColor.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(ExpressiveHeartShape(scale = 0.9f))
                                .background(accentColor)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(116.dp, 10.dp).clip(CircleShape).background(ink.copy(alpha = 0.88f)))
                        Box(Modifier.size(72.dp, 7.dp).clip(CircleShape).background(ink.copy(alpha = 0.35f)))
                    }
                }
            }
        }

        // Dynamic live-scaling poster strip showing Poster Size live!
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            repeat(4) { idx ->
                Box(
                    modifier = Modifier
                        .size(width = posterWidth, height = posterHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tileColors[idx % tileColors.size]),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Box(
                        modifier = Modifier
                            .padding(6.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(cardBg.copy(alpha = 0.65f))
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveSwatchButton(
    choice: ExpressiveSwatchChoice,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 0.94f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium),
        label = "swatchScale"
    )
    val shape: Shape = remember(choice.shapeKind) {
        when (choice.shapeKind) {
            0 -> ExpressiveScallopShape(lobes = 10, amplitude = 0.14f)
            1 -> ExpressiveScallopShape(lobes = 4, amplitude = 0.24f, rotationDeg = 45f)
            2 -> ExpressiveHeartShape(scale = 0.94f)
            3 -> ExpressiveScallopShape(lobes = 8, amplitude = 0.18f)
            4 -> RoundedCornerShape(50)
            else -> ExpressiveSoftDiamondShape(exponent = 0.66f)
        }
    }

    PressableExpressiveBox(
        onClick = onClick,
        pressedScale = 0.86f,
        modifier = Modifier
            .size(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = if (choice.shapeKind == 5) 45f else 0f
            }
            .clip(shape)
            .background(choice.displayColor)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = if (choice.shapeKind == 5) -45f else 0f },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = choice.swatch.displayName,
                    tint = if (choice.shapeKind == 0) Color.White else OnboardingPalette.SageInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemeModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) OnboardingPalette.SageInk else Color.Transparent,
        animationSpec = tween(220),
        label = "tmBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) OnboardingPalette.SageCard else OnboardingPalette.SageInk,
        animationSpec = tween(220),
        label = "tmFg"
    )
    PressableExpressiveBox(
        onClick = onClick,
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(vertical = 11.dp, horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = fg,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
