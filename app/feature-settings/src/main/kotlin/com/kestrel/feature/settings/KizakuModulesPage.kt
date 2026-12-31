// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kestrel.core.designsystem.AnisuFrostedCard
import com.kestrel.core.designsystem.AnisuFrostedTopBar
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.preferences.KIZAKU_MODULE_TUBE_ID
import com.kestrel.core.preferences.KizakuModuleRuntimeState
import com.kestrel.core.preferences.KizakuModuleStatus
import com.kestrel.core.preferences.KizakuModulesStore
import com.kestrel.domain.model.AnisuUiRedesignSettings

/**
 * Provider-style download hub for expandable Kizaku Modules (20 MB+ add-on hubs & engines)
 * under Extensions & Repositories -> Kizaku Modules.
 */
@Composable
internal fun KizakuModulesPage(
    settings: AnisuUiRedesignSettings,
    accent: Color,
    onAccent: Color,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { KizakuModulesStore.ensureInitialized(context) }

    val modulesMap by KizakuModulesStore.modules.collectAsStateWithLifecycle()
    val moduleList = KizakuModulesStore.moduleList(modulesMap)
    val installedCount = moduleList.count { it.isInstalled }
    val totalInstalledBytes = moduleList.filter { it.isInstalled }.sumOf { it.downloadedBytes }
    val themeColors = KestrelTheme.colors

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp,
                start = 16.dp,
                end = 16.dp,
                bottom = 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AnisuFrostedCard(blurSettings = settings.frostedBlur, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Widgets, null, tint = accent, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Kizaku Modules",
                                color = themeColors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$installedCount of ${moduleList.size} installed · ${KizakuModulesStore.formatBytes(totalInstalledBytes)} used · More modules coming",
                                color = themeColors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            items(moduleList, key = { it.spec.id }) { state ->
                KizakuModuleCard(
                    state = state,
                    settings = settings,
                    accent = accent,
                    onAccent = onAccent,
                    onDownload = { KizakuModulesStore.startDownload(context, state.spec.id) },
                    onCancel = { KizakuModulesStore.cancelDownload(state.spec.id) },
                    onOpen = {
                        if (state.spec.id == KIZAKU_MODULE_TUBE_ID) {
                            KizakuModulesStore.openTube()
                        }
                    },
                    onUninstall = { KizakuModulesStore.uninstallModule(context, state.spec.id) }
                )
            }

            item {
                AnisuFrostedCard(blurSettings = settings.frostedBlur, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Extension, null, tint = themeColors.textSecondary, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Additional engines and standalone media hubs will appear here automatically. Installed modules are accessible from Downloads and Kizaku's top bar.",
                            color = themeColors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        AnisuFrostedTopBar(
            title = "Kizaku Modules",
            onBack = onBack,
            blurSettings = settings.frostedBlur
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KizakuModuleCard(
    state: KizakuModuleRuntimeState,
    settings: AnisuUiRedesignSettings,
    accent: Color,
    onAccent: Color,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onOpen: () -> Unit,
    onUninstall: () -> Unit
) {
    val spec = state.spec
    val modAccent = Color(spec.accentHex)
    val themeColors = KestrelTheme.colors

    AnisuFrostedCard(
        blurSettings = settings.frostedBlur,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (state.isInstalled) modAccent.copy(alpha = 0.45f) else themeColors.borderSubtle,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(modAccent, modAccent.copy(alpha = 0.65f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = spec.name,
                            color = themeColors.textPrimary,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(modAccent.copy(alpha = 0.18f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(spec.badge, color = modAccent, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Text(
                        text = "${spec.categoryLabel} · v${spec.version} · ${if (state.isInstalled) KizakuModulesStore.formatBytes(state.downloadedBytes) else spec.displaySizeLabel}",
                        color = themeColors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Text(
                text = spec.description,
                color = themeColors.textSecondary,
                fontSize = 12.8.sp,
                lineHeight = 18.sp
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                spec.tags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(themeColors.surfaceHigh)
                            .border(0.75.dp, themeColors.borderSubtle, CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(tag, color = themeColors.textPrimary.copy(alpha = 0.85f), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            when (state.status) {
                KizakuModuleStatus.NOT_INSTALLED, KizakuModuleStatus.ERROR -> {
                    if (state.status == KizakuModuleStatus.ERROR && !state.errorMessage.isNullOrBlank()) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            color = Color(0xFFFF6B81),
                            fontSize = 11.5.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(modAccent)
                            .clickable(onClick = onDownload)
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Download, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = if (state.status == KizakuModuleStatus.ERROR) {
                                "Retry Download (${spec.displaySizeLabel})"
                            } else {
                                "Download Module (${spec.displaySizeLabel})"
                            },
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                KizakuModuleStatus.DOWNLOADING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            color = modAccent,
                            trackColor = themeColors.surfaceHigh,
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Downloading… ${KizakuModulesStore.formatBytes(state.downloadedBytes)} / ${KizakuModulesStore.formatBytes(state.totalBytes)} (${(state.progress * 100).toInt()}%)",
                                color = themeColors.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(themeColors.surfaceHigh)
                                    .clickable(onClick = onCancel)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.Close, null, tint = themeColors.textPrimary, modifier = Modifier.size(14.dp))
                                Text("Cancel", color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                KizakuModuleStatus.INSTALLED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(modAccent)
                                .clickable(onClick = onOpen)
                                .padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = Color.White, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Open", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(themeColors.surfaceHigh)
                                .border(1.dp, themeColors.borderSubtle, CircleShape)
                                .clickable(onClick = onUninstall)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF6B81), modifier = Modifier.size(17.dp))
                                Text("Remove", color = themeColors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
