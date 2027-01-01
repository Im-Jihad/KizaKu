// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import com.kestrel.core.designsystem.liquidGlassSurface
import android.content.Context
import android.os.Build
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
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.kestrel.core.designsystem.glassBackdropSource
import com.kestrel.core.designsystem.rememberGlassBackdrop
import com.kestrel.core.preferences.KIZAKU_MODULE_TUBE_ID
import com.kestrel.core.preferences.KizakuModulesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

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
    val glassBackdrop = rememberGlassBackdrop(preBlurred = false)

    LaunchedEffect(Unit) { TubeAuthManager.initialize(context) }
    val account by TubeAuthManager.accountState.collectAsStateWithLifecycle()
    val modulesMap by KizakuModulesStore.modules.collectAsStateWithLifecycle()
    val tubeModule = modulesMap[KIZAKU_MODULE_TUBE_ID]

    var selectedTab by remember { mutableStateOf(TubeTab.HOME) }
    var appMode by remember { mutableStateOf(TubeAppMode.VIDEO) }
    var activeSubPage by remember { mutableStateOf(TubeSubPage.NONE) }
    var showGoogleSignIn by remember { mutableStateOf(false) }

    var topBarVisible by remember { mutableStateOf(true) }
    var bottomBarHidden by remember { mutableStateOf(false) }

    // Home feed + real infinite scroll state
    var activeCategory by remember { mutableStateOf(DefaultTubeCategories[0]) }
    var homeFeedPage by remember { mutableStateOf(TubeFeedPage()) }
    val homeVideos = remember { mutableStateListOf<TubeVideo>() }
    val homeShorts = remember { mutableStateListOf<TubeVideo>() }
    var isHomeLoading by remember { mutableStateOf(true) }
    var isHomeRefreshing by remember { mutableStateOf(false) }
    var isLoadingMoreHome by remember { mutableStateOf(false) }
    var homePageIndex by remember { mutableIntStateOf(1) }

    // Channel page state
    var activeChannelPage by remember { mutableStateOf<TubeChannelPage?>(null) }
    var isChannelLoading by remember { mutableStateOf(false) }
    val syncedSubscriptions = remember { mutableStateListOf<TubeSubscribedChannel>() }

    // Explore / Account lists (watch history & personalization persisted for unsigned users!)
    var explorePageTitle by remember { mutableStateOf("Explore") }
    var exploreVideos by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isExploreLoading by remember { mutableStateOf(false) }
    val syncedHistory = remember { mutableStateListOf<TubeVideo>().apply { addAll(loadSavedTubeVideoList(context, KEY_WATCH_HISTORY_JSON)) } }
    val syncedLiked = remember { mutableStateListOf<TubeVideo>() }
    val syncedWatchLater = remember { mutableStateListOf<TubeVideo>().apply { addAll(loadSavedTubeVideoList(context, KEY_WATCH_LATER_JSON)) } }
    val blockedChannels = remember { mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, KEY_BLOCKED_CHANNELS)) } }
    val notInterestedIds = remember { mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, KEY_NOT_INTERESTED_IDS)) } }
    val pinnedChannels = remember { mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, KEY_PINNED_CHANNELS)) } }
    val seenShortIds = remember { mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, KEY_SEEN_SHORT_IDS)) } }
    var homeRefreshSeed by remember { mutableIntStateOf(0) }
    val shownHomeIds = remember { mutableSetOf<String>() }
    var moreMenuVideo by remember { mutableStateOf<TubeVideo?>(null) }

    // Music Mode (MeeTune self-contained!)
    var activeMusicChip by remember { mutableStateOf(DefaultTubeMusicChips[0]) }
    var musicSongs by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isMusicLoading by remember { mutableStateOf(false) }
    var musicPlayerExpanded by remember { mutableStateOf(false) }
    var musicLyrics by remember { mutableStateOf<List<TubeLyricLine>>(emptyList()) }
    var showMusicLyrics by remember { mutableStateOf(false) }

    // Shorts feed
    var shortsFeed by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var isShortsLoading by remember { mutableStateOf(false) }

    // Search
    var searchQuery by remember { mutableStateOf("") }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var searchFilter by remember { mutableStateOf("All") }
    var isSearching by remember { mutableStateOf(false) }
    var searchSubmitted by remember { mutableStateOf(false) }
    val recentSearches = remember { mutableStateListOf<String>().apply { addAll(loadTubeHistory(context, "tube_recent_searches")) } }

    // Settings & local state
    var autoplayNext by remember { mutableStateOf(true) }
    var sponsorSkipEnabled by remember { mutableStateOf(true) }
    var defaultQuality by remember { mutableStateOf("Auto") }
    var audioOnlyMode by remember { mutableStateOf(false) }
    val likedIds = remember { mutableStateMapOf<String, Boolean>() }
    val dislikedIds = remember { mutableStateMapOf<String, Boolean>() }
    val subscribedChannels = remember { mutableStateMapOf<String, Boolean>() }
    val savedDownloads = remember {
        mutableStateListOf<TubeSavedDownload>().apply {
            addAll(loadSavedTubeDownloads(context))
        }
    }
    var showShortsPackDialog by remember { mutableStateOf(false) }
    var shortsPackProgress by remember { mutableStateOf<TubeShortsPackProgress?>(null) }
    var shortsPackJob by remember { mutableStateOf<Job?>(null) }
    var offlineShortsPagerOpen by remember { mutableStateOf(false) }
    var offlineShortsStartIndex by remember { mutableIntStateOf(0) }
    var isLoadingMoreShorts by remember { mutableStateOf(false) }
    var shortsTopicIndex by remember { mutableIntStateOf(0) }

    // Dedicated ExoPlayer (NO callTimeout client!)
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }

    // Active playback state
    var activeVideo by remember { mutableStateOf<TubeVideo?>(null) }
    var activeQueue by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var activePlayback by remember { mutableStateOf<TubeResolvedPlayback?>(null) }
    var activeRelated by remember { mutableStateOf<List<TubeVideo>>(emptyList()) }
    var activeComments by remember { mutableStateOf<List<TubeCommentItem>>(emptyList()) }
    var activeCommentsToken by remember { mutableStateOf<String?>(null) }
    var activeCommentsTotalLabel by remember { mutableStateOf<String?>(null) }
    var extraAudioTracks by remember { mutableStateOf<List<TubeQualityStream>>(emptyList()) }
    var activeCaptionTracks by remember { mutableStateOf<List<TubeCaptionTrack>>(emptyList()) }
    var selectedCaptionTrack by remember { mutableStateOf<TubeCaptionTrack?>(null) }
    var isLoadingComments by remember { mutableStateOf(false) }
    var isLoadingMoreComments by remember { mutableStateOf(false) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var isPlayerFullscreen by remember { mutableStateOf(false) }
    var isResolvingStream by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var selectedAudioLabel by remember { mutableStateOf("") }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var miniPlaying by remember { mutableStateOf(false) }
    var miniProgress by remember { mutableFloatStateOf(0f) }
    var triedClients by remember { mutableStateOf<Set<String>>(emptySet()) }
    var triedHlsFallbackForId by remember { mutableStateOf<String?>(null) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }
    var commentsJob by remember { mutableStateOf<Job?>(null) }
    var downloadSheetVideo by remember { mutableStateOf<TubeVideo?>(null) }
    var downloadSheetPlayback by remember { mutableStateOf<TubeResolvedPlayback?>(null) }
    var downloadSheetLoading by remember { mutableStateOf(false) }

    fun playStream(
        playback: TubeResolvedPlayback,
        stream: TubeQualityStream,
        audioOverride: TubeQualityStream? = null,
        forceAudioOnly: Boolean = false,
        captionOverride: TubeCaptionTrack? = selectedCaptionTrack
    ) {
        val chosenAudio = audioOverride ?: playback.audioStream
        val effective = if (forceAudioOnly && chosenAudio != null) chosenAudio else stream
        val pairAudio = if (!effective.isMuxed && !effective.isHls && !effective.audioOnly) chosenAudio else null
        selectedQualityLabel = if (effective.audioOnly) "Audio" else effective.qualityLabel
        selectedAudioLabel = chosenAudio?.audioTrackName?.takeIf { it.isNotBlank() }
            ?: chosenAudio?.audioSpecLabel.orEmpty()
        exoPlayer.setMediaSource(createTubeMediaSource(context, effective, pairAudio, captionOverride))
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun fallbackNextClient(video: TubeVideo, forceAudio: Boolean) {
        val currentPb = activePlayback
        val currentHls = currentPb?.hlsUrl
        if (!forceAudio && !currentHls.isNullOrBlank() && triedHlsFallbackForId != video.id) {
            triedHlsFallbackForId = video.id
            val hlsStream = TubeQualityStream(
                qualityLabel = "Auto",
                height = 720,
                url = currentHls,
                mimeType = "application/x-mpegURL",
                userAgent = currentPb.clientUserAgent,
                isHls = true,
                isMuxed = true
            )
            playerError = null
            isResolvingStream = false
            playStream(currentPb, hlsStream, forceAudioOnly = false)
            return
        }
        val nextTried = triedClients + (currentPb?.clientTag?.takeIf { it.isNotBlank() } ?: "IOS_PRODUCER")
        if (nextTried.size >= 6) {
            playerError = "Stream unavailable. Tap Retry."
            isResolvingStream = false
            return
        }
        triedClients = nextTried
        resolveJob?.cancel()
        resolveJob = scope.launch {
            isResolvingStream = true
            val resolved = TubeInnerTubeClient.resolvePlayback(video, skipClientTags = nextTried)
            val chosen = if (forceAudio) resolved?.audioStream ?: resolved?.bestStream else resolved?.bestVideoStream ?: resolved?.bestStream
            if (resolved != null && chosen != null) {
                activePlayback = resolved
                isResolvingStream = false
                playerError = null
                playStream(resolved, chosen, forceAudioOnly = forceAudio)
            } else {
                isResolvingStream = false
                playerError = "Stream unavailable. Tap Retry."
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { miniPlaying = isPlaying }
            override fun onPlayerError(error: PlaybackException) {
                val vid = activeVideo ?: return
                fallbackNextClient(vid, audioOnlyMode || musicPlayerExpanded)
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
            delay(400L)
        }
    }

    fun syncAccountData() {
        if (!TubeAuthManager.isSignedIn) return
        scope.launch {
            TubeInnerTubeClient.syncAccountProfile()?.let { info ->
                TubeAuthManager.updateProfile(context, info.displayName, info.handle, info.avatarUrl)
            }
            launch {
                val subs = TubeInnerTubeClient.fetchSubscribedChannels()
                if (subs.isNotEmpty()) { syncedSubscriptions.clear(); syncedSubscriptions.addAll(subs) }
            }
            launch {
                val hist = TubeInnerTubeClient.fetchAccountBrowseVideos("FEhistory")
                if (hist.isNotEmpty()) { syncedHistory.clear(); syncedHistory.addAll(hist) }
            }
            launch {
                val likes = TubeInnerTubeClient.fetchAccountBrowseVideos("VLLL")
                if (likes.isNotEmpty()) { syncedLiked.clear(); syncedLiked.addAll(likes) }
            }
            launch {
                val wl = TubeInnerTubeClient.fetchAccountBrowseVideos("VLWL")
                if (wl.isNotEmpty()) { syncedWatchLater.clear(); syncedWatchLater.addAll(wl) }
            }
        }
    }

    LaunchedEffect(account.isSignedIn) {
        if (account.isSignedIn) syncAccountData()
    }

    fun loadCommentsFor(videoId: String, token: String? = null) {
        commentsJob?.cancel()
        isLoadingComments = true
        isLoadingMoreComments = false
        activeCommentsToken = null
        commentsJob = scope.launch {
            val page = TubeInnerTubeClient.fetchCommentsPage(videoId, token)
            if (activeVideo?.id == videoId) {
                activeComments = page.items
                activeCommentsToken = page.continuationToken
                activeCommentsTotalLabel = page.totalCountLabel
            }
            isLoadingComments = false
        }
    }

    fun loadMoreComments() {
        val vid = activeVideo?.id ?: return
        val tok = activeCommentsToken ?: return
        if (isLoadingMoreComments || isLoadingComments) return
        isLoadingMoreComments = true
        scope.launch {
            val page = TubeInnerTubeClient.fetchCommentsPage(vid, tok)
            if (activeVideo?.id == vid) {
                val existing = activeComments.mapTo(HashSet()) { it.author + "|" + it.text.take(64) }
                val fresh = page.items.filter { existing.add(it.author + "|" + it.text.take(64)) }
                activeComments = activeComments + fresh
                activeCommentsToken = page.continuationToken
                if (!page.totalCountLabel.isNullOrBlank()) activeCommentsTotalLabel = page.totalCountLabel
            }
            isLoadingMoreComments = false
        }
    }

    fun openVideo(video: TubeVideo, queue: List<TubeVideo>, expand: Boolean = true, forceAudio: Boolean = audioOnlyMode, asMusic: Boolean = false) {
        resolveJob?.cancel()
        commentsJob?.cancel()
        triedClients = emptySet()
        triedHlsFallbackForId = null
        activeVideo = video
        activeQueue = queue
        activePlayback = null
        activeRelated = emptyList()
        activeComments = emptyList()
        activeCommentsToken = null
        activeCommentsTotalLabel = null
        extraAudioTracks = emptyList()
        activeCaptionTracks = emptyList()
        selectedCaptionTrack = null
        isLoadingMoreComments = false
        musicLyrics = emptyList()
        playerError = null
        isResolvingStream = true
        if (asMusic) {
            musicPlayerExpanded = true
            isPlayerExpanded = false
        } else {
            isPlayerExpanded = expand
            musicPlayerExpanded = false
        }
        isPlayerFullscreen = false
        syncedHistory.removeAll { it.id == video.id }
        syncedHistory.add(0, video)
        if (syncedHistory.size > 60) syncedHistory.removeAt(syncedHistory.lastIndex)
        saveSavedTubeVideoList(context, KEY_WATCH_HISTORY_JSON, syncedHistory.toList())

        val offline = savedDownloads.firstOrNull { it.video.id == video.id && File(it.localPath).exists() }
        if (offline != null) {
            isResolvingStream = false
            selectedQualityLabel = offline.qualityLabel
            val local = TubeQualityStream(qualityLabel = offline.qualityLabel, height = 720, url = File(offline.localPath).toURI().toString(), mimeType = "video/mp4", userAgent = "KizakuTube/1.0", isMuxed = true)
            exoPlayer.setMediaSource(createTubeMediaSource(context, local, null))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            return
        }

        resolveJob = scope.launch {
            val resolved = TubeInnerTubeClient.resolvePlayback(video)
            val chosen = when {
                resolved == null -> null
                (forceAudio || asMusic) && resolved.audioStream != null -> resolved.audioStream
                else -> resolved.pickVideoStream(defaultQuality) ?: resolved.bestStream
            }
            if (resolved == null || chosen == null) {
                isResolvingStream = false
                playerError = "Stream unavailable. Tap Retry."
                return@launch
            }
            activePlayback = resolved
            isResolvingStream = false
            playStream(resolved, chosen, forceAudioOnly = forceAudio || asMusic)

            launch {
                val (related, pair) = TubeInnerTubeClient.fetchRelatedAndCommentsToken(video.id)
                activeRelated = related
                if (pair.first != null) {
                    activePlayback = activePlayback?.copy(commentsContinuation = pair.first, createCommentParams = pair.second)
                    loadCommentsFor(video.id, pair.first)
                }
            }
            launch {
                val (dubAudios, caps) = TubeInnerTubeClient.fetchAudioTracksAndCaptions(video)
                if (activeVideo?.id == video.id) {
                    extraAudioTracks = dubAudios
                    activeCaptionTracks = caps
                }
            }
            if (asMusic) {
                launch {
                    musicLyrics = TubeInnerTubeClient.fetchSyncedLyrics(video.title, video.channelName)
                }
            }
        }
    }

    fun openChannel(channelId: String, name: String, avatar: String?) {
        isPlayerExpanded = false
        musicPlayerExpanded = false
        activeSubPage = TubeSubPage.CHANNEL
        isChannelLoading = true
        activeChannelPage = TubeChannelPage(channelId, name, avatarUrl = avatar)
        scope.launch {
            activeChannelPage = TubeInnerTubeClient.fetchChannelPage(channelId, name, avatar)
            isChannelLoading = false
        }
    }

    fun openDownloadSheet(vid: TubeVideo, pb: TubeResolvedPlayback? = null) {
        downloadSheetVideo = vid
        if (pb != null && pb.videoId == vid.id) {
            downloadSheetPlayback = pb
            downloadSheetLoading = false
        } else {
            downloadSheetPlayback = null
            downloadSheetLoading = true
            scope.launch {
                val resolved = TubeInnerTubeClient.resolvePlayback(vid)
                if (downloadSheetVideo?.id == vid.id) {
                    downloadSheetPlayback = resolved
                    downloadSheetLoading = false
                }
            }
        }
    }

    fun downloadSelectedStream(
        vid: TubeVideo,
        pb: TubeResolvedPlayback?,
        target: TubeQualityStream,
        isAudioOnly: Boolean
    ) {
        downloadSheetVideo = null
        scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                val label = if (isAudioOnly) target.audioSpecLabel.ifBlank { target.qualityLabel } else target.qualityLabel
                Toast.makeText(context, "Downloading ${vid.title.take(24)} ($label)…", Toast.LENGTH_SHORT).show()
            }
            runCatching {
                val dir = File(context.filesDir, "kizaku_tube_downloads").apply { mkdirs() }
                val safeTag = if (isAudioOnly) "aud_${target.itag}" else "vid_${target.itag}"
                val outExt = when {
                    isAudioOnly && target.isOpus -> "webm"
                    isAudioOnly -> "m4a"
                    !target.isMp4 -> "webm"
                    else -> "mp4"
                }
                val finalFile = File(dir, "${vid.id}_$safeTag.$outExt")

                suspend fun downloadWithFreshRetry(
                    initialTarget: TubeQualityStream,
                    dest: File,
                    audioFlag: Boolean
                ): Long {
                    return try {
                        TubeInnerTubeClient.downloadStreamChunked(
                            url = initialTarget.url,
                            userAgent = initialTarget.userAgent,
                            contentLengthHint = initialTarget.contentLength,
                            dest = dest,
                            isAudio = audioFlag
                        )
                    } catch (err: Throwable) {
                        if (err.message?.contains("403") != true) throw err
                        val refreshed = TubeInnerTubeClient.resolvePlayback(vid) ?: throw err
                        val freshStream = if (audioFlag) {
                            refreshed.audioStreams.firstOrNull { it.itag == initialTarget.itag } ?: refreshed.audioStream
                        } else {
                            (refreshed.muxedStreams + refreshed.adaptiveVideoStreams)
                                .firstOrNull { it.height == initialTarget.height && it.isMuxed == initialTarget.isMuxed }
                                ?: refreshed.pickVideoStream("${initialTarget.height}p")
                        } ?: throw err
                        TubeInnerTubeClient.downloadStreamChunked(
                            url = freshStream.url,
                            userAgent = freshStream.userAgent,
                            contentLengthHint = freshStream.contentLength,
                            dest = dest,
                            isAudio = audioFlag
                        )
                    }
                }

                if (isAudioOnly || target.isMuxed) {
                    downloadWithFreshRetry(target, finalFile, isAudioOnly)
                } else {
                    val matchedAudio = pb?.audioStreams?.firstOrNull { a ->
                        if (target.isMp4) a.mimeType.contains("mp4a", true) else a.isOpus
                    } ?: pb?.audioStream
                    val tmpVid = File(dir, ".tmp_${vid.id}_v_${target.itag}.$outExt")
                    downloadWithFreshRetry(target, tmpVid, false)
                    if (matchedAudio != null) {
                        val tmpAud = File(dir, ".tmp_${vid.id}_a_${matchedAudio.itag}.${if (matchedAudio.isOpus) "webm" else "m4a"}")
                        downloadWithFreshRetry(matchedAudio, tmpAud, true)
                        val muxedOk = muxMp4VideoAndAudio(tmpVid, tmpAud, finalFile)
                        if (muxedOk && finalFile.length() > 0L) {
                            runCatching { tmpVid.delete() }
                            runCatching { tmpAud.delete() }
                        } else {
                            runCatching { tmpAud.delete() }
                            runCatching { if (finalFile.exists()) finalFile.delete() }
                            tmpVid.renameTo(finalFile)
                        }
                    } else {
                        runCatching { if (finalFile.exists()) finalFile.delete() }
                        tmpVid.renameTo(finalFile)
                    }
                }
                val displayLabel = if (isAudioOnly) "Audio · ${target.audioSpecLabel.ifBlank { target.qualityLabel }}" else target.qualityLabel
                withContext(Dispatchers.Main) {
                    savedDownloads.removeAll { it.video.id == vid.id && it.qualityLabel == displayLabel }
                    savedDownloads.add(0, TubeSavedDownload(vid, finalFile.absolutePath, finalFile.length(), displayLabel, System.currentTimeMillis()))
                    saveSavedTubeDownloads(context, savedDownloads.toList())
                    Toast.makeText(context, "Saved $displayLabel (${KizakuModulesStore.formatBytes(finalFile.length())})", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Download failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startShortsPackDownload(targetCount: Int, qualityPref: String) {
        shortsPackJob?.cancel()
        showShortsPackDialog = true
        shortsPackProgress = TubeShortsPackProgress(
            targetCount = targetCount,
            isRunning = true,
            statusLabel = "Collecting $targetCount Shorts…"
        )
        shortsPackJob = scope.launch(Dispatchers.IO) {
            val dir = File(context.filesDir, "kizaku_tube_downloads").apply { mkdirs() }
            val existingIds = withContext(Dispatchers.Main) {
                savedDownloads.filter { it.video.isShort && File(it.localPath).exists() }.map { it.video.id }.toSet()
            }
            val found = TubeInnerTubeClient.fetchShortsBatch(
                targetCount = targetCount,
                excludeIds = existingIds
            ) { count ->
                shortsPackProgress = shortsPackProgress?.copy(statusLabel = "Found $count / $targetCount Shorts…")
            }.ifEmpty {
                TubeInnerTubeClient.fetchShortsBatch(targetCount)
            }
            val actualTarget = found.size.coerceAtMost(targetCount)
            if (actualTarget == 0) {
                withContext(Dispatchers.Main) {
                    shortsPackProgress = null
                    Toast.makeText(context, "Could not fetch Shorts list right now", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            shortsPackProgress = TubeShortsPackProgress(
                targetCount = actualTarget,
                isRunning = true,
                statusLabel = "Downloading $actualTarget Shorts ($qualityPref)…"
            )
            var done = 0
            var failed = 0
            var bytesTotal = 0L
            val sem = Semaphore(2)
            val lock = Any()
            val wantedHeight = qualityPref.filter { it.isDigit() }.toIntOrNull() ?: 480
            val audioOnlyPack = qualityPref.equals("Audio", ignoreCase = true)

            coroutineScope {
                found.take(actualTarget).map { shortItem ->
                    async {
                        sem.withPermit {
                            val saved = runCatching {
                                val resolved = TubeInnerTubeClient.resolvePlayback(shortItem) ?: error("Unavailable")
                                val enrichedVideo = shortItem.copy(
                                    title = resolved.title.ifBlank { shortItem.title },
                                    channelName = resolved.channelName.ifBlank { shortItem.channelName },
                                    channelId = resolved.channelId.ifBlank { shortItem.channelId },
                                    viewCountLabel = resolved.viewCountLabel.ifBlank { shortItem.viewCountLabel },
                                    isShort = true
                                )
                                if (audioOnlyPack) {
                                    val aud = resolved.audioStream ?: error("No audio")
                                    val outExt = if (aud.isOpus) "webm" else "m4a"
                                    val outFile = File(dir, "${enrichedVideo.id}_short_aud_${aud.itag}.$outExt")
                                    TubeInnerTubeClient.downloadStreamChunked(aud.url, aud.userAgent, aud.contentLength, outFile, isAudio = true)
                                    TubeSavedDownload(enrichedVideo, outFile.absolutePath, outFile.length(), "Audio · Short", System.currentTimeMillis())
                                } else {
                                    val candidates = (resolved.muxedStreams + resolved.adaptiveVideoStreams)
                                        .filter { !it.isHls && it.isMp4 }
                                        .sortedWith(
                                            compareBy<TubeQualityStream> { abs(it.height - wantedHeight) }
                                                .thenByDescending { it.isAvc1 }
                                                .thenByDescending { it.isMuxed }
                                        )
                                    val vidStream = candidates.firstOrNull()
                                        ?: resolved.muxedStreams.firstOrNull()
                                        ?: resolved.adaptiveVideoStreams.firstOrNull { !it.isHls }
                                        ?: error("No stream")
                                    val outExt = if (vidStream.isMp4) "mp4" else "webm"
                                    val finalFile = File(dir, "${enrichedVideo.id}_short_${vidStream.height}p.$outExt")
                                    if (vidStream.isMuxed) {
                                        TubeInnerTubeClient.downloadStreamChunked(vidStream.url, vidStream.userAgent, vidStream.contentLength, finalFile, isAudio = false)
                                    } else {
                                        val aud = resolved.audioStreams.firstOrNull { a ->
                                            if (vidStream.isMp4) a.mimeType.contains("mp4a", true) else a.isOpus
                                        } ?: resolved.audioStream
                                        val tmpV = File(dir, ".tmp_${enrichedVideo.id}_sv.$outExt")
                                        TubeInnerTubeClient.downloadStreamChunked(vidStream.url, vidStream.userAgent, vidStream.contentLength, tmpV, isAudio = false)
                                        if (aud != null) {
                                            val tmpA = File(dir, ".tmp_${enrichedVideo.id}_sa.${if (aud.isOpus) "webm" else "m4a"}")
                                            TubeInnerTubeClient.downloadStreamChunked(aud.url, aud.userAgent, aud.contentLength, tmpA, isAudio = true)
                                            val ok = muxMp4VideoAndAudio(tmpV, tmpA, finalFile)
                                            if (ok && finalFile.length() > 0L) {
                                                runCatching { tmpV.delete() }
                                                runCatching { tmpA.delete() }
                                            } else {
                                                runCatching { tmpA.delete() }
                                                runCatching { if (finalFile.exists()) finalFile.delete() }
                                                tmpV.renameTo(finalFile)
                                            }
                                        } else {
                                            runCatching { if (finalFile.exists()) finalFile.delete() }
                                            tmpV.renameTo(finalFile)
                                        }
                                    }
                                    TubeSavedDownload(enrichedVideo, finalFile.absolutePath, finalFile.length(), "${vidStream.height}p · Short", System.currentTimeMillis())
                                }
                            }.getOrNull()

                            if (saved != null && File(saved.localPath).exists() && saved.sizeBytes > 0L) {
                                val (curDone, curFailed, curBytes) = synchronized(lock) {
                                    done++
                                    bytesTotal += saved.sizeBytes
                                    Triple(done, failed, bytesTotal)
                                }
                                withContext(Dispatchers.Main) {
                                    savedDownloads.removeAll { it.video.id == saved.video.id && it.qualityLabel == saved.qualityLabel }
                                    savedDownloads.add(0, saved)
                                    saveSavedTubeDownloads(context, savedDownloads.toList())
                                    shortsPackProgress = TubeShortsPackProgress(
                                        targetCount = actualTarget,
                                        completedCount = curDone,
                                        failedCount = curFailed,
                                        totalBytes = curBytes,
                                        currentTitle = saved.video.title,
                                        isRunning = true,
                                        statusLabel = "Saved $curDone / $actualTarget"
                                    )
                                }
                            } else {
                                val (curDone, curFailed, curBytes) = synchronized(lock) {
                                    failed++
                                    Triple(done, failed, bytesTotal)
                                }
                                withContext(Dispatchers.Main) {
                                    shortsPackProgress = shortsPackProgress?.copy(
                                        completedCount = curDone,
                                        failedCount = curFailed,
                                        totalBytes = curBytes
                                    )
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
            withContext(Dispatchers.Main) {
                shortsPackProgress = shortsPackProgress?.copy(isRunning = false, statusLabel = "Done! Saved $done Shorts.")
                Toast.makeText(context, "Saved $done offline Shorts!", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun downloadVideoOffline(vid: TubeVideo, pb: TubeResolvedPlayback? = activePlayback) {
        openDownloadSheet(vid, pb)
    }

    fun extractPersonalKeywords(): List<String> {
        val stopWords = setOf("official", "video", "audio", "lyrics", "full", "hd", "4k", "song", "the", "and", "for", "with", "you", "this", "that", "from", "shorts", "new")
        val out = LinkedHashSet<String>()
        syncedHistory.take(8).forEach { v ->
            val words = v.title.replace(Regex("[^A-Za-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 3 && it.lowercase() !in stopWords }
                .take(3)
                .joinToString(" ")
            if (words.isNotBlank()) out.add(words)
            if (v.channelName.isNotBlank() && !v.channelName.equals("YouTube", true) && !v.channelName.equals("Shorts", true)) {
                out.add(v.channelName)
            }
        }
        return out.toList().take(6)
    }

    fun loadHomeInitial(chip: TubeCategoryChip, refresh: Boolean = false) {
        if (refresh) {
            isHomeRefreshing = true
            homeRefreshSeed++
        } else {
            isHomeLoading = homeVideos.isEmpty()
        }
        homePageIndex = 1
        scope.launch {
            val blockedSet = blockedChannels.map { it.lowercase() }.toSet()
            val hiddenSet = notInterestedIds.toSet()
            val excludeSet = if (refresh) (shownHomeIds + hiddenSet) else hiddenSet
            val personal = if (!TubeAuthManager.isSignedIn) extractPersonalKeywords() else emptyList()
            val page = TubeInnerTubeClient.fetchHomeFeed(
                category = chip,
                refreshSeed = homeRefreshSeed,
                personalKeywords = personal,
                excludeIds = excludeSet
            )
            val filteredVideos = page.videos.filter {
                it.id !in hiddenSet && it.channelName.lowercase() !in blockedSet
            }
            val filteredShorts = page.shorts.filter {
                it.id !in hiddenSet && it.channelName.lowercase() !in blockedSet
            }
            homeFeedPage = page
            homeVideos.clear(); homeVideos.addAll(filteredVideos)
            homeShorts.clear(); homeShorts.addAll(filteredShorts)
            if (refresh) shownHomeIds.clear()
            filteredVideos.forEach { shownHomeIds.add(it.id) }
            if (shownHomeIds.size > 200) shownHomeIds.clear()
            isHomeLoading = false
            isHomeRefreshing = false
        }
    }

    fun loadHomeMore() {
        if (isLoadingMoreHome || isHomeLoading) return
        isLoadingMoreHome = true
        scope.launch {
            val next = TubeInnerTubeClient.loadMoreFeed(activeCategory, homeFeedPage, homePageIndex)
            homePageIndex++
            homeFeedPage = next
            val blockedSet = blockedChannels.map { it.lowercase() }.toSet()
            val hiddenSet = notInterestedIds.toSet()
            val existing = homeVideos.map { it.id }.toSet()
            val newVids = next.videos.filter {
                it.id !in existing && it.id !in hiddenSet && it.channelName.lowercase() !in blockedSet
            }
            homeVideos.addAll(newVids)
            newVids.forEach { shownHomeIds.add(it.id) }
            val existingShorts = homeShorts.map { it.id }.toSet()
            homeShorts.addAll(next.shorts.filter { it.id !in existingShorts && it.id !in hiddenSet })
            isLoadingMoreHome = false
        }
    }

    LaunchedEffect(activeCategory.id, account.isSignedIn) { loadHomeInitial(activeCategory) }

    LaunchedEffect(appMode, activeMusicChip.id) {
        if (appMode == TubeAppMode.MUSIC) {
            isMusicLoading = true
            musicSongs = TubeInnerTubeClient.fetchMusicFeed(activeMusicChip)
            isMusicLoading = false
        }
    }

    LaunchedEffect(selectedTab) {
        activeSubPage = TubeSubPage.NONE
        bottomBarHidden = false
        topBarVisible = true
        if (selectedTab == TubeTab.SHORTS && shortsFeed.isEmpty()) {
            isShortsLoading = true
            val topics = listOf("viral shorts trending #shorts", "funny clips #shorts", "anime edits #shorts", "amazing facts #shorts", "sports highlights #shorts", "music clips #shorts")
            val topic = topics[shortsTopicIndex % topics.size]
            shortsTopicIndex++
            val fetched = TubeInnerTubeClient.fetchShortsFeed(topic, excludeIds = seenShortIds.toSet())
            val fromHome = homeShorts.filter { it.id !in seenShortIds }
            shortsFeed = (fetched + fromHome).distinctBy { it.id }
            isShortsLoading = false
        }
        if (selectedTab == TubeTab.SHORTS && exoPlayer.isPlaying && !isPlayerExpanded) exoPlayer.pause()
    }

    LaunchedEffect(searchQuery, searchSubmitted) {
        if (selectedTab == TubeTab.SEARCH && searchQuery.isNotBlank() && !searchSubmitted) {
            delay(220L)
            searchSuggestions = TubeInnerTubeClient.fetchSuggestions(searchQuery)
        } else if (searchQuery.isBlank()) searchSuggestions = emptyList()
    }

    fun submitSearch(q: String) {
        val clean = q.trim()
        if (clean.isEmpty()) return
        searchQuery = clean; searchSubmitted = true; searchSuggestions = emptyList(); isSearching = true
        recentSearches.remove(clean); recentSearches.add(0, clean)
        if (recentSearches.size > 12) recentSearches.removeAt(recentSearches.lastIndex)
        saveTubeHistory(context, "tube_recent_searches", recentSearches.toList())
        scope.launch {
            val effectiveQuery = if (searchFilter == "Music") "$clean official audio" else clean
            val page = TubeInnerTubeClient.searchVideos(effectiveQuery, shortsOnly = searchFilter == "Shorts")
            searchResults = page.videos + page.shorts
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
                    if (travelled < -32f) {
                        topBarVisible = false
                        if (selectedTab == TubeTab.HOME) bottomBarHidden = true
                    } else if (travelled > 20f) {
                        topBarVisible = true
                        bottomBarHidden = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    BackHandler(enabled = !isPlayerExpanded && !musicPlayerExpanded && !showGoogleSignIn) {
        when {
            activeSubPage != TubeSubPage.NONE -> activeSubPage = TubeSubPage.NONE
            appMode == TubeAppMode.MUSIC -> appMode = TubeAppMode.VIDEO
            selectedTab != TubeTab.HOME -> selectedTab = TubeTab.HOME
            else -> onExitToKizaku()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF060709)).nestedScroll(scrollHideConnection)) {
        if (activeSubPage != TubeSubPage.NONE || selectedTab == TubeTab.YOU || selectedTab == TubeTab.DOWNLOADS) {
            AsyncImage(model = homeVideos.firstOrNull()?.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(64.dp))
            Box(Modifier.fillMaxSize().background(Color(0xB3060709)))
        }
        // Real backdrop capture source for Android 12+ frosted glass bars!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(
                    backdrop = glassBackdrop,
                    enabled = !isPlayerExpanded && !musicPlayerExpanded && !showGoogleSignIn && selectedTab != TubeTab.SHORTS,
                    bottomStripDp = 98.dp
                )
        ) {
            if (appMode == TubeAppMode.MUSIC) {
                TubeMeeTuneMusicHomeView(
                    chips = DefaultTubeMusicChips,
                    activeChip = activeMusicChip,
                    songs = musicSongs,
                    isLoading = isMusicLoading,
                    onSelectChip = { activeMusicChip = it },
                    onPlaySong = { s -> openVideo(s, musicSongs, expand = false, forceAudio = true, asMusic = true) },
                    onOpenArtist = { id, name, av -> openChannel(id, name, av) },
                    onBackToVideo = { appMode = TubeAppMode.VIDEO }
                )
            } else if (activeSubPage != TubeSubPage.NONE) {
                when (activeSubPage) {
                    TubeSubPage.CHANNEL -> {
                        val ch = activeChannelPage
                        TubeChannelPageView(
                            channel = ch,
                            isLoading = isChannelLoading,
                            isSubscribed = ch != null && (subscribedChannels[ch.channelId] == true || ch.isSubscribed),
                            onToggleSubscribe = {
                                val target = ch ?: return@TubeChannelPageView
                                val next = subscribedChannels[target.channelId] != true
                                subscribedChannels[target.channelId] = next
                                if (TubeAuthManager.isSignedIn && target.channelId.isNotBlank()) {
                                    scope.launch { TubeInnerTubeClient.setSubscriptionState(target.channelId, next) }
                                }
                                Toast.makeText(context, if (next) "Subscribed to ${target.name}" else "Unsubscribed", Toast.LENGTH_SHORT).show()
                            },
                            onOpenVideo = { v -> openVideo(v, ch?.videos.orEmpty()) },
                            onBack = { activeSubPage = TubeSubPage.NONE }
                        )
                    }
                    TubeSubPage.SETTINGS -> TubeSettingsSubPage(
                        account = account,
                        defaultQuality = defaultQuality,
                        audioOnly = audioOnlyMode,
                        autoplayNext = autoplayNext,
                        sponsorSkip = sponsorSkipEnabled,
                        moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                        moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                        onOpenSignIn = { showGoogleSignIn = true },
                        onSignOut = {
                            TubeAuthManager.signOut(context)
                            syncedSubscriptions.clear(); syncedLiked.clear(); syncedWatchLater.clear()
                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                        },
                        onCycleQuality = {
                            val opts = listOf("Auto", "1080", "720", "480", "360")
                            defaultQuality = opts[(opts.indexOf(defaultQuality) + 1) % opts.size]
                        },
                        onToggleAudioOnly = { audioOnlyMode = !audioOnlyMode },
                        onToggleAutoplay = { autoplayNext = !autoplayNext },
                        onToggleSponsorSkip = { sponsorSkipEnabled = !sponsorSkipEnabled },
                        onClearSearchHistory = { recentSearches.clear(); saveTubeHistory(context, "tube_recent_searches", emptyList()); Toast.makeText(context, "Search history cleared", Toast.LENGTH_SHORT).show() },
                        onClearWatchHistory = {
                            syncedHistory.clear()
                            saveSavedTubeVideoList(context, KEY_WATCH_HISTORY_JSON, emptyList())
                            Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
                        },
                        onExitToKizaku = onExitToKizaku,
                        onBack = { activeSubPage = TubeSubPage.NONE }
                    )
                    TubeSubPage.ACCOUNTS -> TubeAccountsSubPage(
                        account = account,
                        onSignIn = { showGoogleSignIn = true },
                        onSignOut = {
                            TubeAuthManager.signOut(context)
                            syncedSubscriptions.clear(); syncedLiked.clear(); syncedWatchLater.clear()
                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                        },
                        onSyncNow = { syncAccountData(); Toast.makeText(context, "Syncing YouTube account…", Toast.LENGTH_SHORT).show() },
                        onBack = { activeSubPage = TubeSubPage.NONE }
                    )
                    TubeSubPage.SUBSCRIPTIONS -> TubeSubscriptionsSubPage(
                        channels = syncedSubscriptions,
                        isSignedIn = account.isSignedIn,
                        onSignIn = { showGoogleSignIn = true },
                        onOpenChannel = { ch -> openChannel(ch.channelId, ch.name, ch.avatarUrl) },
                        onBack = { activeSubPage = TubeSubPage.NONE }
                    )
                    TubeSubPage.HISTORY -> TubeSimpleListSubPage("Watch history", if (account.isSignedIn) "No history synced yet." else "Sign in in You tab to sync real YouTube watch history.", syncedHistory, onOpenVideo = { openVideo(it, syncedHistory) }, onOpenChannel = { id, n, a -> openChannel(id, n, a) }, onBack = { activeSubPage = TubeSubPage.NONE })
                    TubeSubPage.WATCH_LATER -> TubeSimpleListSubPage("Watch later", "Save videos to Watch later from any player or Short.", syncedWatchLater, onOpenVideo = { openVideo(it, syncedWatchLater) }, onOpenChannel = { id, n, a -> openChannel(id, n, a) }, onBack = { activeSubPage = TubeSubPage.NONE })
                    TubeSubPage.LIKED -> TubeSimpleListSubPage("Liked videos", "Tap Like on any video to sync here.", syncedLiked, onOpenVideo = { openVideo(it, syncedLiked) }, onOpenChannel = { id, n, a -> openChannel(id, n, a) }, onBack = { activeSubPage = TubeSubPage.NONE })
                    TubeSubPage.PLAYLISTS -> TubeSimpleListSubPage("Playlists", "Liked (${syncedLiked.size}) and Watch later (${syncedWatchLater.size}) are ready.", (syncedLiked + syncedWatchLater).distinctBy { it.id }, onOpenVideo = { openVideo(it, syncedLiked + syncedWatchLater) }, onOpenChannel = { id, n, a -> openChannel(id, n, a) }, onBack = { activeSubPage = TubeSubPage.NONE })
                    TubeSubPage.EXPLORE_FEED -> TubeSimpleListSubPage(explorePageTitle, "No videos loaded.", exploreVideos, isExploreLoading, onOpenVideo = { openVideo(it, exploreVideos) }, onOpenChannel = { id, n, a -> openChannel(id, n, a) }, onBack = { activeSubPage = TubeSubPage.NONE })
                    TubeSubPage.NONE -> Unit
                }
            } else {
                when (selectedTab) {
                    TubeTab.HOME -> TubeHomeFeedView(
                        videos = homeVideos,
                        shorts = homeShorts,
                        isLoading = isHomeLoading,
                        isRefreshing = isHomeRefreshing,
                        isLoadingMore = isLoadingMoreHome,
                        activeCategory = activeCategory,
                        onSelectCategory = { activeCategory = it },
                        onRefresh = { loadHomeInitial(activeCategory, refresh = true) },
                        onLoadMore = { loadHomeMore() },
                        onOpenVideo = { v -> openVideo(v, homeVideos) },
                        onOpenShort = { s ->
                            // Open as a FULL-SCREEN vertical Short (NOT a 16:9 long video!)
                            val rest = (homeShorts + shortsFeed).filter { it.id != s.id }.distinctBy { it.id }
                            shortsFeed = listOf(s.copy(isShort = true)) + rest
                            selectedTab = TubeTab.SHORTS
                        },
                        onOpenChannel = { id, name, av -> openChannel(id, name, av) },
                        onOpenMoreMenu = { v -> moreMenuVideo = v },
                        onOpenShortsTab = { selectedTab = TubeTab.SHORTS }
                    )
                    TubeTab.SHORTS -> TubeShortsPagerView(
                        shorts = shortsFeed,
                        offlineDownloads = savedDownloads,
                        isLoading = isShortsLoading,
                        likedIds = likedIds,
                        subscribedChannels = subscribedChannels,
                        savedIds = syncedWatchLater.map { it.id }.toSet(),
                        isSignedIn = account.isSignedIn,
                        onToggleLike = { s ->
                            val next = likedIds[s.id] != true
                            likedIds[s.id] = next
                            if (next) { if (syncedLiked.none { it.id == s.id }) syncedLiked.add(0, s) } else syncedLiked.removeAll { it.id == s.id }
                            if (TubeAuthManager.isSignedIn) scope.launch { TubeInnerTubeClient.setVideoLikeState(s.id, if (next) "LIKE" else "NONE") }
                        },
                        onToggleSave = { s ->
                            if (syncedWatchLater.any { it.id == s.id }) syncedWatchLater.removeAll { it.id == s.id }
                            else { syncedWatchLater.add(0, s); Toast.makeText(context, "Saved to Watch later", Toast.LENGTH_SHORT).show() }
                            saveSavedTubeVideoList(context, KEY_WATCH_LATER_JSON, syncedWatchLater.toList())
                        },
                        onMarkShortSeen = { id ->
                            if (id !in seenShortIds) {
                                seenShortIds.add(0, id)
                                if (seenShortIds.size > 400) seenShortIds.removeAt(seenShortIds.lastIndex)
                                saveTubeHistory(context, KEY_SEEN_SHORT_IDS, seenShortIds.toList())
                            }
                            val foundShort = shortsFeed.firstOrNull { it.id == id }
                            if (foundShort != null) {
                                syncedHistory.removeAll { it.id == id }
                                syncedHistory.add(0, foundShort.copy(isShort = true))
                                if (syncedHistory.size > 60) syncedHistory.removeAt(syncedHistory.lastIndex)
                                saveSavedTubeVideoList(context, KEY_WATCH_HISTORY_JSON, syncedHistory.toList())
                            }
                        },
                        onToggleSubscribe = { chId, chName ->
                            val key = chId.ifBlank { chName }
                            val next = subscribedChannels[key] != true
                            subscribedChannels[key] = next
                            if (TubeAuthManager.isSignedIn && chId.isNotBlank()) scope.launch { TubeInnerTubeClient.setSubscriptionState(chId, next) }
                        },
                        onOpenChannel = { id, name, av -> openChannel(id, name, av) },
                        onDownloadShort = { s -> downloadVideoOffline(s, null) },
                        onOpenPackDownload = { showShortsPackDialog = true },
                        onLoadMoreShorts = {
                            if (!isLoadingMoreShorts) {
                                isLoadingMoreShorts = true
                                scope.launch {
                                    val topics = listOf("trending #shorts", "funny #shorts", "anime edits #shorts", "sports #shorts", "music #shorts", "gaming #shorts")
                                    val extra = TubeInnerTubeClient.fetchShortsFeed(
                                        topic = topics[shortsTopicIndex % topics.size],
                                        excludeIds = seenShortIds.toSet()
                                    )
                                    shortsTopicIndex++
                                    val seen = shortsFeed.mapTo(HashSet()) { it.id }
                                    shortsFeed = shortsFeed + extra.filter { seen.add(it.id) }
                                    isLoadingMoreShorts = false
                                }
                            }
                        },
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
                        onQueryChange = { searchQuery = it; searchSubmitted = false },
                        onSubmit = { submitSearch(it) },
                        onSelectFilter = { f -> searchFilter = f; if (searchQuery.isNotBlank() && searchSubmitted) submitSearch(searchQuery) },
                        onOpenMusicMode = { appMode = TubeAppMode.MUSIC },
                        onOpenVideo = { v -> openVideo(v, searchResults) },
                        onOpenChannel = { id, name, av -> openChannel(id, name, av) },
                        onRemoveRecent = { recentSearches.remove(it); saveTubeHistory(context, "tube_recent_searches", recentSearches.toList()) },
                        onBack = { selectedTab = TubeTab.HOME }
                    )
                    TubeTab.DOWNLOADS -> TubeDownloadsView(
                        downloads = savedDownloads,
                        packProgress = shortsPackProgress,
                        moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                        moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                        onPlayOffline = { item ->
                            if (item.video.isShort || item.qualityLabel.contains("Short", ignoreCase = true)) {
                                val shortItems = savedDownloads.filter { it.video.isShort || it.qualityLabel.contains("Short", ignoreCase = true) }
                                offlineShortsStartIndex = shortItems.indexOfFirst { it.localPath == item.localPath }.coerceAtLeast(0)
                                offlineShortsPagerOpen = true
                            } else {
                                openVideo(item.video, savedDownloads.map { it.video })
                            }
                        },
                        onOpenOfflineShortsPager = {
                            offlineShortsStartIndex = 0
                            offlineShortsPagerOpen = true
                        },
                        onOpenShortsPackDialog = { showShortsPackDialog = true },
                        onDeleteDownload = { item ->
                            runCatching { File(item.localPath).delete() }
                            savedDownloads.removeAll { it.localPath == item.localPath }
                            saveSavedTubeDownloads(context, savedDownloads.toList())
                        },
                        onOpenKizakuDownloads = onOpenKizakuDownloads
                    )
                    TubeTab.YOU -> TubeYouMeeTubeView(
                        account = account,
                        history = syncedHistory,
                        moduleVersion = tubeModule?.installedVersion ?: "3.9.5",
                        moduleSizeLabel = KizakuModulesStore.formatBytes(tubeModule?.downloadedBytes ?: 0L),
                        onOpenAccounts = { activeSubPage = TubeSubPage.ACCOUNTS },
                        onOpenSettings = { activeSubPage = TubeSubPage.SETTINGS },
                        onOpenHistory = { activeSubPage = TubeSubPage.HISTORY },
                        onOpenHistoryVideo = { v -> openVideo(v, syncedHistory) },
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
                                "Kids" -> { explorePageTitle = "Kids"; activeSubPage = TubeSubPage.EXPLORE_FEED; isExploreLoading = true; scope.launch { exploreVideos = TubeInnerTubeClient.searchVideos("kids animation fun").videos; isExploreLoading = false } }
                                "Hype" -> { explorePageTitle = "Hype"; activeSubPage = TubeSubPage.EXPLORE_FEED; isExploreLoading = true; scope.launch { exploreVideos = TubeInnerTubeClient.searchVideos("viral trending 2026").videos; isExploreLoading = false } }
                                "Sports" -> { explorePageTitle = "Sports"; activeSubPage = TubeSubPage.EXPLORE_FEED; isExploreLoading = true; scope.launch { exploreVideos = TubeInnerTubeClient.searchVideos("sports highlights").videos; isExploreLoading = false } }
                                "Live" -> { explorePageTitle = "Live"; activeSubPage = TubeSubPage.EXPLORE_FEED; isExploreLoading = true; scope.launch { exploreVideos = TubeInnerTubeClient.searchVideos("live stream now").videos; isExploreLoading = false } }
                                "Gaming" -> { explorePageTitle = "Gaming"; activeSubPage = TubeSubPage.EXPLORE_FEED; isExploreLoading = true; scope.launch { exploreVideos = TubeInnerTubeClient.searchVideos("gaming highlights").videos; isExploreLoading = false } }
                                "News" -> { explorePageTitle = "News"; activeSubPage = TubeSubPage.EXPLORE_FEED; isExploreLoading = true; scope.launch { exploreVideos = TubeInnerTubeClient.searchVideos("world news latest").videos; isExploreLoading = false } }
                                "Music" -> appMode = TubeAppMode.MUSIC
                            }
                        }
                    )
                }
            }
        }

        // REAL frosted glass top bar (hides smoothly on scroll, hidden on Search/Shorts/Subpages)
        if (activeSubPage == TubeSubPage.NONE) {
            TubeFloatingTopBar(
                visible = topBarVisible && selectedTab != TubeTab.SEARCH && selectedTab != TubeTab.SHORTS,
                mode = appMode,
                backdrop = glassBackdrop,
                onToggleMode = { appMode = if (appMode == TubeAppMode.MUSIC) TubeAppMode.VIDEO else TubeAppMode.MUSIC },
                onCastClick = { Toast.makeText(context, "Cast ready on same Wi-Fi", Toast.LENGTH_SHORT).show() },
                onNotificationsClick = { Toast.makeText(context, "All caught up", Toast.LENGTH_SHORT).show() },
                onExitToKizaku = onExitToKizaku,
                modifier = Modifier.align(Alignment.TopCenter),
                below = {
                    if (selectedTab == TubeTab.HOME && appMode == TubeAppMode.VIDEO && activeSubPage == TubeSubPage.NONE) {
                        TubeGlassChips(activeCategory, glassBackdrop, { activeCategory = it })
                    }
                }
            )
        }

        // Minimized frosted mini-player pill above bottom bar
        val miniVideo = activeVideo
        if (miniVideo != null && !isPlayerExpanded && !musicPlayerExpanded && selectedTab != TubeTab.SHORTS) {
            TubeMiniPlayerPill(
                title = activePlayback?.title ?: miniVideo.title,
                channelName = activePlayback?.channelName ?: miniVideo.channelName,
                isPlaying = miniPlaying,
                progressFraction = miniProgress,
                backdrop = glassBackdrop,
                onExpand = { if (appMode == TubeAppMode.MUSIC) musicPlayerExpanded = true else isPlayerExpanded = true },
                onTogglePlayPause = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                onClose = { exoPlayer.stop(); activeVideo = null; isPlayerExpanded = false; musicPlayerExpanded = false },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (bottomBarHidden) 82.dp else 84.dp)
            )
        }

        // Exact MeeTube REAL frosted glass bottom bar — completely hidden on Shorts & subpages!
        if (activeSubPage == TubeSubPage.NONE && selectedTab != TubeTab.SHORTS) {
            TubeLiquidGlassBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { appMode = TubeAppMode.VIDEO; selectedTab = it },
                backdrop = glassBackdrop,
                barHiddenByScroll = bottomBarHidden && selectedTab == TubeTab.HOME,
                showSearchOrb = selectedTab != TubeTab.SEARCH,
                onSearchOrbClick = { appMode = TubeAppMode.VIDEO; selectedTab = TubeTab.SEARCH },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Full Video Player Overlay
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
                    commentsTotalLabel = activeCommentsTotalLabel,
                    hasMoreComments = !activeCommentsToken.isNullOrBlank(),
                    isLoadingComments = isLoadingComments,
                    isLoadingMoreComments = isLoadingMoreComments,
                    isResolving = isResolvingStream,
                    errorMessage = playerError,
                    selectedQualityLabel = selectedQualityLabel,
                    selectedAudioLabel = selectedAudioLabel,
                    extraAudioTracks = extraAudioTracks,
                    captionTracks = activeCaptionTracks,
                    selectedCaptionTrack = selectedCaptionTrack,
                    playbackSpeed = playbackSpeed,
                    audioOnlyMode = audioOnlyMode,
                    isFullscreen = isPlayerFullscreen,
                    isLiked = likedIds[currentVideo.id] == true,
                    isDisliked = dislikedIds[currentVideo.id] == true,
                    isSubscribed = subscribedChannels[currentVideo.channelId.ifBlank { currentVideo.channelName }] == true,
                    isSignedIn = account.isSignedIn,
                    relatedVideos = activeRelated,
                    onMinimize = { isPlayerFullscreen = false; isPlayerExpanded = false },
                    onClose = { isPlayerFullscreen = false; isPlayerExpanded = false; exoPlayer.stop(); activeVideo = null },
                    onOpenChannel = { chId, chName, av -> openChannel(chId, chName, av) },
                    onTogglePlayPause = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                    onSelectVideo = { next -> openVideo(next, activeRelated.ifEmpty { activeQueue }) },
                    onPlayNext = {
                        val list = activeRelated.ifEmpty { activeQueue }
                        val idx = list.indexOfFirst { it.id == currentVideo.id }
                        list.getOrNull(idx + 1)?.let { openVideo(it, list) }
                    },
                    onPlayPrev = {
                        val idx = activeQueue.indexOfFirst { it.id == currentVideo.id }
                        activeQueue.getOrNull(idx - 1)?.let { openVideo(it, activeQueue) }
                    },
                    onSelectQuality = { q ->
                        val pb = activePlayback ?: return@TubeVideoPlayerOverlay
                        val pos = exoPlayer.currentPosition
                        playStream(pb, q, forceAudioOnly = false)
                        if (pos > 0L) exoPlayer.seekTo(pos)
                    },
                    onSelectAudioQuality = { a ->
                        val pb = activePlayback ?: return@TubeVideoPlayerOverlay
                        val pos = exoPlayer.currentPosition
                        val curVid = pb.pickVideoStream(selectedQualityLabel) ?: pb.bestVideoStream ?: a
                        playStream(pb, curVid, audioOverride = a, forceAudioOnly = audioOnlyMode)
                        if (pos > 0L) exoPlayer.seekTo(pos)
                        val label = a.audioTrackName.ifBlank { a.audioSpecLabel }
                        Toast.makeText(context, "Audio: $label", Toast.LENGTH_SHORT).show()
                    },
                    onSelectCaptionTrack = { cap ->
                        selectedCaptionTrack = cap
                        val pb = activePlayback ?: return@TubeVideoPlayerOverlay
                        val pos = exoPlayer.currentPosition
                        val curVid = pb.pickVideoStream(selectedQualityLabel) ?: pb.bestVideoStream ?: return@TubeVideoPlayerOverlay
                        playStream(pb, curVid, forceAudioOnly = audioOnlyMode, captionOverride = cap)
                        if (pos > 0L) exoPlayer.seekTo(pos)
                        Toast.makeText(context, if (cap != null) "Captions: ${cap.label}" else "Captions off", Toast.LENGTH_SHORT).show()
                    },
                    onChangeSpeed = { sp -> playbackSpeed = sp; exoPlayer.playbackParameters = PlaybackParameters(sp) },
                    onToggleAudioOnly = {
                        audioOnlyMode = !audioOnlyMode
                        val pb = activePlayback ?: return@TubeVideoPlayerOverlay
                        val pos = exoPlayer.currentPosition
                        val next = if (audioOnlyMode) pb.audioStream ?: pb.bestStream else pb.bestVideoStream ?: pb.bestStream
                        if (next != null) { playStream(pb, next, forceAudioOnly = audioOnlyMode); if (pos > 0L) exoPlayer.seekTo(pos) }
                    },
                    onToggleFullscreen = { isPlayerFullscreen = !isPlayerFullscreen },
                    onToggleLike = {
                        val next = likedIds[currentVideo.id] != true
                        likedIds[currentVideo.id] = next
                        if (next) { dislikedIds[currentVideo.id] = false; if (syncedLiked.none { it.id == currentVideo.id }) syncedLiked.add(0, currentVideo) }
                        else syncedLiked.removeAll { it.id == currentVideo.id }
                        if (TubeAuthManager.isSignedIn) scope.launch { TubeInnerTubeClient.setVideoLikeState(currentVideo.id, if (next) "LIKE" else "NONE") }
                    },
                    onToggleDislike = {
                        val next = dislikedIds[currentVideo.id] != true
                        dislikedIds[currentVideo.id] = next
                        if (next) { likedIds[currentVideo.id] = false; syncedLiked.removeAll { it.id == currentVideo.id } }
                        if (TubeAuthManager.isSignedIn) scope.launch { TubeInnerTubeClient.setVideoLikeState(currentVideo.id, if (next) "DISLIKE" else "NONE") }
                    },
                    onToggleSubscribe = {
                        val chId = activePlayback?.channelId?.ifBlank { currentVideo.channelId } ?: currentVideo.channelId
                        val key = chId.ifBlank { currentVideo.channelName }
                        val next = subscribedChannels[key] != true
                        subscribedChannels[key] = next
                        if (TubeAuthManager.isSignedIn && chId.isNotBlank()) scope.launch { TubeInnerTubeClient.setSubscriptionState(chId, next) }
                        Toast.makeText(context, if (next) "Subscribed" else "Unsubscribed", Toast.LENGTH_SHORT).show()
                    },
                    onRequestComments = { if (activeComments.isEmpty() && !isLoadingComments) loadCommentsFor(currentVideo.id, activePlayback?.commentsContinuation) },
                    onLoadMoreComments = { loadMoreComments() },
                    onPostComment = { text ->
                        if (!TubeAuthManager.isSignedIn) {
                            showGoogleSignIn = true
                            return@TubeVideoPlayerOverlay
                        }
                        scope.launch {
                            val ok = TubeInnerTubeClient.postComment(activePlayback?.createCommentParams, text)
                            Toast.makeText(context, if (ok) "Comment posted!" else "Could not post comment right now", Toast.LENGTH_SHORT).show()
                            if (ok) activeComments = listOf(TubeCommentItem(account.displayName, account.avatarUrl, "Just now", text)) + activeComments
                        }
                    },
                    onDownloadClick = { downloadVideoOffline(currentVideo, activePlayback) },
                    onRetry = { openVideo(currentVideo, activeQueue) }
                )
            }
        }

        // MeeTune-style Full Blurry Glass Music Player Sheet
        AnimatedVisibility(
            visible = currentVideo != null && musicPlayerExpanded,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 4 } + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            if (currentVideo != null) {
                TubeMeeTuneFullPlayer(
                    song = currentVideo,
                    exoPlayer = exoPlayer,
                    playback = activePlayback,
                    lyrics = musicLyrics,
                    showLyrics = showMusicLyrics,
                    audioSpecLabel = selectedAudioLabel.ifBlank { "OPUS · 136 kbps · 48 kHz" },
                    isLiked = likedIds[currentVideo.id] == true,
                    onToggleLyrics = { showMusicLyrics = !showMusicLyrics },
                    onToggleLike = {
                        val next = likedIds[currentVideo.id] != true
                        likedIds[currentVideo.id] = next
                        if (TubeAuthManager.isSignedIn) scope.launch { TubeInnerTubeClient.setVideoLikeState(currentVideo.id, if (next) "LIKE" else "NONE") }
                    },
                    onOpenArtist = {
                        val chId = activePlayback?.channelId?.ifBlank { currentVideo.channelId } ?: currentVideo.channelId
                        openChannel(chId, activePlayback?.channelName ?: currentVideo.channelName, currentVideo.channelAvatarUrl)
                    },
                    onSelectAudioQuality = { a ->
                        val pb = activePlayback ?: return@TubeMeeTuneFullPlayer
                        val pos = exoPlayer.currentPosition
                        playStream(pb, a, audioOverride = a, forceAudioOnly = true)
                        if (pos > 0L) exoPlayer.seekTo(pos)
                    },
                    onSwitchToVideo = {
                        musicPlayerExpanded = false
                        isPlayerExpanded = true
                        val pb = activePlayback ?: return@TubeMeeTuneFullPlayer
                        pb.bestVideoStream?.let { vs ->
                            val pos = exoPlayer.currentPosition
                            playStream(pb, vs, forceAudioOnly = false)
                            if (pos > 0L) exoPlayer.seekTo(pos)
                        }
                    },
                    onPrev = {
                        val idx = activeQueue.indexOfFirst { it.id == currentVideo.id }
                        activeQueue.getOrNull(idx - 1)?.let { openVideo(it, activeQueue, asMusic = true) }
                    },
                    onNext = {
                        val idx = activeQueue.indexOfFirst { it.id == currentVideo.id }
                        activeQueue.getOrNull(idx + 1)?.let { openVideo(it, activeQueue, asMusic = true) }
                    },
                    onDownloadClick = { openDownloadSheet(currentVideo, activePlayback) },
                    onMinimize = { musicPlayerExpanded = false }
                )
            }
        }

        // Multi-quality Video & Audio Download Picker (Videos, Shorts & Music)
        val dlVid = downloadSheetVideo
        if (dlVid != null) {
            TubeDownloadQualitySheet(
                video = dlVid,
                playback = downloadSheetPlayback,
                isLoading = downloadSheetLoading,
                onSelectVideo = { s -> downloadSelectedStream(dlVid, downloadSheetPlayback, s, isAudioOnly = false) },
                onSelectAudio = { a -> downloadSelectedStream(dlVid, downloadSheetPlayback, a, isAudioOnly = true) },
                onDismiss = { downloadSheetVideo = null }
            )
        }

        // Offline Shorts Pack Downloader (20–1000 Shorts cached locally)
        if (showShortsPackDialog) {
            TubeShortsPackDialog(
                progress = shortsPackProgress,
                onStartPack = { count, quality -> startShortsPackDownload(count, quality) },
                onCancelPack = {
                    shortsPackJob?.cancel()
                    shortsPackJob = null
                    shortsPackProgress = shortsPackProgress?.copy(isRunning = false, statusLabel = "Stopped. Saved Shorts kept offline.")
                },
                onDismiss = { showShortsPackDialog = false }
            )
        }

        // TikTok-style Offline Shorts Pager
        if (offlineShortsPagerOpen) {
            val offlineShorts = savedDownloads.filter {
                (it.video.isShort || it.qualityLabel.contains("Short", ignoreCase = true)) && File(it.localPath).exists()
            }
            TubeOfflineShortsPager(
                shorts = offlineShorts,
                initialIndex = offlineShortsStartIndex,
                onDelete = { item ->
                    runCatching { File(item.localPath).delete() }
                    savedDownloads.removeAll { it.localPath == item.localPath }
                    saveSavedTubeDownloads(context, savedDownloads.toList())
                },
                onClose = { offlineShortsPagerOpen = false }
            )
        }

        // 3-dot Video Action Bottom Sheet (matches MeeTube / YouTube menu screenshots)
        val menuVid = moreMenuVideo
        if (menuVid != null) {
            TubeVideoMoreMenuSheet(
                video = menuVid,
                isSaved = syncedWatchLater.any { it.id == menuVid.id },
                isSubscribed = subscribedChannels[menuVid.channelId.ifBlank { menuVid.channelName }] == true,
                isPinned = menuVid.channelName in pinnedChannels,
                onSaveWatchLater = {
                    if (syncedWatchLater.any { it.id == menuVid.id }) {
                        syncedWatchLater.removeAll { it.id == menuVid.id }
                        Toast.makeText(context, "Removed from Watch later", Toast.LENGTH_SHORT).show()
                    } else {
                        syncedWatchLater.add(0, menuVid)
                        Toast.makeText(context, "Saved to Watch later", Toast.LENGTH_SHORT).show()
                    }
                    saveSavedTubeVideoList(context, KEY_WATCH_LATER_JSON, syncedWatchLater.toList())
                    moreMenuVideo = null
                },
                onDownload = {
                    moreMenuVideo = null
                    downloadVideoOffline(menuVid, null)
                },
                onShare = {
                    moreMenuVideo = null
                    shareTubeVideo(context, menuVid)
                },
                onPlayNext = {
                    moreMenuVideo = null
                    val nextQueue = activeQueue.toMutableList()
                    val curIdx = activeVideo?.let { av -> nextQueue.indexOfFirst { it.id == av.id } } ?: -1
                    nextQueue.removeAll { it.id == menuVid.id }
                    nextQueue.add((curIdx + 1).coerceIn(0, nextQueue.size), menuVid)
                    activeQueue = nextQueue
                    Toast.makeText(context, "Added to Play next", Toast.LENGTH_SHORT).show()
                },
                onNotInterested = {
                    moreMenuVideo = null
                    if (menuVid.id !in notInterestedIds) {
                        notInterestedIds.add(menuVid.id)
                        saveTubeHistory(context, KEY_NOT_INTERESTED_IDS, notInterestedIds.toList())
                    }
                    homeVideos.removeAll { it.id == menuVid.id }
                    Toast.makeText(context, "Won't recommend this video", Toast.LENGTH_SHORT).show()
                },
                onBlockChannel = {
                    moreMenuVideo = null
                    val ch = menuVid.channelName
                    if (ch.isNotBlank() && ch !in blockedChannels) {
                        blockedChannels.add(ch)
                        saveTubeHistory(context, KEY_BLOCKED_CHANNELS, blockedChannels.toList())
                    }
                    homeVideos.removeAll { it.channelName.equals(ch, ignoreCase = true) }
                    Toast.makeText(context, "Blocked $ch", Toast.LENGTH_SHORT).show()
                },
                onOpenChannel = {
                    moreMenuVideo = null
                    openChannel(menuVid.channelId, menuVid.channelName, menuVid.channelAvatarUrl)
                },
                onToggleSubscribe = {
                    val key = menuVid.channelId.ifBlank { menuVid.channelName }
                    val next = subscribedChannels[key] != true
                    subscribedChannels[key] = next
                    if (TubeAuthManager.isSignedIn && menuVid.channelId.isNotBlank()) {
                        scope.launch { TubeInnerTubeClient.setSubscriptionState(menuVid.channelId, next) }
                    }
                    Toast.makeText(context, if (next) "Subscribed to ${menuVid.channelName}" else "Unsubscribed", Toast.LENGTH_SHORT).show()
                    moreMenuVideo = null
                },
                onPinChannel = {
                    val ch = menuVid.channelName
                    if (ch in pinnedChannels) {
                        pinnedChannels.remove(ch)
                        Toast.makeText(context, "Unpinned $ch", Toast.LENGTH_SHORT).show()
                    } else if (ch.isNotBlank()) {
                        pinnedChannels.add(0, ch)
                        Toast.makeText(context, "Pinned $ch to You", Toast.LENGTH_SHORT).show()
                    }
                    saveTubeHistory(context, KEY_PINNED_CHANNELS, pinnedChannels.toList())
                    moreMenuVideo = null
                },
                onDismiss = { moreMenuVideo = null }
            )
        }

        // Real Google Sign-In Dialog (captures YouTube session cookies + SAPISIDHASH)
        if (showGoogleSignIn) {
            TubeGoogleSignInDialog(
                onSignedIn = { cookie ->
                    TubeAuthManager.saveSessionCookie(context, cookie)
                    showGoogleSignIn = false
                    Toast.makeText(context, "Signed in to YouTube! Syncing…", Toast.LENGTH_SHORT).show()
                    syncAccountData()
                },
                onDismiss = { showGoogleSignIn = false }
            )
        }
    }
}

// ───────────────────────── HOME FEED (INFINITE SCROLL) ─────────────────────────

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TubeHomeFeedView(
    videos: List<TubeVideo>,
    shorts: List<TubeVideo>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    activeCategory: TubeCategoryChip,
    onSelectCategory: (TubeCategoryChip) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenVideo: (TubeVideo) -> Unit,
    onOpenShort: (TubeVideo) -> Unit,
    onOpenChannel: (channelId: String, name: String, avatar: String?) -> Unit,
    onOpenMoreMenu: (TubeVideo) -> Unit = {},
    onOpenShortsTab: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, videos.size) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 3 && last >= info.totalItemsCount - 3
        }.distinctUntilChanged().collect { nearBottom ->
            if (nearBottom) onLoadMore()
        }
    }

    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentPadding = PaddingValues(top = 128.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoading && videos.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(vertical = 100.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TubeRed) } }
            } else {
                val beforeShorts = videos.take(3)
                val afterShorts = videos.drop(3)
                items(beforeShorts, key = { "pre_${it.id}" }) { v ->
                    TubeVideoFeedCard(
                        video = v,
                        onClick = { onOpenVideo(v) },
                        onChannelClick = { onOpenChannel(v.channelId, v.channelName, v.channelAvatarUrl) },
                        onMoreClick = { onOpenMoreMenu(v) }
                    )
                }
                if (shorts.isNotEmpty()) {
                    item(key = "tube_shorts_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenShortsTab).padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TubeYouTubeLogoMark(modifier = Modifier.size(width = 22.dp, height = 18.dp))
                                Text("Shorts", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(shorts.take(12), key = { "sh_${it.id}" }) { s -> TubeShortShelfCard(s) { onOpenShort(s) } }
                            }
                        }
                    }
                }
                items(afterShorts, key = { "post_${it.id}" }) { v ->
                    TubeVideoFeedCard(
                        video = v,
                        onClick = { onOpenVideo(v) },
                        onChannelClick = { onOpenChannel(v.channelId, v.channelName, v.channelAvatarUrl) },
                        onMoreClick = { onOpenMoreMenu(v) }
                    )
                }
                if (isLoadingMore) {
                    item(key = "tube_load_more") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = TubeRed, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TubeVideoFeedCard(
    video: TubeVideo,
    onClick: () -> Unit,
    onChannelClick: () -> Unit = {},
    onMoreClick: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF17191E))) {
            AsyncImage(model = video.thumbnailUrl, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (video.durationLabel.isNotBlank()) {
                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(6.dp)).background(if (video.isLive) TubeRed else Color.Black.copy(alpha = 0.80f)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Text(video.durationLabel, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF262A34)).clickable(onClick = onChannelClick), contentAlignment = Alignment.Center) {
                if (!video.channelAvatarUrl.isNullOrBlank()) AsyncImage(model = video.channelAvatarUrl, contentDescription = video.channelName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text(video.channelName.take(1).uppercase(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(video.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 2, lineHeight = 20.sp, overflow = TextOverflow.Ellipsis)
                Text(
                    text = listOfNotNull(video.channelName.takeIf { it.isNotBlank() }, video.viewCountLabel.takeIf { it.isNotBlank() }, video.publishedLabel.takeIf { it.isNotBlank() }).joinToString(" • "),
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onChannelClick)
                )
            }
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "More",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMoreClick)
                    .padding(2.dp)
            )
        }
    }
}

@Composable
private fun TubeShortShelfCard(short: TubeVideo, onClick: () -> Unit) {
    Box(modifier = Modifier.width(152.dp).aspectRatio(9f / 15.5f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF17191E)).clickable(onClick = onClick)) {
        AsyncImage(model = short.thumbnailUrl, contentDescription = short.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = arrayOf(0.0f to Color.Transparent, 0.55f to Color.Transparent, 1.0f to Color.Black.copy(alpha = 0.84f)))))
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(short.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (short.viewCountLabel.isNotBlank()) Text(short.viewCountLabel, color = Color.White.copy(alpha = 0.75f), fontSize = 10.5.sp)
        }
    }
}

// ───────────────────────── SHORTS AUTO-PLAYER (WITH CLIENT FALLBACK!) ─────────────────────────

@OptIn(UnstableApi::class)
@Composable
private fun TubeShortsPagerView(
    shorts: List<TubeVideo>,
    offlineDownloads: List<TubeSavedDownload>,
    isLoading: Boolean,
    likedIds: Map<String, Boolean>,
    subscribedChannels: Map<String, Boolean>,
    savedIds: Set<String>,
    isSignedIn: Boolean,
    onToggleLike: (TubeVideo) -> Unit,
    onToggleSave: (TubeVideo) -> Unit,
    onMarkShortSeen: (String) -> Unit = {},
    onToggleSubscribe: (channelId: String, name: String) -> Unit,
    onOpenChannel: (channelId: String, name: String, avatar: String?) -> Unit,
    onDownloadShort: (TubeVideo) -> Unit,
    onOpenPackDownload: () -> Unit,
    onLoadMoreShorts: () -> Unit,
    onOpenSearch: () -> Unit,
    onExitShorts: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shortsLoadControl = remember {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(12_000, 30_000, 500, 1_000)
            .build()
    }
    val shortsPlayer = remember(context) {
        ExoPlayer.Builder(context)
            .setLoadControl(shortsLoadControl)
            .build()
            .apply { repeatMode = Player.REPEAT_MODE_ONE; playWhenReady = true }
    }
    DisposableEffect(shortsPlayer) { onDispose { shortsPlayer.release() } }

    var activeShortIndex by remember { mutableIntStateOf(0) }
    var triedClients by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentClientTag by remember { mutableStateOf("IOS_PRODUCER") }
    var shortBuffering by remember { mutableStateOf(true) }
    var shortError by remember { mutableStateOf(false) }
    var shortProgress by remember { mutableFloatStateOf(0f) }
    var comments by remember { mutableStateOf<List<TubeCommentItem>>(emptyList()) }
    var commentsToken by remember { mutableStateOf<String?>(null) }
    var commentsTotalLabel by remember { mutableStateOf<String?>(null) }
    var activeCommentVideoId by remember { mutableStateOf<String?>(null) }
    var loadingComments by remember { mutableStateOf(false) }
    var loadingMoreComments by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var createParams by remember { mutableStateOf<String?>(null) }
    val shortMetaCache = remember { mutableStateMapOf<String, TubeShortMeta>() }
    val shortPlaybackCache = remember { mutableStateMapOf<String, TubeResolvedPlayback>() }

    fun prefetchShort(short: TubeVideo) {
        if (short.id !in shortMetaCache) {
            scope.launch {
                TubeInnerTubeClient.fetchShortDetails(short.id)?.let { shortMetaCache[short.id] = it }
            }
        }
        if (short.id !in shortPlaybackCache) {
            scope.launch {
                TubeInnerTubeClient.resolvePlayback(short)?.let { pb ->
                    shortPlaybackCache[short.id] = pb
                    if (pb.channelName.isNotBlank() && short.id !in shortMetaCache) {
                        shortMetaCache[short.id] = TubeShortMeta(
                            videoId = short.id,
                            channelName = pb.channelName,
                            channelId = pb.channelId,
                            viewCountLabel = pb.viewCountLabel,
                            title = pb.title
                        )
                    }
                }
            }
        }
    }

    fun loadShort(short: TubeVideo, skip: Set<String>) {
        scope.launch {
            shortBuffering = true; shortError = false
            // Play instantly from offline storage if already cached in Shorts pack!
            val offlineHit = offlineDownloads.firstOrNull { it.video.id == short.id && File(it.localPath).exists() }
            if (offlineHit != null && skip.isEmpty()) {
                val localStream = TubeQualityStream(
                    qualityLabel = offlineHit.qualityLabel,
                    height = 720,
                    url = File(offlineHit.localPath).toURI().toString(),
                    mimeType = "video/mp4",
                    userAgent = "KizakuTube/1.0",
                    isMuxed = true
                )
                shortsPlayer.setMediaSource(createTubeMediaSource(context, localStream, null))
                shortsPlayer.prepare()
                shortsPlayer.playWhenReady = true
                shortBuffering = false
                return@launch
            }
            if (short.id !in shortMetaCache) {
                launch {
                    TubeInnerTubeClient.fetchShortDetails(short.id)?.let { meta ->
                        shortMetaCache[short.id] = meta
                    }
                }
            }
            val resolved = if (skip.isEmpty()) {
                shortPlaybackCache[short.id] ?: TubeInnerTubeClient.resolvePlayback(short)?.also {
                    shortPlaybackCache[short.id] = it
                }
            } else {
                TubeInnerTubeClient.resolvePlayback(short, skipClientTags = skip)
            }
            val vStream = resolved?.bestVideoStream ?: resolved?.bestStream
            if (resolved != null && vStream != null) {
                currentClientTag = resolved.clientTag
                if (resolved.channelName.isNotBlank() && short.id !in shortMetaCache) {
                    shortMetaCache[short.id] = TubeShortMeta(
                        videoId = short.id,
                        channelName = resolved.channelName,
                        channelId = resolved.channelId,
                        viewCountLabel = resolved.viewCountLabel,
                        title = resolved.title
                    )
                }
                val audioPair = if (!vStream.isMuxed && !vStream.isHls && !vStream.audioOnly) resolved.audioStream else null
                shortsPlayer.setMediaSource(createTubeMediaSource(context, vStream, audioPair))
                shortsPlayer.prepare()
                shortsPlayer.playWhenReady = true
            } else {
                shortBuffering = false; shortError = true
            }
        }
    }

    DisposableEffect(shortsPlayer, shorts) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { shortBuffering = state == Player.STATE_BUFFERING }
            override fun onPlayerError(error: PlaybackException) {
                val active = shorts.getOrNull(activeShortIndex) ?: return
                val nextTried = triedClients + currentClientTag
                if (nextTried.size < 6) {
                    triedClients = nextTried
                    loadShort(active, nextTried)
                } else { shortBuffering = false; shortError = true }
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
                    activeShortIndex = pagerState.currentPage
                    triedClients = emptySet()
                    shortProgress = 0f
                    shortsPlayer.stop()
                    onMarkShortSeen(activeShort.id)
                    loadShort(activeShort, emptySet())
                    // Prefetch upcoming Shorts so swiping feels instantaneous with minimal buffering
                    shorts.getOrNull(pagerState.currentPage + 1)?.let { prefetchShort(it) }
                    shorts.getOrNull(pagerState.currentPage + 2)?.let { prefetchShort(it) }
                    if (pagerState.currentPage >= shorts.lastIndex - 3) onLoadMoreShorts()
                }

                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val s = shorts[page]
                    val meta = shortMetaCache[s.id]
                    val isCurrent = page == pagerState.currentPage
                    val isLiked = likedIds[s.id] == true
                    val isSaved = s.id in savedIds
                    val displayChannel = meta?.handle?.takeIf { it.isNotBlank() }
                        ?: meta?.channelName?.takeIf { it.isNotBlank() }
                        ?: s.channelHandle.takeIf { it.isNotBlank() }
                        ?: s.channelName.takeIf { it.isNotBlank() && !it.equals("Shorts", true) }
                        ?: "Creator"
                    val realChannelId = meta?.channelId?.ifBlank { s.channelId } ?: s.channelId
                    val realAvatar = meta?.avatarUrl ?: s.channelAvatarUrl
                    val displayViews = meta?.viewCountLabel?.ifBlank { s.viewCountLabel } ?: s.viewCountLabel
                    val displayDate = meta?.publishedLabel?.ifBlank { s.publishedLabel } ?: s.publishedLabel
                    val likeLabel = if (isLiked) "Liked" else (meta?.likeCountLabel?.ifBlank { "Like" } ?: "Like")
                    val commentLabel = meta?.commentCountLabel?.ifBlank { "Comments" } ?: "Comments"
                    val isSub = subscribedChannels[realChannelId.ifBlank { displayChannel }] == true
                    val enrichedShort = s.copy(
                        title = meta?.title?.ifBlank { s.title } ?: s.title,
                        channelName = meta?.channelName?.ifBlank { displayChannel } ?: displayChannel,
                        channelId = realChannelId,
                        channelHandle = meta?.handle?.ifBlank { s.channelHandle } ?: s.channelHandle,
                        channelAvatarUrl = realAvatar,
                        viewCountLabel = displayViews,
                        publishedLabel = displayDate
                    )
                    Box(modifier = Modifier.fillMaxSize().clickable { if (isCurrent) { if (shortsPlayer.isPlaying) shortsPlayer.pause() else shortsPlayer.play() } }) {
                        if (isCurrent) {
                            AndroidView(
                                factory = { ctx -> PlayerView(ctx).apply { useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM; layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); player = shortsPlayer } },
                                update = { view -> if (view.player !== shortsPlayer) view.player = shortsPlayer },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else AsyncImage(model = s.thumbnailUrl, contentDescription = s.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = arrayOf(0.0f to Color.Black.copy(alpha = 0.36f), 0.24f to Color.Transparent, 0.58f to Color.Transparent, 1.0f to Color.Black.copy(alpha = 0.88f)))))
                        if (isCurrent && shortBuffering) CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(44.dp).align(Alignment.Center))
                        if (isCurrent && shortError) Text("Tap to retry Short", color = Color.White, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center).clip(CircleShape).background(Color.Black.copy(alpha = 0.7f)).clickable { triedClients = emptySet(); loadShort(s, emptySet()) }.padding(horizontal = 16.dp, vertical = 8.dp))

                        // Clean borderless right rail matching the reference Shorts screenshot
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 12.dp, bottom = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            ShortRailButton(if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder, likeLabel, if (isLiked) Color(0xFFFF2D55) else Color.White) { onToggleLike(enrichedShort) }
                            ShortRailButton(Icons.Outlined.ThumbDown, "Dislike") { Toast.makeText(context, "Noted", Toast.LENGTH_SHORT).show() }
                            ShortRailButton(Icons.Outlined.ChatBubbleOutline, commentLabel) {
                                showComments = true; loadingComments = true; comments = emptyList()
                                commentsToken = null; commentsTotalLabel = null; activeCommentVideoId = s.id
                                scope.launch {
                                    val (_, pair) = TubeInnerTubeClient.fetchRelatedAndCommentsToken(s.id)
                                    createParams = pair.second
                                    val pageRes = TubeInnerTubeClient.fetchCommentsPage(s.id, pair.first)
                                    comments = pageRes.items
                                    commentsToken = pageRes.continuationToken
                                    commentsTotalLabel = pageRes.totalCountLabel
                                    loadingComments = false
                                }
                            }
                            ShortRailButton(Icons.Outlined.Share, "Share") { shareTubeVideo(context, enrichedShort) }
                            ShortRailButton(if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder, if (isSaved) "Saved" else "Save") { onToggleSave(enrichedShort) }
                            ShortRailButton(Icons.Outlined.Download, "Download") { onDownloadShort(enrichedShort) }
                            ShortRailButton(Icons.Outlined.MoreVert, "") { onDownloadShort(enrichedShort) }
                        }

                        // Creator avatar + real @handle / ID + Subscribe pill + caption + views · date (full-screen, no bottom bar overlap!)
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .navigationBarsPadding()
                                .padding(start = 14.dp, end = 78.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2B2E38))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                        .clickable { onOpenChannel(realChannelId, displayChannel, realAvatar) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!realAvatar.isNullOrBlank()) AsyncImage(model = realAvatar, contentDescription = displayChannel, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    else Text(displayChannel.removePrefix("@").take(1).uppercase(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = displayChannel,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clickable { onOpenChannel(realChannelId, displayChannel, realAvatar) }
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isSub) Color.White.copy(alpha = 0.24f) else Color.White)
                                        .clickable { onToggleSubscribe(realChannelId, displayChannel) }
                                        .padding(horizontal = 13.dp, vertical = 5.5.dp)
                                ) {
                                    Text(if (isSub) "Subscribed" else "Subscribe", color = if (isSub) Color.White else Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(enrichedShort.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val metaLine = listOfNotNull(
                                displayViews.takeIf { it.isNotBlank() },
                                displayDate.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (metaLine.isNotBlank()) {
                                Text(metaLine, color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (isCurrent) {
                            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().height(2.5.dp).background(Color.White.copy(alpha = 0.20f))) {
                                Box(modifier = Modifier.fillMaxWidth(shortProgress).fillMaxHeight().background(TubeRed))
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onExitShorts))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable(onClick = onOpenPackDownload)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("Pack 500+", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Outlined.Download, "Save", tint = Color.White, modifier = Modifier.size(24.dp).clickable { shorts.getOrNull(activeShortIndex)?.let(onDownloadShort) })
                Icon(Icons.Outlined.Search, "Search", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onOpenSearch))
            }
        }

        if (showComments) {
            TubeCommentsBottomSheet(
                comments = comments,
                totalCountLabel = commentsTotalLabel,
                hasMore = !commentsToken.isNullOrBlank(),
                isLoading = loadingComments,
                isLoadingMore = loadingMoreComments,
                isSignedIn = isSignedIn,
                onLoadMore = {
                    val tok = commentsToken ?: return@TubeCommentsBottomSheet
                    val vidId = activeCommentVideoId ?: return@TubeCommentsBottomSheet
                    if (loadingMoreComments) return@TubeCommentsBottomSheet
                    loadingMoreComments = true
                    scope.launch {
                        val nextPage = TubeInnerTubeClient.fetchCommentsPage(vidId, tok)
                        val seen = comments.mapTo(HashSet()) { it.author + "|" + it.text.take(64) }
                        comments = comments + nextPage.items.filter { seen.add(it.author + "|" + it.text.take(64)) }
                        commentsToken = nextPage.continuationToken
                        if (!nextPage.totalCountLabel.isNullOrBlank()) commentsTotalLabel = nextPage.totalCountLabel
                        loadingMoreComments = false
                    }
                },
                onPostComment = { text ->
                    scope.launch {
                        val ok = TubeInnerTubeClient.postComment(createParams, text)
                        Toast.makeText(context, if (ok) "Comment posted!" else "Sign in or try again", Toast.LENGTH_SHORT).show()
                        if (ok) comments = listOf(TubeCommentItem("You", null, "Just now", text)) + comments
                    }
                },
                onDismiss = { showComments = false }
            )
        }
    }
}

@Composable
private fun ShortRailButton(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Icon(icon, label.ifBlank { "More" }, tint = tint, modifier = Modifier.size(30.dp))
        if (label.isNotBlank()) {
            Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

// ───────────────────────── CHANNEL PAGE (REAL!) ─────────────────────────

@Composable
private fun TubeChannelPageView(
    channel: TubeChannelPage?,
    isLoading: Boolean,
    isSubscribed: Boolean,
    onToggleSubscribe: () -> Unit,
    onOpenVideo: (TubeVideo) -> Unit,
    onBack: () -> Unit
) {
    var tab by remember { mutableStateOf("Videos") }
    LazyColumn(modifier = Modifier.fillMaxSize().background(Color.Transparent), contentPadding = PaddingValues(bottom = 116.dp)) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(160.dp).background(Color(0xFF14161D))) {
                if (!channel?.bannerUrl.isNullOrBlank()) AsyncImage(model = channel?.bannerUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color(0xFF060709)))))
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(14.dp).size(26.dp).clickable(onClick = onBack))
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(modifier = Modifier.size(68.dp).clip(CircleShape).background(Color(0xFF23262E)).border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) {
                        if (!channel?.avatarUrl.isNullOrBlank()) AsyncImage(model = channel?.avatarUrl, contentDescription = channel?.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text(channel?.name?.take(1)?.uppercase() ?: "C", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(channel?.name ?: "Channel", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(listOfNotNull(channel?.handle?.takeIf { it.isNotBlank() }, channel?.subscriberCountLabel?.takeIf { it.isNotBlank() }, channel?.videoCountLabel?.takeIf { it.isNotBlank() }).joinToString(" · "), color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().clip(CircleShape).background(if (isSubscribed) Color.White.copy(alpha = 0.14f) else Color.White).clickable(onClick = onToggleSubscribe).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(if (isSubscribed) "Subscribed" else "Subscribe", color = if (isSubscribed) Color.White else Color.Black, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Videos", "Shorts", "About").forEach { t ->
                        val sel = tab == t
                        Box(modifier = Modifier.clip(CircleShape).background(if (sel) Color.White else Color.White.copy(alpha = 0.10f)).clickable { tab = t }.padding(horizontal = 16.dp, vertical = 7.dp)) {
                            Text(t, color = if (sel) Color.Black else Color.White, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        when {
            isLoading -> item { Box(Modifier.fillMaxWidth().padding(60.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TubeRed) } }
            tab == "About" -> item { Text(channel?.description?.ifBlank { "No channel description." } ?: "", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(16.dp)) }
            tab == "Shorts" -> {
                val list = channel?.shorts.orEmpty()
                if (list.isEmpty()) item { Text("No Shorts found on this channel.", color = Color.White.copy(alpha = 0.58f), modifier = Modifier.padding(24.dp)) }
                else items(list, key = { "chs_${it.id}" }) { v -> Column { TubeVideoFeedCard(v, { onOpenVideo(v) }); Spacer(Modifier.height(14.dp)) } }
            }
            else -> {
                val list = channel?.videos.orEmpty()
                if (list.isEmpty()) item { Text("No videos loaded yet.", color = Color.White.copy(alpha = 0.58f), modifier = Modifier.padding(24.dp)) }
                else items(list, key = { "chv_${it.id}" }) { v -> Column { TubeVideoFeedCard(v, { onOpenVideo(v) }); Spacer(Modifier.height(14.dp)) } }
            }
        }
    }
}

// ───────────────────────── MEETUNE MUSIC HOME & FULL PLAYER ─────────────────────────

@Composable
private fun TubeMeeTuneMusicHomeView(
    chips: List<TubeCategoryChip>,
    activeChip: TubeCategoryChip,
    songs: List<TubeVideo>,
    isLoading: Boolean,
    onSelectChip: (TubeCategoryChip) -> Unit,
    onPlaySong: (TubeVideo) -> Unit,
    onOpenArtist: (channelId: String, name: String, avatar: String?) -> Unit,
    onBackToVideo: () -> Unit
) {
    var musicSection by remember { mutableStateOf("Home") }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF000000)),
        contentPadding = PaddingValues(top = 10.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // MeeTune Top Header (heart note logo + title + Explore pill + profile exit button)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Favorite, null, tint = Color(0xFFFF2D55), modifier = Modifier.size(26.dp))
                    Text("MeeTune", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Home", "Explore").forEach { tabName ->
                        val active = musicSection == tabName
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.12f))
                                .clickable { musicSection = tabName }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(tabName, color = if (active) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onBackToVideo),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Person, "Back to Video", tint = Color.Black, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (musicSection == "Explore") {
            item { Text("Explore", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 16.dp)) }
            songs.firstOrNull()?.let { hero ->
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(178.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onPlaySong(hero) }
                    ) {
                        AsyncImage(model = hero.thumbnailUrl, contentDescription = hero.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))))
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                            Text("MeeTune Reels", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Swipe through songs picked for you", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp)
                        }
                    }
                }
            }
            item {
                val pair = songs.drop(1).take(2)
                if (pair.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("New releases", "Charts").forEachIndexed { i, title ->
                            val item = pair.getOrNull(i) ?: songs.firstOrNull()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(124.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (i == 0) Color(0xFF141820) else Color(0xFF4C3C82))
                                    .clickable { item?.let(onPlaySong) }
                            ) {
                                if (item != null) {
                                    AsyncImage(model = item.thumbnailUrl, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))))
                                Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(14.dp))
                            }
                        }
                    }
                }
            }
            item {
                Text("Moods & genres", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val moods = listOf("Chill" to Color(0xFF5D331B), "Commute" to Color(0xFF6B6520))
                    moods.forEachIndexed { i, (label, bg) ->
                        val chip = chips.firstOrNull { it.label.equals(label, true) } ?: chips.getOrNull(i + 1) ?: chips.first()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(112.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.verticalGradient(listOf(bg.copy(alpha = 0.9f), Color(0xFF181414))))
                                .clickable { onSelectChip(chip); musicSection = "Home" }
                                .padding(14.dp)
                        ) {
                            Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart))
                        }
                    }
                }
            }
            item { Text("New music videos", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp)) }
            items(songs.drop(2), key = { "ex_${it.id}" }) { s ->
                Row(modifier = Modifier.fillMaxWidth().clickable { onPlaySong(s) }.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AsyncImage(model = s.thumbnailUrl, contentDescription = s.title, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1A1C22)))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.channelName, color = Color.White.copy(alpha = 0.62f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Outlined.Headphones, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(19.dp))
                }
            }
        } else {
            // Mood / Category pill bar matching MeeTune screenshot
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(chips, key = { it.id }) { chip ->
                        val sel = chip.id == activeChip.id
                        Box(modifier = Modifier.clip(CircleShape).background(if (sel) Color.White else Color.Transparent).clickable { onSelectChip(chip) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(chip.label, color = if (sel) Color.Black else Color.White, fontSize = 15.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }

            if (isLoading && songs.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(60.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFFF2D55)) } }
            } else if (songs.isNotEmpty()) {
                // Big tall full-bleed cover poster cards ("Positive vibes only") matching MeeTune screenshot!
                item {
                    Text("Positive vibes only", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(songs.take(6), key = { "tall_${it.id}" }) { s ->
                            Box(
                                modifier = Modifier
                                    .width(204.dp)
                                    .height(278.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color(0xFF14161D))
                                    .clickable { onPlaySong(s) }
                            ) {
                                AsyncImage(model = s.thumbnailUrl, contentDescription = s.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = arrayOf(0.0f to Color.Transparent, 0.52f to Color.Transparent, 1.0f to Color.Black.copy(alpha = 0.88f)))))
                                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(s.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, lineHeight = 22.sp, overflow = TextOverflow.Ellipsis)
                                    Text(s.channelName, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Square cover shelf ("Trending Hits" / "Indian Music") matching MeeTune screenshot!
                item {
                    Text(if (activeChip.id == "hindi" || activeChip.id == "bangla") "${activeChip.label} Music" else "Trending Hits", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(songs.drop(3).take(10).ifEmpty { songs }, key = { "sq_${it.id}" }) { s ->
                            Column(modifier = Modifier.width(156.dp).clickable { onPlaySong(s) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1C22))) {
                                    AsyncImage(model = s.thumbnailUrl, contentDescription = s.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    Box(modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.56f)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(s.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.channelName, color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { onOpenArtist(s.channelId, s.channelName, s.channelAvatarUrl) })
                            }
                        }
                    }
                }

                // "Because you played ..." + "Play all"
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Because you played", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
                            Text(songs.first().title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("Play all", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onPlaySong(songs.first()) })
                    }
                }
                items(songs, key = { "ms_${it.id}" }) { s ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { onPlaySong(s) }.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AsyncImage(model = s.thumbnailUrl, contentDescription = s.title, contentScale = ContentScale.Crop, modifier = Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1A1C22)))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(s.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.channelName, color = Color.White.copy(alpha = 0.62f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { onOpenArtist(s.channelId, s.channelName, s.channelAvatarUrl) })
                        }
                        Icon(Icons.Outlined.Headphones, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TubeMeeTuneFullPlayer(
    song: TubeVideo,
    exoPlayer: ExoPlayer,
    playback: TubeResolvedPlayback?,
    lyrics: List<TubeLyricLine>,
    showLyrics: Boolean,
    audioSpecLabel: String,
    isLiked: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenArtist: () -> Unit,
    onSelectAudioQuality: (TubeQualityStream) -> Unit,
    onSwitchToVideo: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDownloadClick: () -> Unit,
    onMinimize: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var posMs by remember { mutableLongStateOf(0L) }
    var durMs by remember { mutableLongStateOf(0L) }
    var showAudioPicker by remember { mutableStateOf(false) }

    DisposableEffect(exoPlayer) {
        val l = object : Player.Listener { override fun onIsPlayingChanged(p: Boolean) { isPlaying = p } }
        exoPlayer.addListener(l)
        onDispose { exoPlayer.removeListener(l) }
    }
    LaunchedEffect(exoPlayer) {
        while (true) { posMs = exoPlayer.currentPosition.coerceAtLeast(0L); durMs = exoPlayer.duration.coerceAtLeast(0L); delay(300L) }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A080C))) {
        AsyncImage(model = song.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(72.dp) else Modifier))
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x88000000), Color(0xBB08070B), Color(0xEE040406)))))

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onMinimize), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.KeyboardArrowDown, "Minimize", tint = Color.White)
                }
                Box(modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape).clickable(onClick = onSwitchToVideo).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text("Song · Video", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onDownloadClick), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Download, "Download", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable { showAudioPicker = true }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.GraphicEq, "Audio Quality", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (showLyrics) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                    if (lyrics.isEmpty()) Text("No synced lyrics found for this track.", color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp)
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(lyrics) { ln ->
                            val active = ln.timeMs <= posMs && (lyrics.firstOrNull { it.timeMs > posMs }?.timeMs ?: Long.MAX_VALUE) > ln.timeMs
                            Text(ln.text, color = if (active) Color.White else Color.White.copy(alpha = 0.42f), fontSize = if (active) 22.sp else 18.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, lineHeight = 28.sp)
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    AsyncImage(model = song.thumbnailUrl, contentDescription = song.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth(0.86f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Color(0xFF1A1C22)))
                    // Real MeeTune audio format badge pill!
                    Box(modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape).clickable { showAudioPicker = true }.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text(audioSpecLabel, color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).clickable(onClick = onOpenArtist)) {
                        Text(playback?.title ?: song.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(playback?.channelName ?: song.channelName, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder, "Like", tint = if (isLiked) Color(0xFFFF2D55) else Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onToggleLike))
                }
                val prog = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
                Slider(value = prog, onValueChange = { if (durMs > 0L) exoPlayer.seekTo((it * durMs).toLong()) }, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.28f)))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(posMs), color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp)
                    Text(formatTime(durMs), color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Shuffle, "Shuffle", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                    Icon(Icons.Outlined.SkipPrevious, "Prev", tint = Color.White, modifier = Modifier.size(34.dp).clickable(onClick = onPrev))
                    Box(modifier = Modifier.size(66.dp).clip(CircleShape).background(Color.White).clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }, contentAlignment = Alignment.Center) {
                        Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(36.dp))
                    }
                    Icon(Icons.Outlined.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp).clickable(onClick = onNext))
                    Icon(Icons.Outlined.Lyrics, "Lyrics", tint = if (showLyrics) Color(0xFFFF4D8D) else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp).clickable(onClick = onToggleLyrics))
                }
            }
        }

        if (showAudioPicker) {
            val audios = playback?.audioStreams.orEmpty()
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { showAudioPicker = false }, contentAlignment = Alignment.Center) {
                Column(modifier = Modifier.width(280.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xF0171A22)).border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Audio Quality", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    audios.forEach { a ->
                        Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)).clickable { onSelectAudioQuality(a); showAudioPicker = false }.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(a.audioSpecLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── YOU TAB, ACCOUNTS, SUBSCRIPTIONS, SETTINGS, SEARCH, DOWNLOADS ─────────────────────────

@Composable
private fun TubeYouMeeTubeView(
    account: TubeAccountInfo,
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
    val libraryTiles = remember { listOf(Icons.Outlined.Subscriptions to "Subscriptions", Icons.Outlined.Download to "Downloads", Icons.Outlined.Schedule to "Watch later", Icons.Outlined.ThumbUp to "Liked videos", Icons.Outlined.PlaylistPlay to "Playlists", Icons.Outlined.VideoLibrary to "My videos") }
    val exploreTiles = remember { listOf(Icons.Outlined.ChildCare to "Kids", Icons.Outlined.LocalFireDepartment to "Hype", Icons.Outlined.EmojiEvents to "Sports", Icons.Outlined.Radio to "Live", Icons.Outlined.SportsEsports to "Gaming", Icons.Outlined.Newspaper to "News", Icons.Outlined.MusicNote to "Music") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = arrayOf(0.0f to Color(0xFF1E0B0E), 0.35f to Color(0xFF0A080A), 1.0f to Color(0xFF040506)))),
        contentPadding = PaddingValues(top = 74.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.statusBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(modifier = Modifier.size(72.dp).clip(CircleShape).background(Color(0xFF1E2025)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                        if (!account.avatarUrl.isNullOrBlank()) AsyncImage(model = account.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Outlined.Person, null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (account.isSignedIn) account.displayName else "Sign in", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(if (account.isSignedIn && account.handle.isNotBlank()) account.handle else "Ad-free · v$moduleVersion · $moduleSizeLabel", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x1FFFFFFF)).border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.weight(1f).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).clickable(onClick = onOpenAccounts).padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text("Accounts", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(modifier = Modifier.weight(1f).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).clickable(onClick = onOpenSettings).padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text("Settings", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.clickable(onClick = onOpenHistory), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("History", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                if (history.isEmpty()) Text("No watch history yet.", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                else LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(history.take(12), key = { it.id }) { v ->
                        Column(modifier = Modifier.width(156.dp).clickable { onOpenHistoryVideo(v) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9.5f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1A1C22))) {
                                AsyncImage(model = v.thumbnailUrl, contentDescription = v.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                if (v.isShort) {
                                    Box(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.78f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                        Text("SHORTS", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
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
        item { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Library", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold); TubeTileGridCard(libraryTiles, onOpenLibraryTile) } }
        item { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Explore", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold); TubeTileGridCard(exploreTiles, onOpenExploreTile) } }
    }
}

@Composable
private fun TubeTileGridCard(tiles: List<Pair<ImageVector, String>>, onTileClick: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x1FFFFFFF)).border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(4).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (icon, label) ->
                    Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF)).border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).clickable { onTileClick(label) }.padding(vertical = 14.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
                        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TubeAccountsSubPage(account: TubeAccountInfo, onSignIn: () -> Unit, onSignOut: () -> Unit, onSyncNow: () -> Unit, onBack: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onBack)); Text("Accounts", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) } }
        item {
            Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0x1FFFFFFF)).border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (account.isSignedIn) "Signed in as ${account.displayName}" else "Use without account", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(if (account.isSignedIn) "Subscriptions, Watch History, Likes, and Comments sync with your real YouTube account." else "Sign in with Google to sync your real YouTube subscriptions, history, liked videos, and post comments.", color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp, lineHeight = 18.sp)
                if (account.isSignedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onSyncNow).padding(vertical = 11.dp), contentAlignment = Alignment.Center) { Text("Sync Now", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                        Box(modifier = Modifier.weight(1f).clip(CircleShape).background(TubeRed).clickable(onClick = onSignOut).padding(vertical = 11.dp), contentAlignment = Alignment.Center) { Text("Sign Out", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color.White).clickable(onClick = onSignIn).padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Text("+ Sign in to YouTube", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun TubeSubscriptionsSubPage(channels: List<TubeSubscribedChannel>, isSignedIn: Boolean, onSignIn: () -> Unit, onOpenChannel: (TubeSubscribedChannel) -> Unit, onBack: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onBack)); Text("Subscriptions", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) } }
        if (!isSignedIn) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 24.dp)) {
                    Text("Sign in to view and open all your subscribed YouTube channels.", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                    Box(modifier = Modifier.clip(CircleShape).background(Color.White).clickable(onClick = onSignIn).padding(horizontal = 20.dp, vertical = 10.dp)) { Text("Sign in with Google", color = Color.Black, fontWeight = FontWeight.Bold) }
                }
            }
        } else if (channels.isEmpty()) {
            item { Text("No channels loaded yet. Pull to refresh or sign in again.", color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 20.dp)) }
        } else {
            items(channels, key = { it.channelId }) { ch ->
                Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x1FFFFFFF)).clickable { onOpenChannel(ch) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF252932)), contentAlignment = Alignment.Center) {
                        if (!ch.avatarUrl.isNullOrBlank()) AsyncImage(model = ch.avatarUrl, contentDescription = ch.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text(ch.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.name, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        if (ch.subscriberLabel.isNotBlank()) Text(ch.subscriberLabel, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun TubeSettingsSubPage(
    account: TubeAccountInfo,
    defaultQuality: String,
    audioOnly: Boolean,
    autoplayNext: Boolean,
    sponsorSkip: Boolean,
    moduleVersion: String,
    moduleSizeLabel: String,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onCycleQuality: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onToggleSponsorSkip: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearWatchHistory: () -> Unit,
    onExitToKizaku: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onBack)); Text("YouTube Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) } }
        item { TubeSettingActionRow(if (account.isSignedIn) "Account: ${account.displayName}" else "Sign in to YouTube", if (account.isSignedIn) "Tap to sign out" else "Sync subscriptions, history & comments", if (account.isSignedIn) onSignOut else onOpenSignIn) }
        item { TubeSettingActionRow("Default playback quality", if (defaultQuality == "Auto") "Auto (720p/1080p H.264)" else "${defaultQuality}p", onCycleQuality) }
        item { TubeSettingToggleRow("Audio-only background mode", "Play audio streams without video rendering", audioOnly, onToggleAudioOnly) }
        item { TubeSettingToggleRow("Autoplay next video", "Play related videos automatically", autoplayNext, onToggleAutoplay) }
        item { TubeSettingToggleRow("Skip sponsor segments", "Automatically skip promos and intros", sponsorSkip, onToggleSponsorSkip) }
        item { TubeSettingActionRow("Clear search history", "Remove saved YouTube searches", onClearSearchHistory) }
        item { TubeSettingActionRow("Clear watch history", "Remove local watch history", onClearWatchHistory) }
        item { TubeSettingActionRow("Engine module", "v$moduleVersion · $moduleSizeLabel installed", {}) }
        item { Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(CircleShape).background(TubeRed).clickable(onClick = onExitToKizaku).padding(vertical = 13.dp), contentAlignment = Alignment.Center) { Text("Exit to Kizaku", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) } }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun TubeSettingToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF)).border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp) }
        Switch(checked = checked, onCheckedChange = { onToggle() }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = TubeRed))
    }
}

