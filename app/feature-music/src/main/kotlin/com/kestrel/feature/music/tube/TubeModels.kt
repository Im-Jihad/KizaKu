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
    TubeCategoryChip("subscriptions", "Subscriptions", "popular new videos today"),
    TubeCategoryChip("all", "All", "trending videos 2026"),
    TubeCategoryChip("music", "Music", "official music videos trending"),
    TubeCategoryChip("gaming", "Gaming", "gaming highlights trending"),
    TubeCategoryChip("news", "News", "world news latest"),
    TubeCategoryChip("live", "Live", "live stream now"),
    TubeCategoryChip("sports", "Sports", "sports highlights latest"),
    TubeCategoryChip("movies", "Movies", "movie trailers official 4k"),
    TubeCategoryChip("kids", "Kids", "fun kids animation videos"),
    TubeCategoryChip("hype", "Hype", "viral trending today"),
    TubeCategoryChip("tech", "Tech", "smartphone tech review 4k")
)

val DefaultTubeMusicChips = listOf(
    TubeCategoryChip("all", "All", "top songs official music video"),
    TubeCategoryChip("trending", "Trending", "trending music videos 2026"),
    TubeCategoryChip("lofi", "Lo-Fi", "lofi hip hop chill beats"),
    TubeCategoryChip("pop", "Pop", "pop hits official audio"),
    TubeCategoryChip("hiphop", "Hip-Hop", "hip hop rap hits official"),
    TubeCategoryChip("bangla", "Bangla", "bangla new song official"),
    TubeCategoryChip("hindi", "Hindi", "hindi bollywood new song official"),
    TubeCategoryChip("phonk", "Phonk", "phonk drift music mix")
)

@Immutable
data class TubeVideo(
    val id: String,
    val title: String,
    val channelName: String,
    val channelAvatarUrl: String? = null,
    val thumbnailUrl: String,
    val durationLabel: String = "",
    val viewCountLabel: String = "",
    val publishedLabel: String = "",
    val isShort: Boolean = false,
    val isLive: Boolean = false,
    val description: String = ""
)

@Immutable
data class TubeQualityStream(
    val qualityLabel: String,
    val height: Int,
    val url: String,
    val mimeType: String,
    val userAgent: String,
    val isHls: Boolean = false,
    val isMuxed: Boolean = true,
    val audioOnly: Boolean = false,
    val bitrate: Int = 0
)

@Immutable
data class TubeResolvedPlayback(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val durationSeconds: Long = 0L,
    val viewCountLabel: String = "",
    val description: String = "",
    val clientUserAgent: String = "",
    val hlsUrl: String? = null,
    val muxedStreams: List<TubeQualityStream> = emptyList(),
    val adaptiveVideoStreams: List<TubeQualityStream> = emptyList(),
    val audioStream: TubeQualityStream? = null,
    val commentsContinuation: String? = null
) {
    /**
     * All selectable video quality options (never falls back to audio-only unless no video exists).
     */
    val videoStreams: List<TubeQualityStream>
        get() = (muxedStreams + adaptiveVideoStreams)
            .distinctBy { it.qualityLabel }
            .sortedWith(
                compareByDescending<TubeQualityStream> { it.height }
                    .thenByDescending { it.isMuxed }
                    .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
            )

    val bestVideoStream: TubeQualityStream?
        get() = hlsUrl?.let {
            TubeQualityStream(
                qualityLabel = "Auto",
                height = 1080,
                url = it,
                mimeType = "application/x-mpegURL",
                userAgent = clientUserAgent,
                isHls = true,
                isMuxed = true
            )
        }
            ?: muxedStreams.maxByOrNull { it.height }
            ?: adaptiveVideoStreams.firstOrNull { it.height in 480..1080 && it.mimeType.contains("mp4", ignoreCase = true) }
            ?: adaptiveVideoStreams.firstOrNull { it.mimeType.contains("mp4", ignoreCase = true) }
            ?: adaptiveVideoStreams.firstOrNull()

    val bestStream: TubeQualityStream?
        get() = bestVideoStream ?: audioStream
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
data class TubeSavedDownload(
    val video: TubeVideo,
    val localPath: String,
    val sizeBytes: Long,
    val qualityLabel: String,
    val savedAtMs: Long
)
