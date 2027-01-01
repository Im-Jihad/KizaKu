// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import androidx.compose.runtime.Immutable

enum class TubeTab(val label: String) {
    HOME("Home"),
    SHORTS("Shorts"),
    SEARCH("Search"),
    DOWNLOADS("Downloads"),
    YOU("You")
}

enum class TubeAppMode {
    VIDEO,
    MUSIC
}

enum class TubeSubPage {
    NONE,
    SETTINGS,
    ACCOUNTS,
    CHANNEL,
    HISTORY,
    WATCH_LATER,
    LIKED,
    SUBSCRIPTIONS,
    PLAYLISTS,
    EXPLORE_FEED
}

@Immutable
data class TubeCategoryChip(
    val id: String,
    val label: String,
    val query: String
)

val DefaultTubeCategories = listOf(
    TubeCategoryChip("all", "All", "popular videos 2026"),
    TubeCategoryChip("subscriptions", "Subscriptions", "new videos today"),
    TubeCategoryChip("music", "Music", "official music videos 2026"),
    TubeCategoryChip("gaming", "Gaming", "gaming highlights 2026"),
    TubeCategoryChip("news", "News", "world news today"),
    TubeCategoryChip("live", "Live", "live stream now"),
    TubeCategoryChip("sports", "Sports", "sports highlights"),
    TubeCategoryChip("movies", "Movies", "official movie trailer 4k"),
    TubeCategoryChip("anime", "Anime", "anime highlights 4k"),
    TubeCategoryChip("kids", "Kids", "kids animation fun"),
    TubeCategoryChip("tech", "Tech", "smartphone tech review 4k")
)

val DefaultTubeMusicChips = listOf(
    TubeCategoryChip("all", "All", "official music video hits"),
    TubeCategoryChip("energize", "Energize", "workout hype music hits"),
    TubeCategoryChip("relax", "Relax", "relaxing chill music"),
    TubeCategoryChip("bangla", "Bangla", "new bangla song official"),
    TubeCategoryChip("hindi", "Hindi", "new hindi song official"),
    TubeCategoryChip("lofi", "Lo-Fi", "lofi hip hop beats"),
    TubeCategoryChip("pop", "Pop", "pop hits 2026"),
    TubeCategoryChip("hiphop", "Hip-Hop", "hip hop rap hits"),
    TubeCategoryChip("phonk", "Phonk", "phonk drift bass boosted")
)

@Immutable
data class TubeAccountInfo(
    val isSignedIn: Boolean = false,
    val displayName: String = "Kizaku YouTube",
    val handle: String = "",
    val email: String = "",
    val avatarUrl: String? = null
)

@Immutable
data class TubeVideo(
    val id: String,
    val title: String,
    val channelName: String,
    val channelId: String = "",
    val channelHandle: String = "",
    val channelAvatarUrl: String? = null,
    val thumbnailUrl: String,
    val durationLabel: String = "",
    val viewCountLabel: String = "",
    val publishedLabel: String = "",
    val likeCountLabel: String = "",
    val commentCountLabel: String = "",
    val isShort: Boolean = false,
    val isLive: Boolean = false,
    val description: String = ""
)

@Immutable
data class TubeShortMeta(
    val videoId: String,
    val channelName: String = "",
    val channelId: String = "",
    val handle: String = "",
    val avatarUrl: String? = null,
    val viewCountLabel: String = "",
    val likeCountLabel: String = "",
    val commentCountLabel: String = "",
    val publishedLabel: String = "",
    val title: String = ""
)

@Immutable
data class TubeFeedPage(
    val videos: List<TubeVideo> = emptyList(),
    val shorts: List<TubeVideo> = emptyList(),
    val continuationToken: String? = null,
    val fromBrowse: Boolean = false
)

@Immutable
data class TubeChannelPage(
    val channelId: String,
    val name: String,
    val handle: String = "",
    val subscriberCountLabel: String = "",
    val videoCountLabel: String = "",
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val description: String = "",
    val isSubscribed: Boolean = false,
    val videos: List<TubeVideo> = emptyList(),
    val shorts: List<TubeVideo> = emptyList(),
    val continuationToken: String? = null
)

@Immutable
data class TubeSubscribedChannel(
    val channelId: String,
    val name: String,
    val avatarUrl: String? = null,
    val subscriberLabel: String = ""
)

@Immutable
data class TubeCaptionTrack(
    val languageCode: String,
    val label: String,
    val url: String
)

@Immutable
data class TubeQualityStream(
    val itag: Int = 0,
    val qualityLabel: String,
    val height: Int,
    val url: String,
    val mimeType: String,
    val userAgent: String,
    val isHls: Boolean = false,
    val isMuxed: Boolean = true,
    val audioOnly: Boolean = false,
    val bitrate: Int = 0,
    val sampleRate: Int = 0,
    val contentLength: Long = 0L,
    val audioTrackId: String = "",
    val audioTrackName: String = "",
    val isDefaultAudio: Boolean = false
) {
    val isAvc1: Boolean get() = mimeType.contains("avc1", ignoreCase = true)
    val isMp4: Boolean get() = mimeType.contains("mp4", ignoreCase = true)
    val isOpus: Boolean get() = mimeType.contains("opus", ignoreCase = true)

    val audioSpecLabel: String
        get() {
            val codec = when {
                isOpus -> "OPUS"
                mimeType.contains("mp4a", ignoreCase = true) -> "AAC"
                else -> "AUDIO"
            }
            val kbps = if (bitrate > 0) "${bitrate / 1000} kbps" else ""
            val khz = if (sampleRate > 0) {
                val k = sampleRate / 1000.0
                if (k == k.toInt().toDouble()) "${k.toInt()} kHz" else "${String.format(java.util.Locale.US, "%.1f", k)} kHz"
            } else ""
            return listOf(codec, kbps, khz).filter { it.isNotBlank() }.joinToString(" · ")
        }
}