@Composable
private fun TubeSettingActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF)).border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp) }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.5f))
    }
}

@Composable
private fun TubeSimpleListSubPage(title: String, emptyText: String, videos: List<TubeVideo>, isLoading: Boolean = false, onOpenVideo: (TubeVideo) -> Unit, onOpenChannel: (String, String, String?) -> Unit, onBack: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding(), contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(26.dp).clickable(onClick = onBack)); Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) } }
        when {
            isLoading -> item { Box(Modifier.fillMaxWidth().padding(64.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TubeRed) } }
            videos.isEmpty() -> item { Text(emptyText, color = Color.White.copy(alpha = 0.62f), fontSize = 13.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(24.dp)) }
            else -> items(videos, key = { "sub_${it.id}" }) { v -> TubeVideoFeedCard(v, { onOpenVideo(v) }, { onOpenChannel(v.channelId, v.channelName, v.channelAvatarUrl) }) }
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
    onOpenChannel: (String, String, String?) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onBack: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    val filters = remember { listOf("All", "Videos", "Shorts", "Music") }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF000000)).statusBarsPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Row(modifier = Modifier.weight(1f).height(42.dp).clip(CircleShape).background(Color(0x1FFFFFFF)).border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(value = query, onValueChange = onQueryChange, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 15.sp), cursorBrush = SolidColor(TubeRed), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); onSubmit(query) }), modifier = Modifier.fillMaxWidth().focusRequester(focusRequester), decorationBox = { inner -> if (query.isEmpty()) Text("Search for videos", color = Color.White.copy(alpha = 0.48f), fontSize = 15.sp); inner() })
                }
                if (query.isNotEmpty()) Icon(Icons.Rounded.Close, "Clear", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp).clickable { onQueryChange("") })
            }
            Icon(Icons.Outlined.MusicNote, "YT Music", tint = Color.White.copy(alpha = 0.86f), modifier = Modifier.size(22.dp).clickable(onClick = onOpenMusicMode))
            Icon(Icons.Outlined.Mic, "Voice", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
            Icon(Icons.Outlined.Tune, "Shorts filter", tint = if (activeFilter == "Shorts") TubeRed else Color.White.copy(alpha = 0.86f), modifier = Modifier.size(22.dp).clickable { onSelectFilter(if (activeFilter == "Shorts") "All" else "Shorts") })
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters, key = { it }) { f ->
                val sel = f == activeFilter
                Box(modifier = Modifier.clip(CircleShape).background(if (sel) Color.White else Color(0xFF1B1C21)).clickable { onSelectFilter(f) }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(f, color = if (sel) Color.Black else Color.White, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
        if (isSearching) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TubeRed) }
        else if (searchSubmitted && results.isNotEmpty()) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(results, key = { it.id }) { v -> TubeVideoFeedCard(v, { onOpenVideo(v) }, { onOpenChannel(v.channelId, v.channelName, v.channelAvatarUrl) }) }
            }
        } else {
            val listItems = if (query.isNotBlank() && suggestions.isNotEmpty()) suggestions else recentSearches
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                items(listItems, key = { it }) { item ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { keyboard?.hide(); onSubmit(item) }.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(if (query.isBlank()) Icons.Outlined.History else Icons.Outlined.Search, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
                        Text(item, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (query.isBlank()) Icon(Icons.Outlined.Close, "Remove", tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp).clickable { onRemoveRecent(item) })
                        else Icon(Icons.Outlined.ArrowOutward, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TubeDownloadsView(
    downloads: List<TubeSavedDownload>,
    packProgress: TubeShortsPackProgress?,
    moduleVersion: String,
    moduleSizeLabel: String,
    onPlayOffline: (TubeSavedDownload) -> Unit,
    onOpenOfflineShortsPager: () -> Unit,
    onOpenShortsPackDialog: () -> Unit,
    onDeleteDownload: (TubeSavedDownload) -> Unit,
    onOpenKizakuDownloads: () -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    val validDownloads = remember(downloads.size, downloads.firstOrNull()?.localPath) {
        downloads.filter { File(it.localPath).exists() }
    }
    val offlineShortsCount = validDownloads.count { it.video.isShort || it.qualityLabel.contains("Short", ignoreCase = true) }
    val filtered = when (filter) {
        "Shorts" -> validDownloads.filter { it.video.isShort || it.qualityLabel.contains("Short", ignoreCase = true) }
        "Videos" -> validDownloads.filter { !it.video.isShort && !it.qualityLabel.contains("Audio", ignoreCase = true) && !it.qualityLabel.contains("Short", ignoreCase = true) }
        "Audio" -> validDownloads.filter { it.qualityLabel.contains("Audio", ignoreCase = true) }
        else -> validDownloads
    }
    val filters = remember { listOf("All", "Videos", "Shorts", "Audio") }

    LazyColumn(modifier = Modifier.fillMaxSize().background(Color(0xFF060709)), contentPadding = PaddingValues(top = 86.dp, start = 16.dp, end = 16.dp, bottom = 116.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF15171D)).border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    TubeYouTubeLogoMark(modifier = Modifier.size(width = 28.dp, height = 22.dp))
                    Column { Text("Kizaku YouTube", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold); Text("v$moduleVersion · $moduleSizeLabel · ${validDownloads.size} saved", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp) }
                }
                Box(modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onOpenKizakuDownloads).padding(horizontal = 12.dp, vertical = 7.dp)) {
                    Text("Kizaku Downloads", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1E1318))
                        .border(0.75.dp, TubeRed.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenShortsPackDialog)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        if (packProgress?.isRunning == true) "Saving ${packProgress.completedCount}/${packProgress.targetCount}" else "Download Shorts Pack",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (packProgress?.isRunning == true) "Tap to view progress" else "Save 20–1000 Shorts offline",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF131A24))
                        .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                        .clickable(enabled = offlineShortsCount > 0, onClick = onOpenOfflineShortsPager)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Offline Shorts ($offlineShortsCount)",
                        color = if (offlineShortsCount > 0) Color.White else Color.White.copy(alpha = 0.5f),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (offlineShortsCount > 0) "Scroll TikTok-style offline" else "Download Shorts first",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 11.sp
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters, key = { it }) { f ->
                    val sel = f == filter
                    Box(modifier = Modifier.clip(CircleShape).background(if (sel) Color.White else Color.White.copy(alpha = 0.10f)).clickable { filter = f }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        Text(f, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (filtered.isEmpty()) item { Column(modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Icons.Outlined.Download, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(40.dp)); Text("No offline items in $filter", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); Text("Tap Save inside any video or use Download Shorts Pack.", color = Color.White.copy(alpha = 0.58f), fontSize = 12.5.sp) } }
        else items(filtered, key = { "${it.localPath}_${it.qualityLabel}" }) { item ->
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x1FFFFFFF)).clickable { onPlayOffline(item) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AsyncImage(model = item.video.thumbnailUrl, contentDescription = item.video.title, contentScale = ContentScale.Crop, modifier = Modifier.width(if (item.video.isShort) 62.dp else 104.dp).aspectRatio(if (item.video.isShort) 9f / 14f else 16f / 9f).clip(RoundedCornerShape(10.dp)))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.video.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${item.qualityLabel} · ${KizakuModulesStore.formatBytes(item.sizeBytes)}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                }
                Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF6B81), modifier = Modifier.size(22.dp).clickable { onDeleteDownload(item) })
            }
        }
    }
}

