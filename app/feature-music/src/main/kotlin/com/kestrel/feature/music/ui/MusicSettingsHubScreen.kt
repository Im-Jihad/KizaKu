// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.feature.music.model.HeadphoneAutoPlayMode
import com.kestrel.feature.music.model.MusicAppThemeStyle
import com.kestrel.feature.music.model.MusicCoverFadeDuration
import com.kestrel.feature.music.model.MusicCoverPresentation
import com.kestrel.feature.music.model.MusicCoverShape
import com.kestrel.feature.music.model.MusicDownloadCountMode
import com.kestrel.feature.music.model.MusicListeningStatsSummary
import com.kestrel.feature.music.model.MusicSettingsState
import com.kestrel.feature.music.model.MusicThemeMode
import com.kestrel.feature.music.player.EqualizerPreset
import com.kestrel.feature.music.player.EqualizerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MusicSettingsPage {
    HUB,
    EQUALIZER,
    STATS,
    APPEARANCE,
    LAYOUT,
    PLAYER,
    PLAYBACK,
    LYRICS,
    PODCASTS_BOOKS,
    DEVICES,
    DOWNLOADS_FILES,
    EXTENSIONS,
    GENERAL,
    STORAGE,
    BACKUP,
    ABOUT
}

/**
 * Complete Music Settings hub & every subpage matching the reference video.
 * Kept strictly distinct from Main Native KizaKu Settings.
 */
@Composable
fun MusicSettingsHubScreen(
    settings: MusicSettingsState,
    eqState: EqualizerState,
    stats7d: MusicListeningStatsSummary,
    stats30d: MusicListeningStatsSummary,
    stats365d: MusicListeningStatsSummary,
    appVersionName: String,
    cacheBytes: Long,
    coverCacheBytes: Long,
    installedExtensionsCount: Int,
    onUpdateSettings: ((MusicSettingsState) -> MusicSettingsState) -> Unit,
    onUpdateEq: ((EqualizerState) -> EqualizerState) -> Unit,
    onEqPreset: (EqualizerPreset) -> Unit,
    onEqBandGain: (Int, Float) -> Unit,
    onEqBypass: (Boolean) -> Unit,
    onClearListeningHistory: () -> Unit,
    onClearAllCache: () -> Unit,
    onClearCoverCache: () -> Unit,
    onOpenExtensionsTab: () -> Unit,
    onClose: () -> Unit,
    initialPage: MusicSettingsPage = MusicSettingsPage.HUB
) {
    val tokens = rememberMusicMintTokens(settings)
    var page by rememberSaveable { mutableStateOf(initialPage) }

    LaunchedEffect(page) {
        if (page == MusicSettingsPage.EXTENSIONS) {
            onOpenExtensionsTab()
            page = MusicSettingsPage.HUB
        }
    }

    CompositionLocalProvider(LocalMusicMintTokens provides tokens) {
        when (page) {
            MusicSettingsPage.EQUALIZER -> MusicEqualizerScreen(
                state = eqState,
                onBack = { page = MusicSettingsPage.HUB },
                onToggleEnabled = { v -> onUpdateEq { it.copy(enabled = v) } },
                onSelectPreset = onEqPreset,
                onSelectBandMode = { bands, parametric ->
                    onUpdateEq { it.copy(modeBands = bands, parametricRequested = parametric) }
                },
                onBandGainChange = onEqBandGain,
                onBypassCompare = onEqBypass,
                onUpdateState = onUpdateEq
            )
            MusicSettingsPage.HUB -> MusicSettingsHubContent(
                settings = settings,
                appVersionName = appVersionName,
                installedExtensionsCount = installedExtensionsCount,
                cacheBytes = cacheBytes,
                onToggleDark = {
                    val next = if (settings.themeMode == MusicThemeMode.DARK) MusicThemeMode.LIGHT else MusicThemeMode.DARK
                    onUpdateSettings { it.copy(themeMode = next) }
                },
                onNavigate = { dest ->
                    if (dest == MusicSettingsPage.EXTENSIONS) onOpenExtensionsTab() else page = dest
                },
                onBack = onClose
            )
            MusicSettingsPage.STATS -> MusicStatsSubPage(stats7d, stats30d, stats365d, onClearListeningHistory) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.APPEARANCE -> MusicAppearanceSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.LAYOUT -> MusicLayoutSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.PLAYER -> MusicPlayerSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.PLAYBACK -> MusicPlaybackSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.LYRICS -> MusicLyricsSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.PODCASTS_BOOKS -> MusicPodcastsSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.DEVICES -> MusicDevicesSubPage { page = MusicSettingsPage.HUB }
            MusicSettingsPage.DOWNLOADS_FILES -> MusicFilesSubPage { page = MusicSettingsPage.HUB }
            MusicSettingsPage.GENERAL -> MusicGeneralSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.STORAGE -> MusicStorageSubPage(cacheBytes, coverCacheBytes, onClearAllCache, onClearCoverCache) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.BACKUP -> MusicBackupSubPage(settings, onUpdateSettings) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.ABOUT -> MusicAboutSubPage(appVersionName) { page = MusicSettingsPage.HUB }
            MusicSettingsPage.EXTENSIONS -> Unit
        }
    }
}

