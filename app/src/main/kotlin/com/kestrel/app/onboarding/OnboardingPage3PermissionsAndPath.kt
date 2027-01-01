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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun OnboardingPage3PermissionsAndPath(
    pageKey: Int,
    notificationsGranted: Boolean,
    downloadPathLabel: String,
    usingCustomFolder: Boolean,
    onRequestNotifications: () -> Unit,
    onUseDefaultFolder: () -> Unit,
    onSelectCustomFolder: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val floatPhase = rememberFloatingPhase(durationMs = 5600)
    val spinSlow = rememberContinuousRotation(durationMs = 20000)
    val bottomStarColor by animateColorAsState(
        targetValue = if (notificationsGranted) OnboardingPalette.YellowEspresso else OnboardingPalette.TangerineBar,
        animationSpec = tween(320),
        label = "starTint"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingPalette.YellowBg)
    ) {
        // Playful background skyline bars & rotating sun burst (reference 00:14–00:26)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawPath(
                path = buildScallopPath(
                    center = Offset(w * 0.90f, h * 0.14f + sin(floatPhase) * 8f),
                    radius = w * 0.17f,
                    lobes = 12,
                    amplitude = 0.13f,
                    rotationDeg = spinSlow * 0.5f
                ),
                color = OnboardingPalette.YellowSoft
            )
            // Soft bottom architectural pill silhouettes
            val barH = listOf(0.11f, 0.17f, 0.09f, 0.14f, 0.20f)
            val barW = w / 5.4f
            barH.forEachIndexed { idx, frac ->
                drawRoundRect(
                    color = OnboardingPalette.YellowSoft.copy(alpha = 0.65f),
                    topLeft = Offset(idx * barW * 1.08f + 8f, h * (1f - frac) + cos(floatPhase + idx) * 6f),
                    size = Size(barW * 0.85f, h * frac + 60f),
                    cornerRadius = CornerRadius(barW * 0.4f, barW * 0.4f)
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
                inkColor = OnboardingPalette.YellowEspresso,
                showBack = true,
                showSkip = true,
                onBack = onBack,
                onSkip = onSkip
            )

            Spacer(modifier = Modifier.height(6.dp))

            MaskedDisplayHeadline(
                lines = listOf("Alerts &", "downloads"),
                color = OnboardingPalette.YellowEspresso,
                pageKey = pageKey,
                fontSizeSp = 42f,
                lineHeightSp = 44f
            )

            Spacer(modifier = Modifier.height(8.dp))

            ExpressiveSubtitle(
                text = "Tap the ticket to allow notifications, then pick where downloads live.",
                color = OnboardingPalette.YellowSubInk,
                pageKey = pageKey
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Signature Perforated Paper Ticket Card — Notifications
                SpringEntrance(key = pageKey, delayMs = 150, initialRotation = -2.4f) {
                    NotificationPerforatedTicket(
                        granted = notificationsGranted,
                        spinAngle = spinSlow,
                        onClick = onRequestNotifications
                    )
                }

                // 2. Signature 3D Rounded Folder Card — Download Path / Files
                SpringEntrance(key = pageKey, delayMs = 240, initialOffsetY = 44f) {
                    DownloadFolderExpressiveCard(
                        pathLabel = downloadPathLabel,
                        usingCustomFolder = usingCustomFolder,
                        floatPhase = floatPhase,
                        onUseDefault = onUseDefaultFolder,
                        onSelectCustom = onSelectCustomFolder
                    )
                }

                // Playful decorative floating heart & star cluster (reference 00:18–00:21)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(34.dp)
                            .graphicsLayer {
                                rotationZ = -12f + sin(floatPhase) * 6f
                                translationY = cos(floatPhase) * 4f
                            }
                    ) {
                        drawPath(
                            buildHeartPath(size, scale = 0.88f),
                            color = OnboardingPalette.TangerineBar
                        )
                    }
                    Spacer(modifier = Modifier.width(18.dp))
                    Canvas(
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer { translationY = sin(floatPhase + 1.2f) * 5f }
                    ) {
                        rotate(spinSlow * 0.7f) {
                            drawPath(
                                buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, 8, 0.22f),
                                color = bottomStarColor
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ExpressiveBottomBar(
                stepProgress = 0.60f,
                accentColor = OnboardingPalette.YellowEspresso,
                onAccentColor = OnboardingPalette.YellowCream,
                trackColor = OnboardingPalette.YellowEspresso.copy(alpha = 0.22f),
                ctaLabel = "Next",
                onCtaClick = onNext
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun NotificationPerforatedTicket(
    granted: Boolean,
    spinAngle: Float,
    onClick: () -> Unit
) {
    val ticketBg by animateColorAsState(
        targetValue = if (granted) OnboardingPalette.YellowEspresso else OnboardingPalette.YellowCream,
        animationSpec = tween(280),
        label = "ticketBg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (granted) OnboardingPalette.YellowCream else OnboardingPalette.YellowEspresso,
        animationSpec = tween(280),
        label = "ticketTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (granted) OnboardingPalette.YellowSoft else OnboardingPalette.YellowSubInk,
        animationSpec = tween(280),
        label = "ticketSub"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (granted) OnboardingPalette.YellowBg else OnboardingPalette.YellowBg,
        animationSpec = tween(280),
        label = "ticketBadge"
    )
    val ticketTilt by animateFloatAsState(
        targetValue = if (granted) 0f else -0.8f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "ticketTilt"
    )
    val ticketShape = remember {
        PerforatedTicketShape(cornerRadiusDp = 26.dp, splitFraction = 0.30f, notchRadiusDp = 11.dp)
    }

    PressableExpressiveBox(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .graphicsLayer { rotationZ = ticketTilt }
            .clip(ticketShape)
            .background(ticketBg)
    ) {
        // Dashed perforation seam
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawVerticalPerforation(
                splitFraction = 0.30f,
                dashColor = if (granted) OnboardingPalette.YellowSoft.copy(alpha = 0.45f)
                else OnboardingPalette.YellowEspresso.copy(alpha = 0.24f),
                insetDp = 16.dp
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left stub: 12-lobe golden starburst badge
            Box(
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    rotate(if (granted) spinAngle * 0.4f else 0f) {
                        drawPath(
                            buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, 12, 0.14f),
                            color = badgeBg
                        )
                    }
                }
                Icon(
                    imageVector = when {
                        granted -> Icons.Rounded.Check
                        else -> Icons.Rounded.NotificationsActive
                    },
                    contentDescription = null,
                    tint = OnboardingPalette.YellowEspresso,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Right ticket body
            Column(
                modifier = Modifier
                    .weight(0.70f)
                    .padding(start = 18.dp, end = 18.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Notifications",
                        color = titleColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp
                    )
                    if (!granted) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = OnboardingPalette.TerracottaTab,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = if (granted) {
                        "Allowed — you'll get episode, repo & download alerts."
                    } else {
                        "Tap to allow alerts for downloads & new episodes."
                    },
                    color = subColor,
                    fontSize = 13.sp,
                    lineHeight = 17.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun DownloadFolderExpressiveCard(
    pathLabel: String,
    usingCustomFolder: Boolean,
    floatPhase: Float,
    onUseDefault: () -> Unit,
    onSelectCustom: () -> Unit
) {
    val stickerPop by animateDpAsState(
        targetValue = if (usingCustomFolder) (-12).dp else (-4).dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow),
        label = "stickerPop"
    )
    val defaultBg by animateColorAsState(
        if (!usingCustomFolder) OnboardingPalette.YellowEspresso else OnboardingPalette.FolderCream,
        tween(220),
        label = "defBtnBg"
    )
    val defaultInk by animateColorAsState(
        if (!usingCustomFolder) OnboardingPalette.YellowCream else OnboardingPalette.YellowEspresso,
        tween(220),
        label = "defBtnInk"
    )
    val customBg by animateColorAsState(
        if (usingCustomFolder) OnboardingPalette.YellowEspresso else OnboardingPalette.FolderCream,
        tween(220),
        label = "cusBtnBg"
    )
    val customInk by animateColorAsState(
        if (usingCustomFolder) OnboardingPalette.YellowCream else OnboardingPalette.YellowEspresso,
        tween(220),
        label = "cusBtnInk"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 3D Rounded Folder graphic with peeking colorful artwork tabs (from reference 00:23–00:26)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Folder back + tab
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            ) {
                val w = size.width
                val h = size.height
                val tabW = w * 0.42f
                val tabH = 34.dp.toPx()
                // Back tab
                drawRoundRect(
                    color = OnboardingPalette.TerracottaTab,
                    topLeft = Offset(0f, 8.dp.toPx()),
                    size = Size(tabW, tabH + 28.dp.toPx()),
                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                )
                // Back body
                drawRoundRect(
                    color = OnboardingPalette.TerracottaTab,
                    topLeft = Offset(0f, tabH - 2.dp.toPx()),
                    size = Size(w, h - tabH + 2.dp.toPx()),
                    cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx())
                )
            }

            // Peeking colorful media stickers inside folder
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .offset(y = stickerPop),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 44.dp)
                        .graphicsLayer {
                            rotationZ = -8f + sin(floatPhase) * 3f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(OnboardingPalette.CyanPop)
                )
                Box(
                    modifier = Modifier
                        .size(width = 66.dp, height = 48.dp)
                        .graphicsLayer {
                            rotationZ = 4f + cos(floatPhase) * 3f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(OnboardingPalette.BlushBg)
                )
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 42.dp)
                        .graphicsLayer {
                            rotationZ = 10f - sin(floatPhase) * 3f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(OnboardingPalette.MintBg)
                )
            }

            // Front pale cream folder flap with live path text
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(OnboardingPalette.FolderCream)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(ExpressiveScallopShape(lobes = 8, amplitude = 0.14f))
                            .background(OnboardingPalette.TangerineBar),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (usingCustomFolder) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = OnboardingPalette.YellowEspresso,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Text(
                        text = if (usingCustomFolder) "Custom Folder" else "KizaKu Vault",
                        color = OnboardingPalette.YellowEspresso,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = pathLabel.ifBlank { "Default (Internal Vault)" },
                        color = OnboardingPalette.TerracottaTab,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Movies, anime & offline episodes are saved here.",
                        color = OnboardingPalette.YellowSubInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Two expressive pill buttons under the folder
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PressableExpressiveBox(
                onClick = onUseDefault,
                pressedScale = 0.95f,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(defaultBg)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Use Default",
                        color = defaultInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            PressableExpressiveBox(
                onClick = onSelectCustom,
                pressedScale = 0.95f,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(customBg)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Select Folder",
                        color = customInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
