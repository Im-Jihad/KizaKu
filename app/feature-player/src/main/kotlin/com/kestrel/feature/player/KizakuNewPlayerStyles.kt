// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kestrel.core.network.DisguisedHlsMediaInterceptor
import com.kestrel.core.network.KestrelGlobalInterceptors
import com.kestrel.core.preferences.SubtitlePrefsStore
import com.kestrel.core.preferences.SubtitleVisualEffect
import com.kestrel.domain.playback.PlaybackSession
import com.kestrel.domain.model.StreamSource
import java.util.Locale

private enum class CinemaInspectorTab(val label: String) {
    SERVERS("SERVERS"),
    SETTINGS("SETTINGS"),
    AUDIO("AUDIO"),
    SUBTITLES("SUBTITLES")
}

private val UPSCALE_OPTIONS = listOf(
    "Auto",
    "Off",
    "Low (CAS)",
    "Medium (Anime Edge)",
    "High (Anime4K)"
)

private val PLAYER_ACCENT = Color(0xFF9E6BFF)
private val PLAYER_SAGE_GREEN = Color(0xFF66E299)
private val PLAYER_GLASS_BG = Color(0xD916161B)

/**
 * Player Style A: Cinema Glass Inspector (matches IMG_20261229_102152, 102150, 101807 1:1)
 */