@Composable
private fun MusicSettingsHubContent(
    settings: MusicSettingsState,
    appVersionName: String,
    installedExtensionsCount: Int,
    cacheBytes: Long,
    onToggleDark: () -> Unit,
    onNavigate: (MusicSettingsPage) -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalMusicMintTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(tokens.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(tokens.surface)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
                }
                IconButton(onClick = { onNavigate(MusicSettingsPage.STATS) }, modifier = Modifier.clip(CircleShape).background(tokens.surface)) {
                    Icon(Icons.Outlined.Search, "Stats", tint = tokens.textPrimary)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Settings", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Spacer(Modifier.height(10.dp))
            // Profile row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(tokens.surfaceCard)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(tokens.accentSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Person, null, tint = tokens.accent)
                }
                Column {
                    Text(settings.profileName.ifBlank { "Set up your profile" }, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                    Text("Edit name and listening preferences", fontSize = 12.sp, color = tokens.textSecondary)
                }
            }
        }
        item {
            // Appearance hero card with dark-mode toggle circle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(tokens.accentSoft)
                    .clickable { onNavigate(MusicSettingsPage.APPEARANCE) }
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Appearance", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                    Text("${settings.appStyle.label} • ${settings.themeMode.label}", fontSize = 12.5.sp, color = tokens.textSecondary)
                }
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(tokens.accent).clickable(onClick = onToggleDark),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.DarkMode, "Toggle theme mode", tint = tokens.onAccent) }
            }
        }
        item {
            TwoColRow(
                left = { MusicGridTile("Layout", if (settings.libraryGridView) "Grid" else "List", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.LAYOUT) } },
                right = { MusicGridTile("Player", settings.coverPresentation.label, Modifier.weight(1f)) { onNavigate(MusicSettingsPage.PLAYER) } }
            )
        }
        item { MusicWideTile("Playback", if (settings.gaplessPlayback) "No gaps" else "Standard") { onNavigate(MusicSettingsPage.PLAYBACK) } }
        item {
            TwoColRow(
                left = { MusicGridTile("Sound", "Equalizer", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.EQUALIZER) } },
                right = { MusicGridTile("Lyrics", "${settings.lyricsTextSizePercent}%", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.LYRICS) } }
            )
        }
        item {
            TwoColRow(
                left = { MusicGridTile("Devices", "DLNA / Share", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.DEVICES) } },
                right = { MusicGridTile("Podcasts & books", if (settings.radioTabEnabled) "Radio on" else "Radio off", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.PODCASTS_BOOKS) } }
            )
        }
        item {
            TwoColRow(
                left = { MusicGridTile("Files", "Downloads", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.DOWNLOADS_FILES) } },
                right = { MusicGridTile("Extensions", "$installedExtensionsCount tracked", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.EXTENSIONS) } }
            )
        }
        item { MusicWideTile("General", "Covers, notifications & widgets") { onNavigate(MusicSettingsPage.GENERAL) } }
        item {
            TwoColRow(
                left = { MusicGridTile("Storage", formatBytes(cacheBytes), Modifier.weight(1f)) { onNavigate(MusicSettingsPage.STORAGE) } },
                right = { MusicGridTile("Backup", if (settings.backupAutomatic) "Auto on" else "Manual", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.BACKUP) } }
            )
        }
        item {
            TwoColRow(
                left = { MusicGridTile("Statistics", "History & charts", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.STATS) } },
                right = { MusicGridTile("About", "Version $appVersionName", Modifier.weight(1f)) { onNavigate(MusicSettingsPage.ABOUT) } }
            )
        }
    }
}

