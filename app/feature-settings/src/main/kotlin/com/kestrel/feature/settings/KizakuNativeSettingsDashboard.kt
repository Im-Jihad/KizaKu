// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewCarousel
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.core.designsystem.KizakuMintPalette
import com.kestrel.domain.model.AppAppearanceSettings
import com.kestrel.domain.model.AppThemeMode

/**
 * Main Native KizaKu Settings Dashboard matching Screenshots 1, 3, 4 & 5.
 * Every card opens its real, connected destination in KizaKu's native navigation.
 */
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
    onOpenExtensionsAndRepos: () -> Unit,
    onOpenContentAndCatalog: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenNetShield: () -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit
) {
    val isLight = appearance.themeMode != AppThemeMode.BLACK && appearance.themeMode != AppThemeMode.PURPLE
    val canvas = if (isLight) KizakuMintPalette.LightCanvas else KizakuMintPalette.DarkCanvas

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(canvas).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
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
                ModernPastelTileCard("Appearance", "Follows device, accent colors", Icons.Outlined.Palette, onOpenAppearance, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Home layout", "Grid, custom feed", Icons.Outlined.GridView, onOpenHomeLayout, isLight, Modifier.weight(1f))
            }
        }
        item {
            ModernWaveformBannerCard("Playback & player", "No gaps, full screen player", onOpenPlaybackAndPlayer, isLight)
        }
        item {
            TwoCol {
                ModernPastelTileCard("Music equalizer", "Sound preset, custom bands", Icons.Outlined.GraphicEq, onOpenMusicEqualizer, isLight, Modifier.weight(1f))
                ModernPastelTileCard("AI Curator", "Smart mixes, recommendations", Icons.Outlined.AutoAwesome, onOpenAiCurator, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Integrations & accounts", "Connected services, MangaBaka", Icons.Outlined.Hub, onOpenIntegrations, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Debrid & KizaKu Cloud", "Cloud streaming, debrid link", Icons.Outlined.Cloud, onOpenDebridAndCloud, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Extensions & repos", "Add-ons, repositories", Icons.Outlined.Extension, onOpenExtensionsAndRepos, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Content & catalog", "Sources, regional filters", Icons.Outlined.Movie, onOpenContentAndCatalog, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Downloads", "Offline media, storage", Icons.Outlined.Download, onOpenDownloads, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Net Shield", "Network protection, privacy", Icons.Outlined.Security, onOpenNetShield, isLight, Modifier.weight(1f))
            }
        }
    }
}

/**
 * Redesigned Native Appearance Grid matching Screenshot 1 (all 13 destinations).
 */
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
        modifier = Modifier.fillMaxSize().background(canvas).statusBarsPadding(),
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
                ModernPastelTileCard("App UI Style", "Design style & density", Icons.Outlined.Tune, onOpenAppUiStyle, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Navigation bar", "Bottom bar & gestures", Icons.Outlined.DashboardCustomize, onOpenNavBar, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Custom app logo", "Alternative app icon variations", Icons.Outlined.Star, onOpenCustomLogo, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Layout & mode", "Grid, list & viewing modes", Icons.Outlined.GridView, onOpenLayoutMode, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Glass & motion", "Blurs, transitions & animations", Icons.Outlined.Layers, onOpenGlassMotion, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Chroma & Sky Studio", "Ambient glow & dynamic gradients", Icons.Outlined.AutoAwesome, onOpenChromaSky, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Dock & Interface Forge", "Floating player & dock", Icons.Outlined.Settings, onOpenDockForge, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Poster Frame Tuner", "Artwork sizing & frame borders", Icons.Outlined.ViewCarousel, onOpenPosterFrameTuner, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Detail Stage Designer", "Track view & details presentation", Icons.Outlined.SmartDisplay, onOpenDetailStageDesigner, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Player Look", "Full screen & mini player", Icons.Outlined.PlayCircle, onOpenPlayerLook, isLight, Modifier.weight(1f))
            }
        }
        item {
            TwoCol {
                ModernPastelTileCard("Subtitles", "Caption styling & font sizes", Icons.Outlined.Subtitles, onOpenSubtitles, isLight, Modifier.weight(1f))
                ModernPastelTileCard("Language", "App localization & translation", Icons.Outlined.Language, onOpenLanguage, isLight, Modifier.weight(1f))
            }
        }
    }
}

/**
 * Navigation Bar Customization Page matching Screenshot 4.
 * Provides live Aura Glass Bar preview, shape selector, dimension sliders, and behavior toggles.
 */
@Composable
fun KizakuNavigationBarCustomizerPage(
    initialShapeIndex: Int = 3,
    initialRoundness: Float = 0.75f,
    initialOpacity: Float = 0.50f,
    initialBarSize: Float = 1.0f,
    initialBottomDistanceDp: Float = 14f,
    initialIndicatorLine: Boolean = false,
    initialBigBoxSlide: Boolean = true,
    initialFrostedSheen: Boolean = true,
    initialHideOnScroll: Boolean = true,
    onApply: (
        shapeIdx: Int,
        roundness: Float,
        opacity: Float,
        size: Float,
        bottomDp: Float,
        indicatorLine: Boolean,
        bigBoxSlide: Boolean,
        frostedSheen: Boolean,
        hideOnScroll: Boolean
    ) -> Unit,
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
                Text("AURA GLASS BAR PREVIEW", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = KizakuMintPalette.InkSecondary)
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
                Text("AURA GLASS BAR SHAPE", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = KizakuMintPalette.InkSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text("Bar Dimensions", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                MintSlider("Roundness", roundness, 0f..1f, "${(roundness * 100).toInt()}%") { roundness = it; emit() }
                MintSlider("Glass Opacity", opacity, 0.25f..1f, "${(opacity * 100).toInt()}%") { opacity = it; emit() }
                MintSlider("Navigation Bar Size", barSize, 0.8f..1.25f, "${(barSize * 100).toInt()}%") { barSize = it; emit() }
                MintSlider("Bottom Edge Distance", bottomDp, 0f..32f, "${bottomDp.toInt()} dp") { bottomDp = it; emit() }
            }
        }
        item {
            ModernSettingsGroupCard(isLight = true) {
                Text("Behavior & Effects", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                MintToggle("Hikari bottom indicator line", "Crisp bottom indicator bar inside dock", indicatorLine) { indicatorLine = it; emit() }
                MintToggle("Big Box sliding effect", "Elastic rounded-rectangle sliding highlight", bigBoxSlide) { bigBoxSlide = it; emit() }
                MintToggle("Frosted blur sheen", "Translucent reflection behind floating bar", frostedSheen) { frostedSheen = it; emit() }
                MintToggle("Hide on scroll down", "Slide floating nav bar away while scrolling", hideOnScroll) { hideOnScroll = it; emit() }
            }
        }
    }
}

@Composable
private fun TwoCol(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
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
                thumbColor = Color(0xFFF3EFE8),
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
