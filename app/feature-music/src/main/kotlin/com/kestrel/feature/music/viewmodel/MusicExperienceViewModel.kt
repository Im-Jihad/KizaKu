// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.viewmodel

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.kestrel.feature.music.data.MornyeExtensionRepository
import com.kestrel.feature.music.data.MusicExperienceStore
import com.kestrel.feature.music.model.InstalledMornyeExtension
import com.kestrel.feature.music.model.MornyeRegistryExtension
import com.kestrel.feature.music.model.MusicHomeSectionConfig
import com.kestrel.feature.music.model.MusicHomeSectionType
import com.kestrel.feature.music.model.MusicListeningStatsSummary
import com.kestrel.feature.music.model.MusicOnboardingState
import com.kestrel.feature.music.model.MusicSettingsState
import com.kestrel.feature.music.model.RadioStation
import com.kestrel.feature.music.player.EqualizerPreset
import com.kestrel.feature.music.player.EqualizerState
import com.kestrel.feature.music.player.MusicAudioEffectsEngine
import com.kestrel.feature.music.remote.RadioBrowserClient
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Live Hilt ViewModel backing MusicExperienceScreen, MusicSettingsHubScreen, and MusicEqualizerScreen:
 * - Persisted Music Settings, Onboarding, Edit Home order/visibility, Radio favourites, listening stats
 * - Live Radio Browser stations/genres/countries + real ExoPlayer radio playback
 * - Live Mornye Official Extension Registry sync, SHA-256 download, safe inspection & enable/uninstall
 * - Live AudioFX Equalizer engine bound to both the radio player and MusicPlaybackController session
 */