@Composable
private fun MusicStatsSubPage(
    stats7d: MusicListeningStatsSummary,
    stats30d: MusicListeningStatsSummary,
    stats365d: MusicListeningStatsSummary,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalMusicMintTokens.current
    var rangeIdx by rememberSaveable { mutableIntStateOf(0) }
    val active = when (rangeIdx) {
        0 -> stats7d
        1 -> stats30d
        else -> stats365d
    }
    SubPageScaffold("Listening statistics", onBack) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("7 days", "30 days", "Year").forEachIndexed { idx, label ->
                    PillChoice(label, rangeIdx == idx) { rangeIdx = idx }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(formatDurationReadout(active.totalSeconds), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Text(
                active.firstDayEpochMs?.let { "First day: ${SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(it))}" }
                    ?: "No listening history recorded yet",
                fontSize = 12.5.sp,
                color = tokens.textSecondary
            )
        }
        item {
            val maxSec = (active.buckets.maxOfOrNull { it.totalSeconds } ?: 1L).coerceAtLeast(1L)
            Row(
                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)).background(tokens.surfaceCard).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                active.buckets.forEach { bucket ->
                    val frac = (bucket.totalSeconds.toFloat() / maxSec).coerceIn(0.05f, 1f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height((frac * 92f).dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (bucket.totalSeconds > 0L) tokens.accent else tokens.divider)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(bucket.label, fontSize = 10.sp, color = tokens.textMuted)
                    }
                }
            }
        }
        if (active.topArtists.isNotEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tokens.surfaceCard).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Top artists", fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                    active.topArtists.forEach { (artist, secs) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(artist, color = tokens.textPrimary)
                            Text(formatDurationReadout(secs), color = tokens.textMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = onClear,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.warmPink, contentColor = tokens.textPrimary),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Clear listening history")
            }
        }
    }
}

@Composable
private fun MusicAppearanceSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    SubPageScaffold("Appearance", onBack) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChoice("Theme", tab == 0) { tab = 0 }
                PillChoice("Text and motion", tab == 1) { tab = 1 }
            }
        }
        if (tab == 0) {
            item {
                SettingsGroup {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicAppThemeStyle.entries.forEach { style ->
                            PillChoice(style.label, settings.appStyle == style) { onUpdate { it.copy(appStyle = style) } }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicThemeMode.entries.forEach { mode ->
                            PillChoice(mode.label, settings.themeMode == mode) { onUpdate { it.copy(themeMode = mode) } }
                        }
                    }
                    ToggleRow("Softer background", "Slightly darker neutral light surfaces", settings.softerBackground) { v -> onUpdate { it.copy(softerBackground = v) } }
                    ToggleRow("AMOLED Dark", "Pure black background in dark mode", settings.amoledDark) { v -> onUpdate { it.copy(amoledDark = v) } }
                    ToggleRow("Dynamic Color", "Use wallpaper-derived colors", settings.dynamicColor) { v -> onUpdate { it.copy(dynamicColor = v) } }
                    ToggleRow("Match app icon color", "Adapt app icon tint to theme", settings.matchAppIconColor) { v -> onUpdate { it.copy(matchAppIconColor = v) } }
                    SliderRow("Glass clarity", settings.glassClarity, 0.45f..1f, "${(settings.glassClarity * 100).toInt()}%") { v -> onUpdate { it.copy(glassClarity = v) } }
                }
            }
        } else {
            item {
                SettingsGroup {
                    SliderRow("Text scale", settings.fontScale, 0.85f..1.25f, "${(settings.fontScale * 100).toInt()}%") { v -> onUpdate { it.copy(fontScale = v) } }
                    ToggleRow("Reduced motion", "Minimize transitions and spring effects", settings.reducedMotion) { v -> onUpdate { it.copy(reducedMotion = v) } }
                }
            }
        }
    }
}

