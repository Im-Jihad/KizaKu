package com.kestrel.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/**
 * Compact frosted liquid-glass floating dock matching the MeeTube/MeeTune reference:
 * - 56dp height capsule with real backdrop blur & crisp specular rim
 * - Smooth spring sliding pill indicator supporting both taps and horizontal scrubbing
 * - Collapses smoothly on scroll down, revealing a floating circular Search orb on the right
 */
@Composable
fun PosterGlassDock(
    items: List<GlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hidden: Boolean,
    onSearch: () -> Unit,
    backdrop: GlassBackdrop?,
    modifier: Modifier = Modifier
) {
    val config = remember { LiquidGlassUiConfig(enabled = true, blurPercent = 96) }
    val hasBlurApi = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val select by rememberUpdatedState(onSelect)
    var drag by remember { mutableStateOf<Int?>(null) }
    val shown = drag ?: selectedIndex
    val slideY by animateDpAsState(
        targetValue = if (hidden) 96.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 400f),
        label = "dockHideY"
    )
    val dockAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "dockHideAlpha"
    )
    val glass = @Composable { m: Modifier ->
        // Deep smoky black frosted glass matching the MeeTube dock (never white/washed-out)
        m
            .shadow(18.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.62f), spotColor = Color.Black.copy(alpha = 0.72f))
            .clip(CircleShape)
            .liquidGlassSurface(31.dp, true, Color(0xFF0A0A0C), backdrop, config, bar = true)
            .background(
                Brush.verticalGradient(
                    if (hasBlurApi) {
                        listOf(Color(0xC2141418), Color(0xDC070709))
                    } else {
                        listOf(Color(0xEB111115), Color(0xF6060608))
                    }
                )
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                ),
                shape = CircleShape
            )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (items.isNotEmpty()) {
            BoxWithConstraints(
                glass(
                    Modifier
                        .offset(y = slideY)
                        .graphicsLayer { alpha = dockAlpha }
                        .fillMaxWidth()
                        .height(62.dp)
                )
                    .padding(4.dp)
                    .pointerInput(items.size) {
                        fun slot(x: Float) = (x / (size.width.toFloat() / items.size.coerceAtLeast(1)))
                            .toInt()
                            .coerceIn(0, items.lastIndex)
                        detectHorizontalDragGestures(
                            onDragStart = { drag = slot(it.x) },
                            onDragEnd = {
                                drag?.let(select)
                                drag = null
                            },
                            onDragCancel = { drag = null }
                        ) { change, _ ->
                            drag = slot(change.position.x)
                        }
                    }
            ) {
                val slotWidth = maxWidth / items.size
                val pillX by animateDpAsState(
                    targetValue = slotWidth * shown.coerceAtLeast(0),
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                    label = "dockPill"
                )
                if (shown >= 0) {
                    // Elevated dark smoky capsule pill (matches MeeTube active tab)
                    Box(
                        Modifier
                            .offset(x = pillX)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xD82C2C32), Color(0xE81C1C20))
                                )
                            )
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    )
                }
                Row(Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val active = index == shown
                        val tint = if (active) Color.White else Color.White.copy(alpha = 0.66f)
                        val iconScale by animateFloatAsState(
                            targetValue = if (active) 1.05f else 0.96f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                            label = "dockIconScale"
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable { select(index) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (!item.profileAvatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.profileAvatarUrl,
                                    contentDescription = item.label,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = if (active) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                                    tint = tint
                                )
                            }
                            Text(
                                text = item.label,
                                color = tint,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = hidden,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.78f, animationSpec = spring(0.70f, 420f)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.80f) + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                glass(Modifier.size(52.dp)).clickable(onClick = onSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Search, "Search", Modifier.size(22.dp), Color.White)
            }
        }
    }
}