@Immutable
data class TubeResolvedPlayback(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long = 0L,
    val viewCountLabel: String = "",
    val description: String = "",
    val clientTag: String = "",
    val clientUserAgent: String = "",
    val hlsUrl: String? = null,
    val muxedStreams: List<TubeQualityStream> = emptyList(),
    val adaptiveVideoStreams: List<TubeQualityStream> = emptyList(),
    val audioStreams: List<TubeQualityStream> = emptyList(),
    val captionTracks: List<TubeCaptionTrack> = emptyList(),
    val commentsContinuation: String? = null,
    val createCommentParams: String? = null
) {
    /** Distinct dubbed/original audio languages (e.g. English original, Hindi, Bangla, Arabic). */
    val audioLanguages: List<TubeQualityStream>
        get() = audioStreams
            .sortedWith(
                compareByDescending<TubeQualityStream> { it.isDefaultAudio }
                    .thenByDescending { it.mimeType.contains("mp4a.40.2", ignoreCase = true) }
                    .thenByDescending { it.bitrate }
                    .thenBy { it.audioTrackName }
            )
            .distinctBy { it.audioTrackId.ifBlank { it.audioTrackName.ifBlank { "${it.itag}_${it.bitrate / 20_000}" } } }
    val videoStreams: List<TubeQualityStream>
        get() = (muxedStreams + adaptiveVideoStreams)
            .distinctBy { it.qualityLabel }
            .sortedWith(
                compareByDescending<TubeQualityStream> { it.height }
                    .thenByDescending { it.isAvc1 }
                    .thenByDescending { it.isMp4 }
                    .thenByDescending { it.isMuxed }
            )

    val audioStream: TubeQualityStream?
        get() = audioStreams
            .sortedWith(
                compareByDescending<TubeQualityStream> { it.mimeType.contains("mp4a.40.2", ignoreCase = true) }
                    .thenByDescending { it.isOpus }
                    .thenByDescending { it.bitrate }
            )
            .firstOrNull()

    /**
     * Picks the most reliable hardware-decoded stream first (avc1 MP4 720p/1080p/480p/360p)
     * so playback starts immediately on every Android device.
     */
    fun pickVideoStream(preferredHeightLabel: String = "Auto"): TubeQualityStream? {
        if (preferredHeightLabel != "Auto") {
            val wanted = preferredHeightLabel.filter { it.isDigit() }.toIntOrNull()
            if (wanted != null) {
                videoStreams.firstOrNull { it.height == wanted && it.isAvc1 }?.let { return it }
                videoStreams.firstOrNull { it.height == wanted }?.let { return it }
            }
        }
        // Prefer AVC1 MP4 adaptive streams (guaranteed hardware decode) merged with AAC/OPUS audio
        adaptiveVideoStreams.firstOrNull { it.height == 720 && it.isAvc1 }?.let { return it }
        adaptiveVideoStreams.firstOrNull { it.height == 1080 && it.isAvc1 }?.let { return it }
        muxedStreams.maxByOrNull { it.height }?.let { return it }
        adaptiveVideoStreams.firstOrNull { it.isAvc1 }?.let { return it }
        adaptiveVideoStreams.firstOrNull { it.isMp4 }?.let { return it }
        hlsUrl?.let {
            return TubeQualityStream(
                qualityLabel = "Auto",
                height = 720,
                url = it,
                mimeType = "application/x-mpegURL",
                userAgent = clientUserAgent,
                isHls = true,
                isMuxed = true
            )
        }
        return adaptiveVideoStreams.firstOrNull()
    }

    val bestVideoStream: TubeQualityStream? get() = pickVideoStream("Auto")
    val bestStream: TubeQualityStream? get() = bestVideoStream ?: audioStream
}

@Immutable
data class TubeCommentItem(
    val author: String,
    val avatarUrl: String? = null,
    val timeLabel: String,
    val text: String,
    val likeLabel: String = ""
)

@Immutable
data class TubeCommentsPage(
    val items: List<TubeCommentItem> = emptyList(),
    val continuationToken: String? = null,
    val totalCountLabel: String? = null
)

@Immutable
data class TubeShortsPackProgress(
    val targetCount: Int,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val totalBytes: Long = 0L,
    val currentTitle: String = "",
    val isRunning: Boolean = false,
    val statusLabel: String = "Preparing…"
)

@Immutable
data class TubeLyricLine(
    val timeMs: Long,
    val text: String
)

@Immutable
data class TubeSavedDownload(
    val video: TubeVideo,
    val localPath: String,
    val sizeBytes: Long,
    val qualityLabel: String,
    val savedAtMs: Long
)
