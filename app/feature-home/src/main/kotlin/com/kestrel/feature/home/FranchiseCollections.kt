// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kestrel.core.designsystem.rememberKestrelImageRequest
import com.kestrel.domain.model.CatalogRow
import com.kestrel.domain.model.MediaSummary
import com.kestrel.domain.model.MediaType
import com.kestrel.pluginhost.builtin.BuiltInMetadataClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

@Immutable
data class FranchiseUniverseSpec(
    val id: String,
    val badgeTitle: String,
    val subtitle: String,
    val accentHex: Long,
    val backdropTintHex: Long,
    val bannerImdbId: String,
    val movieQueries: List<String>,
    val seriesQueries: List<String>,
    val matchKeywords: List<String>
) {
    val bannerBackdropUrl: String
        get() = "https://images.metahub.space/background/medium/$bannerImdbId/img"
}

val DefaultFranchiseUniverses: List<FranchiseUniverseSpec> = listOf(
    FranchiseUniverseSpec(
        id = "mcu",
        badgeTitle = "MARVEL",
        subtitle = "CINEMATIC UNIVERSE",
        accentHex = 0xFFE62429L,
        backdropTintHex = 0xFF3A1214L,
        bannerImdbId = "tt4154796",
        movieQueries = listOf("Avengers", "Spider-Man", "Iron Man", "Captain America", "Thor", "Guardians of the Galaxy", "Doctor Strange", "Black Panther"),
        seriesQueries = listOf("Loki", "WandaVision", "Daredevil", "Moon Knight", "Hawkeye", "VisionQuest"),
        matchKeywords = listOf("avengers", "iron man", "thor", "spider-man", "captain america", "doctor strange", "black panther", "loki", "wandavision", "guardians of the galaxy", "deadpool", "ant-man", "marvel", "visionquest", "daredevil")
    ),
    FranchiseUniverseSpec(
        id = "dcu",
        badgeTitle = "DC",
        subtitle = "UNIVERSE",
        accentHex = 0xFF2896FFL,
        backdropTintHex = 0xFF0E2540L,
        bannerImdbId = "tt5950044",
        movieQueries = listOf("Superman", "Batman", "Supergirl", "Clayface", "Wonder Woman", "Aquaman", "Justice League", "The Flash"),
        seriesQueries = listOf("Lanterns", "Peacemaker", "The Penguin", "Creature Commandos", "Titans"),
        matchKeywords = listOf("superman", "batman", "supergirl", "clayface", "lanterns", "wonder woman", "aquaman", "justice league", "peacemaker", "joker", "penguin", "flash", "dc")
    ),
    FranchiseUniverseSpec(
        id = "wizarding_world",
        badgeTitle = "WIZARDING",
        subtitle = "WORLD",
        accentHex = 0xFFD4A853L,
        backdropTintHex = 0xFF2D2212L,
        bannerImdbId = "tt1201607",
        movieQueries = listOf("Harry Potter", "Fantastic Beasts"),
        seriesQueries = listOf("Harry Potter"),
        matchKeywords = listOf("harry potter", "fantastic beasts", "hogwarts")
    ),
    FranchiseUniverseSpec(
        id = "star_wars",
        badgeTitle = "STAR WARS",
        subtitle = "GALAXY SAGA",
        accentHex = 0xFFFFD54FL,
        backdropTintHex = 0xFF141822L,
        bannerImdbId = "tt0076759",
        movieQueries = listOf("Star Wars", "Rogue One"),
        seriesQueries = listOf("Mandalorian", "Andor", "Ahsoka", "Obi-Wan Kenobi"),
        matchKeywords = listOf("star wars", "mandalorian", "andor", "ahsoka", "rogue one", "jedi", "obi-wan")
    ),
    FranchiseUniverseSpec(
        id = "dune",
        badgeTitle = "DUNE",
        subtitle = "SAGA",
        accentHex = 0xFFE3A869L,
        backdropTintHex = 0xFF332314L,
        bannerImdbId = "tt15239678",
        movieQueries = listOf("Dune"),
        seriesQueries = listOf("Dune: Prophecy"),
        matchKeywords = listOf("dune")
    ),
    FranchiseUniverseSpec(
        id = "john_wick",
        badgeTitle = "JOHN WICK",
        subtitle = "UNIVERSE",
        accentHex = 0xFFEF5350L,
        backdropTintHex = 0xFF261216L,
        bannerImdbId = "tt10366206",
        movieQueries = listOf("John Wick", "Ballerina"),
        seriesQueries = listOf("The Continental"),
        matchKeywords = listOf("john wick", "continental", "ballerina")
    )
)