private const val KEY_SAVED_DOWNLOADS_JSON = "tube_saved_downloads_json"
private const val KEY_WATCH_HISTORY_JSON = "tube_watch_history_json"
private const val KEY_WATCH_LATER_JSON = "tube_watch_later_json"
private const val KEY_BLOCKED_CHANNELS = "tube_blocked_channels"
private const val KEY_NOT_INTERESTED_IDS = "tube_not_interested_ids"
private const val KEY_PINNED_CHANNELS = "tube_pinned_channels"
private const val KEY_SEEN_SHORT_IDS = "tube_seen_short_ids"

private fun loadSavedTubeVideoList(context: Context, key: String): List<TubeVideo> = runCatching {
    val raw = context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
        .getString(key, "").orEmpty()
    if (raw.isBlank()) return@runCatching emptyList()
    val arr = JSONArray(raw)
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            add(
                TubeVideo(
                    id = id,
                    title = o.optString("title"),
                    channelName = o.optString("channelName"),
                    channelId = o.optString("channelId"),
                    channelHandle = o.optString("channelHandle"),
                    channelAvatarUrl = o.optString("channelAvatarUrl").ifBlank { null },
                    thumbnailUrl = o.optString("thumbnailUrl"),
                    durationLabel = o.optString("durationLabel"),
                    viewCountLabel = o.optString("viewCountLabel"),
                    publishedLabel = o.optString("publishedLabel"),
                    isShort = o.optBoolean("isShort", false)
                )
            )
        }
    }
}.getOrDefault(emptyList())

