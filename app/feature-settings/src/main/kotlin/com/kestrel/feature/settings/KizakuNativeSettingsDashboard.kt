// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.core.designsystem.KizakuIllustrationKind
import com.kestrel.core.designsystem.KizakuMintIllustration
import com.kestrel.core.designsystem.KizakuMintPalette
import com.kestrel.domain.model.AppAppearanceSettings
import com.kestrel.domain.model.AppThemeMode

@Composable
fun KizakuNativeSettingsDashboard(
    appearance: AppAppearanceSettings,
    onToggleThemeDarkLight: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenHomeLayout: () -> Unit,
    onOpenPlaybackAndPlayer: () -> Unit,
    onOpenMusicEqualizer: () -> Unit,
    onOpenAiCurator: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenDebridAndCloud: () -> Unit,
    onOpenWweHub: () -> Unit,
    onOpenLiveHotfix: () -> Unit,
    onOpenExtensionsAndRepos: () -> Unit,
    onOpenContentAndCatalog: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenNetShield: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenUpdatesAndCommits: () -> Unit,
    onOpenSystem: () -> Unit,
    onOpenBackupAndRestore: () -> Unit,
    onOpenLicense: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit
) {
    val isLight = appearance.themeMode != AppThemeMode.BLACK && appearance.themeMode != AppThemeMode.PURPLE
    val canvas = if (isLight) KizakuMintPalette.LightCanvas else KizakuMintPalette.DarkCanvas

    var showHotfixSheet by remember { mutableStateOf(false) }

    if (showHotfixSheet) {
        KizakuLiveProviderHotfixDialog(
            isLight = isLight,
            onDismiss = { showHotfixSheet = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ModernSettingsTopBar("Settings", onBack = onBack, onSearch = onOpenSearch, isLight = isLight) }
        item {
            ModernThemeBannerCard(
                title = "Theme",
                subtitle = "${appearance.themeMode.displayName}${if (appearance.amoledBlack) " • AMOLED" else ""}",
                onClick = onOpenTheme,
                onToggleDarkMode = onToggleThemeDarkLight,
                isLight = isLight
            )
        }
        item {
            TwoCol {
                IllustratedSettingsTile(
                    title = "Appearance",
                    subtitle = "Follows device, accent colors",
                    kind = KizakuIllustrationKind.APPEARANCE_PHONE,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAppearance
                )
                IllustratedSettingsTile(
                    title = "Home layout",
                    subtitle = "Grid, custom feed",
                    kind = KizakuIllustrationKind.LAYOUT_GRID,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHomeLayout
                )
            }
        }
        item {
            ModernWaveformBannerCard(
                title = "Playback & player",
                subtitle = "No gaps, full screen player",
                onClick = onOpenPlaybackAndPlayer,
                isLight = isLight
            )
        }
        item {
            TwoCol {
                IllustratedSettingsTile(
                    title = "Music equalizer",
                    subtitle = "Sound preset, custom bands",
                    kind = KizakuIllustrationKind.EQUALIZER_BARS,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenMusicEqualizer
                )
                IllustratedSettingsTile(
                    title = "AI Curator",
                    subtitle = "Smart mixes, recommendations",
                    kind = KizakuIllustrationKind.AI_CURATOR_VINYL,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAiCurator
                )
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("WWE Wrestling Hub", "RAW, SmackDown, NXT & highlights", KizakuIllustrationKind.PODCASTS_STACK, isLight, Modifier.weight(1f), onOpenWweHub)
                IllustratedSettingsTile(
                    "Live Provider Hotfix",
                    "Hot-update mirrors & headers",
                    KizakuIllustrationKind.FILES_PILL,
                    isLight,
                    Modifier.weight(1f)
                ) {
                    showHotfixSheet = true
                    onOpenLiveHotfix()
                }
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile(
                    title = "Integrations & accounts",
                    subtitle = "Connected services, profiles",
                    kind = KizakuIllustrationKind.ACCOUNTS_BADGES,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenIntegrations
                )
                IllustratedSettingsTile(
                    title = "Debrid & KizaKu Cloud",
                    subtitle = "Cloud, Telegram & QR Transfer",
                    kind = KizakuIllustrationKind.CLOUD_DEBRID,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebridAndCloud
                )
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile(
                    title = "Extensions & repos",
                    subtitle = "Add-ons, repositories",
                    kind = KizakuIllustrationKind.EXTENSIONS_BADGES,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenExtensionsAndRepos
                )
                IllustratedSettingsTile(
                    title = "Content & catalog",
                    subtitle = "Sources, regional filters",
                    kind = KizakuIllustrationKind.CONTENT_CATALOG,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenContentAndCatalog
                )
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile(
                    title = "Downloads",
                    subtitle = "Offline media, storage",
                    kind = KizakuIllustrationKind.DOWNLOADS_STACK,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDownloads
                )
                IllustratedSettingsTile(
                    title = "Net Shield",
                    subtitle = "Network protection, privacy",
                    kind = KizakuIllustrationKind.NET_SHIELD,
                    isLight = isLight,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenNetShield
                )
            }
        }
        // Restored options previously hidden from the new Settings UI!
        item {
            TwoCol {
                IllustratedSettingsTile("Updates & commits", "App updates & GitHub history", KizakuIllustrationKind.ABOUT_SEAL, isLight, Modifier.weight(1f), onOpenUpdatesAndCommits)
                IllustratedSettingsTile("Community", "Feedback, Discord & links", KizakuIllustrationKind.ACCOUNTS_BADGES, isLight, Modifier.weight(1f), onOpenCommunity)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("System", "Engine, cache & diagnostics", KizakuIllustrationKind.DEVICES_WIREFRAME, isLight, Modifier.weight(1f), onOpenSystem)
                IllustratedSettingsTile("Backup & restore", "Export & restore preferences", KizakuIllustrationKind.BACKUP_SEAL, isLight, Modifier.weight(1f), onOpenBackupAndRestore)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("License & attribution", "Open-source notices", KizakuIllustrationKind.LYRICS_LINES, isLight, Modifier.weight(1f), onOpenLicense)
                IllustratedSettingsTile("About", "Version & KizaKu credits", KizakuIllustrationKind.STORAGE_SEAL, isLight, Modifier.weight(1f), onOpenAbout)
            }
        }
    }
}

@Composable
fun KizakuNativeAppearanceGrid(
    appearance: AppAppearanceSettings,
    onToggleDarkMode: () -> Unit,
    onOpenThemeColors: () -> Unit,
    onOpenAppUiStyle: () -> Unit,
    onOpenNavBar: () -> Unit,
    onOpenCustomLogo: () -> Unit,
    onOpenLayoutMode: () -> Unit,
    onOpenGlassMotion: () -> Unit,
    onOpenChromaSky: () -> Unit,
    onOpenDockForge: () -> Unit,
    onOpenPosterFrameTuner: () -> Unit,
    onOpenDetailStageDesigner: () -> Unit,
    onOpenPlayerLook: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit
) {
    val isLight = appearance.themeMode != AppThemeMode.BLACK && appearance.themeMode != AppThemeMode.PURPLE
    val canvas = if (isLight) KizakuMintPalette.LightCanvas else KizakuMintPalette.DarkCanvas

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ModernSettingsTopBar("Appearance", onBack = onBack, onSearch = onOpenSearch, isLight = isLight) }
        item {
            ModernThemeBannerCard(
                title = "Theme & colors",
                subtitle = "System palette, accent colors & dark mode",
                onClick = onOpenThemeColors,
                onToggleDarkMode = onToggleDarkMode,
                isLight = isLight
            )
        }
        item {
            TwoCol {
                IllustratedSettingsTile("App UI Style", "Design style & density", KizakuIllustrationKind.APP_UI_STYLE, isLight, Modifier.weight(1f), onOpenAppUiStyle)
                IllustratedSettingsTile("Navigation bar", "Bottom bar & gestures", KizakuIllustrationKind.NAV_BAR_PREVIEW, isLight, Modifier.weight(1f), onOpenNavBar)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("Custom app logo", "Alternative icon variations", KizakuIllustrationKind.CUSTOM_LOGO, isLight, Modifier.weight(1f), onOpenCustomLogo)
                IllustratedSettingsTile("Layout & mode", "Grid, list & viewing modes", KizakuIllustrationKind.LAYOUT_GRID, isLight, Modifier.weight(1f), onOpenLayoutMode)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("Glass & motion", "Blurs, transitions & animations", KizakuIllustrationKind.GLASS_MOTION, isLight, Modifier.weight(1f), onOpenGlassMotion)
                IllustratedSettingsTile("Chroma & Sky Studio", "Ambient glow & gradients", KizakuIllustrationKind.CHROMA_WAVE, isLight, Modifier.weight(1f), onOpenChromaSky)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("Dock & Interface Forge", "Floating player & dock", KizakuIllustrationKind.DOCK_FORGE, isLight, Modifier.weight(1f), onOpenDockForge)
                IllustratedSettingsTile("Poster Frame Tuner", "Artwork sizing & borders", KizakuIllustrationKind.POSTER_FRAMES, isLight, Modifier.weight(1f), onOpenPosterFrameTuner)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("Detail Stage Designer", "Track view & details stage", KizakuIllustrationKind.DETAIL_STAGE, isLight, Modifier.weight(1f), onOpenDetailStageDesigner)
                IllustratedSettingsTile("Player Look", "Full screen & mini player", KizakuIllustrationKind.PLAYER_ART, isLight, Modifier.weight(1f), onOpenPlayerLook)
            }
        }
        item {
            TwoCol {
                IllustratedSettingsTile("Subtitles", "Caption styling & font sizes", KizakuIllustrationKind.LYRICS_LINES, isLight, Modifier.weight(1f), onOpenSubtitles)
                IllustratedSettingsTile("Language", "App localization & translation", KizakuIllustrationKind.LANGUAGE_GLOBE, isLight, Modifier.weight(1f), onOpenLanguage)
            }
        }
    }
}

