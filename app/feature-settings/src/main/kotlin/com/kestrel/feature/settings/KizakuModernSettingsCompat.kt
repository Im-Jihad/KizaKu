// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Backward-compatible aliases for the legacy Settings / Anisu settings hub screens.
 * The redesigned Mint UI lives in KizakuModernSettingsUi.kt.
 */
internal object ModernSettingsPalette {
    val Background = Color(0xFF0E0F0E)
    val CardSurface = Color(0xFF1A1B1A)
    val SearchSurface = Color(0xFF232523)
    val Divider = Color(0xFF272927)
    val InkPrimary = Color(0xFFF2F2F0)
    val InkSecondary = Color(0xFF9EA29E)
    val Chevron = Color(0xFF727672)

    val Orange = Color(0xFFF59E0B)
    val Coral = Color(0xFFF97316)
    val Green = Color(0xFF22C55E)
    val Blue = Color(0xFF3B82F6)
    val Yellow = Color(0xFFEAB308)
    val Purple = Color(0xFFA855F7)
    val Teal = Color(0xFF14B8A6)
    val Pink = Color(0xFFEC4899)
    val Cyan = Color(0xFF06B6D4)
}

internal object ModernRecentSettingsStore {
    fun load(context: Context): List<String> = ModernSettingsRecentStore.load(context)

    fun record(context: Context, key: String) = ModernSettingsRecentStore.record(context, key)
}

@Composable
internal fun ModernSettingsLargeTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        color = ModernSettingsPalette.InkPrimary,
        fontSize = 33.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.6).sp,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
internal fun ModernSettingsTopBar(
    onBack: () -> Unit,
    onSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        ModernSettingsTopBar(
            title = "",
            onBack = onBack,
            onSearch = onSearch
        )
    }
}

@Composable
internal fun ModernThemeBannerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModernThemeBannerCard(
        title = "Theme",
        subtitle = "Colors, dark mode & appearance",
        onClick = onClick,
        onToggleDarkMode = onClick,
        isLight = false,
        modifier = modifier
    )
}

@Composable
internal fun ModernSettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    showDivider: Boolean = false,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    color = ModernSettingsPalette.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = ModernSettingsPalette.InkSecondary,
                        fontSize = 12.5.sp
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ModernSettingsPalette.Chevron,
                modifier = Modifier.size(20.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                color = ModernSettingsPalette.Divider,
                thickness = 1.dp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
internal fun <T> ModernSettingsSearchScreen(
    items: List<ModernSettingsSearchItem<T>>,
    recentKeys: List<String>,
    onBack: () -> Unit,
    onSelect: (ModernSettingsSearchItem<T>) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val orderedItems = remember(query, items, recentKeys) {
        if (query.isBlank()) {
            val byKey = items.associateBy { it.key }
            val recents = recentKeys.mapNotNull { byKey[it] }
            (recents + items).distinctBy { it.key }
        } else {
            items
        }
    }
    Box(modifier = modifier.background(ModernSettingsPalette.Background)) {
        ModernSettingsSearchScreen(
            query = query,
            items = orderedItems,
            onQueryChange = { query = it },
            onSelect = onSelect,
            onBack = onBack,
            isLight = false
        )
    }
}
