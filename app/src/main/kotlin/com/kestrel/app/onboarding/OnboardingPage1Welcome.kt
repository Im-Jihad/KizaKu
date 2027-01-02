// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.app.R
import kotlin.math.cos
import kotlin.math.sin

internal const val KIZAKU_GITHUB_URL = "https://github.com/Im-Jihad/KizaKu"

internal data class KizakuLauncherIconChoice(
    val id: String,
    val label: String,
    val aliasClassName: String,
    val previewResId: Int,
    val isSeasonalWinter: Boolean = false
)

internal val OnboardingLauncherIcons: List<KizakuLauncherIconChoice> = listOf(
    KizakuLauncherIconChoice("winter", "Winter", "com.kestrel.app.MainActivityAliasWinter", R.drawable.kizaku_icon_winter, isSeasonalWinter = true),
    KizakuLauncherIconChoice("default", "Classic", "com.kestrel.app.MainActivityAliasDefault", R.drawable.ic_launcher_foreground),
    KizakuLauncherIconChoice("indigo", "Indigo", "com.kestrel.app.MainActivityAliasIndigo", R.drawable.kizaku_icon_indigo_vector),
    KizakuLauncherIconChoice("mint", "Mint", "com.kestrel.app.MainActivityAliasMint", R.drawable.kizaku_icon_mint_vector),
    KizakuLauncherIconChoice("sakura", "Sakura", "com.kestrel.app.MainActivityAliasSakura", R.drawable.kizaku_icon_sakura_vector),
    KizakuLauncherIconChoice("obsidian", "Obsidian", "com.kestrel.app.MainActivityAliasObsidian", R.drawable.kizaku_icon_obsidian_vector)
)

