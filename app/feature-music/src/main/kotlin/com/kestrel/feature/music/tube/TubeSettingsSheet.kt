package com.kestrel.feature.music.tube

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/** Large frosted settings sheet tinted by the video thumbnail. */
@Composable
internal fun TubeSettingsSheet(
    thumbnailUrl: String?,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null
) {
    val icons = listOf(Icons.Outlined.Tune, Icons.Outlined.GraphicEq, Icons.Outlined.Speed,
        Icons.Outlined.Palette, Icons.Outlined.Headphones, Icons.Outlined.ClosedCaption, Icons.Outlined.Lock)
    val shape = RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(onClick = onDismiss), Alignment.BottomCenter) {
        Box(Modifier.navigationBarsPadding().padding(4.dp).fillMaxWidth().clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.2f), shape).clickable {}) {
            AsyncImage(thumbnailUrl, null, Modifier.matchParentSize().blur(48.dp), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Color(0xCC141519)))
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).background(Color.Gray, shape))
                if (title != null) {
                    Text(title, Modifier.padding(22.dp, 14.dp), Color.White, fontSize = 19.sp)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x33FFFFFF)))
                }
                options.forEachIndexed { i, (label, on) ->
                    Row(Modifier.fillMaxWidth().clickable { onSelect(i) }.height(56.dp).padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (title == null) icons.getOrElse(i) { Icons.Outlined.Settings } else Icons.Outlined.Check, null, Modifier.size(26.dp), if (title == null || on) Color.White else Color.Transparent)
                        Text(if (title != null) label else label.substringBefore(":"), Modifier.padding(start = 22.dp).weight(1f), Color.White, fontSize = 17.sp)
                        if (title == null) Text(label.substringAfter(": ", ""), color = if (on) TubeRed else Color.LightGray, fontSize = 15.sp)
                        if (title == null) Icon(Icons.Outlined.ChevronRight, null, tint = Color.White)
                    }
                }
            }
        }
    }
}