private fun saveSavedTubeVideoList(context: Context, key: String, items: List<TubeVideo>) {
    runCatching {
        val arr = JSONArray()
        items.forEach { v ->
            arr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("title", v.title)
                    put("channelName", v.channelName)
                    put("channelId", v.channelId)
                    put("channelHandle", v.channelHandle)
                    put("channelAvatarUrl", v.channelAvatarUrl.orEmpty())
                    put("thumbnailUrl", v.thumbnailUrl)
                    put("durationLabel", v.durationLabel)
                    put("viewCountLabel", v.viewCountLabel)
                    put("publishedLabel", v.publishedLabel)
                    put("isShort", v.isShort)
                }
            )
        }
        context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
            .edit().putString(key, arr.toString()).apply()
    }
}

@Composable
private fun TubeVideoMoreMenuSheet(
    video: TubeVideo,
    isSaved: Boolean,
    isSubscribed: Boolean,
    isPinned: Boolean,
    onSaveWatchLater: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onPlayNext: () -> Unit,
    onNotInterested: () -> Unit,
    onBlockChannel: () -> Unit,
    onOpenChannel: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onPinChannel: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.60f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(Color(0xF514161D))
                .border(0.85.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .navigationBarsPadding()
                .clickable(enabled = false) {}
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.30f))
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = video.title,
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val rows = listOf(
                Triple(Icons.Outlined.PlaylistPlay, if (isSaved) "Remove from Watch later" else "Save to Watch later", onSaveWatchLater),
                Triple(Icons.Outlined.Download, "Download", onDownload),
                Triple(Icons.Outlined.Share, "Share", onShare),
                Triple(Icons.Outlined.SkipNext, "Play next", onPlayNext),
                Triple(Icons.Outlined.Close, "Not interested", onNotInterested),
                Triple(Icons.Outlined.DeleteOutline, "Block the channel", onBlockChannel),
                Triple(Icons.Outlined.Person, "Open channel", onOpenChannel),
                Triple(Icons.Outlined.Subscriptions, if (isSubscribed) "Unsubscribe" else "Subscribe", onToggleSubscribe),
                Triple(Icons.Outlined.BookmarkBorder, if (isPinned) "Unpin channel from You" else "Pin channel to You", onPinChannel)
            )
            rows.forEach { (icon, label, action) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
                    Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun loadSavedTubeDownloads(context: Context): List<TubeSavedDownload> = runCatching {
    val raw = context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
        .getString(KEY_SAVED_DOWNLOADS_JSON, "")
        .orEmpty()
    if (raw.isBlank()) return@runCatching emptyList()
    val arr = JSONArray(raw)
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val path = o.optString("localPath")
            if (path.isBlank() || !File(path).exists()) continue
            val v = TubeVideo(
                id = o.optString("id"),
                title = o.optString("title"),
                channelName = o.optString("channelName"),
                channelId = o.optString("channelId"),
                channelHandle = o.optString("channelHandle"),
                thumbnailUrl = o.optString("thumbnailUrl"),
                viewCountLabel = o.optString("viewCountLabel"),
                isShort = o.optBoolean("isShort", false)
            )
            add(
                TubeSavedDownload(
                    video = v,
                    localPath = path,
                    sizeBytes = File(path).length().takeIf { it > 0L } ?: o.optLong("sizeBytes"),
                    qualityLabel = o.optString("qualityLabel", "Saved"),
                    savedAtMs = o.optLong("savedAtMs", System.currentTimeMillis())
                )
            )
        }
    }
}.getOrDefault(emptyList())