@Composable
internal fun OnboardingPage1Welcome(
    pageKey: Int,
    selectedIconId: String,
    githubStarred: Boolean,
    telegramJoined: Boolean,
    onSelectAppIcon: (KizakuLauncherIconChoice) -> Unit,
    onStarGithub: () -> Unit,
    onJoinTelegram: () -> Unit,
    onGetStarted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val floatPhase = rememberFloatingPhase(durationMs = 5400)
    val spinSlow = rememberContinuousRotation(durationMs = 22000)
    var showAboutSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingPalette.IndigoBg)
    ) {
        // Subtle ambient floating background shapes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawPath(
                path = buildScallopPath(
                    center = Offset(w * 0.96f, h * 0.08f + sin(floatPhase) * 14f),
                    radius = w * 0.24f,
                    lobes = 10,
                    amplitude = 0.14f,
                    rotationDeg = spinSlow * 0.5f
                ),
                color = OnboardingPalette.IndigoSurface.copy(alpha = 0.55f)
            )
            drawPath(
                path = buildOrganicBlobPath(
                    center = Offset(w * 0.06f, h * 0.88f + cos(floatPhase) * 12f),
                    radius = w * 0.20f,
                    phase = floatPhase
                ),
                color = OnboardingPalette.IndigoSurface.copy(alpha = 0.48f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.Start
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            MaskedDisplayHeadline(
                lines = listOf("Welcome", "to KizaKu"),
                color = OnboardingPalette.IndigoInk,
                pageKey = pageKey,
                fontSizeSp = 46f,
                lineHeightSp = 48f
            )

            Spacer(modifier = Modifier.height(10.dp))

            ExpressiveSubtitle(
                text = "Movies, series, anime & music in one expressive home — zero hosted media, powered by your choice.",
                color = OnboardingPalette.IndigoSubInk,
                pageKey = pageKey
            )

            Spacer(modifier = Modifier.weight(1f))

            // Signature 3x3 Expressive Material 3 Mosaic Grid (from reference 00:04)
            ExpressiveWelcomeMosaic(
                pageKey = pageKey,
                selectedIconId = selectedIconId,
                floatPhase = floatPhase,
                spinSlow = spinSlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Seasonal App Icon Switcher (restarts app with chosen icon alias)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "App icon • tap to switch & restart",
                    color = OnboardingPalette.IndigoSubInk.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OnboardingLauncherIcons.forEach { choice ->
                        val active = choice.id == selectedIconId
                        PressableExpressiveBox(
                            onClick = { onSelectAppIcon(choice) },
                            pressedScale = 0.90f,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (active) OnboardingPalette.IndigoButtonBg
                                    else OnboardingPalette.IndigoSurface.copy(alpha = 0.85f)
                                )
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) OnboardingPalette.CyanPop else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = choice.previewResId),
                                    contentDescription = choice.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(OnboardingPalette.IndigoDeepTile)
                                )
                                Text(
                                    text = if (choice.isSeasonalWinter) "❄ ${choice.label}" else choice.label,
                                    color = if (active) OnboardingPalette.IndigoButtonInk else OnboardingPalette.IndigoInk,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Star on GitHub + Join Telegram expressive pills
            SpringEntrance(
                key = pageKey,
                delayMs = 140,
                initialOffsetY = 20f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CommunityActionPill(
                        label = if (githubStarred) "Starred!" else "Star on GitHub",
                        icon = if (githubStarred) Icons.Rounded.Check else Icons.Rounded.Star,
                        active = githubStarred,
                        activeBg = OnboardingPalette.YellowBg,
                        activeInk = OnboardingPalette.YellowEspresso,
                        idleBg = OnboardingPalette.IndigoSurface,
                        idleInk = OnboardingPalette.IndigoInk,
                        badgeColor = OnboardingPalette.YellowBg,
                        onClick = onStarGithub,
                        modifier = Modifier.weight(1f)
                    )
                    CommunityActionPill(
                        label = if (telegramJoined) "Joined!" else "Join Telegram",
                        icon = if (telegramJoined) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                        active = telegramJoined,
                        activeBg = OnboardingPalette.CyanPop,
                        activeInk = OnboardingPalette.IndigoDeepTile,
                        idleBg = OnboardingPalette.IndigoSurface,
                        idleInk = OnboardingPalette.IndigoInk,
                        badgeColor = OnboardingPalette.CyanPop,
                        onClick = onJoinTelegram,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Secondary subtle "About this project" trigger
            PressableExpressiveBox(
                onClick = { showAboutSheet = true },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = OnboardingPalette.IndigoSubInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "About KizaKu & disclaimer",
                        color = OnboardingPalette.IndigoSubInk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Giant full-pill crisp lavender-white "Get Started" CTA
            SpringEntrance(
                key = pageKey,
                delayMs = 420,
                initialScale = 0.90f,
                initialOffsetY = 26f,
                modifier = Modifier.fillMaxWidth()
            ) {
                PressableExpressiveBox(
                    onClick = onGetStarted,
                    pressedScale = 0.96f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(CircleShape)
                        .background(OnboardingPalette.IndigoButtonBg)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Get Started",
                            color = OnboardingPalette.IndigoButtonInk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.2).sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Expressive inline About & Content Notice card overlay
        AnimatedVisibility(
            visible = showAboutSheet,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(260, easing = ExpressiveEase)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB80E0728))
                    .clickable { showAboutSheet = false }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .background(OnboardingPalette.IndigoButtonBg)
                        .clickable(enabled = false) {}
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "About KizaKu",
                            color = OnboardingPalette.IndigoButtonInk,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.6).sp
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(OnboardingPalette.IndigoBg.copy(alpha = 0.12f))
                                .clickable { showAboutSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = OnboardingPalette.IndigoButtonInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = "KizaKu is an open-source media hub built with care by the community. It does not host, bundle, or provide any copyrighted media files or servers.",
                        color = OnboardingPalette.IndigoButtonInk.copy(alpha = 0.88f),
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Catalogs and streams come from the Built-in keyless metadata indexer and third-party extension repositories (.cs3, Nuvio, Stremio, etc.) that you explicitly choose to add. You are responsible for the sources you access.",
                        color = OnboardingPalette.IndigoButtonInk.copy(alpha = 0.72f),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PressableExpressiveBox(
                        onClick = { showAboutSheet = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(OnboardingPalette.IndigoBg)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Got it",
                                color = OnboardingPalette.IndigoInk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeBg: Color,
    activeInk: Color,
    idleBg: Color,
    idleInk: Color,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(if (active) activeBg else idleBg, tween(240), label = "commBg")
    val ink by animateColorAsState(if (active) activeInk else idleInk, tween(240), label = "commInk")
    val borderColor = if (active) Color.Transparent else badgeColor.copy(alpha = 0.35f)

    PressableExpressiveBox(
        onClick = onClick,
        modifier = modifier
            .height(50.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, borderColor, CircleShape)
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(ExpressiveScallopShape(lobes = 8, amplitude = 0.14f))
                    .background(if (active) activeInk.copy(alpha = 0.16f) else badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) activeInk else OnboardingPalette.IndigoDeepTile,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = label,
                color = ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ExpressiveWelcomeMosaic(
    pageKey: Int,
    selectedIconId: String,
    floatPhase: Float,
    spinSlow: Float,
    modifier: Modifier = Modifier
) {
    val activeIconRes = remember(selectedIconId) {
        OnboardingLauncherIcons.firstOrNull { it.id == selectedIconId }?.previewResId
            ?: R.drawable.kizaku_icon_winter
    }
    val gap = 12.dp
    Column(
        modifier = modifier.widthIn(max = 266.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Row 1: Scallop sticker square | Arched pill | Rotated soft diamond
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            SpringEntrance(
                key = pageKey,
                delayMs = 90,
                initialRotation = -10f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = sin(floatPhase) * 4f }
                        .clip(RoundedCornerShape(22.dp))
                        .background(OnboardingPalette.IndigoButtonBg),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize(0.76f)) {
                        rotate(spinSlow * 0.6f) {
                            drawPath(
                                buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, 12, 0.15f),
                                color = OnboardingPalette.VioletBright
                            )
                        }
                        drawPath(
                            buildHeartPath(Size(size.width * 0.46f, size.height * 0.46f)).apply {
                                translate(Offset(size.width * 0.04f, size.height * 0.48f))
                            },
                            color = OnboardingPalette.HotPink
                        )
                    }
                }
            }
            SpringEntrance(
                key = pageKey,
                delayMs = 150,
                initialOffsetY = 48f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = cos(floatPhase + 0.7f) * 5f }
                        .clip(ExpressiveArchShape())
                        .background(OnboardingPalette.IndigoSurface)
                )
            }
            SpringEntrance(
                key = pageKey,
                delayMs = 210,
                initialRotation = 16f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = sin(floatPhase * 0.6f) * 4f + 45f
                            scaleX = 0.86f
                            scaleY = 0.86f
                        }
                        .clip(ExpressiveSoftDiamondShape(exponent = 0.66f))
                        .background(OnboardingPalette.IndigoDeepTile)
                )
            }
        }

        // Row 2: Purple 8-lobe starburst | CENTER KizaKu 12-lobe Cookie Badge | Dark circle + cyan/pink spiky star
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            SpringEntrance(
                key = pageKey,
                delayMs = 140,
                initialRotation = -18f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = sin(floatPhase + 1.5f) * 5f }
                ) {
                    rotate(-spinSlow * 0.45f) {
                        drawPath(
                            buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f, 8, 0.19f),
                            color = OnboardingPalette.IndigoSurface
                        )
                    }
                }
            }
            SpringEntrance(
                key = pageKey,
                delayMs = 0,
                initialScale = 0.72f,
                initialRotation = -12f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val breathe = 1f + sin(floatPhase) * 0.025f
                            scaleX = breathe
                            scaleY = breathe
                        }
                        .clip(SharedScallop12)
                        .background(OnboardingPalette.IndigoDeepTile),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = activeIconRes),
                        contentDescription = "KizaKu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize(0.86f)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }
            SpringEntrance(
                key = pageKey,
                delayMs = 200,
                initialScale = 0.6f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = cos(floatPhase + 2.0f) * 5f }
                        .clip(CircleShape)
                        .background(OnboardingPalette.CharcoalDot),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize(0.86f)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        rotate(spinSlow * 0.9f, pivot = c) {
                            drawPath(
                                buildSpikyStarPath(c, size.minDimension * 0.45f, size.minDimension * 0.18f, 11),
                                color = OnboardingPalette.CyanPop
                            )
                        }
                        rotate(-spinSlow * 1.1f, pivot = Offset(c.x + 4f, c.y + 4f)) {
                            drawPath(
                                buildSpikyStarPath(Offset(c.x + 4f, c.y + 4f), size.minDimension * 0.34f, size.minDimension * 0.11f, 9),
                                color = OnboardingPalette.HotPink
                            )
                        }
                    }
                }
            }
        }

        // Row 3: Lavender Heart | Periwinkle blob w/ orange & blue pills | Vibrant royal-purple 8-lobe clover
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            SpringEntrance(
                key = pageKey,
                delayMs = 220,
                initialRotation = 12f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = sin(floatPhase + 0.9f) * 4f - 6f
                            translationY = cos(floatPhase) * 4f
                        }
                        .clip(ExpressiveHeartShape(scale = 0.92f))
                        .background(OnboardingPalette.Periwinkle)
                )
            }
            SpringEntrance(
                key = pageKey,
                delayMs = 260,
                initialScale = 0.65f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = sin(floatPhase + 2.4f) * 4f }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawPath(
                            buildOrganicBlobPath(
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension * 0.44f,
                                phase = floatPhase * 0.8f
                            ),
                            color = OnboardingPalette.Periwinkle
                        )
                        drawCircle(
                            color = OnboardingPalette.PeachPop,
                            radius = size.minDimension * 0.21f,
                            center = Offset(size.width * 0.34f, size.height * 0.60f)
                        )
                        drawRoundRect(
                            color = Color(0xFF4564E6),
                            topLeft = Offset(size.width * 0.50f, size.height * 0.24f),
                            size = Size(size.width * 0.24f, size.height * 0.44f),
                            cornerRadius = CornerRadius(24f, 24f)
                        )
                    }
                }
            }
            SpringEntrance(
                key = pageKey,
                delayMs = 300,
                initialRotation = 20f,
                modifier = Modifier.weight(1f).aspectRatio(1f)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = cos(floatPhase + 1.1f) * 5f }
                ) {
                    rotate(spinSlow * 0.35f) {
                        drawPath(
                            buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f, 8, 0.20f),
                            color = OnboardingPalette.VioletBright
                        )
                    }
                }
            }
        }
    }
}
