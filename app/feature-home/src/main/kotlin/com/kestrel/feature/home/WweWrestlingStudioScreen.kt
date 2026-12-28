// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kestrel.pluginhost.wrestling.WrestlingBrand
import com.kestrel.pluginhost.wrestling.WrestlingMirror
import com.kestrel.pluginhost.wrestling.WrestlingShow

private object StudioChayyColors {
    val Background = Color(0xFF2B3036)
    val Card = Color(0xFF393F48)
    val CardFocused = Color(0xFF535B66)
    val Border = Color(0x55C7CDD4)
    val BorderFocus = Color(0xFFF3F6FA)
    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFFC5CCD6)
    val AccentChip = Color(0xFF6B7380)
}

@Composable
fun WweWrestlingStudioScreen(
    shows: List<WrestlingShow>,
    selectedBrand: WrestlingBrand,
    isLoading: Boolean,
    mirrors: List<WrestlingMirror>,
    activeShow: WrestlingShow?,
    onSelectBrand: (WrestlingBrand) -> Unit,
    onOpenShow: (WrestlingShow) -> Unit,
    onPlayMirror: (WrestlingShow, WrestlingMirror) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioChayyColors.Background)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "WWE & Wrestling Studio",
                color = StudioChayyColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "RAW · SmackDown · NXT · AEW · ROH · TNA · NJPW · PLEs (watchwrestling.ae)",
                color = StudioChayyColors.TextSecondary,
                fontSize = 13.sp
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WrestlingBrand.entries, key = { it.name }) { brand ->
                val selected = brand == selectedBrand
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) StudioChayyColors.CardFocused else StudioChayyColors.Card)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) StudioChayyColors.BorderFocus else StudioChayyColors.Border,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .focusable()
                        .clickable { onSelectBrand(brand) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = brand.label,
                        color = StudioChayyColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (activeShow != null && mirrors.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioChayyColors.Card)
                    .border(1.dp, StudioChayyColors.Border, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select HD Mirror — ${activeShow.title}",
                    color = StudioChayyColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(mirrors, key = { it.url }) { mirror ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioChayyColors.AccentChip)
                                .focusable()
                                .clickable { onPlayMirror(activeShow, mirror) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${mirror.serverGroup.replace("Watch ", "")} · ${mirror.partLabel}",
                                color = StudioChayyColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = StudioChayyColors.TextPrimary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 210.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(shows, key = { it.pageUrl }) { show ->
                    WrestlingShowCard(show = show, onClick = { onOpenShow(show) })
                }
            }
        }
    }
}

@Composable
private fun WrestlingShowCard(show: WrestlingShow, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) StudioChayyColors.CardFocused else StudioChayyColors.Card)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) StudioChayyColors.BorderFocus else StudioChayyColors.Border,
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(StudioChayyColors.Background)
        ) {
            AsyncImage(
                model = show.coverImageUrl,
                contentDescription = show.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xD9454C55))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = show.brand,
                    color = StudioChayyColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = show.title,
                color = StudioChayyColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (show.dateLabel.isNotBlank()) {
                Text(
                    text = show.dateLabel,
                    color = StudioChayyColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}