@Composable
private fun MusicLayoutSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    SubPageScaffold("Layout", onBack) {
        item {
            SettingsGroup {
                SliderRow("UI Scale", settings.uiScale, 0.85f..1.15f, "${(settings.uiScale * 100).toInt()}%") { v -> onUpdate { it.copy(uiScale = v) } }
                ToggleRow("Hide status bar", "Swipe down from top to peek", settings.hideStatusBar) { v -> onUpdate { it.copy(hideStatusBar = v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChoice("List", !settings.libraryGridView) { onUpdate { it.copy(libraryGridView = false) } }
                    PillChoice("Grid", settings.libraryGridView) { onUpdate { it.copy(libraryGridView = true) } }
                }
                ToggleRow("Continue listening", "Show recent songs on Music Home", settings.continueListeningEnabled) { v -> onUpdate { it.copy(continueListeningEnabled = v) } }
                ToggleRow("Recommended for you", "Show personalized discovery rows", settings.recommendationsEnabled) { v -> onUpdate { it.copy(recommendationsEnabled = v) } }
            }
        }
    }
}

@Composable
private fun MusicPlayerSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    SubPageScaffold("Player", onBack) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChoice("Player", tab == 0) { tab = 0 }
                PillChoice("Lock screen", tab == 1) { tab = 1 }
            }
        }
        item {
            SettingsGroup {
                if (tab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicCoverPresentation.entries.forEach { p ->
                            PillChoice(p.label, settings.coverPresentation == p) { onUpdate { it.copy(coverPresentation = p) } }
                        }
                    }
                    ToggleRow("Cover fade", "Smooth crossfade between album art", settings.coverFadeEnabled) { v -> onUpdate { it.copy(coverFadeEnabled = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicCoverFadeDuration.entries.forEach { d ->
                            PillChoice(d.label, settings.coverFadeDuration == d) { onUpdate { it.copy(coverFadeDuration = d) } }
                        }
                    }
                    ToggleRow("Show whole cover", "Avoid cropping square artwork", settings.wholeCoverDisplay) { v -> onUpdate { it.copy(wholeCoverDisplay = v) } }
                    ToggleRow("Compact player", "Keep slim bar when controls hide", settings.compactPlayerWhenHidden) { v -> onUpdate { it.copy(compactPlayerWhenHidden = v) } }
                    ToggleRow("Animated artwork", "Play animated covers when available", settings.animatedArtwork) { v -> onUpdate { it.copy(animatedArtwork = v) } }
                    ToggleRow("Moving background", "Ambient colors drift behind player", settings.movingBackground) { v -> onUpdate { it.copy(movingBackground = v) } }
                } else {
                    ToggleRow("Lock-screen artwork", "Display album art on lock screen", settings.lockScreenArtwork) { v -> onUpdate { it.copy(lockScreenArtwork = v) } }
                    ToggleRow("Lock-screen controls", "Enable MediaSession controls", settings.lockScreenControls) { v -> onUpdate { it.copy(lockScreenControls = v) } }
                }
            }
        }
    }
}

