// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.kestrel.core.preferences.KIZAKU_MODULE_TUBE_ID
import com.kestrel.core.preferences.KizakuModulesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Complete self-contained ad-free Kizaku YouTube experience modeled after MeeTube's Liquid Glass UI.
 * - Real YouTube rounded-rect play logo
 * - Dedicated ExoPlayer using matched InnerTube User-Agent + MergingMediaSource for real HD video & audio
 * - Working vertical Shorts auto-player with live comments sheet & MeeTube action rail
 * - Self-contained YT Music mode (NEVER redirects to primary Kizaku Music!)
 * - Full MeeTube-style You tab (Accounts, Settings, History, Library grid, Explore grid)
 * - Side-by-side floating Search orb next to the bottom glass capsule bar
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KizakuTubeScreen(
    onExitToKizaku: () -> Unit,
    onOpenKizakuDownloads: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modulesMap by KizakuModulesStore.modules.collectAsStateWithLifecycle()
    val tubeModule = modulesMap[KIZAKU_MODULE_TUBE_ID]

    var selectedTab by remember { mutableStateOf(TubeTab.HOME) }
    var appMode by remember { mutableStateOf(TubeAppMode.VIDEO) }
    var activeSubPage by remember { mutableStateOf(TubeSubPage.NONE) }
    var explorePageTitle by remember { mutableStateOf("Explore") }
    var exploreVideos by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isExploreLoading by remember { mutableStateOf(false) }
    var topBarVisible by remember { mutableStateOf(true) }

    // Home feed state
    var activeCategory by remember { mutableStateOf(DefaultTubeCategories[1]) } // "All"
    var homeVideos by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var homeShorts by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isHomeLoading by remember { mutableStateOf(true) }
    var isHomeRefreshing by remember { mutableStateOf(false) }

    // Self-contained YT Music mode state
    var activeMusicChip by remember { mutableStateOf(DefaultTubeMusicChips[0]) }
    var musicVideos by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isMusicLoading by remember { mutableStateOf(false) }

    // Shorts feed state
    var shortsFeed by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isShortsLoading by remember { mutableStateOf(false) }

    // Search state
    var searchQuery by remember { mutableStateOf("") }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var searchFilter by remember { mutableStateOf("All") } // All, Videos, Shorts, Music
    var isSearching by remember { mutableStateOf(false) }
    var searchSubmitted by remember { mutableStateOf(false) }
    val recentSearches = remember {
        mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, "tube_recent_searches")) }
    }

    // Settings state
    var autoplayNext by remember { mutableStateOf(true) }
    var sponsorSkipEnabled by remember { mutableStateOf(true) }
    var defaultQuality by remember { mutableStateOf("Auto") }
    var audioOnlyMode by remember { mutableStateOf(false) }

    // Local library state
    val watchHistory = remember { mutableStateListOf<TubeVideo>() }
    val watchLater = remember { mutableStateListOf<TubeVideo>() }
    val likedVideos = remember { mutableStateListOf<TubeVideo>() }
    val likedIds = remember { mutableStateMapOf<String, Boolean>() }
    val dislikedIds = remember { mutableStateMapOf<String, Boolean>() }
    val subscribedChannels = remember { mutableStateMapOf<String, Boolean>() }
    val savedDownloads = remember { mutableStateListOf<TubeSavedDownload>() }

    // Dedicated Video ExoPlayer (separate from Kizaku movie player)
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    // Player UI state
    var activeVideo by remember { mutableStateOf<TubeVideo?>(null) }
    var activeQueue by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var activePlayback by remember { mutableStateOf<TubeResolvedPlayback?>(null) }
    var activeRelated by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var activeComments by remember { mutableStateOf<List<TubeCommentItem>>(emptyList()) }
    var isLoadingComments by remember { mutableStateOf(false) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var isPlayerFullscreen by remember { mutableStateOf(false) }
    var isResolvingStream by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var miniPlaying by remember { mutableStateOf(false) }
    var miniProgress by remember { mutableFloatStateOf(0f) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }
    var commentsJob by remember { mutableStateOf<Job?>(null) }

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

    fun playResolvedStream(playback: TubeResolvedPlayback, stream: TubeQualityStream, forceAudioOnly: Boolean = false) {
        val effectiveStream = if (forceAudioOnly && playback.audioStream != null) playback.audioStream else stream
        val audioPair = if (!effectiveStream.isMuxed && !effectiveStream.isHls && !effectiveStream.audioOnly) playback.audioStream else null
        selectedQualityLabel = if (effectiveStream.audioOnly) "Audio" else effectiveStream.qualityLabel
        val mediaSource = createTubeMediaSource(context, effectiveStream, audioPair)
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun loadCommentsFor(videoId: String, token: String? = null) {
        commentsJob?.cancel()
        isLoadingComments = true
        commentsJob = scope.launch {
            activeComments = TubeInnerTubeClient.fetchComments(videoId, token)
            isLoadingComments = false
        }
    }

    fun openVideo(video: TubeVideo, queue: List<TubeVideo>, expand: Boolean = true, forceAudio: Boolean = audioOnlyMode) {
        resolveJob?.cancel()
        commentsJob?.cancel()
        activeVideo = video
        activeQueue = queue
        activePlayback = null
        activeRelated = emptyList()
        activeComments = emptyList()
        playerError = null
        isResolvingStream = true
        isPlayerExpanded = expand
        isPlayerFullscreen = false
        watchHistory.removeAll { it.id == video.id }
        watchHistory.add(0, video)

        val offline = savedDownloads.firstOrNull { it.video.id == video.id && File(it.localPath).exists() }
        if (offline != null) {
            isResolvingStream = false
            selectedQualityLabel = offline.qualityLabel
            val localStream = TubeQualityStream(
                qualityLabel = offline.qualityLabel,
                height = 720,
                url = File(offline.localPath).toURI().toString(),
                mimeType = "video/mp4",
                userAgent = "KizakuTube/1.0",
                isMuxed = true
            )
            exoPlayer.setMediaSource(createTubeMediaSource(context, localStream, null))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            return
        }

        resolveJob = scope.launch {
            val resolved = TubeInnerTubeClient.resolvePlayback(video)
            val chosen = when {
                resolved == null -> null
                forceAudio && resolved.audioStream != null -> resolved.audioStream
                defaultQuality != "Auto" -> resolved.videoStreams.firstOrNull { it.qualityLabel.startsWith(defaultQuality) } ?: resolved.bestVideoStream
                else -> resolved.bestVideoStream
            } ?: resolved?.audioStream

            if (resolved == null || chosen == null) {
                isResolvingStream = false
                playerError = "Stream unavailable. Tap Retry."
                return@launch
            }
            activePlayback = resolved
            isResolvingStream = false
            playResolvedStream(resolved, chosen, forceAudioOnly = forceAudio)

            launch {
                val (related, commentToken) = TubeInnerTubeClient.fetchRelatedAndCommentsToken(video.id)
                activeRelated = related
                if (commentToken != null) {
                    loadCommentsFor(video.id, commentToken)
                }
            }
        }
    }

    fun downloadVideoOffline(vid: TubeVideo, pb: TubeResolvedPlayback? = activePlayback) {
        scope.launch(Dispatchers.IO) {
            val resolved = pb ?: TubeInnerTubeClient.resolvePlayback(vid)
            val target = resolved?.muxedStreams?.firstOrNull()
                ?: resolved?.adaptiveVideoStreams?.firstOrNull { it.mimeType.contains("mp4") }
                ?: resolved?.audioStream
            if (target == null || target.isHls) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Direct download unavailable for this stream", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Saving ${vid.title.take(26)}…", Toast.LENGTH_SHORT).show()
            }
            runCatching {
                val dir = File(context.filesDir, "kizaku_tube_downloads").apply { mkdirs() }
                val outFile = File(dir, "${vid.id}.mp4")
                val req = Request.Builder().url(target.url).header("User-Agent", target.userAgent).build()
                TubeInnerTubeClient.streamOkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.byteStream()?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                }
                withContext(Dispatchers.Main) {
                    savedDownloads.removeAll { it.video.id == vid.id }
                    savedDownloads.add(0, TubeSavedDownload(vid, outFile.absolutePath, outFile.length(), target.qualityLabel, System.currentTimeMillis()))
                    Toast.makeText(context, "Saved offline (${KizakuModulesStore.formatBytes(outFile.length())})", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun openExploreTopic(title: String, query: String) {
        explorePageTitle = title
        activeSubPage = TubeSubPage.EXPLORE_FEED
        isExploreLoading = true
        scope.launch {
            exploreVideos = TubeInnerTubeClient.searchVideos(query, shortsOnly = false)
            isExploreLoading = false
        }
    }

    LaunchedEffect(Unit) {
        val dir = File(context.filesDir, "kizaku_tube_downloads")
        if (dir.exists()) {
            dir.listFiles { f -> f.extension.equals("mp4", ignoreCase = true) }?.forEach { f ->
                val id = f.nameWithoutExtension
                if (savedDownloads.none { it.video.id == id }) {
                    savedDownloads.add(
                        TubeSavedDownload(
                            video = TubeVideo(id = id, title = "Saved video ($id)", channelName = "Offline", thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg"),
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

    LaunchedEffect(activeCategory.id) {
        isHomeLoading = homeVideos.isEmpty()
        val (videos, shorts) = TubeInnerTubeClient.fetchHomeFeed(activeCategory)
        homeVideos = videos
        homeShorts = shorts
        isHomeLoading = false
        isHomeRefreshing = false
    }

    LaunchedEffect(appMode, activeMusicChip.id) {
        if (appMode == TubeAppMode.MUSIC) {
            isMusicLoading = true
            musicVideos = TubeInnerTubeClient.fetchMusicFeed(activeMusicChip)
            isMusicLoading = false
        }
    }

    LaunchedEffect(selectedTab) {
        activeSubPage = TubeSubPage.NONE
        if (selectedTab == TubeTab.SHORTS && shortsFeed.isEmpty()) {
            isShortsLoading = true
            shortsFeed = if (homeShorts.size >= 6) homeShorts else TubeInnerTubeClient.fetchShortsFeed()
            isShortsLoading = false
        }
        // Pause main player when entering Shorts auto-player
        if (selectedTab == TubeTab.SHORTS && exoPlayer.isPlaying && !isPlayerExpanded) {
            exoPlayer.pause()
        }
        topBarVisible = true
    }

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
            val effectiveQuery = if (searchFilter == "Music") "$clean official audio" else clean
            searchResults = TubeInnerTubeClient.searchVideos(effectiveQuery, shortsOnly = searchFilter == "Shorts")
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

    BackHandler(enabled = !isPlayerExpanded) {
        when {
            activeSubPage != TubeSubPage.NONE -> activeSubPage = TubeSubPage.NONE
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
            // Completely self-contained YT Music UI (NO redirect to primary Kizaku Music!)
            TubeSelfContainedMusicView(
                chips = DefaultTubeMusicChips,
                activeChip = activeMusicChip,
                songs = musicVideos,
                isLoading = isMusicLoading,
                onSelectChip = { activeMusicChip = it },
                onPlaySong = { song -> openVideo(song, musicVideos, expand = true, forceAudio = false) },
                onPlayAudioOnly = { song -> openVideo(song, musicVideos, expand = false, forceAudio = true) },
                onBackToVideo = { appMode = TubeAppMode.VIDEO }
            )

            TubeFloatingTopBar(
                visible = topBarVisible,
                mode = TubeAppMode.MUSIC,
                onToggleMode = { appMode = TubeAppMode.VIDEO },
                onCastClick = { Toast.makeText(context, "Cast ready on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                onNotificationsClick = { Toast.makeText(context, "All caught up", Toast.LENGTH_SHORT).show() },
                onExitToKizaku = onExitToKizaku,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        } else if (activeSubPage != TubeSubPage.NONE) {
            when (activeSubPage) {
                TubeSubPage.SETTINGS -> TubeSettingsSubPage(
                    defaultQuality = defaultQuality,
                    audioOnly = audioOnlyMode,
                    autoplayNext = autoplayNext,
                    sponsorSkip = sponsorSkipEnabled,
                    moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                    moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                    onCycleQuality = {
                        val opts = listOf("Auto", "1080", "720", "480", "360")
                        val next = (opts.indexOf(defaultQuality) + 1) % opts.size
                        defaultQuality = opts[next]
                    },
                    onToggleAudioOnly = { audioOnlyMode = !audioOnlyMode },
                    onToggleAutoplay = { autoplayNext = !autoplayNext },
                    onToggleSponsorSkip = { sponsorSkipEnabled = !sponsorSkipEnabled },
                    onClearSearchHistory = {
                        recentSearches.clear()
                        saveTubeHistory(context, "tube_recent_searches", emptyList())
                        Toast.makeText(context, "Search history cleared", Toast.LENGTH_SHORT).show()
                    },
                    onClearWatchHistory = {
                        watchHistory.clear()
                        Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
                    },
                    onExitToKizaku = onExitToKizaku,
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.ACCOUNTS -> TubeSimpleListSubPage(
                    title = "Accounts",
                    emptyText = "Ad-free local profile active.\nNo Google sign-in required to watch, search, save offline, or play Shorts & Music.",
                    videos = emptyList(),
                    onOpenVideo = {},
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.HISTORY -> TubeSimpleListSubPage(
                    title = "Watch history",
                    emptyText = "Videos you watch will appear here.",
                    videos = watchHistory,
                    onOpenVideo = { v -> openVideo(v, watchHistory) },
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.WATCH_LATER -> TubeSimpleListSubPage(
                    title = "Watch later",
                    emptyText = "Save videos to Watch later from the feed or Shorts.",
                    videos = watchLater,
                    onOpenVideo = { v -> openVideo(v, watchLater) },
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.LIKED -> TubeSimpleListSubPage(
                    title = "Liked videos",
                    emptyText = "Tap Like on any video or Short to add it here.",
                    videos = likedVideos,
                    onOpenVideo = { v -> openVideo(v, likedVideos) },
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.SUBSCRIPTIONS -> TubeSimpleListSubPage(
                    title = "Subscriptions",
                    emptyText = if (subscribedChannels.isEmpty()) "Subscribe to channels inside the player or Shorts." else "Subscribed to ${subscribedChannels.values.count { it }} channel(s).",
                    videos = homeVideos.filter { subscribedChannels[it.channelName] == true },
                    onOpenVideo = { v -> openVideo(v, homeVideos) },
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.PLAYLISTS -> TubeSimpleListSubPage(
                    title = "Playlists",
                    emptyText = "Your Watch later (${watchLater.size}) and Liked videos (${likedVideos.size}) are ready in Library.",
                    videos = (likedVideos + watchLater).distinctBy { it.id },
                    onOpenVideo = { v -> openVideo(v, likedVideos + watchLater) },
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.EXPLORE_FEED -> TubeSimpleListSubPage(
                    title = explorePageTitle,
                    emptyText = "No videos loaded.",
                    videos = exploreVideos,
                    isLoading = isExploreLoading,
                    onOpenVideo = { v -> openVideo(v, exploreVideos) },
                    onBack = { activeSubPage = TubeSubPage.NONE }
                )

                TubeSubPage.NONE -> Unit
            }
        } else {
            when (selectedTab) {
                TubeTab.HOME -> TubeHomeFeedView(
                    videos = homeVideos,
                    shorts = homeShorts,
                    isLoading = isHomeLoading,
                    isRefreshing = isHomeRefreshing,
                    activeCategory = activeCategory,
                    onSelectCategory = { chip -> activeCategory = chip },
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
                    likedIds = likedIds,
                    subscribedChannels = subscribedChannels,
                    savedIds = watchLater.map { it.id }.toSet(),
                    onToggleLike = { s ->
                        val next = likedIds[s.id] != true
                        likedIds[s.id] = next
                        if (next) {
                            if (likedVideos.none { it.id == s.id }) likedVideos.add(0, s)
                        } else likedVideos.removeAll { it.id == s.id }
                    },
                    onToggleSave = { s ->
                        if (watchLater.any { it.id == s.id }) watchLater.removeAll { it.id == s.id }
                        else {
                            watchLater.add(0, s)
                            Toast.makeText(context, "Saved to Watch later", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onToggleSubscribe = { ch ->
                        subscribedChannels[ch] = subscribedChannels[ch] != true
                    },
                    onDownloadShort = { s -> downloadVideoOffline(s, null) },
                    onOpenSearch = { selectedTab = TubeTab.SEARCH },
                    onExitShorts = { selectedTab = TubeTab.HOME }
                )

                TubeTab.SEARCH -> TubeSearchView(
                    query = searchQuery,
                    suggestions = searchSuggestions,
                    recentSearches = recentSearches,
                    results = searchResults,
                    activeFilter = searchFilter,
                    isSearching = isSearching,
                    searchSubmitted = searchSubmitted,
                    onQueryChange = {
                        searchQuery = it
                        searchSubmitted = false
                    },
                    onSubmit = { submitSearch(it) },
                    onSelectFilter = { f ->
                        searchFilter = f
                        if (searchQuery.isNotBlank() && searchSubmitted) submitSearch(searchQuery)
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

                TubeTab.YOU -> TubeYouMeeTubeView(
                    history = watchHistory,
                    moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                    moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                    onOpenAccounts = { activeSubPage = TubeSubPage.ACCOUNTS },
                    onOpenSettings = { activeSubPage = TubeSubPage.SETTINGS },
                    onOpenHistory = { activeSubPage = TubeSubPage.HISTORY },
                    onOpenHistoryVideo = { v -> openVideo(v, watchHistory) },
                    onOpenLibraryTile = { tile ->
                        when (tile) {
                            "Subscriptions" -> activeSubPage = TubeSubPage.SUBSCRIPTIONS
                            "Downloads" -> selectedTab = TubeTab.DOWNLOADS
                            "Watch later" -> activeSubPage = TubeSubPage.WATCH_LATER
                            "Liked videos" -> activeSubPage = TubeSubPage.LIKED
                            "Playlists" -> activeSubPage = TubeSubPage.PLAYLISTS
                            "My videos" -> onExitToKizaku()
                        }
                    },
                    onOpenExploreTile = { tile ->
                        when (tile) {
                            "Kids" -> openExploreTopic("Kids", "kids animation fun videos")
                            "Hype" -> openExploreTopic("Hype", "viral hype trending videos")
                            "Sports" -> openExploreTopic("Sports", "sports highlights latest")
                            "Live" -> openExploreTopic("Live", "live stream now")
                            "Gaming" -> openExploreTopic("Gaming", "gaming highlights trending")
                            "News" -> openExploreTopic("News", "world news latest")
                            "Music" -> appMode = TubeAppMode.MUSIC
                        }
                    }
                )
            }

            // Top floating MeeTube bar (real YouTube logo + Music/Cast/Bell + X Exit)
            TubeFloatingTopBar(
                visible = topBarVisible && selectedTab != TubeTab.SEARCH && selectedTab != TubeTab.SHORTS,
                mode = appMode,
                onToggleMode = { appMode = TubeAppMode.MUSIC },
                onCastClick = { Toast.makeText(context, "Cast ready on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                onNotificationsClick = { Toast.makeText(context, "No new notifications", Toast.LENGTH_SHORT).show() },
                onExitToKizaku = onExitToKizaku,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // Minimized floating mini-player capsule above bottom bar
        val miniVideo = activeVideo
        if (miniVideo != null && !isPlayerExpanded && selectedTab != TubeTab.SHORTS) {
            TubeMiniPlayerPill(
                title = activePlayback?.title ?: miniVideo.title,
                channelName = activePlayback?.channelName ?: miniVideo.channelName,
                isPlaying = miniPlaying,
                progressFraction = miniProgress,
                onExpand = { isPlayerExpanded = true },
                onTogglePlayPause = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                onClose = {
                    exoPlayer.stop()
                    activeVideo = null
                    isPlayerExpanded = false
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 80.dp)
            )
        }

        // MeeTube-style bottom glass bar + side-by-side circular Search orb (zero overlap!)
        if (activeSubPage == TubeSubPage.NONE) {
            TubeLiquidGlassBottomBar(
                selectedTab = selectedTab,
                onSelectTab = {
                    appMode = TubeAppMode.VIDEO
                    selectedTab = it
                },
                showSearchOrb = selectedTab != TubeTab.SEARCH && selectedTab != TubeTab.SHORTS,
                onSearchOrbClick = {
                    appMode = TubeAppMode.VIDEO
                    selectedTab = TubeTab.SEARCH
                },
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
                    comments = activeComments,
                    isLoadingComments = isLoadingComments,
                    isResolving = isResolvingStream,
                    errorMessage = playerError,
                    selectedQualityLabel = selectedQualityLabel,
                    playbackSpeed = playbackSpeed,
                    audioOnlyMode = audioOnlyMode,
                    isFullscreen = isPlayerFullscreen,
                    isLiked = likedIds[currentVideo.id] == true,
                    isDisliked = dislikedIds[currentVideo.id] == true,
                    isSubscribed = subscribedChannels[currentVideo.channelName] == true,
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
                    onTogglePlayPause = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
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
                        val pb = activePlayback ?: return@TubeVideoPlayerOverlay
                        val pos = exoPlayer.currentPosition
                        playResolvedStream(pb, q, forceAudioOnly = false)
                        if (pos > 0L) exoPlayer.seekTo(pos)
                    },
                    onChangeSpeed = { sp ->
                        playbackSpeed = sp
                        exoPlayer.playbackParameters = PlaybackParameters(sp)
                    },
                    onToggleAudioOnly = {
                        audioOnlyMode = !audioOnlyMode
                        val pb = activePlayback ?: return@TubeVideoPlayerOverlay
                        val pos = exoPlayer.currentPosition
                        val nextStream = if (audioOnlyMode) pb.audioStream ?: pb.bestStream else pb.bestVideoStream ?: pb.bestStream
                        if (nextStream != null) {
                            playResolvedStream(pb, nextStream, forceAudioOnly = audioOnlyMode)
                            if (pos > 0L) exoPlayer.seekTo(pos)
                        }
                    },
                    onToggleFullscreen = { isPlayerFullscreen = !isPlayerFullscreen },
                    onToggleLike = {
                        val next = likedIds[currentVideo.id] != true
                        likedIds[currentVideo.id] = next
                        if (next) {
                            dislikedIds[currentVideo.id] = false
                            if (likedVideos.none { it.id == currentVideo.id }) likedVideos.add(0, currentVideo)
                        } else likedVideos.removeAll { it.id == currentVideo.id }
                    },
                    onToggleDislike = {
                        val next = dislikedIds[currentVideo.id] != true
                        dislikedIds[currentVideo.id] = next
                        if (next) {
                            likedIds[currentVideo.id] = false
                            likedVideos.removeAll { it.id == currentVideo.id }
                        }
                    },
                    onToggleSubscribe = {
                        subscribedChannels[currentVideo.channelName] = subscribedChannels[currentVideo.channelName] != true
                    },
                    onRequestComments = {
                        if (activeComments.isEmpty() && !isLoadingComments) {
                            loadCommentsFor(currentVideo.id, activePlayback?.commentsContinuation)
                        }
                    },
                    onDownloadClick = { downloadVideoOffline(currentVideo, activePlayback) },
                    onRetry = { openVideo(currentVideo, activeQueue) }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TubeShortsPagerView(
    shorts: List<TubeVideo>,
    isLoading: Boolean,
    likedIds: Map<String, Boolean>,
    subscribedChannels: Map<String, Boolean>,
    savedIds: Set<String>,
    onToggleLike: (TubeVideo) -> Unit,
    onToggleSave: (TubeVideo) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onDownloadShort: (TubeVideo) -> Unit,
    onOpenSearch: () -> Unit,
    onExitShorts: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shortsPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }
    DisposableEffect(shortsPlayer) {
        onDispose { shortsPlayer.release() }
    }

    var activeShortComments by remember { mutableStateOf<List<TubeCommentItem>>(emptyList()) }
    var loadingComments by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var shortBuffering by remember { mutableStateOf(true) }
    var shortError by remember { mutableStateOf(false) }
    var shortProgress by remember { mutableFloatStateOf(0f) }

    DisposableEffect(shortsPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                shortBuffering = state == Player.STATE_BUFFERING
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                shortBuffering = false
                shortError = true
            }
        }
        shortsPlayer.addListener(listener)
        onDispose { shortsPlayer.removeListener(listener) }
    }

    LaunchedEffect(shortsPlayer) {
        while (true) {
            val d = shortsPlayer.duration.coerceAtLeast(0L)
            val p = shortsPlayer.currentPosition.coerceAtLeast(0L)
            shortProgress = if (d > 0L) (p.toFloat() / d.toFloat()).coerceIn(0f, 1f) else 0f
            delay(180L)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when {
            isLoading && shorts.isEmpty() -> CircularProgressIndicator(color = TubeRed, modifier = Modifier.align(Alignment.Center))
            shorts.isEmpty() -> Text("No Shorts loaded yet", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.Center))
            else -> {
                val pagerState = rememberPagerState(pageCount = { shorts.size })
                val activeShort = shorts[pagerState.currentPage]

                LaunchedEffect(activeShort.id) {
                    shortBuffering = true
                    shortError = false
                    shortProgress = 0f
                    shortsPlayer.stop()
                    val resolved = TubeInnerTubeClient.resolvePlayback(activeShort)
                    val videoStream = resolved?.bestVideoStream ?: resolved?.bestStream
                    if (resolved != null && videoStream != null) {
                        val audioPair = if (!videoStream.isMuxed && !videoStream.isHls && !videoStream.audioOnly) resolved.audioStream else null
                        shortsPlayer.setMediaSource(createTubeMediaSource(context, videoStream, audioPair))
                        shortsPlayer.prepare()
                        shortsPlayer.playWhenReady = true
                    } else {
                        shortBuffering = false
                        shortError = true
                    }
                }

                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val s = shorts[page]
                    val isCurrent = page == pagerState.currentPage
                    val isLiked = likedIds[s.id] == true
                    val isSub = subscribedChannels[s.channelName] == true
                    val isSaved = s.id in savedIds

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                if (isCurrent) {
                                    if (shortsPlayer.isPlaying) shortsPlayer.pause() else shortsPlayer.play()
                                }
                            }
                    ) {
                        if (isCurrent) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        layoutParams = FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        player = shortsPlayer
                                    }
                                },
                                update = { view ->
                                    if (view.player !== shortsPlayer) view.player = shortsPlayer
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AsyncImage(
                                model = s.thumbnailUrl,
                                contentDescription = s.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Subtle top/bottom gradient scrim
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black.copy(alpha = 0.42f),
                                            0.28f to Color.Transparent,
                                            0.62f to Color.Transparent,
                                            1.0f to Color.Black.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        )

                        if (isCurrent && shortBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(44.dp).align(Alignment.Center)
                            )
                        }
                        if (isCurrent && shortError) {
                            Text(
                                text = "Swipe for next Short",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        // Right-side MeeTube Shorts action rail (matches Image 14!)
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 12.dp, bottom = 92.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ShortRailButton(
                                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                label = if (isLiked) "Liked" else "Like",
                                tint = if (isLiked) TubeRed else Color.White,
                                onClick = { onToggleLike(s) }
                            )
                            ShortRailButton(
                                icon = Icons.Outlined.ThumbDown,
                                label = "Dislike",
                                onClick = { Toast.makeText(context, "Noted", Toast.LENGTH_SHORT).show() }
                            )
                            ShortRailButton(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                label = "Comments",
                                onClick = {
                                    showComments = true
                                    loadingComments = true
                                    activeShortComments = emptyList()
                                    scope.launch {
                                        activeShortComments = TubeInnerTubeClient.fetchComments(s.id)
                                        loadingComments = false
                                    }
                                }
                            )
                            ShortRailButton(
                                icon = Icons.Outlined.Share,
                                label = "Share",
                                onClick = { shareTubeVideo(context, s) }
                            )
                            ShortRailButton(
                                icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = if (isSaved) "Saved" else "Save",
                                onClick = { onToggleSave(s) }
                            )
                        }

                        // Bottom channel info + Subscribe pill + title
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 14.dp, end = 80.dp, bottom = 94.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF2B2E38)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!s.channelAvatarUrl.isNullOrBlank()) {
                                        AsyncImage(model = s.channelAvatarUrl, contentDescription = s.channelName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Text(s.channelName.take(1).uppercase(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = s.channelName,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isSub) Color.White.copy(alpha = 0.22f) else Color.White)
                                        .clickable { onToggleSubscribe(s.channelName) }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (isSub) "Subscribed" else "Subscribe",
                                        color = if (isSub) Color.White else Color.Black,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = s.title,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Thin red playback progress bar right above bottom nav
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = 80.dp)
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(shortProgress)
                                        .fillMaxHeight()
                                        .background(TubeRed)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Shorts Header matching Image 14 (Back arrow on left, Download & Search on right)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(26.dp).clickable(onClick = onExitShorts)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Download Short",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp).clickable {
                        shorts.firstOrNull()?.let(onDownloadShort)
                    }
                )
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp).clickable(onClick = onOpenSearch)
                )
            }
        }

        if (showComments) {
            TubeCommentsBottomSheet(
                comments = activeShortComments,
                isLoading = loadingComments,
                onDismiss = { showComments = false }
            )
        }
    }
}

@Composable
private fun ShortRailButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.36f))
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TubeSelfContainedMusicView(
    chips: List<TubeCategoryChip>,
    activeChip: TubeCategoryChip,
    songs: List<TubeVideo>,
    isLoading: Boolean,
    onSelectChip: (TubeCategoryChip) -> Unit,
    onPlaySong: (TubeVideo) -> Unit,
    onPlayAudioOnly: (TubeVideo) -> Unit,
    onBackToVideo: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F0A14), Color(0xFF0A080C), Color(0xFF060709))
                )
            ),
        contentPadding = PaddingValues(top = 66.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chips, key = { it.id }) { chip ->
                    val selected = chip.id == activeChip.id
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.10f))
                            .border(0.75.dp, if (selected) Color.White else Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable { onSelectChip(chip) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = chip.label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Trending Music", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Back to Video",
                    color = Color(0xFFFF5C8A),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onBackToVideo)
                )
            }
        }
        if (isLoading && songs.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFFF2D55))
                }
            }
        } else {
            items(songs, key = { "mus_${it.id}" }) { song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlaySong(song) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1A1C22))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.channelName, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { onPlayAudioOnly(song) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Headphones, contentDescription = "Audio only", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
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
    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().background(Color(0xFF060709)),
            contentPadding = PaddingValues(top = 64.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
                                .background(if (selected) Color.White else Color(0xFF1D1F24))
                                .border(0.75.dp, if (selected) Color.White else Color.White.copy(alpha = 0.12f), CircleShape)
                                .clickable { onSelectCategory(chip) }
                                .padding(horizontal = 15.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = chip.label,
                                color = if (selected) Color(0xFF0B0C0E) else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (isLoading && videos.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 100.dp), contentAlignment = Alignment.Center) {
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
                                TubeYouTubeLogoMark(modifier = Modifier.size(width = 22.dp, height = 18.dp))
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
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF17191E))
        ) {
            AsyncImage(model = video.thumbnailUrl, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (video.durationLabel.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (video.isLive) TubeRed else Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(video.durationLabel, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF262A34)),
                contentAlignment = Alignment.Center
            ) {
                if (!video.channelAvatarUrl.isNullOrBlank()) {
                    AsyncImage(model = video.channelAvatarUrl, contentDescription = video.channelName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(video.channelName.take(1).uppercase(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(video.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 20.sp, overflow = TextOverflow.Ellipsis)
                Text(
                    text = listOfNotNull(video.channelName.takeIf { it.isNotBlank() }, video.viewCountLabel.takeIf { it.isNotBlank() }, video.publishedLabel.takeIf { it.isNotBlank() }).joinToString(" · "),
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Outlined.MoreVert, contentDescription = "More", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun TubeShortShelfCard(short: TubeVideo, onClick: () -> Unit) {
    Box(
        modifier = Modifier.width(152.dp).aspectRatio(9f / 15.5f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF17191E)).clickable(onClick = onClick)
    ) {
        AsyncImage(model = short.thumbnailUrl, contentDescription = short.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(colorStops = arrayOf(0.0f to Color.Transparent, 0.55f to Color.Transparent, 1.0f to Color.Black.copy(alpha = 0.84f)))
            )
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(short.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (short.viewCountLabel.isNotBlank()) {
                Text(short.viewCountLabel, color = Color.White.copy(alpha = 0.75f), fontSize = 10.5.sp)
            }
        }
    }
}

/**
 * Exact MeeTube-style `You` tab (matching uploaded Images 2, 3, 15!):
 * - Sign in / Profile header + Accounts & Settings pills
 * - History > horizontal row
 * - Library frosted container (4-column tile grid)
 * - Explore frosted container (4-column tile grid)
 */
@Composable
private fun TubeYouMeeTubeView(
    history: List<TubeVideo>,
    moduleVersion: String,
    moduleSizeLabel: String,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHistoryVideo: (TubeVideo) -> Unit,
    onOpenLibraryTile: (String) -> Unit,
    onOpenExploreTile: (String) -> Unit
) {
    val libraryTiles = remember {
        listOf(
            Icons.Outlined.Subscriptions to "Subscriptions",
            Icons.Outlined.Download to "Downloads",
            Icons.Outlined.Schedule to "Watch later",
            Icons.Outlined.ThumbUp to "Liked videos",
            Icons.Outlined.PlaylistPlay to "Playlists",
            Icons.Outlined.VideoLibrary to "My videos"
        )
    }
    val exploreTiles = remember {
        listOf(
            Icons.Outlined.ChildCare to "Kids",
            Icons.Outlined.LocalFireDepartment to "Hype",
            Icons.Outlined.EmojiEvents to "Sports",
            Icons.Outlined.Radio to "Live",
            Icons.Outlined.SportsEsports to "Gaming",
            Icons.Outlined.Newspaper to "News",
            Icons.Outlined.MusicNote to "Music"
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(0.0f to Color(0xFF1E0B0E), 0.35f to Color(0xFF0A080A), 1.0f to Color(0xFF040506))
                )
            ),
        contentPadding = PaddingValues(top = 74.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Profile Header + Accounts & Settings capsule buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.statusBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(
                        modifier = Modifier.size(72.dp).clip(CircleShape).background(Color(0xFF1E2025)).border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Person, null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Kizaku YouTube", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Ad-free · v$moduleVersion · $moduleSizeLabel", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color(0xFF141214))
                        .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .clickable(onClick = onOpenAccounts)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Accounts", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .clickable(onClick = onOpenSettings)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Settings", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // History > horizontal shelf
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.clickable(onClick = onOpenHistory),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("History", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                if (history.isEmpty()) {
                    Text("Videos you watch will appear here.", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(history.take(12), key = { it.id }) { v ->
                            Column(modifier = Modifier.width(156.dp).clickable { onOpenHistoryVideo(v) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9.5f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1A1C22))) {
                                    AsyncImage(model = v.thumbnailUrl, contentDescription = v.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    if (v.durationLabel.isNotBlank()) {
                                        Box(
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.8f)).padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(if (v.isShort) "SHORTS" else v.durationLabel, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Text(v.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(v.channelName, color = Color.White.copy(alpha = 0.56f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Library frosted tile grid (matches Image 2 & 3!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Library", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TubeTileGridCard(tiles = libraryTiles, onTileClick = onOpenLibraryTile)
            }
        }

        // Explore frosted tile grid (matches Image 3!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Explore", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TubeTileGridCard(tiles = exploreTiles, onTileClick = onOpenExploreTile)
            }
        }
    }
}

@Composable
private fun TubeTileGridCard(
    tiles: List<Pair<ImageVector, String>>,
    onTileClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF100F11))
            .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tiles.chunked(4).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (icon, label) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF171618))
                            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                            .clickable { onTileClick(label) }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
                        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TubeSettingsSubPage(
    defaultQuality: String,
    audioOnly: Boolean,
    autoplayNext: Boolean,
    sponsorSkip: Boolean,
    moduleVersion: String,
    moduleSizeLabel: String,
    onCycleQuality: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onToggleSponsorSkip: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearWatchHistory: () -> Unit,
    onExitToKizaku: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF060709)).statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onBack))
                Text("YouTube Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            TubeSettingActionRow("Default playback quality", if (defaultQuality == "Auto") "Auto (Best available)" else "${defaultQuality}p", onCycleQuality)
        }
        item {
            TubeSettingToggleRow("Audio-only background mode", "Play audio streams without video rendering", audioOnly, onToggleAudioOnly)
        }
        item {
            TubeSettingToggleRow("Autoplay next video", "Continue playing related videos automatically", autoplayNext, onToggleAutoplay)
        }
        item {
            TubeSettingToggleRow("Skip sponsor segments", "Automatically skip promos and intros", sponsorSkip, onToggleSponsorSkip)
        }
        item { TubeSettingActionRow("Clear search history", "Remove saved YouTube searches", onClearSearchHistory) }
        item { TubeSettingActionRow("Clear watch history", "Remove local watch history", onClearWatchHistory) }
        item {
            TubeSettingActionRow("Engine module", "v$moduleVersion · $moduleSizeLabel installed", {})
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(TubeRed)
                    .clickable(onClick = onExitToKizaku)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Exit to Kizaku", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun TubeSettingToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF14161B))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = TubeRed)
        )
    }
}

@Composable
private fun TubeSettingActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF14161B))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.5f))
    }
}

@Composable
private fun TubeSimpleListSubPage(
    title: String,
    emptyText: String,
    videos: List<TubeVideo>,
    isLoading: Boolean = false,
    onOpenVideo: (TubeVideo) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF060709)).statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onBack))
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        when {
            isLoading -> item {
                Box(Modifier.fillMaxWidth().padding(64.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TubeRed) }
            }
            videos.isEmpty() -> item {
                Text(emptyText, color = Color.White.copy(alpha = 0.62f), fontSize = 13.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(24.dp))
            }
            else -> items(videos, key = { "sub_${it.id}" }) { v ->
                TubeVideoFeedCard(video = v, onClick = { onOpenVideo(v) })
            }
        }
    }
}

@Composable
private fun TubeSearchView(
    query: String,
    suggestions: List<String>,
    recentSearches: List<String>,
    results: List<TubeVideo>,
    activeFilter: String,
    isSearching: Boolean,
    searchSubmitted: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onOpenMusicMode: () -> Unit,
    onOpenVideo: (TubeVideo) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onBack: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    val filters = remember { listOf("All", "Videos", "Shorts", "Music") }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF000000)).statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF17181C))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(TubeRed),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboard?.hide()
                            onSubmit(query)
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                        decorationBox = { inner ->
                            if (query.isEmpty()) Text("Search for videos", color = Color.White.copy(alpha = 0.48f), fontSize = 15.sp)
                            inner()
                        }
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(Icons.Rounded.Close, "Clear", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp).clickable { onQueryChange("") })
                }
            }
            Icon(Icons.Outlined.MusicNote, "YT Music", tint = Color.White.copy(alpha = 0.86f), modifier = Modifier.size(22.dp).clickable(onClick = onOpenMusicMode))
            Icon(Icons.Outlined.Mic, "Voice", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
            Icon(Icons.Outlined.Tune, "Shorts filter", tint = if (activeFilter == "Shorts") TubeRed else Color.White.copy(alpha = 0.86f), modifier = Modifier.size(22.dp).clickable { onSelectFilter(if (activeFilter == "Shorts") "All" else "Shorts") })
        }

        // Filter chips (All, Videos, Shorts, Music)
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters, key = { it }) { f ->
                val sel = f == activeFilter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) Color.White else Color(0xFF1B1C21))
                        .clickable { onSelectFilter(f) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(f, color = if (sel) Color.Black else Color.White, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        if (isSearching) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TubeRed) }
        } else if (searchSubmitted && results.isNotEmpty()) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(results, key = { it.id }) { v -> TubeVideoFeedCard(video = v, onClick = { onOpenVideo(v) }) }
            }
        } else {
            val listItems = if (query.isNotBlank() && suggestions.isNotEmpty()) suggestions else recentSearches
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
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
                        Icon(if (query.isBlank()) Icons.Outlined.History else Icons.Outlined.Search, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
                        Text(item, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (query.isBlank()) {
                            Icon(Icons.Outlined.Close, "Remove", tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp).clickable { onRemoveRecent(item) })
                        } else {
                            Icon(Icons.Outlined.ArrowOutward, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(18.dp))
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
        contentPadding = PaddingValues(top = 86.dp, start = 16.dp, end = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF15171D))
                    .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    TubeYouTubeLogoMark(modifier = Modifier.size(width = 28.dp, height = 22.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Kizaku YouTube", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("v$moduleVersion · $moduleSizeLabel installed", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onOpenKizakuDownloads).padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text("Kizaku Downloads", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (downloads.isEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Download, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(40.dp))
                    Text("No offline videos yet", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap Download inside any video to save it offline.", color = Color.White.copy(alpha = 0.58f), fontSize = 12.5.sp)
                }
            }
        } else {
            items(downloads, key = { it.video.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF14161B))
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .clickable { onPlayOffline(item) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(model = item.video.thumbnailUrl, contentDescription = item.video.title, contentScale = ContentScale.Crop, modifier = Modifier.width(104.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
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

private fun loadTubeHistory(context: Context, key: String): List<String> =
    context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
        .getString(key, "").orEmpty().split("\n").map { it.trim() }.filter { it.isNotEmpty() }

private fun saveTubeHistory(context: Context, key: String, items: List<String>) {
    context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
        .edit().putString(key, items.joinToString("\n")).apply()
}
