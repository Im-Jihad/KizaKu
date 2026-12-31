// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.kestrel.core.preferences.KIZAKU_MODULE_TUBE_ID
import com.kestrel.core.preferences.KizakuModulesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Full-screen ad-free Kizaku YouTube experience modeled after MeeTube's Liquid Glass UI.
 * When active, all primary Kizaku chrome (top bar, bottom bar, overlays) is hidden.
 * Tapping the top-right Cross (X) exits cleanly back to primary Kizaku.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KizakuTubeScreen(
    onExitToKizaku: () -> Unit,
    onOpenKizakuDownloads: () -> Unit = {},
    musicModeContent: (@Composable (onBackToVideo: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modulesMap by KizakuModulesStore.modules.collectAsStateWithLifecycle()
    val tubeModule = modulesMap[KIZAKU_MODULE_TUBE_ID]

    var selectedTab by remember { mutableStateOf(TubeTab.HOME) }
    var appMode by remember { mutableStateOf(TubeAppMode.VIDEO) }
    var topBarVisible by remember { mutableStateOf(true) }

    // Home feed state
    var activeCategory by remember { mutableStateOf(DefaultTubeCategories[1]) } // "All"
    var homeVideos by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var homeShorts by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isHomeLoading by remember { mutableStateOf(true) }
    var isHomeRefreshing by remember { mutableStateOf(false) }

    // Shorts feed state
    var shortsFeed by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isShortsLoading by remember { mutableStateOf(false) }

    // Search state
    var searchQuery by remember { mutableStateOf("") }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var searchShortsOnly by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var searchSubmitted by remember { mutableStateOf(false) }
    val recentSearches = remember {
        mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, "tube_recent_searches")) }
    }

    // Local library state
    val watchHistory = remember { mutableStateListOf<TubeVideo>() }
    val likedIds = remember { mutableStateMapOf<String, Boolean>() }
    val dislikedIds = remember { mutableStateMapOf<String, Boolean>() }
    val savedDownloads = remember { mutableStateListOf<TubeSavedDownload>() }

    // Dedicated MeeTube ExoPlayer (completely separate from Kizaku's movie player)
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    // Player UI state
    var activeVideo by remember { mutableStateOf<TubeVideo?>(null) }
    var activeQueue by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var activePlayback by remember { mutableStateOf<TubeResolvedPlayback?>(null) }
    var activeRelated by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var isPlayerFullscreen by remember { mutableStateOf(false) }
    var isResolvingStream by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var audioOnlyMode by remember { mutableStateOf(false) }
    var miniPlaying by remember { mutableStateOf(false) }
    var miniProgress by remember { mutableFloatStateOf(0f) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                miniPlaying = isPlaying
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(exoPlayer, activeVideo) {
        while (activeVideo != null) {
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            miniProgress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
            delay(450L)
        }
    }

    fun playStream(stream: TubeQualityStream) {
        selectedQualityLabel = stream.qualityLabel
        exoPlayer.setMediaItem(createTubeMediaItem(stream))
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun openVideo(video: TubeVideo, queue: List<TubeVideo>, expand: Boolean = true) {
        resolveJob?.cancel()
        activeVideo = video
        activeQueue = queue
        activePlayback = null
        activeRelated = emptyList()
        playerError = null
        isResolvingStream = true
        isPlayerExpanded = expand
        isPlayerFullscreen = false
        watchHistory.removeAll { it.id == video.id }
        watchHistory.add(0, video)

        // Check if already downloaded offline
        val offline = savedDownloads.firstOrNull { it.video.id == video.id && File(it.localPath).exists() }
        if (offline != null) {
            isResolvingStream = false
            selectedQualityLabel = offline.qualityLabel
            exoPlayer.setMediaItem(
                createTubeMediaItem(
                    TubeQualityStream(
                        qualityLabel = offline.qualityLabel,
                        height = 720,
                        url = File(offline.localPath).toURI().toString(),
                        mimeType = "video/mp4"
                    )
                )
            )
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            return
        }

        resolveJob = scope.launch {
            val resolved = TubeInnerTubeClient.resolvePlayback(video)
            if (resolved == null || resolved.bestStream == null) {
                isResolvingStream = false
                playerError = "Could not extract ad-free stream. Tap Retry."
                return@launch
            }
            activePlayback = resolved
            isResolvingStream = false
            val targetStream = if (audioOnlyMode && resolved.audioStream != null) {
                resolved.audioStream
            } else {
                resolved.bestStream
            }
            if (targetStream != null) playStream(targetStream)

            launch {
                val (related, _) = TubeInnerTubeClient.fetchRelatedAndComments(video.id)
                activeRelated = related
            }
        }
    }

    fun downloadActiveVideo() {
        val vid = activeVideo ?: return
        val pb = activePlayback
        val target = pb?.videoStreams?.firstOrNull { it.isMuxed && !it.audioOnly } ?: pb?.bestStream
        if (target == null || target.isHls) {
            Toast.makeText(context, "Direct MP4 not available for this stream yet", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(context, "Saving ${vid.title.take(28)}…", Toast.LENGTH_SHORT).show()
        scope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "kizaku_tube_downloads").apply { mkdirs() }
                val outFile = File(dir, "${vid.id}.mp4")
                val dlClient = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder().url(target.url).build()
                dlClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.byteStream()?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                }
                withContext(Dispatchers.Main) {
                    savedDownloads.removeAll { it.video.id == vid.id }
                    savedDownloads.add(
                        0,
                        TubeSavedDownload(
                            video = vid,
                            localPath = outFile.absolutePath,
                            sizeBytes = outFile.length(),
                            qualityLabel = target.qualityLabel,
                            savedAtMs = System.currentTimeMillis()
                        )
                    )
                    Toast.makeText(context, "Saved offline (${KizakuModulesStore.formatBytes(outFile.length())})", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Download failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Load offline downloads on open
    LaunchedEffect(Unit) {
        val dir = File(context.filesDir, "kizaku_tube_downloads")
        if (dir.exists()) {
            dir.listFiles { f -> f.extension.equals("mp4", ignoreCase = true) }?.forEach { f ->
                val id = f.nameWithoutExtension
                if (savedDownloads.none { it.video.id == id }) {
                    savedDownloads.add(
                        TubeSavedDownload(
                            video = TubeVideo(
                                id = id,
                                title = "Saved video ($id)",
                                channelName = "Offline",
                                thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                            ),
                            localPath = f.absolutePath,
                            sizeBytes = f.length(),
                            qualityLabel = "Offline",
                            savedAtMs = f.lastModified()
                        )
                    )
                }
            }
        }
    }

    // Fetch Home feed on category change
    LaunchedEffect(activeCategory.id) {
        isHomeLoading = homeVideos.isEmpty()
        val (videos, shorts) = TubeInnerTubeClient.fetchHomeFeed(activeCategory)
        homeVideos = videos
        homeShorts = shorts
        isHomeLoading = false
        isHomeRefreshing = false
    }

    // Fetch Shorts when entering Shorts tab
    LaunchedEffect(selectedTab) {
        if (selectedTab == TubeTab.SHORTS && shortsFeed.isEmpty()) {
            isShortsLoading = true
            shortsFeed = if (homeShorts.size >= 6) homeShorts else TubeInnerTubeClient.fetchShortsFeed()
            isShortsLoading = false
        }
        topBarVisible = true
    }

    // Debounced live autocomplete suggestions
    LaunchedEffect(searchQuery, searchSubmitted) {
        if (selectedTab == TubeTab.SEARCH && searchQuery.isNotBlank() && !searchSubmitted) {
            delay(220L)
            searchSuggestions = TubeInnerTubeClient.fetchSuggestions(searchQuery)
        } else if (searchQuery.isBlank()) {
            searchSuggestions = emptyList()
        }
    }

    fun submitSearch(q: String) {
        val clean = q.trim()
        if (clean.isEmpty()) return
        searchQuery = clean
        searchSubmitted = true
        searchSuggestions = emptyList()
        isSearching = true
        recentSearches.remove(clean)
        recentSearches.add(0, clean)
        if (recentSearches.size > 12) recentSearches.removeAt(recentSearches.lastIndex)
        saveTubeHistory(context, "tube_recent_searches", recentSearches.toList())
        scope.launch {
            searchResults = TubeInnerTubeClient.searchVideos(clean, shortsOnly = searchShortsOnly)
            isSearching = false
        }
    }

    val scrollHideConnection = remember {
        object : NestedScrollConnection {
            private var travelled = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (abs(available.y) > abs(available.x) && available.y != 0f) {
                    if ((available.y < 0f) != (travelled < 0f)) travelled = 0f
                    travelled += available.y
                    if (travelled < -28f && topBarVisible) topBarVisible = false
                    else if (travelled > 18f && !topBarVisible) topBarVisible = true
                }
                return Offset.Zero
            }
        }
    }

    // Root BackHandler: minimize player first, switch Music->Video, Search/other->Home, Home->exit
    BackHandler(enabled = !isPlayerExpanded) {
        when {
            appMode == TubeAppMode.MUSIC -> appMode = TubeAppMode.VIDEO
            selectedTab != TubeTab.HOME -> selectedTab = TubeTab.HOME
            else -> onExitToKizaku()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060709))
            .nestedScroll(scrollHideConnection)
    ) {
        if (appMode == TubeAppMode.MUSIC) {
            // Music mode UI (MeeTune experience inside Kizaku YouTube)
            if (musicModeContent != null) {
                musicModeContent { appMode = TubeAppMode.VIDEO }
            } else {
                TubeHomeFeedView(
                    videos = homeVideos,
                    shorts = emptyList(),
                    isLoading = isHomeLoading,
                    isRefreshing = isHomeRefreshing,
                    activeCategory = DefaultTubeCategories.first { it.id == "music" },
                    onSelectCategory = { activeCategory = it },
                    onRefresh = {
                        isHomeRefreshing = true
                        scope.launch {
                            val (v, s) = TubeInnerTubeClient.fetchHomeFeed(DefaultTubeCategories.first { it.id == "music" })
                            homeVideos = v; homeShorts = s; isHomeRefreshing = false
                        }
                    },
                    onOpenVideo = { v -> openVideo(v, homeVideos) },
                    onOpenShort = { s -> openVideo(s, homeShorts) },
                    onOpenShortsTab = { selectedTab = TubeTab.SHORTS }
                )
            }

            // Compact top pill to switch back to Video or exit to Kizaku
            TubeFloatingTopBar(
                visible = true,
                mode = TubeAppMode.MUSIC,
                onToggleMode = { appMode = TubeAppMode.VIDEO },
                onCastClick = { Toast.makeText(context, "Cast ready", Toast.LENGTH_SHORT).show() },
                onNotificationsClick = { Toast.makeText(context, "All caught up", Toast.LENGTH_SHORT).show() },
                onExitToKizaku = onExitToKizaku,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        } else {
            when (selectedTab) {
                TubeTab.HOME -> TubeHomeFeedView(
                    videos = homeVideos,
                    shorts = homeShorts,
                    isLoading = isHomeLoading,
                    isRefreshing = isHomeRefreshing,
                    activeCategory = activeCategory,
                    onSelectCategory = { chip ->
                        activeCategory = chip
                        if (chip.id == "music") {
                            Toast.makeText(context, "Tap Kizaku Tube logo for Music Mode", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRefresh = {
                        isHomeRefreshing = true
                        scope.launch {
                            val (v, s) = TubeInnerTubeClient.fetchHomeFeed(activeCategory)
                            homeVideos = v; homeShorts = s; isHomeRefreshing = false
                        }
                    },
                    onOpenVideo = { v -> openVideo(v, homeVideos) },
                    onOpenShort = { s -> openVideo(s, homeShorts) },
                    onOpenShortsTab = { selectedTab = TubeTab.SHORTS }
                )

                TubeTab.SHORTS -> TubeShortsPagerView(
                    shorts = shortsFeed,
                    isLoading = isShortsLoading,
                    onOpenInPlayer = { s -> openVideo(s, shortsFeed) },
                    onExitShorts = { selectedTab = TubeTab.HOME }
                )

                TubeTab.SEARCH -> TubeSearchView(
                    query = searchQuery,
                    suggestions = searchSuggestions,
                    recentSearches = recentSearches,
                    results = searchResults,
                    shortsOnly = searchShortsOnly,
                    isSearching = isSearching,
                    searchSubmitted = searchSubmitted,
                    onQueryChange = {
                        searchQuery = it
                        searchSubmitted = false
                    },
                    onSubmit = { submitSearch(it) },
                    onToggleShortsOnly = {
                        searchShortsOnly = !searchShortsOnly
                        if (searchQuery.isNotBlank()) submitSearch(searchQuery)
                    },
                    onOpenMusicMode = { appMode = TubeAppMode.MUSIC },
                    onOpenVideo = { v -> openVideo(v, searchResults) },
                    onRemoveRecent = {
                        recentSearches.remove(it)
                        saveTubeHistory(context, "tube_recent_searches", recentSearches.toList())
                    },
                    onBack = { selectedTab = TubeTab.HOME }
                )

                TubeTab.DOWNLOADS -> TubeDownloadsView(
                    downloads = savedDownloads,
                    moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                    moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                    onPlayOffline = { item -> openVideo(item.video, savedDownloads.map { it.video }) },
                    onDeleteDownload = { item ->
                        runCatching { File(item.localPath).delete() }
                        savedDownloads.removeAll { it.video.id == item.video.id }
                    },
                    onOpenKizakuDownloads = onOpenKizakuDownloads
                )

                TubeTab.YOU -> TubeYouProfileView(
                    history = watchHistory,
                    likedCount = likedIds.values.count { it },
                    audioOnlyDefault = audioOnlyMode,
                    moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                    moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                    onToggleAudioOnly = { audioOnlyMode = !audioOnlyMode },
                    onOpenHistoryVideo = { v -> openVideo(v, watchHistory) },
                    onExitToKizaku = onExitToKizaku
                )
            }

            // Floating MeeTube top bar (hides smoothly on scroll, hidden on Search/Shorts)
            TubeFloatingTopBar(
                visible = topBarVisible && selectedTab != TubeTab.SEARCH && selectedTab != TubeTab.SHORTS,
                mode = appMode,
                onToggleMode = { appMode = TubeAppMode.MUSIC },
                onCastClick = { Toast.makeText(context, "Cast ready on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                onNotificationsClick = { Toast.makeText(context, "No new notifications", Toast.LENGTH_SHORT).show() },
                onExitToKizaku = onExitToKizaku,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Floating Search orb (matches MeeTube frames when scrolled down)
            TubeFloatingSearchOrb(
                visible = selectedTab == TubeTab.HOME && !isPlayerExpanded,
                onClick = { selectedTab = TubeTab.SEARCH },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = if (activeVideo != null) 144.dp else 86.dp)
            )

            // Minimized floating player capsule above bottom bar
            val miniVideo = activeVideo
            if (miniVideo != null && !isPlayerExpanded) {
                TubeMiniPlayerPill(
                    title = activePlayback?.title ?: miniVideo.title,
                    channelName = activePlayback?.channelName ?: miniVideo.channelName,
                    isPlaying = miniPlaying,
                    progressFraction = miniProgress,
                    onExpand = { isPlayerExpanded = true },
                    onTogglePlayPause = {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    },
                    onClose = {
                        exoPlayer.stop()
                        activeVideo = null
                        isPlayerExpanded = false
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 82.dp)
                )
            }

            // Floating liquid-glass capsule bottom bar (Home / Shorts / Search / Downloads / You)
            TubeLiquidGlassBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Dedicated MeeTube-style Full Video Player Overlay
        val currentVideo = activeVideo
        AnimatedVisibility(
            visible = currentVideo != null && isPlayerExpanded,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 4 } + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            if (currentVideo != null) {
                TubeVideoPlayerOverlay(
                    video = currentVideo,
                    queue = activeQueue,
                    exoPlayer = exoPlayer,
                    playback = activePlayback,
                    isResolving = isResolvingStream,
                    errorMessage = playerError,
                    selectedQualityLabel = selectedQualityLabel,
                    playbackSpeed = playbackSpeed,
                    audioOnlyMode = audioOnlyMode,
                    isFullscreen = isPlayerFullscreen,
                    isLiked = likedIds[currentVideo.id] == true,
                    isDisliked = dislikedIds[currentVideo.id] == true,
                    relatedVideos = activeRelated,
                    onMinimize = {
                        isPlayerFullscreen = false
                        isPlayerExpanded = false
                    },
                    onClose = {
                        isPlayerFullscreen = false
                        isPlayerExpanded = false
                        exoPlayer.stop()
                        activeVideo = null
                    },
                    onTogglePlayPause = {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    },
                    onSelectVideo = { next -> openVideo(next, activeRelated.ifEmpty { activeQueue }) },
                    onPlayNext = {
                        val list = activeRelated.ifEmpty { activeQueue }
                        val idx = list.indexOfFirst { it.id == currentVideo.id }
                        val next = list.getOrNull(idx + 1) ?: list.firstOrNull { it.id != currentVideo.id }
                        if (next != null) openVideo(next, list)
                    },
                    onPlayPrev = {
                        val idx = activeQueue.indexOfFirst { it.id == currentVideo.id }
                        val prev = activeQueue.getOrNull(idx - 1)
                        if (prev != null) openVideo(prev, activeQueue)
                    },
                    onSelectQuality = { q ->
                        val pos = exoPlayer.currentPosition
                        playStream(q)
                        if (pos > 0L) exoPlayer.seekTo(pos)
                    },
                    onChangeSpeed = { sp ->
                        playbackSpeed = sp
                        exoPlayer.playbackParameters = PlaybackParameters(sp)
                    },
                    onToggleAudioOnly = {
                        audioOnlyMode = !audioOnlyMode
                        val pb = activePlayback
                        if (audioOnlyMode && pb?.audioStream != null) {
                            val pos = exoPlayer.currentPosition
                            playStream(pb.audioStream)
                            if (pos > 0L) exoPlayer.seekTo(pos)
                        } else if (!audioOnlyMode && pb?.bestStream != null) {
                            val pos = exoPlayer.currentPosition
                            playStream(pb.bestStream!!)
                            if (pos > 0L) exoPlayer.seekTo(pos)
                        }
                    },
                    onToggleFullscreen = { isPlayerFullscreen = !isPlayerFullscreen },
                    onToggleLike = {
                        val next = likedIds[currentVideo.id] != true
                        likedIds[currentVideo.id] = next
                        if (next) dislikedIds[currentVideo.id] = false
                    },
                    onToggleDislike = {
                        val next = dislikedIds[currentVideo.id] != true
                        dislikedIds[currentVideo.id] = next
                        if (next) likedIds[currentVideo.id] = false
                    },
                    onDownloadClick = { downloadActiveVideo() },
                    onRetry = { openVideo(currentVideo, activeQueue) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TubeHomeFeedView(
    videos: List<TubeVideo>,
    shorts: List<TubeVideo>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    activeCategory: TubeCategoryChip,
    onSelectCategory: (TubeCategoryChip) -> Unit,
    onRefresh: () -> Unit,
    onOpenVideo: (TubeVideo) -> Unit,
    onOpenShort: (TubeVideo) -> Unit,
    onOpenShortsTab: () -> Unit
) {
    val listState = rememberLazyListState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().background(Color(0xFF060709)),
            contentPadding = PaddingValues(top = 66.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Category filter chips pill bar matching screenshot
            item(key = "tube_chips") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DefaultTubeCategories, key = { it.id }) { chip ->
                        val selected = chip.id == activeCategory.id
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) Color.White else Color(0xFF1F2127))
                                .border(
                                    1.dp,
                                    if (selected) Color.White else Color.White.copy(alpha = 0.14f),
                                    CircleShape
                                )
                                .clickable { onSelectCategory(chip) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = chip.label,
                                color = if (selected) Color(0xFF0B0C0E) else Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (isLoading && videos.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TubeRed)
                    }
                }
            } else {
                val beforeShorts = videos.take(3)
                val afterShorts = videos.drop(3)

                items(beforeShorts, key = { "pre_${it.id}" }) { video ->
                    TubeVideoFeedCard(video = video, onClick = { onOpenVideo(video) })
                }

                if (shorts.isNotEmpty()) {
                    item(key = "tube_shorts_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenShortsTab)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TubeRed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                                Text("Shorts", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(shorts.take(10), key = { "sh_${it.id}" }) { s ->
                                    TubeShortShelfCard(short = s, onClick = { onOpenShort(s) })
                                }
                            }
                        }
                    }
                }

                items(afterShorts, key = { "post_${it.id}" }) { video ->
                    TubeVideoFeedCard(video = video, onClick = { onOpenVideo(video) })
                }
            }
        }
    }
}

@Composable
private fun TubeVideoFeedCard(video: TubeVideo, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF17191E))
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (video.durationLabel.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (video.isLive) TubeRed else Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = video.durationLabel,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF262A34)),
                contentAlignment = Alignment.Center
            ) {
                if (!video.channelAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = video.channelAvatarUrl,
                        contentDescription = video.channelName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = video.channelName.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = video.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    lineHeight = 20.sp,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        video.channelName.takeIf { it.isNotBlank() },
                        video.viewCountLabel.takeIf { it.isNotBlank() },
                        video.publishedLabel.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "More",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TubeShortShelfCard(short: TubeVideo, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(152.dp)
            .aspectRatio(9f / 15.5f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF17191E))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = short.thumbnailUrl,
            contentDescription = short.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.82f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = short.title,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (short.viewCountLabel.isNotBlank()) {
                Text(
                    text = short.viewCountLabel,
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 10.5.sp
                )
            }
        }
    }
}

@Composable
private fun TubeShortsPagerView(
    shorts: List<TubeVideo>,
    isLoading: Boolean,
    onOpenInPlayer: (TubeVideo) -> Unit,
    onExitShorts: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when {
            isLoading && shorts.isEmpty() -> CircularProgressIndicator(color = TubeRed, modifier = Modifier.align(Alignment.Center))
            shorts.isEmpty() -> Text("No Shorts loaded yet", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.Center))
            else -> {
                val pagerState = rememberPagerState(pageCount = { shorts.size })
                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val s = shorts[page]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onOpenInPlayer(s) }
                    ) {
                        AsyncImage(
                            model = s.thumbnailUrl,
                            contentDescription = s.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black.copy(alpha = 0.35f),
                                            0.5f to Color.Transparent,
                                            1.0f to Color.Black.copy(alpha = 0.80f)
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.2.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 16.dp, end = 86.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "@${s.channelName.replace(" ", "")}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = s.title,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 14.sp,
                                maxLines = 3
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 14.dp, bottom = 108.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Icon(Icons.Outlined.ThumbUp, null, tint = Color.White, modifier = Modifier.size(28.dp))
                            Icon(Icons.Outlined.Share, null, tint = Color.White, modifier = Modifier.size(26.dp))
                            Icon(Icons.Outlined.PlayArrow, null, tint = TubeRed, modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(14.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onExitShorts),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White)
        }
    }
}

@Composable
private fun TubeSearchView(
    query: String,
    suggestions: List<String>,
    recentSearches: List<String>,
    results: List<TubeVideo>,
    shortsOnly: Boolean,
    isSearching: Boolean,
    searchSubmitted: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onToggleShortsOnly: () -> Unit,
    onOpenMusicMode: () -> Unit,
    onOpenVideo: (TubeVideo) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onBack: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .statusBarsPadding()
    ) {
        // Minimal search header matching Screenrecording_20261231_081511.mp4 frame 00:18
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack)
            )
            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(TubeRed),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        keyboard?.hide()
                        onSubmit(query)
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("Search for videos", color = Color.White.copy(alpha = 0.48f), fontSize = 16.sp)
                        }
                        inner()
                    }
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp).clickable { onQueryChange("") }
                )
            }
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = "Music mode",
                tint = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(22.dp).clickable(onClick = onOpenMusicMode)
            )
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = "Voice search",
                tint = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(22.dp)
            )
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Filter shorts",
                tint = if (shortsOnly) TubeRed else Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(22.dp).clickable(onClick = onToggleShortsOnly)
            )
        }

        if (isSearching) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TubeRed)
            }
        } else if (searchSubmitted && results.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(results, key = { it.id }) { v ->
                    TubeVideoFeedCard(video = v, onClick = { onOpenVideo(v) })
                }
            }
        } else {
            val listItems = if (query.isNotBlank() && suggestions.isNotEmpty()) suggestions else recentSearches
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                items(listItems, key = { it }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                keyboard?.hide()
                                onSubmit(item)
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = item,
                            color = Color.White,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (query.isBlank()) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove",
                                tint = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(18.dp).clickable { onRemoveRecent(item) }
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.ArrowOutward,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TubeDownloadsView(
    downloads: List<TubeSavedDownload>,
    moduleVersion: String,
    moduleSizeLabel: String,
    onPlayOffline: (TubeSavedDownload) -> Unit,
    onDeleteDownload: (TubeSavedDownload) -> Unit,
    onOpenKizakuDownloads: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF060709)),
        contentPadding = PaddingValues(top = 86.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF15171D))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Kizaku YouTube Engine", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Module v$moduleVersion · $moduleSizeLabel installed", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenKizakuDownloads)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text("All Downloads", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (downloads.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Download, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(40.dp))
                    Text("No offline videos yet", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap Save inside the player to keep videos offline.", color = Color.White.copy(alpha = 0.58f), fontSize = 12.5.sp)
                }
            }
        } else {
            items(downloads, key = { it.video.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF14161B))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .clickable { onPlayOffline(item) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = item.video.thumbnailUrl,
                        contentDescription = item.video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(104.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.video.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${item.qualityLabel} · ${KizakuModulesStore.formatBytes(item.sizeBytes)}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                    }
                    Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF6B81), modifier = Modifier.size(22.dp).clickable { onDeleteDownload(item) })
                }
            }
        }
    }
}