@OptIn(UnstableApi::class)
@HiltViewModel
class MusicExperienceViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: MusicExperienceStore,
    private val mornyeRepo: MornyeExtensionRepository,
    private val radioClient: RadioBrowserClient,
    val audioEffectsEngine: MusicAudioEffectsEngine
) : ViewModel() {

    val settings: StateFlow<MusicSettingsState> = store.settings
    val onboarding: StateFlow<MusicOnboardingState> = store.onboarding
    val homeSections: StateFlow<List<MusicHomeSectionConfig>> = store.homeSections
    val favouriteStations: StateFlow<List<RadioStation>> = store.favouriteStations

    val mornyeCatalogue: StateFlow<List<MornyeRegistryExtension>> = mornyeRepo.catalogue
    val mornyeInstalled: StateFlow<List<InstalledMornyeExtension>> = mornyeRepo.installed
    val isMornyeLoading: StateFlow<Boolean> = mornyeRepo.isLoading
    val mornyeError: StateFlow<String?> = mornyeRepo.lastError

    val eqState: StateFlow<EqualizerState> = audioEffectsEngine.state

    private val _featuredStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val featuredStations: StateFlow<List<RadioStation>> = _featuredStations.asStateFlow()

    private val _popularStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val popularStations: StateFlow<List<RadioStation>> = _popularStations.asStateFlow()

    private val _radioGenres = MutableStateFlow<List<String>>(emptyList())
    val radioGenres: StateFlow<List<String>> = _radioGenres.asStateFlow()

    private val _radioCountries = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val radioCountries: StateFlow<List<Pair<String, String>>> = _radioCountries.asStateFlow()

    private val _isRadioLoading = MutableStateFlow(false)
    val isRadioLoading: StateFlow<Boolean> = _isRadioLoading.asStateFlow()

    private val _radioError = MutableStateFlow<String?>(null)
    val radioError: StateFlow<String?> = _radioError.asStateFlow()

    private val _activeRadioStation = MutableStateFlow<RadioStation?>(null)
    val activeRadioStation: StateFlow<RadioStation?> = _activeRadioStation.asStateFlow()

    private val _isRadioPlaying = MutableStateFlow(false)
    val isRadioPlaying: StateFlow<Boolean> = _isRadioPlaying.asStateFlow()

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _coverCacheBytes = MutableStateFlow(0L)
    val coverCacheBytes: StateFlow<Long> = _coverCacheBytes.asStateFlow()

    private val _stats7d = MutableStateFlow(store.computeStats(7))
    val stats7d: StateFlow<MusicListeningStatsSummary> = _stats7d.asStateFlow()

    private val _stats30d = MutableStateFlow(store.computeStats(30))
    val stats30d: StateFlow<MusicListeningStatsSummary> = _stats30d.asStateFlow()

    private val _stats365d = MutableStateFlow(store.computeStats(365))
    val stats365d: StateFlow<MusicListeningStatsSummary> = _stats365d.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private var radioPlayer: ExoPlayer? = null

    init {
        refreshRadioHome()
        refreshCacheAndStats()
    }

    fun dismissStatusToast() {
        _statusToast.value = null
    }

    fun updateSettings(transform: (MusicSettingsState) -> MusicSettingsState) {
        store.updateSettings(transform)
    }

    fun saveOnboarding(next: MusicOnboardingState) {
        store.updateOnboarding { next.copy(completed = true) }
    }

    fun moveHomeSection(fromIndex: Int, toIndex: Int) {
        store.moveHomeSection(fromIndex, toIndex)
    }

    fun toggleHomeSection(type: MusicHomeSectionType) {
        store.toggleHomeSectionVisibility(type)
    }

    fun refreshCacheAndStats() {
        viewModelScope.launch {
            val (appCache, coverCache, s7, s30, s365) = withContext(Dispatchers.IO) {
                StatsSnapshot(
                    appCache = store.getAppCacheBytes(),
                    coverCache = store.getCoverCacheBytes(),
                    s7 = store.computeStats(7),
                    s30 = store.computeStats(30),
                    s365 = store.computeStats(365)
                )
            }
            _cacheBytes.value = appCache
            _coverCacheBytes.value = coverCache
            _stats7d.value = s7
            _stats30d.value = s30
            _stats365d.value = s365
        }
    }

    fun clearListeningHistory() {
        store.clearListeningHistory()
        refreshCacheAndStats()
        _statusToast.value = "Listening history cleared"
    }

    fun clearAllCache() {
        viewModelScope.launch(Dispatchers.IO) {
            store.clearAllCaches()
            refreshCacheAndStats()
            _statusToast.value = "Music cache cleared"
        }
    }

    fun clearCoverCache() {
        viewModelScope.launch(Dispatchers.IO) {
            store.clearCoverCache()
            refreshCacheAndStats()
            _statusToast.value = "Cover artwork cache cleared"
        }
    }

    fun refreshRadioHome() {
        if (_isRadioLoading.value) return
        viewModelScope.launch {
            _isRadioLoading.value = true
            _radioError.value = null
            val featuredRes = radioClient.fetchTopStations(limit = 24)
            val popularRes = radioClient.fetchPopularStations(limit = 24)
            val genresRes = radioClient.fetchGenres(limit = 20)
            val countriesRes = radioClient.fetchCountries(limit = 20)

            val favIds = favouriteStations.value.map { it.stationUuid }.toSet()
            featuredRes.onSuccess { list ->
                _featuredStations.value = list.map { it.copy(isFavourite = it.stationUuid in favIds) }
            }.onFailure { err ->
                _radioError.value = err.message ?: "Failed to load radio stations"
            }
            popularRes.onSuccess { list ->
                _popularStations.value = list.map { it.copy(isFavourite = it.stationUuid in favIds) }
            }
            genresRes.onSuccess { _radioGenres.value = it }
            countriesRes.onSuccess { _radioCountries.value = it }
            _isRadioLoading.value = false
        }
    }

    fun selectRadioGenre(genre: String) {
        viewModelScope.launch {
            _isRadioLoading.value = true
            _radioError.value = null
            radioClient.fetchByGenre(genre, limit = 30)
                .onSuccess { list ->
                    val favIds = favouriteStations.value.map { it.stationUuid }.toSet()
                    _popularStations.value = list.map { it.copy(isFavourite = it.stationUuid in favIds) }
                }
                .onFailure { _radioError.value = it.message ?: "Could not load $genre radio" }
            _isRadioLoading.value = false
        }
    }

    fun selectRadioCountry(countryCode: String) {
        viewModelScope.launch {
            _isRadioLoading.value = true
            _radioError.value = null
            radioClient.fetchByCountry(countryCode, limit = 30)
                .onSuccess { list ->
                    val favIds = favouriteStations.value.map { it.stationUuid }.toSet()
                    _popularStations.value = list.map { it.copy(isFavourite = it.stationUuid in favIds) }
                }
                .onFailure { _radioError.value = it.message ?: "Could not load country stations" }
            _isRadioLoading.value = false
        }
    }

    fun toggleFavouriteStation(station: RadioStation) {
        val nowFav = store.toggleFavouriteStation(station)
        val updated = favouriteStations.value.map { it.stationUuid }.toSet()
        _featuredStations.value = _featuredStations.value.map {
            it.copy(isFavourite = it.stationUuid in updated)
        }
        _popularStations.value = _popularStations.value.map {
            it.copy(isFavourite = it.stationUuid in updated)
        }
        _statusToast.value = if (nowFav) "Saved ${station.name}" else "Removed ${station.name}"
    }

    fun playRadioStation(station: RadioStation, onPauseMusicTrack: () -> Unit) {
        onPauseMusicTrack()
        store.recordStationPlayed(station)
        _activeRadioStation.value = station
        val player = ensureRadioPlayer()
        val item = MediaItem.Builder()
            .setMediaId("radio:${station.stationUuid}")
            .setUri(Uri.parse(station.streamUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(station.name)
                    .setArtist(station.country.ifBlank { "Live Radio" })
                    .setArtworkUri(station.faviconUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    .build()
            )
            .build()
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true
    }

    fun toggleRadioPlayPause() {
        val p = radioPlayer ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            p.play()
        }
    }

    fun stopRadio() {
        radioPlayer?.stop()
        _isRadioPlaying.value = false
        _activeRadioStation.value = null
    }

    fun refreshMornyeRegistry() {
        viewModelScope.launch {
            mornyeRepo.refreshRegistry()
                .onFailure { err ->
                    _statusToast.value = err.message ?: "Could not sync Mornye registry"
                }
        }
    }

    fun installMornyeExtension(ext: MornyeRegistryExtension) {
        viewModelScope.launch {
            mornyeRepo.downloadAndInspect(ext)
                .onSuccess { installed ->
                    _statusToast.value = "${ext.name}: ${installed.compatibility.name.lowercase().replace('_', ' ')}"
                }
                .onFailure { err ->
                    _statusToast.value = err.message ?: "Install failed for ${ext.name}"
                }
        }
    }

    fun uninstallMornyeExtension(id: String) {
        mornyeRepo.uninstall(id)
        _statusToast.value = "Extension uninstalled"
    }

    fun toggleMornyeExtension(id: String, enabled: Boolean) {
        val ok = mornyeRepo.setExtensionEnabled(id, enabled)
        if (!ok && enabled) {
            _statusToast.value = "Extension requires unsupported runtime features"
        }
    }

    fun updateEq(transform: (EqualizerState) -> EqualizerState) {
        audioEffectsEngine.updateState(transform)
    }

    fun selectEqPreset(preset: EqualizerPreset) {
        audioEffectsEngine.applyPreset(preset)
    }

    fun setEqBandGain(index: Int, gainDb: Float) {
        audioEffectsEngine.setBandGain(index, gainDb)
    }

    fun setEqBypass(bypassing: Boolean) {
        audioEffectsEngine.setBypassCompare(bypassing)
    }

    fun attachAudioEffectsToSession(sessionId: Int) {
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId != 0) {
            audioEffectsEngine.attachToSession(sessionId)
        }
    }

    private fun ensureRadioPlayer(): ExoPlayer {
        radioPlayer?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
        return ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isRadioPlaying.value = isPlaying
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        attachAudioEffectsToSession(audioSessionId)
                    }
                })
            }
            .also { radioPlayer = it }
    }

    override fun onCleared() {
        runCatching { radioPlayer?.release() }
        radioPlayer = null
        super.onCleared()
    }

    private data class StatsSnapshot(
        val appCache: Long,
        val coverCache: Long,
        val s7: MusicListeningStatsSummary,
        val s30: MusicListeningStatsSummary,
        val s365: MusicListeningStatsSummary
    )
}