@Composable
private fun MusicPlaybackSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    SubPageScaffold("Playback", onBack) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChoice("Up next", tab == 0) { tab = 0 }
                PillChoice("Controls", tab == 1) { tab = 1 }
            }
        }
        item {
            SettingsGroup {
                if (tab == 0) {
                    ToggleRow("Gapless playback", "No silence between tracks", settings.gaplessPlayback) { v -> onUpdate { it.copy(gaplessPlayback = v) } }
                    ToggleRow("AutoMix", "Blend into the next song smoothly", settings.autoMix) { v -> onUpdate { it.copy(autoMix = v) } }
                    ToggleRow("Autoplay from Library", "Continue with related songs", settings.autoplayFromLibrary) { v -> onUpdate { it.copy(autoplayFromLibrary = v) } }
                    ToggleRow("Personalized autoplay", "Learn from plays & skips on-device", settings.personalizedAutoplay) { v -> onUpdate { it.copy(personalizedAutoplay = v) } }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeadphoneAutoPlayMode.entries.forEach { m ->
                            PillChoice(m.label, settings.headphoneAutoPlay == m) { onUpdate { it.copy(headphoneAutoPlay = m) } }
                        }
                    }
                    ToggleRow("Music haptics", "Subtle tactile feedback on actions", settings.musicHaptics) { v -> onUpdate { it.copy(musicHaptics = v) } }
                    ToggleRow("Pause when muted", "Pause automatically at zero volume", settings.pauseWhenMuted) { v -> onUpdate { it.copy(pauseWhenMuted = v) } }
                    ToggleRow("Shuffle Library when empty", "Start shuffled if nothing is queued", settings.shuffleLibraryWhenEmpty) { v -> onUpdate { it.copy(shuffleLibraryWhenEmpty = v) } }
                    ToggleRow("Record listening statistics", "Track playback time locally", settings.recordListeningStats) { v -> onUpdate { it.copy(recordListeningStats = v) } }
                    ToggleRow("Use external player", "Route playback to external app", settings.useExternalPlayer) { v -> onUpdate { it.copy(useExternalPlayer = v) } }
                }
            }
        }
    }
}

