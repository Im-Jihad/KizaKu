package com.kestrel.core.designsystem

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/** Frosted floating bar: poster colours show through, a pill slides between tabs, hides on scroll. */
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
    val config = remember { LiquidGlassUiConfig(enabled = true, blurPercent = 72) }
    val select by rememberUpdatedState(onSelect)
    var drag by remember { mutableStateOf<Int?>(null) }
    val shown = drag ?: selectedIndex
    val slide by animateDpAsState(if (hidden) 120.dp else 0.dp, spring(0.8f, 380f), label = "dockHide")
    val glass = @Composable { m: Modifier ->
        m.clip(CircleShape)
            .liquidGlassSurface(32.dp, true, Color(0xFF2A2C33), backdrop, config, bar = true)
            .background(Color(0x59101116))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
    }

    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        BoxWithConstraints(
            glass(Modifier.offset(y = slide).fillMaxWidth().height(62.dp)).padding(4.dp)
                .pointerInput(items.size) {
                    fun slot(x: Float) = (x / (size.width / items.size)).toInt().coerceIn(0, items.lastIndex)
                    detectHorizontalDragGestures(
                        onDragStart = { drag = slot(it.x) },
                        onDragEnd = { drag?.let(select); drag = null },
                        onDragCancel = { drag = null }
                    ) { change, _ -> drag = slot(change.position.x) }
                }
        ) {
            val slotWidth = maxWidth / items.size
            val pillX by animateDpAsState(slotWidth * shown.coerceAtLeast(0), spring(0.65f, 420f), label = "dockPill")
            if (shown >= 0) {
                Box(Modifier.offset(x = pillX).width(slotWidth).fillMaxHeight()
                    .clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val active = index == shown
                    val tint = if (active) Color.White else Color.White.copy(alpha = 0.66f)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { select(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (!item.profileAvatarUrl.isNullOrBlank()) {
                            AsyncImage(item.profileAvatarUrl, item.label, Modifier.size(24.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                        } else {
                            Icon(if (active) item.selectedIcon else item.icon, item.label, Modifier.size(24.dp), tint)
                        }
                        Text(item.label, color = tint, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
        if (hidden) {
            Box(glass(Modifier.align(Alignment.CenterEnd).size(56.dp)).clickable(onClick = onSearch), Alignment.Center) {
                Icon(Icons.Outlined.Search, "Search", Modifier.size(28.dp), Color.White)
            }
        }
    }
}