private enum class FranchiseFilterTab(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SERIES("Series"),
    OFFLINE("Offline"),
    SAVED("Saved")
}

private object FranchiseLiveFetcher {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<MediaSummary>>()

    suspend fun fetchUniverseTitles(
        spec: FranchiseUniverseSpec,
        pluginRows: List<CatalogRow>
    ): List<MediaSummary> = withContext(Dispatchers.IO) {
        // 1. Collect matching titles directly from active plugin/TMDB rows first
        val fromPlugins = pluginRows
            .flatMap { it.items }
            .filter { item ->
                val t = item.title.lowercase(Locale.US)
                spec.matchKeywords.any { kw -> t.contains(kw) }
            }

        // 2. Fetch live franchise titles from Cinemeta (cached per universe id)
        val fromRemote = cache[spec.id] ?: coroutineScope {
            val movieJobs = spec.movieQueries.map { q ->
                async { queryCinemeta("movie", q) }
            }
            val seriesJobs = spec.seriesQueries.map { q ->
                async { queryCinemeta("series", q) }
            }
            val fetched = (movieJobs + seriesJobs).awaitAll()
                .flatten()
                .filter { item ->
                    val t = item.title.lowercase(Locale.US)
                    spec.matchKeywords.any { kw -> t.contains(kw) }
                }
                .distinctBy { "${it.type}|${it.title.lowercase(Locale.US)}|${it.year ?: 0}" }
            if (fetched.isNotEmpty()) cache[spec.id] = fetched
            fetched
        }

        // Merge preferring plugin entries when matching same title so active extension playback stays seamless
        val merged = LinkedHashMap<String, MediaSummary>()
        for (item in fromPlugins) {
            val k = "${item.type}|${item.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "")}"
            merged.putIfAbsent(k, item)
        }
        for (item in fromRemote) {
            val k = "${item.type}|${item.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "")}"
            val existing = merged[k]
            if (existing == null) {
                merged[k] = item
            } else if (existing.backdropUrl.isNullOrBlank() && !item.backdropUrl.isNullOrBlank()) {
                merged[k] = existing.copy(
                    backdropUrl = item.backdropUrl,
                    logoUrl = existing.logoUrl ?: item.logoUrl,
                    rating = existing.rating ?: item.rating
                )
            }
        }
        merged.values.toList()
    }