@Composable
private fun TubeYouProfileView(
    history: List<TubeVideo>,
    likedCount: Int,
    audioOnlyDefault: Boolean,
    moduleVersion: String,
    moduleSizeLabel: String,
    onToggleAudioOnly: () -> Unit,
    onOpenHistoryVideo: (TubeVideo) -> Unit,
    onExitToKizaku: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF060709)),
        contentPadding = PaddingValues(top = 86.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF15171D))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(54.dp).clip(CircleShape).background(TubeRed.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    TubeHeartLogoMark(modifier = Modifier.size(26.dp), tint = TubeRed)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Kizaku YouTube", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Ad-free · v$moduleVersion · $moduleSizeLabel · $likedCount liked", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF15171D))
                    .clickable(onClick = onToggleAudioOnly)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Headphones, null, tint = if (audioOnlyDefault) TubeRed else Color.White)
                    Column {
                        Text("Audio-only background mode", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Save data and listen with screen graphics off", color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                    }
                }
                Text(if (audioOnlyDefault) "ON" else "OFF", color = if (audioOnlyDefault) TubeRed else Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    .clickable(onClick = onExitToKizaku)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Return to Kizaku", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (history.isNotEmpty()) {
            item { Text("Watch history", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(history.take(15), key = { it.id }) { v ->
                        Column(modifier = Modifier.width(156.dp).clickable { onOpenHistoryVideo(v) }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            AsyncImage(
                                model = v.thumbnailUrl,
                                contentDescription = v.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
                            )
                            Text(v.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private fun loadTubeHistory(context: Context, key: String): List<String> =
    context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
        .getString(key, "")
        .orEmpty()
        .split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

private fun saveTubeHistory(context: Context, key: String, items: List<String>) {
    context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
        .edit()
        .putString(key, items.joinToString("\n"))
        .apply()
}
