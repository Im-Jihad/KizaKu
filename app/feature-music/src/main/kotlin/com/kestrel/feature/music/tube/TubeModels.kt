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
    TubeCategoryChip("movies", "Movies", "movie trailers official 4k"),
    TubeCategoryChip("anime", "Anime", "anime moments edits 4k"),
    TubeCategoryChip("tech", "Tech", "smartphone tech review 4k")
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
    val hlsUrl: String? = null,
    val videoStreams: List<TubeQualityStream> = emptyList(),
    val audioStream: TubeQualityStream? = null
) {
    val bestStream: TubeQualityStream?
        get() = videoStreams.firstOrNull { it.isMuxed && !it.audioOnly }
            ?: hlsUrl?.let {
                TubeQualityStream(
                    qualityLabel = "Auto",
                    height = 1080,
                    url = it,
                    mimeType = "application/x-mpegURL",
                    isHls = true,
                    isMuxed = true
                )
            }
            ?: videoStreams.firstOrNull()
            ?: audioStream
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