    private fun queryCinemeta(kind: String, query: String): List<MediaSummary> {
        val enc = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name()).replace("+", "%20")
        val url = "https://v3-cinemeta.strem.io/catalog/$kind/top/search=$enc.json"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty()
                val metas = json.parseToJsonElement(raw).jsonObject["metas"]?.jsonArray
                    ?: return@use emptyList()
                metas.take(12).mapNotNull { el ->
                    val obj = el.jsonObject
                    val imdb = obj["imdb_id"]?.jsonPrimitive?.contentOrNull
                        ?: obj["id"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (name.isBlank()) return@mapNotNull null
                    val release = obj["releaseInfo"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val year = Regex("""\b(19|20)\d{2}\b""").find(release)?.value?.toIntOrNull()
                    val rating = obj["imdbRating"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                        ?: obj["imdbRating"]?.jsonPrimitive?.doubleOrNull
                    val poster = obj["poster"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.startsWith("http") }
                        ?: "https://images.metahub.space/poster/medium/$imdb/img"
                    val backdrop = obj["background"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.startsWith("http") }
                        ?: "https://images.metahub.space/background/medium/$imdb/img"
                    val logo = obj["logo"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.startsWith("http") }
                        ?: "https://images.metahub.space/logo/medium/$imdb/img"
                    MediaSummary(
                        id = "cinemeta_${kind}_$imdb",
                        providerId = BuiltInMetadataClient.PROVIDER_ID,
                        providerName = "TMDB",
                        title = name,
                        url = "builtin://cinemeta/$kind/$imdb",
                        type = if (kind == "series") MediaType.TV_SERIES else MediaType.MOVIE,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        logoUrl = logo,
                        year = year,
                        rating = rating
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Horizontal Franchise & Universe Collections strip shown on Home (FlixHub-inspired).
 */
@Composable
fun FranchiseCollectionsRow(
    universes: List<FranchiseUniverseSpec> = DefaultFranchiseUniverses,
    onOpenUniverse: (FranchiseUniverseSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 22.dp)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                text = "Franchise & Universe Collections",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Tap a universe to explore in chronological order",
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 12.5.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(universes, key = { it.id }) { spec ->
                val accent = Color(spec.accentHex)
                val req = rememberKestrelImageRequest(
                    url = spec.bannerBackdropUrl,
                    headers = emptyMap(),
                    width = 640,
                    height = 380
                )
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .height(126.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(spec.backdropTintHex))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                        .clickable { onOpenUniverse(spec) }
                ) {
                    AsyncImage(
                        model = req,
                        contentDescription = "${spec.badgeTitle} ${spec.subtitle}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(spec.backdropTintHex).copy(alpha = 0.18f),
                                        Color(spec.backdropTintHex).copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = spec.badgeTitle,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = spec.subtitle,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen chronological franchise universe timeline (matches Marvel/DC reference screens).
 */
@Composable
fun FranchiseTimelineScreen(
    spec: FranchiseUniverseSpec,
    pluginRows: List<CatalogRow>,
    favoriteIds: Set<String>,
    onBack: () -> Unit,
    onPlayMedia: (MediaSummary) -> Unit,
    onOpenDetails: (MediaSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var allTitles by remember(spec.id) { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var isLoading by remember(spec.id) { mutableStateOf(true) }
    var latestFirst by remember(spec.id) { mutableStateOf(true) }
    var activeTab by remember(spec.id) { mutableStateOf(FranchiseFilterTab.ALL) }

    LaunchedEffect(spec.id, pluginRows) {
        isLoading = allTitles.isEmpty()
        val fetched = FranchiseLiveFetcher.fetchUniverseTitles(spec, pluginRows)
        allTitles = fetched
        isLoading = false
    }

    val accent = Color(spec.accentHex)
    val bgTint = Color(spec.backdropTintHex)

    val sortedFiltered = remember(allTitles, latestFirst, activeTab, favoriteIds) {
        val base = when (activeTab) {
            FranchiseFilterTab.ALL -> allTitles
            FranchiseFilterTab.MOVIES -> allTitles.filter { it.type == MediaType.MOVIE }
            FranchiseFilterTab.SERIES -> allTitles.filter { it.type == MediaType.TV_SERIES || it.type == MediaType.ANIME }
            FranchiseFilterTab.OFFLINE -> emptyList()
            FranchiseFilterTab.SAVED -> allTitles.filter { it.id in favoriteIds }
        }
        if (latestFirst) {
            base.sortedByDescending { it.year ?: 0 }
        } else {
            base.sortedBy { it.year ?: 9999 }
        }
    }

    val movieCount = remember(allTitles) { allTitles.count { it.type == MediaType.MOVIE } }
    val seriesCount = remember(allTitles) { allTitles.count { it.type == MediaType.TV_SERIES || it.type == MediaType.ANIME } }
    val sortLabel = if (latestFirst) "Latest First" else "Oldest First"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
    ) {
        // Atmospheric universe banner backdrop at top fading into deep navy/black
        val bannerReq = rememberKestrelImageRequest(
            url = spec.bannerBackdropUrl,
            headers = emptyMap(),
            width = 1080,
            height = 720
        )
        Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
            AsyncImage(
                model = bannerReq,
                contentDescription = spec.badgeTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to bgTint.copy(alpha = 0.45f),
                                0.55f to bgTint.copy(alpha = 0.78f),
                                1.0f to Color(0xFF0A0D14)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar: Back circle + Sort pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable { latestFirst = !latestFirst }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = sortLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 110.dp)
            ) {
                item(key = "universe_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 18.dp, bottom = 14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent)
                                .padding(horizontal = 12.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = spec.badgeTitle,
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = spec.subtitle,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$sortLabel • ${allTitles.size} Titles • $movieCount Movies • $seriesCount Series",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                item(key = "universe_tabs") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FranchiseFilterTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { activeTab = tab }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                if (isLoading) {
                    item(key = "universe_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = accent)
                        }
                    }
                } else if (sortedFiltered.isEmpty()) {
                    item(key = "universe_empty") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (activeTab) {
                                    FranchiseFilterTab.OFFLINE -> "No downloaded titles from this universe yet."
                                    FranchiseFilterTab.SAVED -> "No saved titles from this universe yet."
                                    else -> "No titles found for this filter."
                                },
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = sortedFiltered,
                        key = { idx, item -> "ft_${item.id}_$idx" }
                    ) { idx, item ->
                        FranchiseTimelineRow(
                            index = idx + 1,
                            isFirst = idx == 0,
                            isLast = idx == sortedFiltered.lastIndex,
                            item = item,
                            accent = accent,
                            onPlay = { onPlayMedia(item) },
                            onOpenDetails = { onOpenDetails(item) }
                        )
                    }
                }
            }
        }

        // Floating bottom progress / sort pill
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .clip(CircleShape)
                .background(Color(0xE6141923))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable { latestFirst = !latestFirst }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "0 of ${allTitles.size} Watched • $sortLabel",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = if (latestFirst) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FranchiseTimelineRow(
    index: Int,
    isFirst: Boolean,
    isLast: Boolean,
    item: MediaSummary,
    accent: Color,
    onPlay: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val cardHeight = if (isFirst) 196.dp else 138.dp
    val imgUrl = item.backdropUrl?.takeIf { it.isNotBlank() } ?: item.posterUrl
    val imgReq = rememberKestrelImageRequest(
        url = imgUrl,
        headers = item.posterHeaders,
        width = 720,
        height = 420
    )
    val typeLabel = when (item.type) {
        MediaType.TV_SERIES -> "Series"
        MediaType.ANIME -> "Anime"
        MediaType.MOVIE -> "Movie"
        else -> item.type.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 16.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Number + year column
        Column(
            modifier = Modifier
                .width(42.dp)
                .padding(top = if (isFirst) 60.dp else 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = String.format(Locale.US, "%02d", index),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            item.year?.let {
                Text(
                    text = it.toString(),
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 10.5.sp
                )
            }
        }

        // Timeline vertical spine + glowing dot
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(cardHeight),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = if (isLast) 0.14f else 0.18f))
            )
            Box(
                modifier = Modifier
                    .padding(top = if (isFirst) 66.dp else 50.dp)
                    .size(if (isFirst) 12.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (isFirst) accent else Color.White.copy(alpha = 0.42f))
            )
        }

        Spacer(Modifier.width(6.dp))

        // Wide rounded landscape card
        Box(
            modifier = Modifier
                .weight(1f)
                .height(cardHeight)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF151922))
                .border(1.dp, Color.White.copy(alpha = if (isFirst) 0.18f else 0.08f), RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenDetails)
        ) {
            AsyncImage(
                model = imgReq,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.16f),
                                0.45f to Color.Black.copy(alpha = 0.34f),
                                1.0f to Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            if (isFirst) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "UP NEXT",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = if (isFirst) 19.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = listOfNotNull(typeLabel, item.year?.toString()).joinToString(" • "),
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 12.sp
                    )
                    item.rating?.takeIf { it > 0.0 }?.let { r ->
                        Text("•", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", r),
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (isFirst) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onPlay)
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Play",
                                color = Color.Black,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .clickable(onClick = onOpenDetails),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreHoriz,
                                contentDescription = "More info",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
