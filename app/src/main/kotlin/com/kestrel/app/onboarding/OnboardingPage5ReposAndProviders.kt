// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.onboarding

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import coil3.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.data.repository.DefaultRepositories
import com.kestrel.domain.model.PluginInstallState
import com.kestrel.domain.model.PluginMetadata
import com.kestrel.domain.model.RepoConfig
import kotlin.math.sin

internal data class StarterRepoPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val badgeColor: Color,
    val shapeKind: Int // 0=scallop, 1=clover, 2=heart, 3=diamond
)

internal val OnboardingStarterRepos: List<StarterRepoPack> = listOf(
    StarterRepoPack(
        id = "kizaku_official",
        title = "KizaKu Repo",
        subtitle = "Official pack",
        url = "https://raw.githubusercontent.com/1mjoker/kizaku-repo/main/builds/repo.json",
        badgeColor = OnboardingPalette.YellowBg,
        shapeKind = 0
    ),
    StarterRepoPack(
        id = "phisher",
        title = "PhisherRepo",
        subtitle = "Movies & anime",
        url = DefaultRepositories.CLOUDSTREAM_PHISHER_URL,
        badgeColor = OnboardingPalette.BlushAqua,
        shapeKind = 1
    ),
    StarterRepoPack(
        id = "cloudx",
        title = "CloudX",
        subtitle = "Multi-language",
        url = DefaultRepositories.CLOUDSTREAM_CLOUDX_URL,
        badgeColor = OnboardingPalette.BlushLavender,
        shapeKind = 2
    ),
    StarterRepoPack(
        id = "hikari",
        title = "Hikari Pack",
        subtitle = "Streams & anime",
        url = "https://raw.githubusercontent.com/codegeasse1/hikari-extensions/builds/repo.json",
        badgeColor = OnboardingPalette.BlushPeach,
        shapeKind = 3
    )
)