private fun saveSavedTubeDownloads(context: Context, items: List<TubeSavedDownload>) {
    runCatching {
        val arr = JSONArray()
        items.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.video.id)
                    put("title", d.video.title)
                    put("channelName", d.video.channelName)
                    put("channelId", d.video.channelId)
                    put("channelHandle", d.video.channelHandle)
                    put("thumbnailUrl", d.video.thumbnailUrl)
                    put("viewCountLabel", d.video.viewCountLabel)
                    put("isShort", d.video.isShort)
                    put("localPath", d.localPath)
                    put("sizeBytes", d.sizeBytes)
                    put("qualityLabel", d.qualityLabel)
                    put("savedAtMs", d.savedAtMs)
                }
            )
        }
        context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVED_DOWNLOADS_JSON, arr.toString())
            .apply()
    }
}

private fun loadTubeHistory(context: Context, key: String): List<String> =
    context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE).getString(key, "").orEmpty().split("\n").map { it.trim() }.filter { it.isNotEmpty() }

private fun saveTubeHistory(context: Context, key: String, items: List<String>) {
    context.getSharedPreferences("kizaku_tube_prefs", Context.MODE_PRIVATE).edit().putString(key, items.joinToString("\n")).apply()
}

@Composable
private fun TubeGlassChips(active: TubeCategoryChip, backdrop: com.kestrel.core.designsystem.GlassBackdrop, onSelect: (TubeCategoryChip) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val hasBlurApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val config = remember { com.kestrel.core.designsystem.LiquidGlassUiConfig(enabled = true, blurPercent = 96) }
    LazyRow(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .liquidGlassSurface(22.dp, true, Color(0xFF282C36), backdrop, config, bar = true)
            .background(if (hasBlurApi) Color(0x881A1D24) else Color(0xDD1A1D24))
            .border(0.75.dp, Color.White.copy(alpha = 0.20f), shape),
        contentPadding = PaddingValues(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(DefaultTubeCategories, key = { it.id }) { chip ->
            val selected = chip.id == active.id
            val fill by androidx.compose.animation.animateColorAsState(if (selected) Color.White else Color.Transparent, label = "chip")
            Box(Modifier.clip(CircleShape).background(fill).clickable { onSelect(chip) }.padding(horizontal = 14.dp, vertical = 7.dp)) {
                Text(chip.label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}
