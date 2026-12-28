// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.home

import androidx.compose.ui.platform.LocalUriHandler
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.kestrel.domain.model.MediaDetails
import com.kestrel.domain.model.MediaType
import com.kestrel.domain.model.ResolvedLinks
import com.kestrel.domain.model.StreamFormat
import com.kestrel.domain.model.StreamSource
import com.kestrel.domain.playback.PlaybackSession
import com.kestrel.domain.playback.PlaybackSessionManager
import com.kestrel.pluginhost.wrestling.WatchWrestlingProvider
import com.kestrel.pluginhost.wrestling.WrestlingBrand
import com.kestrel.pluginhost.wrestling.WrestlingMirror
import com.kestrel.pluginhost.wrestling.WrestlingShow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import javax.inject.Inject

data class WweStudioUiState(
    val selectedBrand: WrestlingBrand = WrestlingBrand.ALL,
    val shows: List<WrestlingShow> = emptyList(),
    val activeShow: WrestlingShow? = null,
    val mirrors: List<WrestlingMirror> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMirrors: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class WweWrestlingStudioViewModel @Inject constructor(
    okHttpClient: OkHttpClient,
    private val playbackSessionManager: PlaybackSessionManager
) : ViewModel() {

    private val provider = WatchWrestlingProvider(okHttpClient)
    private val _uiState = MutableStateFlow(WweStudioUiState())
    val uiState: StateFlow<WweStudioUiState> = _uiState.asStateFlow()

    init {
        selectBrand(WrestlingBrand.ALL)
    }

    fun selectBrand(brand: WrestlingBrand) {
        _uiState.update {
            it.copy(
                selectedBrand = brand,
                isLoading = true,
                errorMessage = null,
                activeShow = null,
                mirrors = emptyList()
            )
        }
        viewModelScope.launch {
            provider.fetchShows(brand = brand, page = 1)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            shows = list,
                            isLoading = false,
                            errorMessage = if (list.isEmpty()) "No shows returned for ${brand.label}" else null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load ${brand.label}"
                        )
                    }
                }
        }
    }

    fun openShow(show: WrestlingShow) {
        _uiState.update { it.copy(activeShow = show, isLoadingMirrors = true, errorMessage = null) }
        viewModelScope.launch {
            provider.extractMirrors(show.pageUrl)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            mirrors = list,
                            isLoadingMirrors = false,
                            errorMessage = if (list.isEmpty()) "No playback mirrors found for ${show.title}" else null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingMirrors = false,
                            errorMessage = err.message ?: "Failed to extract mirrors"
                        )
                    }
                }
        }
    }

    fun playMirror(show: WrestlingShow, mirror: WrestlingMirror, onPlayReady: () -> Unit) {
        val lower = mirror.url.lowercase()
        val format = when {
            ".m3u8" in lower -> StreamFormat.HLS
            ".mpd" in lower -> StreamFormat.DASH
            ".mp4" in lower -> StreamFormat.MP4
            else -> StreamFormat.OTHER
        }
        val source = StreamSource(
            id = "ww_${show.id}_${mirror.url.hashCode()}",
            providerId = "watchwrestling",
            providerName = "WatchWrestling",
            extractorName = "${mirror.serverGroup} · ${mirror.partLabel}",
            url = mirror.url,
            qualityLabel = "HD",
            format = format,
            referer = show.pageUrl
        )
        val details = MediaDetails(
            id = show.id,
            providerId = "watchwrestling",
            providerName = "WatchWrestling",
            title = show.title,
            url = show.pageUrl,
            type = MediaType.MOVIE,
            posterUrl = show.coverImageUrl,
            backdropUrl = show.coverImageUrl,
            playDataUrl = show.pageUrl
        )
        playbackSessionManager.startSession(
            PlaybackSession(
                details = details,
                selectedEpisode = null,
                selectedSource = source,
                links = ResolvedLinks(streams = listOf(source)),
                isManuallySelected = true
            )
        )
        onPlayReady()
    }
}

@Composable
fun WweWrestlingStudioRoute(
    onBack: () -> Unit,
    onPlayReady: () -> Unit,
    viewModel: WweWrestlingStudioViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2B3036))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF393F48))
                    .border(1.dp, Color(0x55C7CDD4), CircleShape)
                    .focusable()
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFFF3F5F8),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "WWE & Wrestling Studio",
                color = Color(0xFFF3F5F8),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (state.isLoadingMirrors) {
                CircularProgressIndicator(color = Color(0xFFF3F5F8), modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }

        state.errorMessage?.let { err ->
            Text(
                text = err,
                color = Color(0xFFFCA5A5),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )
        }

        WweWrestlingStudioScreen(
            shows = state.shows,
            selectedBrand = state.selectedBrand,
            isLoading = state.isLoading,
            mirrors = state.mirrors,
            activeShow = state.activeShow,
            onSelectBrand = viewModel::selectBrand,
            onOpenShow = viewModel::openShow,
            onPlayMirror = { show, mirror ->
                val lower = mirror.url.lowercase()
                if (".m3u8" in lower || ".mpd" in lower || ".mp4" in lower) {
                    viewModel.playMirror(show, mirror, onPlayReady)
                } else {
                    // Web player page, not a video file: ExoPlayer cannot play it.
                    runCatching { uriHandler.openUri(mirror.url) }
                }
            },
            modifier = Modifier.weight(1f)
        )
    }
}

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
