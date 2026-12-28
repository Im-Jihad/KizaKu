// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.kestrel.feature.music.model.MusicTrack
import com.kestrel.feature.music.viewmodel.MusicExperienceViewModel
import com.kestrel.feature.music.viewmodel.MusicViewModel

@OptIn(UnstableApi::class)
@Composable
fun MusicExperienceHost(
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    onOpenStudioEqualizer: (() -> Unit)? = null,
    musicViewModel: MusicViewModel = hiltViewModel(),
    expViewModel: MusicExperienceViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val browseState by musicViewModel.browseState.collectAsStateWithLifecycle()
    val playerState by musicViewModel.playerState.collectAsStateWithLifecycle()

    val settings by expViewModel.settings.collectAsStateWithLifecycle()
    val onboarding by expViewModel.onboarding.collectAsStateWithLifecycle()
    val homeSections by expViewModel.homeSections.collectAsStateWithLifecycle()
    val featuredStations by expViewModel.featuredStations.collectAsStateWithLifecycle()
    val popularStations by expViewModel.popularStations.collectAsStateWithLifecycle()
    val favouriteStations by expViewModel.favouriteStations.collectAsStateWithLifecycle()
    val radioGenres by expViewModel.radioGenres.collectAsStateWithLifecycle()
    val radioCountries by expViewModel.radioCountries.collectAsStateWithLifecycle()
    val isRadioLoading by expViewModel.isRadioLoading.collectAsStateWithLifecycle()
    val radioError by expViewModel.radioError.collectAsStateWithLifecycle()
    val activeRadio by expViewModel.activeRadioStation.collectAsStateWithLifecycle()
    val isRadioPlaying by expViewModel.isRadioPlaying.collectAsStateWithLifecycle()

    val mornyeCatalogue by expViewModel.mornyeCatalogue.collectAsStateWithLifecycle()
    val mornyeInstalled by expViewModel.mornyeInstalled.collectAsStateWithLifecycle()
    val isMornyeLoading by expViewModel.isMornyeLoading.collectAsStateWithLifecycle()
    val mornyeError by expViewModel.mornyeError.collectAsStateWithLifecycle()

    val eqState by expViewModel.eqState.collectAsStateWithLifecycle()
    val stats7d by expViewModel.stats7d.collectAsStateWithLifecycle()
    val stats30d by expViewModel.stats30d.collectAsStateWithLifecycle()
    val stats365d by expViewModel.stats365d.collectAsStateWithLifecycle()
    val cacheBytes by expViewModel.cacheBytes.collectAsStateWithLifecycle()
    val coverCacheBytes by expViewModel.coverCacheBytes.collectAsStateWithLifecycle()
    val statusToast by expViewModel.statusToast.collectAsStateWithLifecycle()

    var activeSettingsPage by rememberSaveable { mutableStateOf<MusicSettingsPage?>(null) }

    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("KizaKu")
    }

    LaunchedEffect(browseState.toastMessage) {
        val msg = browseState.toastMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        musicViewModel.dismissToast()
    }

    LaunchedEffect(statusToast) {
        val msg = statusToast ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        expViewModel.dismissStatusToast()
    }

    LaunchedEffect(Unit) {
        musicViewModel.ensureHomeLoaded()
    }

    // Bind AudioFX Equalizer engine to the active MusicPlaybackController audio session.
    LaunchedEffect(playerState.currentTrack?.videoId, playerState.isPlaying) {
        if (playerState.currentTrack == null || !playerState.isPlaying) return@LaunchedEffect
        val sessionId = runCatching {
            musicViewModel.playbackController.exoPlayer.audioSessionId
        }.getOrDefault(0)
        expViewModel.attachAudioEffectsToSession(sessionId)
    }

    if (activeSettingsPage != null) {
        BackHandler { activeSettingsPage = null }
        MusicSettingsHubScreen(
            settings = settings,
            eqState = eqState,
            stats7d = stats7d,
            stats30d = stats30d,
            stats365d = stats365d,
            appVersionName = versionName,
            cacheBytes = cacheBytes,
            coverCacheBytes = coverCacheBytes,
            installedExtensionsCount = mornyeInstalled.size,
            onUpdateSettings = expViewModel::updateSettings,
            onUpdateEq = expViewModel::updateEq,
            onEqPreset = expViewModel::selectEqPreset,
            onEqBandGain = expViewModel::setEqBandGain,
            onEqBypass = expViewModel::setEqBypass,
            onClearListeningHistory = expViewModel::clearListeningHistory,
            onClearAllCache = expViewModel::clearAllCache,
            onClearCoverCache = expViewModel::clearCoverCache,
            onOpenExtensionsTab = { activeSettingsPage = null },
            onClose = { activeSettingsPage = null },
            initialPage = activeSettingsPage ?: MusicSettingsPage.HUB
        )
        return
    }

    val providerOptions = remember(browseState.echoProviders) {
        buildList<Pair<String?, String>> {
            add(null to "YouTube Music")
            browseState.echoProviders.forEach { add(it.id to it.name) }
        }
    }

    val flatSearchResults = remember(browseState.searchResults) {
        browseState.searchResults.flatMap { it.items }
    }

    val radioAsTrack = remember(activeRadio) {
        activeRadio?.let { station ->
            MusicTrack(
                videoId = "radio:${station.stationUuid}",
                title = station.name,
                artist = "${station.country.ifBlank { "Live Radio" }} • ${station.codec.ifBlank { "STREAM" }}",
                thumbnailUrl = station.faviconUrl,
                durationSeconds = 0
            )
        }
    }

    val displayedTrack = radioAsTrack ?: playerState.currentTrack
    val displayedPlaying = if (radioAsTrack != null) isRadioPlaying else playerState.isPlaying
    val displayedQuality = if (radioAsTrack != null) {
        val kbps = activeRadio?.bitrateKbps ?: 0
        if (kbps > 0) "LIVE ${kbps}k" else "LIVE RADIO"
    } else {
        playerState.audioCodecLabel
    }

    val callbacks = remember(musicViewModel, expViewModel, onOpenStudioEqualizer) {
        MusicExperienceCallbacks(
            onOpenSettings = {
                expViewModel.refreshCacheAndStats()
                activeSettingsPage = MusicSettingsPage.HUB
            },
            onOpenStats = {
                expViewModel.refreshCacheAndStats()
                activeSettingsPage = MusicSettingsPage.STATS
            },
            onOpenEqualizer = {
                if (onOpenStudioEqualizer != null) {
                    onOpenStudioEqualizer()
                } else {
                    activeSettingsPage = MusicSettingsPage.EQUALIZER
                }
            },
            onOpenTelegramSearch = {
                musicViewModel.showToast("Open Search → Telegram button to search Telegram movies & music")
            },
            onPlayTrack = { track ->
                expViewModel.stopRadio()
                musicViewModel.playTrack(track, openPlayer = false)
            },
            onPlayQueue = { queue, startIndex ->
                expViewModel.stopRadio()
                val first = queue.getOrNull(startIndex) ?: return@MusicExperienceCallbacks
                musicViewModel.playTrack(first, queue = queue, openPlayer = false)
            },
            onOpenCollection = { card ->
                musicViewModel.onCardClick(card, emptyList())
            },
            onPlayStation = { station ->
                expViewModel.playRadioStation(station) {
                    if (musicViewModel.playerState.value.isPlaying) {
                        musicViewModel.playbackController.togglePlayPause()
                    }
                }
            },
            onToggleFavouriteStation = expViewModel::toggleFavouriteStation,
            onSelectRadioGenre = expViewModel::selectRadioGenre,
            onSelectRadioCountry = expViewModel::selectRadioCountry,
            onSearchSubmit = { query, providerId ->
                musicViewModel.selectEchoProvider(providerId)
                musicViewModel.onSearchQueryChanged(query)
                musicViewModel.submitSearch()
            },
            onToggleLikeTrack = { track ->
                if (musicViewModel.playerState.value.currentTrack?.videoId == track.videoId) {
                    musicViewModel.playbackController.toggleCurrentTrackLike()
                } else {
                    musicViewModel.playTrack(track)
                    musicViewModel.playbackController.toggleCurrentTrackLike()
                }
            },
            onDownloadTrack = { track ->
                musicViewModel.downloadTrack(track)
            },
            onTogglePlayPause = {
                if (expViewModel.activeRadioStation.value != null) {
                    expViewModel.toggleRadioPlayPause()
                } else {
                    musicViewModel.playbackController.togglePlayPause()
                }
            },
            onNextTrack = {
                expViewModel.stopRadio()
                musicViewModel.playbackController.skipNext()
            },
            onPrevTrack = {
                expViewModel.stopRadio()
                musicViewModel.playbackController.skipPrevious()
            },
            onSeekTo = { ms ->
                if (expViewModel.activeRadioStation.value == null) {
                    musicViewModel.playbackController.seekTo(ms)
                }
            },
            onToggleShuffle = { musicViewModel.playbackController.toggleShuffle() },
            onCycleRepeat = { musicViewModel.playbackController.cycleRepeatMode() },
            onRefreshMornyeRegistry = expViewModel::refreshMornyeRegistry,
            onInstallMornyeExtension = expViewModel::installMornyeExtension,
            onUninstallMornyeExtension = expViewModel::uninstallMornyeExtension,
            onToggleMornyeExtension = expViewModel::toggleMornyeExtension,
            onMoveHomeSection = expViewModel::moveHomeSection,
            onToggleHomeSection = expViewModel::toggleHomeSection,
            onSaveOnboarding = expViewModel::saveOnboarding,
            onDismissDetail = musicViewModel::closeCollection
        )
    }

    if (onClose != null && browseState.activeDetail == null && !browseState.searchActive) {
        BackHandler(onBack = onClose)
    }

    MusicExperienceScreen(
        settings = settings,
        onboarding = onboarding,
        homeSections = homeSections,
        homeShelves = browseState.shelves,
        recentlyPlayed = browseState.recentTracks,
        likedTracks = browseState.likedTracks,
        downloadedTracks = browseState.downloadedTracks,
        searchResults = flatSearchResults,
        searchQuery = browseState.searchQuery,
        isSearching = browseState.isSearching,
        providerOptions = providerOptions,
        selectedProviderId = browseState.selectedEchoProviderId,
        featuredStations = featuredStations,
        popularStations = popularStations,
        favouriteStations = favouriteStations,
        radioGenres = radioGenres,
        radioCountries = radioCountries,
        isRadioLoading = isRadioLoading,
        radioError = radioError,
        mornyeCatalogue = mornyeCatalogue,
        mornyeInstalled = mornyeInstalled,
        isMornyeLoading = isMornyeLoading,
        mornyeError = mornyeError,
        currentTrack = displayedTrack,
        isPlaying = displayedPlaying,
        positionMs = if (radioAsTrack != null) 0L else playerState.positionMs,
        durationMs = if (radioAsTrack != null) 0L else playerState.durationMs,
        shuffleEnabled = playerState.shuffleEnabled,
        qualityBadge = displayedQuality,
        activeDetail = browseState.activeDetail,
        callbacks = callbacks,
        modifier = modifier
    )
}