@Composable
private fun MusicLyricsSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    SubPageScaffold("Lyrics", onBack) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChoice("Reading", tab == 0) { tab = 0 }
                PillChoice("Language", tab == 1) { tab = 1 }
                PillChoice("Sources", tab == 2) { tab = 2 }
            }
        }
        item {
            SettingsGroup {
                when (tab) {
                    0 -> {
                        SliderRow("Lyrics text size", settings.lyricsTextSizePercent.toFloat(), 75f..150f, "${settings.lyricsTextSizePercent}%") { v -> onUpdate { it.copy(lyricsTextSizePercent = v.toInt()) } }
                        ToggleRow("Keep screen on", "Stay awake while viewing lyrics", settings.keepScreenOnForLyrics) { v -> onUpdate { it.copy(keepScreenOnForLyrics = v) } }
                        SliderRow("Timing offset", settings.lyricsTimingOffsetMs.toFloat(), -2000f..2000f, "${settings.lyricsTimingOffsetMs} ms") { v -> onUpdate { it.copy(lyricsTimingOffsetMs = v.toInt()) } }
                        ToggleRow("Lyric line in player", "Show active lyric below title", settings.lyricLineInPlayer) { v -> onUpdate { it.copy(lyricLineInPlayer = v) } }
                    }
                    1 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("System", "English", "Original").forEach { lang ->
                                PillChoice(lang, settings.preferredLyricsLanguage == lang) { onUpdate { it.copy(preferredLyricsLanguage = lang) } }
                            }
                        }
                        ToggleRow("Translation support", "Show translated lines when available", settings.translationEnabled) { v -> onUpdate { it.copy(translationEnabled = v) } }
                    }
                    else -> {
                        Text("Source Priority", fontWeight = FontWeight.Bold)
                        settings.lyricsSourcePriority.forEachIndexed { idx, src ->
                            Text("${idx + 1}. ${src.label}", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicPodcastsSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    SubPageScaffold("Podcasts & books", onBack) {
        item {
            SettingsGroup {
                ToggleRow("Radio tab", "Show live Radio tab in bottom nav", settings.radioTabEnabled) { v -> onUpdate { it.copy(radioTabEnabled = v) } }
                ToggleRow("Check for new episodes", "Periodically refresh subscribed shows", settings.checkNewEpisodes) { v -> onUpdate { it.copy(checkNewEpisodes = v) } }
                ToggleRow("Download new episodes", "Save latest episodes offline", settings.downloadNewEpisodes) { v -> onUpdate { it.copy(downloadNewEpisodes = v) } }
                ToggleRow("Remove after listening", "Free storage automatically", settings.removeEpisodesAfterListen) { v -> onUpdate { it.copy(removeEpisodesAfterListen = v) } }
            }
        }
    }
}

@Composable
private fun MusicDevicesSubPage(onBack: () -> Unit) {
    val tokens = LocalMusicMintTokens.current
    SubPageScaffold("Devices", onBack) {
        item {
            SettingsGroup {
                Icon(Icons.Outlined.Info, null, tint = tokens.accent)
                Text("DLNA / UPnP local media server and phone-to-phone sharing are unavailable in this build unless enabled in the system server module.", fontSize = 13.sp, color = tokens.textSecondary)
            }
        }
    }
}

@Composable
private fun MusicFilesSubPage(onBack: () -> Unit) {
    val tokens = LocalMusicMintTokens.current
    SubPageScaffold("Files", onBack) {
        item {
            SettingsGroup {
                Text("Download Location", fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                Text("Managed by KizaKu HighSpeedDownloadManager (app Music folder).", fontSize = 12.5.sp, color = tokens.textSecondary)
                Text("Filename Format", fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                Text("{title} - {artist}", fontSize = 12.5.sp, color = tokens.textMuted)
            }
        }
    }
}

@Composable
private fun MusicGeneralSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    SubPageScaffold("General", onBack) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChoice("General", tab == 0) { tab = 0 }
                PillChoice("Notifications & widgets", tab == 1) { tab = 1 }
            }
        }
        item {
            SettingsGroup {
                if (tab == 0) {
                    ToggleRow("Save download history", "Keep completed downloads in history", settings.saveDownloadHistory) { v -> onUpdate { it.copy(saveDownloadHistory = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillChoice("External browser", !settings.verificationBrowserInApp) { onUpdate { it.copy(verificationBrowserInApp = false) } }
                        PillChoice("In-app browser", settings.verificationBrowserInApp) { onUpdate { it.copy(verificationBrowserInApp = true) } }
                    }
                } else {
                    Text("Cover shape", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicCoverShape.entries.forEach { shape ->
                            PillChoice(shape.label, settings.coverShape == shape) { onUpdate { it.copy(coverShape = shape) } }
                        }
                    }
                    ToggleRow("Colors of the covers", "Progress tints adapt to album art", settings.coverProgressColors) { v -> onUpdate { it.copy(coverProgressColors = v) } }
                    ToggleRow("Covers in notifications", "Display album art in media notification", settings.coversInNotifications) { v -> onUpdate { it.copy(coversInNotifications = v) } }
                    Text("Count while downloading", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicDownloadCountMode.entries.forEach { mode ->
                            PillChoice(mode.label, settings.downloadCountMode == mode) { onUpdate { it.copy(downloadCountMode = mode) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicStorageSubPage(
    cacheBytes: Long,
    coverCacheBytes: Long,
    onClearAll: () -> Unit,
    onClearCovers: () -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalMusicMintTokens.current
    SubPageScaffold("Storage", onBack) {
        item {
            SettingsGroup {
                Text("Cache overview", fontSize = 13.sp, color = tokens.textSecondary)
                Text(formatBytes(cacheBytes), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                Button(
                    onClick = onClearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.warmPink, contentColor = tokens.textPrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Clear all cache") }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Cover image cache", fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        Text(formatBytes(coverCacheBytes), fontSize = 12.sp, color = tokens.textMuted)
                    }
                    PillChoice("Clear", false, onClearCovers)
                }
            }
        }
    }
}

@Composable
private fun MusicBackupSubPage(settings: MusicSettingsState, onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit, onBack: () -> Unit) {
    SubPageScaffold("Backup", onBack) {
        item {
            SettingsGroup {
                ToggleRow("Listening history & recommendations", "Include local listening records", settings.backupIncludeHistory) { v -> onUpdate { it.copy(backupIncludeHistory = v) } }
                ToggleRow("Extensions & settings", "Include Music extension configuration", settings.backupIncludeExtensions) { v -> onUpdate { it.copy(backupIncludeExtensions = v) } }
                ToggleRow("Include extension credentials", "Keep backup files private if enabled", settings.backupIncludeCredentials) { v -> onUpdate { it.copy(backupIncludeCredentials = v) } }
                ToggleRow("Back up automatically", "Save snapshots periodically", settings.backupAutomatic) { v -> onUpdate { it.copy(backupAutomatic = v) } }
            }
        }
    }
}

@Composable
private fun MusicAboutSubPage(appVersionName: String, onBack: () -> Unit) {
    val tokens = LocalMusicMintTokens.current
    SubPageScaffold("About", onBack) {
        item {
            SettingsGroup {
                Text("KizaKu Music", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                Text("Version $appVersionName", fontSize = 13.sp, color = tokens.textSecondary)
                Text("Lyrics powered by LRCLIB. Radio powered by Radio Browser API. Default extension registry: github.com/mornyeapp/Mornye-Extension (visual/motion reference only; KizaKu retains its native architecture).", fontSize = 12.5.sp, color = tokens.textSecondary)
            }
        }
    }
}

@Composable
private fun SubPageScaffold(title: String, onBack: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val tokens = LocalMusicMintTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(tokens.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(tokens.surface)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
            }
            Spacer(Modifier.height(6.dp))
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
        }
        content()
    }
}

@Composable
private fun SettingsGroup(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val tokens = LocalMusicMintTokens.current
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tokens.surfaceCard).border(1.dp, tokens.divider, RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun TwoColRow(left: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit, right: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        left()
        right()
    }
}

@Composable
private fun MusicGridTile(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val tokens = LocalMusicMintTokens.current
    Column(
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(tokens.surfaceCard)
            .border(1.dp, tokens.divider, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
        Text(subtitle, fontSize = 12.sp, color = tokens.textSecondary)
    }
}

@Composable
private fun MusicWideTile(title: String, subtitle: String, onClick: () -> Unit) {
    val tokens = LocalMusicMintTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(tokens.surfaceCard)
            .border(1.dp, tokens.divider, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
        Text(subtitle, fontSize = 12.5.sp, color = tokens.textSecondary)
    }
}

@Composable
private fun PillChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val tokens = LocalMusicMintTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) tokens.accent else tokens.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (selected) tokens.onAccent else tokens.textPrimary)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val tokens = LocalMusicMintTokens.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = tokens.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, readout: String, onChange: (Float) -> Unit) {
    val tokens = LocalMusicMintTokens.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
            Text(readout, fontSize = 12.sp, color = tokens.textMuted)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent, inactiveTrackColor = tokens.divider))
    }
}

private fun formatDurationReadout(seconds: Long): String {
    if (seconds < 60L) return "$seconds second${if (seconds == 1L) "" else "s"}"
    val mins = seconds / 60L
    if (mins < 60L) return "$mins min"
    val hrs = mins / 60L
    val rem = mins % 60L
    return "${hrs}h ${rem}m"
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) String.format(Locale.US, "%.1f GB", mb / 1024.0)
    else String.format(Locale.US, "%.1f MB", mb)
}
