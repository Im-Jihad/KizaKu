// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Winter overlay disabled globally per user design update.
 * Retained as a no-op shim for API compatibility across modules.
 */
@Composable
fun KizakuWinterSnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 44,
    showFrostCorners: Boolean = true,
    enabled: Boolean = false
) {
    // Intentionally disabled — winter ice & snowfall removed.
}

/**
 * Winter snow cap modifier disabled globally per user design update.
 * Retained as a no-op shim for API compatibility across modules.
 */
fun Modifier.winterSnowCap(
    enabled: Boolean = false,
    withIcicles: Boolean = false,
    capHeight: Dp = 9.dp
): Modifier = this
