// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

internal enum class OnboardingGenreFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    ANIME("Anime"),
    SERIES("Series")
}

internal data class OnboardingGenreOption(
    val id: String,
    val label: String,
    val category: String, // "movie" | "anime" | "series"
    val rowIds: List<String>,
    val swatchColor: Color,
    val badgeShapeKind: Int // 0=scallop, 1=clover, 2=heart, 3=diamond, 4=circle
)

internal val OnboardingGenreCatalog: List<OnboardingGenreOption> = listOf(
    OnboardingGenreOption("action", "Action", "movie", listOf("genre_action_movies", "genre_action_anime"), Color(0xFFFF7A64), 0),
    OnboardingGenreOption("scifi", "Sci-Fi", "movie", listOf("genre_scifi_movies", "genre_scifi_anime"), Color(0xFF4FC8E8), 3),
    OnboardingGenreOption("horror", "Horror", "movie", listOf("genre_horror_movies"), Color(0xFF8B5CF6), 0),
    OnboardingGenreOption("ecchi", "Ecchi", "anime", listOf("genre_ecchi_anime"), Color(0xFFFF66B2), 2),
    OnboardingGenreOption("fantasy", "Fantasy & Isekai", "anime", listOf("genre_fantasy_anime", "genre_fantasy_movies"), Color(0xFFA06DF2), 1),
    OnboardingGenreOption("romance", "Romance", "anime", listOf("genre_romance_anime", "genre_romance_movies"), Color(0xFFF472B6), 2),
    OnboardingGenreOption("thriller", "Thriller", "movie", listOf("genre_thriller_movies"), Color(0xFFFFB92E), 3),
    OnboardingGenreOption("comedy", "Comedy", "movie", listOf("genre_comedy_movies", "genre_comedy_anime"), Color(0xFF49C97B), 4),
    OnboardingGenreOption("drama", "Drama", "series", listOf("genre_drama_series", "genre_drama_anime"), Color(0xFF60A5FA), 1),
    OnboardingGenreOption("mystery", "Mystery", "movie", listOf("genre_mystery_movies", "genre_mystery_anime"), Color(0xFF818CF8), 3),
    OnboardingGenreOption("psychological", "Psychological", "anime", listOf("genre_mystery_anime"), Color(0xFF7C3AED), 0),
    OnboardingGenreOption("crime", "Crime & Mafia", "series", listOf("genre_crime_series"), Color(0xFFF97316), 3),
    OnboardingGenreOption("adventure", "Adventure", "movie", listOf("genre_adventure_movies", "genre_adventure_anime"), Color(0xFF34D399), 1),
    OnboardingGenreOption("supernatural", "Supernatural", "anime", listOf("genre_supernatural_anime"), Color(0xFFC084FC), 0),
    OnboardingGenreOption("slice_of_life", "Slice of Life", "anime", listOf("genre_slice_of_life"), Color(0xFFFBBF24), 4),
    OnboardingGenreOption("sports", "Sports", "anime", listOf("genre_sports_anime"), Color(0xFF22D3EE), 4),
    OnboardingGenreOption("mecha", "Mecha", "anime", listOf("genre_mecha_anime"), Color(0xFFFB7185), 3),
    OnboardingGenreOption("mahou_shoujo", "Mahou Shoujo", "anime", listOf("genre_mahou_shoujo_anime"), Color(0xFFF9A8D4), 2),
    OnboardingGenreOption("music", "Music & Idol", "anime", listOf("genre_music_anime"), Color(0xFF67E8F9), 0),
    OnboardingGenreOption("anime_movies", "Anime Movies", "anime", listOf("anime_movies"), Color(0xFFA78BFA), 1),
    OnboardingGenreOption("korean_movies", "Korean Movies", "movie", listOf("genre_korean_movies"), Color(0xFFFB923C), 4),
    OnboardingGenreOption("korean_dramas", "K-Drama", "series", listOf("genre_korean_dramas"), Color(0xFFF472B6), 2),
    OnboardingGenreOption("hindi_movies", "Hindi & Bollywood", "movie", listOf("genre_hindi_movies"), Color(0xFFFACC15), 0),
    OnboardingGenreOption("japanese_cinema", "Japanese Cinema", "movie", listOf("genre_japanese_cinema"), Color(0xFFEF4444), 4),
    OnboardingGenreOption("animation", "Animation", "movie", listOf("genre_animation_movies"), Color(0xFF4ADE80), 1),
    OnboardingGenreOption("family", "Family", "movie", listOf("genre_family_movies"), Color(0xFF38BDF8), 2),
    OnboardingGenreOption("history_war", "History & War", "movie", listOf("genre_history_war", "genre_history_movies"), Color(0xFFD97706), 3),
    OnboardingGenreOption("western", "Western", "movie", listOf("genre_western_movies"), Color(0xFFEA580C), 0),
    OnboardingGenreOption("documentary", "Documentary", "movie", listOf("genre_documentary"), Color(0xFF2DD4BF), 4)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingPage2Genres(
    pageKey: Int,
    selectedGenreIds: Set<String>,
    onToggleGenre: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val floatPhase = rememberFloatingPhase(durationMs = 6000)
    val spinSlow = rememberContinuousRotation(durationMs = 24000)
    var activeFilter by remember { mutableStateOf(OnboardingGenreFilter.ALL) }

    val filteredGenres = remember(activeFilter) {
        when (activeFilter) {
            OnboardingGenreFilter.ALL -> OnboardingGenreCatalog
            OnboardingGenreFilter.MOVIES -> OnboardingGenreCatalog.filter { it.category == "movie" }
            OnboardingGenreFilter.ANIME -> OnboardingGenreCatalog.filter { it.category == "anime" }
            OnboardingGenreFilter.SERIES -> OnboardingGenreCatalog.filter { it.category == "series" }
        }
    }
    val selectedCount = selectedGenreIds.size

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingPalette.MintBg)
    ) {
        // Decorative translucent mint clover bleeding on the bottom-left
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            rotate(degrees = spinSlow * 0.25f, pivot = Offset(w * 0.08f, h * 0.44f)) {
                drawPath(
                    path = buildScallopPath(
                        center = Offset(w * 0.08f, h * 0.44f + sin(floatPhase) * 10f),
                        radius = w * 0.22f,
                        lobes = 4,
                        amplitude = 0.24f
                    ),
                    color = OnboardingPalette.MintTransitionOuter.copy(alpha = 0.42f)
                )
            }
            drawPath(
                path = buildScallopPath(
                    center = Offset(w * 0.94f, h * 0.80f + cos(floatPhase) * 10f),
                    radius = w * 0.16f,
                    lobes = 7,
                    amplitude = 0.15f,
                    rotationDeg = -spinSlow * 0.4f
                ),
                color = OnboardingPalette.MintYellow.copy(alpha = 0.35f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
        ) {
            OnboardingTopRow(
                inkColor = OnboardingPalette.MintInk,
                showBack = true,
                showSkip = true,
                onBack = onBack,
                onSkip = onSkip
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Headline paired with signature rotating 12-lobe dark forest starburst badge + yellow 7-point burst
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    MaskedDisplayHeadline(
                        lines = listOf("Pick your", "genres"),
                        color = OnboardingPalette.MintInk,
                        pageKey = pageKey,
                        fontSizeSp = 40f,
                        lineHeightSp = 42f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ExpressiveSubtitle(
                        text = "Built-in Home shows the worlds you pick.",
                        color = OnboardingPalette.MintSubInk,
                        pageKey = pageKey
                    )
                }

                SpringEntrance(key = pageKey, delayMs = 140, initialScale = 0.45f) {
                    Box(modifier = Modifier.size(106.dp), contentAlignment = Alignment.Center) {
                        // Top-right sunny yellow 7-point burst accent
                        Canvas(
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-6).dp)
                                .graphicsLayer { translationY = sin(floatPhase * 1.2f) * 4f }
                        ) {
                            rotate(-spinSlow * 0.8f) {
                                drawPath(
                                    buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, 7, 0.22f),
                                    color = OnboardingPalette.MintYellow
                                )
                            }
                        }
                        // Dark forest-teal 12-lobe starburst showing live selected count
                        Canvas(
                            modifier = Modifier
                                .size(88.dp)
                                .align(Alignment.Center)
                        ) {
                            rotate(spinSlow * 0.4f) {
                                drawPath(
                                    buildScallopPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, 12, 0.13f),
                                    color = OnboardingPalette.MintAccent
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$selectedCount",
                                color = OnboardingPalette.MintCard,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "picked",
                                color = OnboardingPalette.MintYellow,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Filter row + quick All / Clear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OnboardingGenreFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    val bg by animateColorAsState(
                        if (selected) OnboardingPalette.MintAccent else OnboardingPalette.MintCard.copy(alpha = 0.72f),
                        tween(200),
                        label = "gFilterBg"
                    )
                    val fg by animateColorAsState(
                        if (selected) OnboardingPalette.MintCard else OnboardingPalette.MintInk,
                        tween(200),
                        label = "gFilterFg"
                    )
                    PressableExpressiveBox(
                        onClick = { activeFilter = filter },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = filter.label,
                            color = fg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(OnboardingPalette.MintInk.copy(alpha = 0.22f))
                )

                PressableExpressiveBox(
                    onClick = {
                        if (selectedGenreIds.size == OnboardingGenreCatalog.size) onClearAll() else onSelectAll()
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OnboardingPalette.MintSoftPill)
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = if (selectedGenreIds.size == OnboardingGenreCatalog.size) "Clear" else "Select All",
                        color = OnboardingPalette.MintInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Expressive Scrollable Genre Sticker Cloud
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(OnboardingPalette.MintCard.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        filteredGenres.forEachIndexed { idx, genre ->
                            val isSelected = genre.id in selectedGenreIds
                            GenreStickerChip(
                                genre = genre,
                                selected = isSelected,
                                onClick = { onToggleGenre(genre.id) },
                                index = idx
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            ExpressiveBottomBar(
                stepProgress = 0.40f,
                accentColor = OnboardingPalette.MintAccent,
                onAccentColor = OnboardingPalette.MintCard,
                trackColor = OnboardingPalette.MintInk.copy(alpha = 0.22f),
                ctaLabel = "Next",
                onCtaClick = onNext
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun GenreStickerChip(
    genre: OnboardingGenreOption,
    selected: Boolean,
    onClick: () -> Unit,
    index: Int
) {
    val bg by animateColorAsState(
        targetValue = if (selected) OnboardingPalette.MintAccent else OnboardingPalette.MintCard,
        animationSpec = tween(220),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) OnboardingPalette.MintCard else OnboardingPalette.MintInk,
        animationSpec = tween(220),
        label = "chipFg"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.94f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "badgeScale"
    )
    val badgeShape: Shape = remember(genre.badgeShapeKind) {
        when (genre.badgeShapeKind) {
            0 -> ExpressiveScallopShape(lobes = 10, amplitude = 0.14f)
            1 -> ExpressiveScallopShape(lobes = 4, amplitude = 0.22f, rotationDeg = 45f)
            2 -> ExpressiveHeartShape(scale = 0.92f)
            3 -> ExpressiveSoftDiamondShape(exponent = 0.68f)
            else -> CircleShape
        }
    }

    PressableExpressiveBox(
        onClick = onClick,
        pressedScale = 0.92f,
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) Color.Transparent else OnboardingPalette.MintInk.copy(alpha = 0.10f),
                shape = CircleShape
            )
            .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = badgeScale
                        scaleY = badgeScale
                        rotationZ = if (selected) 0f else ((index % 3) - 1) * 8f
                    }
                    .clip(badgeShape)
                    .background(if (selected) OnboardingPalette.MintYellow else genre.swatchColor),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnboardingPalette.MintAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = genre.label,
                color = fg,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