@Composable
internal fun OnboardingPage5ReposAndProviders(
    pageKey: Int,
    repositories: List<RepoConfig>,
    plugins: List<PluginMetadata>,
    busyRepoIds: Set<String>,
    busyPluginIds: Set<String>,
    isAddingCustomRepo: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    onAddRepoUrl: (String) -> Unit,
    onToggleStarterRepo: (StarterRepoPack) -> Unit,
    onInstallPlugin: (PluginMetadata) -> Unit,
    onInstallAllInRepo: (RepoConfig) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val floatPhase = rememberFloatingPhase(durationMs = 5600)
    val spinSlow = rememberContinuousRotation(durationMs = 24000)
    var customRepoUrl by remember { mutableStateOf("") }

    val addedRepoUrls = remember(repositories) {
        repositories.flatMap { listOf(it.url.lowercase(), it.resolvedUrl.lowercase()) }.toSet()
    }
    val installedCount = remember(plugins) {
        plugins.count {
            it.installState == PluginInstallState.INSTALLED ||
                it.installState == PluginInstallState.UPDATE_AVAILABLE
        }
    }
    val downloadablePlugins = remember(plugins) {
        plugins
            .sortedWith(
                compareByDescending<PluginMetadata> { it.installState == PluginInstallState.INSTALLED }
                    .thenByDescending { it.installState == PluginInstallState.INSTALLING }
                    .thenByDescending { !it.iconUrl.isNullOrBlank() }
                    .thenBy { it.displayName.lowercase() }
            )
            .distinctBy { "${it.displayName.trim().lowercase()}|${it.repoType.name}" }
            .take(18)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingPalette.BlushBg)
    ) {
        // Decorative bleeding organic shapes (from reference 00:28–00:31)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            rotate(degrees = spinSlow * 0.3f, pivot = Offset(w * 0.94f, h * 0.14f)) {
                drawPath(
                    path = buildScallopPath(
                        center = Offset(w * 0.94f, h * 0.14f + sin(floatPhase) * 8f),
                        radius = w * 0.17f,
                        lobes = 10,
                        amplitude = 0.15f
                    ),
                    color = OnboardingPalette.BlushTileAlt.copy(alpha = 0.55f)
                )
            }
            drawPath(
                path = buildScallopPath(
                    center = Offset(w * 0.06f, h * 0.84f),
                    radius = w * 0.14f,
                    lobes = 4,
                    amplitude = 0.22f,
                    rotationDeg = -spinSlow * 0.35f
                ),
                color = OnboardingPalette.BlushCream.copy(alpha = 0.40f)
            )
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
                inkColor = OnboardingPalette.BlushBurgundy,
                showBack = true,
                showSkip = true,
                onBack = onBack,
                onSkip = onSkip
            )

            Spacer(modifier = Modifier.height(4.dp))

            MaskedDisplayHeadline(
                lines = listOf("Add what", "you need"),
                color = OnboardingPalette.BlushBurgundy,
                pageKey = pageKey,
                fontSizeSp = 42f,
                lineHeightSp = 44f
            )

            Spacer(modifier = Modifier.height(6.dp))

            ExpressiveSubtitle(
                text = "Add a repository or pick a starter pack to download providers for Home.",
                color = OnboardingPalette.BlushSubInk,
                pageKey = pageKey
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Dark Burgundy Live Status + Custom Repo URL Card (reference 00:28–00:31)
                SpringEntrance(key = pageKey, delayMs = 110, initialOffsetY = 30f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(OnboardingPalette.BlushBurgundy)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Glowing status chips strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BurgundyStatusPill(
                                label = "${repositories.size} Repos",
                                active = repositories.isNotEmpty(),
                                activeColor = OnboardingPalette.YellowBg,
                                modifier = Modifier.weight(1f)
                            )
                            BurgundyStatusPill(
                                label = "${plugins.size} Listed",
                                active = plugins.isNotEmpty(),
                                activeColor = OnboardingPalette.BlushAqua,
                                modifier = Modifier.weight(1f)
                            )
                            BurgundyStatusPill(
                                label = "$installedCount Ready",
                                active = installedCount > 0,
                                activeColor = OnboardingPalette.BlushLime,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Custom Repo URL Input + Add button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4F2231))
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = OnboardingPalette.BlushBg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (customRepoUrl.isEmpty()) {
                                        Text(
                                            text = "https://.../repo.json",
                                            color = OnboardingPalette.BlushOnDark.copy(alpha = 0.45f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = customRepoUrl,
                                        onValueChange = { customRepoUrl = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(OnboardingPalette.BlushBg),
                                        textStyle = TextStyle(
                                            color = OnboardingPalette.BlushOnDark,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                val trimmed = customRepoUrl.trim()
                                                if (trimmed.isNotEmpty() && !isAddingCustomRepo) {
                                                    onAddRepoUrl(trimmed)
                                                    customRepoUrl = ""
                                                }
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            PressableExpressiveBox(
                                onClick = {
                                    val trimmed = customRepoUrl.trim()
                                    if (trimmed.isNotEmpty() && !isAddingCustomRepo) {
                                        onAddRepoUrl(trimmed)
                                        customRepoUrl = ""
                                    }
                                },
                                modifier = Modifier
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(OnboardingPalette.BlushBg)
                                    .padding(horizontal = 16.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (isAddingCustomRepo) {
                                        CircularProgressIndicator(
                                            color = OnboardingPalette.BlushBurgundy,
                                            strokeWidth = 2.2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "Add",
                                            color = OnboardingPalette.BlushBurgundy,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            Text(
                                text = statusMessage,
                                color = if (statusIsError) Color(0xFFFFB4AB) else OnboardingPalette.BlushLime,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2x2 Expressive Starter Repository Tile Grid (matches reference 00:28–00:31!)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (rowIdx in 0 until 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (colIdx in 0 until 2) {
                                val pack = OnboardingStarterRepos[rowIdx * 2 + colIdx]
                                val added = pack.url.lowercase() in addedRepoUrls
                                val busy = pack.id in busyRepoIds
                                StarterRepoTile(
                                    pack = pack,
                                    added = added,
                                    busy = busy,
                                    onClick = { onToggleStarterRepo(pack) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Downloadable Providers list (appears once at least 1 repo is added!)
                if (downloadablePlugins.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(OnboardingPalette.BlushCream.copy(alpha = 0.72f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Download providers",
                                color = OnboardingPalette.BlushBurgundy,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black
                            )
                            val firstRepo = repositories.firstOrNull()
                            if (firstRepo != null) {
                                PressableExpressiveBox(
                                    onClick = { onInstallAllInRepo(firstRepo) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(OnboardingPalette.BlushBurgundy)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Install All",
                                        color = OnboardingPalette.BlushOnDark,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        downloadablePlugins.forEach { plugin ->
                            ProviderDownloadPillRow(
                                plugin = plugin,
                                busy = plugin.id in busyPluginIds || plugin.installState == PluginInstallState.INSTALLING,
                                onInstall = { onInstallPlugin(plugin) }
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(OnboardingPalette.BlushCream.copy(alpha = 0.50f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = OnboardingPalette.BlushBurgundy,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Tap any starter pack above or paste a URL to download providers right now. Built-in is already active!",
                            color = OnboardingPalette.BlushSubInk,
                            fontSize = 12.5.sp,
                            lineHeight = 16.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ExpressiveBottomBar(
                stepProgress = 1.0f,
                accentColor = OnboardingPalette.BlushBurgundy,
                onAccentColor = OnboardingPalette.BlushOnDark,
                trackColor = OnboardingPalette.BlushBurgundy.copy(alpha = 0.22f),
                ctaLabel = "Open KizaKu",
                onCtaClick = onFinish
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun BurgundyStatusPill(
    label: String,
    active: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(260),
        label = "bStatusBg"
    )
    val dotColor by animateColorAsState(
        targetValue = if (active) activeColor else Color.White.copy(alpha = 0.28f),
        animationSpec = tween(260),
        label = "bStatusDot"
    )
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = OnboardingPalette.BlushOnDark,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StarterRepoTile(
    pack: StarterRepoPack,
    added: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (added) OnboardingPalette.BlushBurgundy else OnboardingPalette.BlushCream,
        animationSpec = tween(260),
        label = "repoTileBg"
    )
    val titleInk by animateColorAsState(
        targetValue = if (added) OnboardingPalette.BlushOnDark else OnboardingPalette.BlushBurgundy,
        animationSpec = tween(260),
        label = "repoTileInk"
    )
    val subInk by animateColorAsState(
        targetValue = if (added) OnboardingPalette.BlushBg else OnboardingPalette.BlushSubInk,
        animationSpec = tween(260),
        label = "repoTileSub"
    )
    val shape: Shape = remember(pack.shapeKind) {
        when (pack.shapeKind) {
            0 -> ExpressiveScallopShape(lobes = 10, amplitude = 0.14f)
            1 -> ExpressiveScallopShape(lobes = 4, amplitude = 0.24f, rotationDeg = 45f)
            2 -> ExpressiveHeartShape(scale = 0.90f)
            else -> ExpressiveSoftDiamondShape(exponent = 0.68f)
        }
    }

    PressableExpressiveBox(
        onClick = onClick,
        pressedScale = 0.94f,
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(
                width = if (added) 0.dp else 1.dp,
                color = if (added) Color.Transparent else OnboardingPalette.BlushBurgundy.copy(alpha = 0.12f),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(shape)
                    .background(pack.badgeColor),
                contentAlignment = Alignment.Center
            ) {
                when {
                    busy -> CircularProgressIndicator(
                        color = OnboardingPalette.BlushBurgundy,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    added -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnboardingPalette.BlushBurgundy,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = OnboardingPalette.BlushBurgundy,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.title,
                    color = titleInk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (added) "Added" else pack.subtitle,
                    color = subInk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProviderDownloadPillRow(
    plugin: PluginMetadata,
    busy: Boolean,
    onInstall: () -> Unit
) {
    val installed = plugin.installState == PluginInstallState.INSTALLED ||
        plugin.installState == PluginInstallState.UPDATE_AVAILABLE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (installed) OnboardingPalette.BlushLime else OnboardingPalette.BlushBg),
            contentAlignment = Alignment.Center
        ) {
            val iconUrl = plugin.iconUrl?.trim().orEmpty()
            if (iconUrl.isNotEmpty()) {
                AsyncImage(
                    model = iconUrl,
                    contentDescription = plugin.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (installed) Icons.Rounded.Check else Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = OnboardingPalette.BlushBurgundy,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (installed && iconUrl.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(OnboardingPalette.BlushLime),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnboardingPalette.BlushBurgundy,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plugin.displayName,
                color = OnboardingPalette.BlushBurgundy,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = plugin.repoType.ecosystemAppName + " • " + plugin.language.uppercase(),
                color = OnboardingPalette.BlushSubInk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        PressableExpressiveBox(
            onClick = { if (!installed && !busy) onInstall() },
            modifier = Modifier
                .clip(CircleShape)
                .background(if (installed) OnboardingPalette.BlushLime else OnboardingPalette.BlushBurgundy)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = OnboardingPalette.BlushOnDark,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
            } else if (installed) {
                Text(
                    text = "Done",
                    color = OnboardingPalette.BlushBurgundy,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = OnboardingPalette.BlushOnDark,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Get",
                        color = OnboardingPalette.BlushOnDark,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
