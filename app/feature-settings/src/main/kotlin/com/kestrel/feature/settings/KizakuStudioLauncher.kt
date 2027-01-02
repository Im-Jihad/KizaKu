// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Navigation & slot actions for Studio, WWE, Debrid and Telegram Hub, provided by the app shell. */
data class KizakuStudioLauncher(
    val openStudio: () -> Unit = {},
    val openWrestling: () -> Unit = {},
    val openTelegram: () -> Unit = {},
    val telegramLoginContent: (@Composable (onOpenFullHub: () -> Unit) -> Unit)? = null
)

val LocalKizakuStudioLauncher = staticCompositionLocalOf { KizakuStudioLauncher() }