@Composable
internal fun IllustratedSettingsTile(
    title: String,
    subtitle: String,
    kind: KizakuIllustrationKind,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (isLight) KizakuMintPalette.LightCard else KizakuMintPalette.DarkCard
    val ink = if (isLight) KizakuMintPalette.InkPrimary else KizakuMintPalette.DarkInkPrimary
    val subInk = if (isLight) KizakuMintPalette.InkSecondary else KizakuMintPalette.DarkInkSecondary
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, spring(stiffness = 500f), label = "ill_tile")

    Box(
        modifier = modifier
            .height(142.dp)
            .scale(scale)
            .clip(RoundedCornerShape(26.dp))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(14.dp)
    ) {
        KizakuMintIllustration(
            kind = kind,
            isLight = isLight,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(104.dp)
                .height(74.dp)
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = subInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun KizakuNavBarCustomizationPage(
    initialShapeIndex: Int = 3,
    initialRoundness: Float = 0.75f,
    initialOpacity: Float = 0.50f,
    initialBarSize: Float = 1.0f,
    initialBottomDistanceDp: Float = 14f,
    initialIndicatorLine: Boolean = false,
    initialBigBoxSlide: Boolean = true,
    initialFrostedSheen: Boolean = true,
    initialHideOnScroll: Boolean = true,
    onApply: (Int, Float, Float, Float, Float, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onBack: () -> Unit
) {
    var shapeIdx by rememberSaveable { mutableIntStateOf(initialShapeIndex) }
    var roundness by rememberSaveable { mutableFloatStateOf(initialRoundness) }
    var opacity by rememberSaveable { mutableFloatStateOf(initialOpacity) }
    var barSize by rememberSaveable { mutableFloatStateOf(initialBarSize) }
    var bottomDp by rememberSaveable { mutableFloatStateOf(initialBottomDistanceDp) }
    var indicatorLine by rememberSaveable { mutableStateOf(initialIndicatorLine) }
    var bigBoxSlide by rememberSaveable { mutableStateOf(initialBigBoxSlide) }
    var frostedSheen by rememberSaveable { mutableStateOf(initialFrostedSheen) }
    var hideOnScroll by rememberSaveable { mutableStateOf(initialHideOnScroll) }
    val shapes = listOf("Sharp", "Subtle", "Rounded", "Pill", "Full Pill")
    val previewRadius = when (shapeIdx) {
        0 -> 6.dp
        1 -> 12.dp
        2 -> 20.dp
        3 -> (roundness * 32f).dp
        else -> 36.dp
    }
    fun emit() = onApply(shapeIdx, roundness, opacity, barSize, bottomDp, indicatorLine, bigBoxSlide, frostedSheen, hideOnScroll)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(KizakuMintPalette.LightCanvas).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ModernSettingsTopBar("Navigation bar", onBack = onBack, isLight = true) }
        item {
            ModernSettingsGroupCard(isLight = true) {
                Text("AURA GLASS BAR PREVIEW", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = KizakuMintPalette.InkSecondary, modifier = Modifier.padding(horizontal = 16.dp))
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .shadow(10.dp, RoundedCornerShape(previewRadius), ambientColor = KizakuMintPalette.ForestAccent.copy(alpha = 0.2f))
                            .clip(RoundedCornerShape(previewRadius))
                            .background(Color.White.copy(alpha = opacity.coerceIn(0.25f, 0.96f)))
                            .border(1.dp, KizakuMintPalette.BorderLight, RoundedCornerShape(previewRadius))
                            .padding(horizontal = 16.dp, vertical = (10f * barSize).dp),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(previewRadius)).background(KizakuMintPalette.SageHighlight).padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Icon(Icons.Outlined.Home, null, tint = KizakuMintPalette.InkPrimary, modifier = Modifier.size(20.dp))
                        }
                        Icon(Icons.Outlined.Search, null, tint = KizakuMintPalette.InkSecondary, modifier = Modifier.size(20.dp))
                        Icon(Icons.Outlined.PlayCircle, null, tint = KizakuMintPalette.InkSecondary, modifier = Modifier.size(20.dp))
                        Icon(Icons.Outlined.Settings, null, tint = KizakuMintPalette.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        item {
            ModernSettingsGroupCard(isLight = true) {
                Text("AURA GLASS BAR SHAPE", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = KizakuMintPalette.InkSecondary, modifier = Modifier.padding(horizontal = 16.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shapes.indices.toList()) { idx ->
                        val active = idx == shapeIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) KizakuMintPalette.ForestAccent else KizakuMintPalette.LightCardStrong)
                                .clickable { shapeIdx = idx; emit() }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) { Text(shapes[idx], color = if (active) Color.White else KizakuMintPalette.InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                    }
                }
            }
        }
        item {
            ModernSettingsGroupCard(isLight = true) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bar Dimensions", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                    MintSlider("Roundness", roundness, 0f..1f, "${(roundness * 100).toInt()}%") { roundness = it; emit() }
                    MintSlider("Glass Opacity", opacity, 0.25f..1f, "${(opacity * 100).toInt()}%") { opacity = it; emit() }
                    MintSlider("Navigation Bar Size", barSize, 0.8f..1.25f, "${(barSize * 100).toInt()}%") { barSize = it; emit() }
                    MintSlider("Bottom Edge Distance", bottomDp, 0f..32f, "${bottomDp.toInt()} dp") { bottomDp = it; emit() }
                }
            }
        }
        item {
            ModernSettingsGroupCard(isLight = true) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Behavior & Effects", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                    MintToggle("Hikari bottom indicator line", "Crisp bottom indicator bar inside dock", indicatorLine) { indicatorLine = it; emit() }
                    MintToggle("Big Box sliding effect", "Elastic rounded-rectangle sliding highlight", bigBoxSlide) { bigBoxSlide = it; emit() }
                    MintToggle("Frosted blur sheen", "Translucent reflection behind floating bar", frostedSheen) { frostedSheen = it; emit() }
                    MintToggle("Hide on scroll down", "Slide floating nav bar away while scrolling", hideOnScroll) { hideOnScroll = it; emit() }
                }
            }
        }
    }
}

@Composable
private fun TwoCol(content: @Composable RowScope.() -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun MintSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, readout: String, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = KizakuMintPalette.InkPrimary)
            Text(readout, fontSize = 12.sp, color = KizakuMintPalette.ForestAccent, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(KizakuMintPalette.SageHighlight).padding(horizontal = 8.dp, vertical = 2.dp))
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = KizakuMintPalette.ForestAccent,
                activeTrackColor = KizakuMintPalette.ForestAccent,
                inactiveTrackColor = KizakuMintPalette.BorderLight
            )
        )
    }
}

@Composable
private fun MintToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = KizakuMintPalette.InkPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = KizakuMintPalette.InkSecondary)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