@Composable
fun CinemaGlassPlayerHud(
    visible: Boolean,
    isLocked: Boolean,
    session: PlaybackSession,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    activeAudioLabel: String,
    activeSubtitleLabel: String,
    onBack: () -> Unit,
    onToggleLock: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekByMs: (Long) -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onSelectSource: (StreamSource) -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenEpisodesOnly: () -> Unit,
    onOpenColorShadersDrawer: () -> Unit,
    onRetryCloudflare: () -> Unit = {}
) {
    var inspectorOpen by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(CinemaInspectorTab.SETTINGS) }
    var upscaleChoice by remember { mutableStateOf("Auto") }
    var force4k by remember { mutableStateOf(false) }
    var debugTelemetry by remember { mutableStateOf(false) }
    var subSourceTab by remember { mutableIntStateOf(2) } // 0=Source, 1=Embedded, 2=Online
    val subPrefs by SubtitlePrefsStore.state.collectAsStateWithLifecycle()

    val frac = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val remaining = (durationMs - positionMs).coerceAtLeast(0L)

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible && !isLocked, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x99000000), Color.Transparent, Color.Transparent, Color(0xBB000000))
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // Top bar
                Row(
                    modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCircleCtrl(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(19.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(session.details.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(session.details.year?.toString() ?: session.selectedSource.qualityLabel, color = Color(0xFFD0D5DD), fontSize = 11.5.sp)
                    }
                    GlassPillCtrl("${String.format(Locale.US, "%.1f", playbackSpeed)}x", onOpenSpeedSheet)
                    GlassCircleCtrl(onClick = { activeTab = CinemaInspectorTab.SUBTITLES; inspectorOpen = true }) {
                        Icon(Icons.Outlined.ClosedCaption, "Subtitles", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    GlassCircleCtrl(onClick = { activeTab = CinemaInspectorTab.AUDIO; inspectorOpen = true }) {
                        Icon(Icons.Outlined.GraphicEq, "Audio", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    GlassCircleCtrl(onClick = { activeTab = CinemaInspectorTab.SETTINGS; inspectorOpen = true }) {
                        Icon(Icons.Outlined.Settings, "Settings", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    GlassCircleCtrl(onClick = onToggleLock) {
                        Icon(Icons.Outlined.LockOpen, "Lock", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                // Center transport controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    Box(
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0x66000000)).clickable { onSeekByMs(-10_000L) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Replay10, "Back 10s", tint = Color.White, modifier = Modifier.size(28.dp)) }
                    Box(
                        modifier = Modifier.size(74.dp).clip(CircleShape).background(Color(0x8833363C)).clickable { onTogglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Box(
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0x66000000)).clickable { onSeekByMs(10_000L) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Forward10, "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp)) }
                }

                // Bottom seekbar + Info / InSight / Up Next
                Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(fmtMs(positionMs), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Slider(
                            value = frac,
                            onValueChange = onSeekToFraction,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color(0x55FFFFFF)
                            )
                        )
                        Text("-${fmtMs(remaining)}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPillCtrl("Info") { activeTab = CinemaInspectorTab.SERVERS; inspectorOpen = true }
                        GlassPillCtrl("InSight") { onOpenColorShadersDrawer() }
                        GlassPillCtrl("Up Next") { onOpenEpisodesOnly() }
                        if (debugTelemetry) {
                            GlassPillCtrl("${session.selectedSource.qualityLabel} • A:${subPrefs.audioDelayMs}ms S:${subPrefs.subtitleDelayMs}ms") {}
                        }
                    }
                }
            }
        }

        if (isLocked) {
            GlassCircleCtrl(
                onClick = onToggleLock,
                modifier = Modifier.align(Alignment.CenterStart).padding(20.dp)
            ) { Icon(Icons.Outlined.Lock, "Unlock", tint = Color.White, modifier = Modifier.size(20.dp)) }
        }

        // Right-side frosted glass Inspector Panel
        AnimatedVisibility(
            visible = inspectorOpen && !isLocked,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(340.dp)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(PLAYER_GLASS_BG)
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (activeTab) {
                            CinemaInspectorTab.SERVERS -> "SERVERS & CF"
                            CinemaInspectorTab.SETTINGS -> "UPSCALE & DELAY"
                            CinemaInspectorTab.AUDIO -> "AUDIO ($activeAudioLabel)"
                            CinemaInspectorTab.SUBTITLES -> "Subtitle Settings"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    GlassCircleCtrl(onClick = { inspectorOpen = false }) { Icon(Icons.Outlined.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp)) }
                }

                // Segmented top tabs
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CinemaInspectorTab.entries.forEach { tab ->
                        val active = tab == activeTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF47494E) else Color(0xFF282A2F))
                                .clickable { activeTab = tab }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) { Text(tab.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }

                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (activeTab) {
                        CinemaInspectorTab.SERVERS -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PLAYER_ACCENT)
                                        .clickable {
                                            KestrelGlobalInterceptors.cloudflareResetDelegate?.invoke()
                                            DisguisedHlsMediaInterceptor.clearHostCache()
                                            onRetryCloudflare()
                                            inspectorOpen = false
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text("Bypass Cloudflare & Retry", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                            }
                            items(session.links.streams) { src ->
                                val active = src.id == session.selectedSource.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) Color(0xFF46494E) else Color.Transparent)
                                        .clickable { onSelectSource(src); inspectorOpen = false }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(src.extractorName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${src.providerName} • ${src.qualityLabel}", color = Color(0xFFB7C0C9), fontSize = 11.sp)
                                    }
                                    if (active) Icon(Icons.Outlined.Check, null, tint = PLAYER_SAGE_GREEN, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        CinemaInspectorTab.SETTINGS -> {
                            items(UPSCALE_OPTIONS) { opt ->
                                val active = opt == upscaleChoice
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) Color(0xFF55575B) else Color.Transparent)
                                        .clickable { upscaleChoice = opt; onOpenColorShadersDrawer() }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(opt, color = Color.White, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontSize = 13.5.sp)
                                    if (active) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            item {
                                HorizontalDivider(color = Color(0x28FFFFFF))
                                InspectorSwitchRow("Force 4K Supersampling", force4k) { force4k = it }
                                InspectorSwitchRow("Debug Telemetry", debugTelemetry) { debugTelemetry = it }
                                DelayControlBlock(
                                    label = "Audio Delay",
                                    valueMs = subPrefs.audioDelayMs,
                                    range = -2000f..2000f,
                                    accent = PLAYER_ACCENT
                                ) { SubtitlePrefsStore.update(subPrefs.copy(audioDelayMs = it)) }
                                DelayControlBlock(
                                    label = "Subtitle Delay",
                                    valueMs = subPrefs.subtitleDelayMs,
                                    range = -5000f..5000f,
                                    accent = PLAYER_ACCENT
                                ) { SubtitlePrefsStore.update(subPrefs.copy(subtitleDelayMs = it)) }
                            }
                        }

                        CinemaInspectorTab.AUDIO -> {
                            item {
                                Text("Active: $activeAudioLabel", color = PLAYER_SAGE_GREEN, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                DelayControlBlock(
                                    label = "Live Audio Delay",
                                    valueMs = subPrefs.audioDelayMs,
                                    range = -2000f..2000f,
                                    accent = PLAYER_ACCENT
                                ) { SubtitlePrefsStore.update(subPrefs.copy(audioDelayMs = it)) }
                            }
                        }

                        CinemaInspectorTab.SUBTITLES -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF14111A)).padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("Source", "Embedded", "Online").forEachIndexed { idx, label ->
                                        val active = idx == subSourceTab
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(if (active) PLAYER_ACCENT else Color.Transparent)
                                                .clickable { subSourceTab = idx }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("Visual Effect", color = Color(0xFFBDC0CA), fontSize = 12.sp)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        SubtitleVisualEffect.OUTLINE to "Crisp Outline",
                                        SubtitleVisualEffect.DROP_SHADOW to "Cinema Drop Shadow",
                                        SubtitleVisualEffect.NEON_GLOW to "Accent Neon"
                                    ).forEach { (fx, label) ->
                                        val active = subPrefs.effect == fx
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (active) PLAYER_ACCENT else Color(0xFF1C1924))
                                                .clickable { SubtitlePrefsStore.update(subPrefs.copy(effect = fx)) }
                                                .padding(horizontal = 11.dp, vertical = 7.dp)
                                        ) { Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Font Size (${subPrefs.fontSizeSp}sp)", color = Color(0xFFD8DCE6), fontSize = 12.sp)
                                Slider(
                                    value = subPrefs.fontSizeSp.toFloat(),
                                    onValueChange = { SubtitlePrefsStore.update(subPrefs.copy(fontSizeSp = it.toInt())) },
                                    valueRange = 14f..36f,
                                    colors = SliderDefaults.colors(thumbColor = PLAYER_ACCENT, activeTrackColor = PLAYER_ACCENT)
                                )
                                Text("Background Opacity (${(subPrefs.backgroundOpacity * 100).toInt()}%)", color = Color(0xFFD8DCE6), fontSize = 12.sp)
                                Slider(
                                    value = subPrefs.backgroundOpacity,
                                    onValueChange = { SubtitlePrefsStore.update(subPrefs.copy(backgroundOpacity = it)) },
                                    valueRange = 0f..0.9f,
                                    colors = SliderDefaults.colors(thumbColor = PLAYER_ACCENT, activeTrackColor = PLAYER_ACCENT)
                                )
                                InspectorSwitchRow("Bilingual Dual Subtitles", subPrefs.bilingualEnabled) {
                                    SubtitlePrefsStore.update(subPrefs.copy(bilingualEnabled = it))
                                }
                                Text("Current: $activeSubtitleLabel", color = Color(0xFFAEB5BF), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Player Style B: Classic Stream + Bilingual Drawer (matches IMG_20261229_102031_540 & 102031_792 1:1)
 */
@Composable
fun ClassicStreamPlayerHud(
    visible: Boolean,
    isLocked: Boolean,
    session: PlaybackSession,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    aspectLabel: String,
    activeAudioLabel: String,
    activeSubtitleLabel: String,
    onBack: () -> Unit,
    onToggleLock: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekByMs: (Long) -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenSourcesOnly: () -> Unit,
    onEnterPip: () -> Unit
) {
    var dualDrawerOpen by remember { mutableStateOf(false) }
    var showDelayPanel by remember { mutableStateOf(false) }
    var subtitleEnabled by remember { mutableStateOf(true) }
    val subPrefs by SubtitlePrefsStore.state.collectAsStateWithLifecycle()
    val frac = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible && !isLocked, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x88000000), Color.Transparent, Color(0xAA000000))))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Minimal Top Bar: < Title | TV, Help, Setting
                Row(modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Color.White) }
                    Text(session.details.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TopTextIcon("TV", Icons.Outlined.Cast, onEnterPip)
                    TopTextIcon("Help", Icons.Outlined.HelpOutline, onOpenSourcesOnly)
                    TopTextIcon("Setting", Icons.Outlined.Settings) { dualDrawerOpen = true }
                }

                // Left Tap to Lock
                Row(
                    modifier = Modifier.align(Alignment.CenterStart).clickable { onToggleLock() }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.LockOpen, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("Tap to Lock", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                // Center (10) || (10)
                Row(modifier = Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(38.dp)) {
                    IconButton(onClick = { onSeekByMs(-10_000L) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Replay10, "Back 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(64.dp)) {
                        Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(50.dp))
                    }
                    IconButton(onClick = { onSeekByMs(10_000L) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Forward10, "Forward 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }

                // Bottom seekbar + || | Fit, Language, 1x, 720P
                Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(fmtMs(positionMs), color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = frac,
                            onValueChange = onSeekToFraction,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x55FFFFFF))
                        )
                        Text(fmtMs(durationMs), color = Color.White, fontSize = 12.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = onTogglePlayPause) {
                            Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, "Play/Pause", tint = Color.White)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(aspectLabel, color = Color.White, fontSize = 13.5.sp, modifier = Modifier.clickable { onCycleAspectRatio() })
                            Text("Language", color = Color.White, fontSize = 13.5.sp, modifier = Modifier.clickable { dualDrawerOpen = true })
                            Text("${playbackSpeed}x", color = Color.White, fontSize = 13.5.sp, modifier = Modifier.clickable { onOpenSpeedSheet() })
                            Text(session.selectedSource.qualityLabel, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onOpenSourcesOnly() })
                        }
                    }
                }
            }
        }

        if (isLocked) {
            GlassCircleCtrl(onClick = onToggleLock, modifier = Modifier.align(Alignment.CenterStart).padding(20.dp)) {
                Icon(Icons.Outlined.Lock, "Unlock", tint = Color.White)
            }
        }

        // Right-side TWO-COLUMN Audio & Bilingual Subtitle Drawer
        AnimatedVisibility(
            visible = dualDrawerOpen && !isLocked,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(420.dp)
                    .background(Color(0xE60B0D10))
                    .padding(16.dp)
            ) {
                // Left column: Audio
                Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Audio", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    listOf("Original Audio", activeAudioLabel).distinct().forEach { track ->
                        val active = track == activeAudioLabel
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(track, color = if (active) PLAYER_SAGE_GREEN else Color.White, fontSize = 14.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                            if (active) Icon(Icons.Outlined.Check, null, tint = PLAYER_SAGE_GREEN, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x33FFFFFF)))

                // Right column: Subtitle + Bilingual + Style + Delay
                Column(modifier = Modifier.weight(1.3f).fillMaxHeight().padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Subtitle", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = subtitleEnabled, onCheckedChange = { subtitleEnabled = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bilingual", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Switch(checked = subPrefs.bilingualEnabled, onCheckedChange = { SubtitlePrefsStore.update(subPrefs.copy(bilingualEnabled = it)) })
                    }
                    Text(activeSubtitleLabel.ifBlank { "Auto" }, color = PLAYER_SAGE_GREEN, fontSize = 13.5.sp)
                    if (showDelayPanel) {
                        DelayControlBlock("Audio Delay", subPrefs.audioDelayMs, -2000f..2000f, PLAYER_SAGE_GREEN) {
                            SubtitlePrefsStore.update(subPrefs.copy(audioDelayMs = it))
                        }
                        DelayControlBlock("Subtitle Delay", subPrefs.subtitleDelayMs, -5000f..5000f, PLAYER_SAGE_GREEN) {
                            SubtitlePrefsStore.update(subPrefs.copy(subtitleDelayMs = it))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(modifier = Modifier.clickable {
                            val nextFx = when (subPrefs.effect) {
                                SubtitleVisualEffect.OUTLINE -> SubtitleVisualEffect.DROP_SHADOW
                                SubtitleVisualEffect.DROP_SHADOW -> SubtitleVisualEffect.NEON_GLOW
                                else -> SubtitleVisualEffect.OUTLINE
                            }
                            SubtitlePrefsStore.update(subPrefs.copy(effect = nextFx))
                        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.Tune, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("Style", color = Color.White, fontSize = 13.5.sp)
                        }
                        Text("Delay", color = if (showDelayPanel) PLAYER_SAGE_GREEN else Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showDelayPanel = !showDelayPanel })
                        IconButton(onClick = { dualDrawerOpen = false }) { Icon(Icons.Outlined.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
    }
}

/**
 * Live Bilingual Dual-Subtitle Overlay (matches IMG_20261229_101805_963 1:1)
 */
@Composable
fun BilingualSubtitleOverlay(
    primaryLine: String,
    secondaryLine: String?,
    modifier: Modifier = Modifier
) {
    val subPrefs by SubtitlePrefsStore.state.collectAsStateWithLifecycle()
    if (primaryLine.isBlank() && secondaryLine.isNullOrBlank()) return
    val shadow = when (subPrefs.effect) {
        SubtitleVisualEffect.OUTLINE -> Shadow(Color.Black, blurRadius = 5f)
        SubtitleVisualEffect.DROP_SHADOW -> Shadow(Color.Black.copy(alpha = 0.95f), blurRadius = 11f)
        SubtitleVisualEffect.NEON_GLOW -> Shadow(PLAYER_ACCENT, blurRadius = 14f)
        else -> null
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = subPrefs.verticalOffsetDp.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(subPrefs.backgroundColorHex).copy(alpha = subPrefs.backgroundOpacity.coerceIn(0f, 0.9f)))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (subPrefs.bilingualEnabled && !secondaryLine.isNullOrBlank()) {
            Text(
                text = secondaryLine,
                style = TextStyle(color = Color(subPrefs.textColorHex), fontSize = subPrefs.fontSizeSp.sp, fontWeight = FontWeight.SemiBold, shadow = shadow),
                textAlign = TextAlign.Center
            )
        }
        if (primaryLine.isNotBlank()) {
            Text(
                text = primaryLine,
                style = TextStyle(color = Color.White, fontSize = (subPrefs.fontSizeSp - 2).coerceAtLeast(13).sp, fontWeight = FontWeight.Medium, shadow = shadow),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DelayControlBlock(
    label: String,
    valueMs: Long,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFDDE3EC), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text("${if (valueMs >= 0) "+" else ""}${valueMs}ms", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = valueMs.toFloat(), onValueChange = { onChange(it.toLong()) }, valueRange = range, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-100L to "-100", 0L to "Reset", 100L to "+100").forEach { (delta, text) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF282B31))
                        .clickable { onChange(if (delta == 0L) 0L else (valueMs + delta).coerceIn(range.start.toLong(), range.endInclusive.toLong())) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) { Text(text, color = Color.White, fontSize = 10.5.sp) }
            }
        }
    }
}

@Composable
private fun InspectorSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun GlassCircleCtrl(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.size(38.dp).clip(CircleShape).background(Color(0x7A212327)).clickable { onClick() }, contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun GlassPillCtrl(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x7A212327)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp)
    ) { Text(text, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun TopTextIcon(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 8.dp).clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, fontSize = 10.sp)
    }
}

private fun fmtMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}
