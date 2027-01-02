// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.onboarding

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kestrel.app.BuildConfig
import com.kestrel.app.R
import com.kestrel.app.ui.KIZAKU_TELEGRAM_URL
import com.kestrel.core.preferences.AppUiStylePrefsStore
import com.kestrel.core.preferences.KestrelSystemDeckStore
import com.kestrel.data.preferences.AppPreferences
import com.kestrel.domain.model.AnisuColorSwatch
import com.kestrel.domain.model.AppAppearanceSettings
import com.kestrel.domain.model.AppCustomizeSettings
import com.kestrel.domain.model.AppThemeMode
import com.kestrel.domain.model.BuiltInCatalogBridge
import com.kestrel.domain.model.DefaultAnisuHomeRows
import com.kestrel.domain.model.PluginMetadata
import com.kestrel.domain.model.RepoConfig
import com.kestrel.domain.model.mergeMissingDefaultHomeRows
import com.kestrel.domain.repository.ExtensionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val TOTAL_ONBOARDING_PAGES = 5

@Composable
fun KizakuOnboardingScreen(
    appPreferences: AppPreferences,
    extensionRepository: ExtensionRepository,
    onCompleted: () -> Unit,
    onLightSystemBarsChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        AppUiStylePrefsStore.initialize(context)
        KestrelSystemDeckStore.initialize(context)
    }

    val customize by appPreferences.appCustomizeSettings.collectAsStateWithLifecycle(initialValue = AppCustomizeSettings())
    val appearance by appPreferences.appAppearanceSettings.collectAsStateWithLifecycle(initialValue = AppAppearanceSettings())
    val uiStyle by AppUiStylePrefsStore.state.collectAsStateWithLifecycle()
    val systemDeck by KestrelSystemDeckStore.state.collectAsStateWithLifecycle()
    val repositories by extensionRepository.repositories.collectAsStateWithLifecycle(initialValue = emptyList())
    val plugins by extensionRepository.plugins.collectAsStateWithLifecycle(initialValue = emptyList())

    // Navigation & bespoke transition wipe state
    var activePage by remember { mutableIntStateOf(0) }
    var pageEnterToken by remember { mutableIntStateOf(0) }
    var isTransitioning by remember { mutableStateOf(false) }
    var activeTransitionKind by remember { mutableStateOf(OnboardingTransitionKind.SCALLOPED_MINT_WAVE) }
    var transitionForward by remember { mutableStateOf(true) }
    val transitionProgress = remember { Animatable(0f) }

    var showReadyOverlay by remember { mutableStateOf(false) }
    val readyExitAlpha = remember { Animatable(1f) }

    LaunchedEffect(activePage, showReadyOverlay) {
        onLightSystemBarsChanged(showReadyOverlay || activePage != 0)
    }

    // Page 1 state
    val iconPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("kizaku_launcher_icon_prefs", Context.MODE_PRIVATE)
    }
    var selectedIconId by remember {
        mutableStateOf(iconPrefs.getString("selected_icon_id", "default") ?: "default")
    }
    var githubStarred by remember { mutableStateOf(false) }
    var telegramJoined by remember { mutableStateOf(false) }

    // Page 2 state (initialized from current enabled Built-in home rows)
    var selectedGenreIds by remember {
        mutableStateOf(
            setOf("action", "scifi", "fantasy", "thriller", "comedy", "romance", "drama", "korean_movies", "korean_dramas")
        )
    }
    var genresHydrated by remember { mutableStateOf(false) }
    LaunchedEffect(customize.anisuRedesign.homeRows) {
        if (!genresHydrated) {
            val enabledIds = customize.anisuRedesign.homeRows
                .filter { it.enabled }
                .map { it.id.lowercase() }
                .toSet()
            val mapped = OnboardingGenreCatalog
                .filter { opt -> opt.rowIds.any { it.lowercase() in enabledIds } }
                .map { it.id }
                .toSet()
            if (mapped.isNotEmpty()) selectedGenreIds = mapped
            genresHydrated = true
        }
    }

    // Page 3 state (Notifications + SAF Download Folder)
    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        scope.launch {
            appPreferences.markNotificationPermissionPrompted()
            appPreferences.updateNotificationPreferences { it.copy(enabled = granted) }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val friendlyLabel = treeUri.lastPathSegment
                ?.substringAfter(':', treeUri.lastPathSegment ?: "Selected Folder")
                ?.ifBlank { "Selected Folder" }
                ?: "Selected Folder"
            KestrelSystemDeckStore.updateTransferVault {
                it.copy(
                    vaultDirectoryUri = treeUri.toString(),
                    vaultDisplayLabel = friendlyLabel
                )
            }
        }
    }

    // Page 5 state (Repos & Providers)
    var busyRepoIds by remember { mutableStateOf(setOf<String>()) }
    var busyPluginIds by remember { mutableStateOf(setOf<String>()) }
    var isAddingCustomRepo by remember { mutableStateOf(false) }
    var repoStatusMessage by remember { mutableStateOf<String?>(null) }
    var repoStatusIsError by remember { mutableStateOf(false) }

    fun transitionKindBetween(from: Int, to: Int): OnboardingTransitionKind {
        val low = minOf(from, to)
        return when (low) {
            0 -> OnboardingTransitionKind.SCALLOPED_MINT_WAVE
            1 -> OnboardingTransitionKind.SUNBURST_EXPLOSION
            2 -> OnboardingTransitionKind.RISING_PILL_BARS
            3 -> OnboardingTransitionKind.CONCAVE_DIAMOND_APERTURE
            else -> OnboardingTransitionKind.SCALLOPED_BLUSH_DROP
        }
    }

    fun navigateToPage(target: Int) {
        val clamped = target.coerceIn(0, TOTAL_ONBOARDING_PAGES - 1)
        if (clamped == activePage || isTransitioning || showReadyOverlay) return
        val from = activePage
        transitionForward = clamped > from
        activeTransitionKind = transitionKindBetween(from, clamped)
        isTransitioning = true
        scope.launch {
            transitionProgress.snapTo(0f)
            transitionProgress.animateTo(
                targetValue = 0.5f,
                animationSpec = tween(durationMillis = 240, easing = LinearEasing)
            )
            activePage = clamped
            pageEnterToken += 1
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = LinearEasing)
            )
            transitionProgress.snapTo(0f)
            isTransitioning = false
        }
    }

    fun applyGenreSelection(nextIds: Set<String>) {
        selectedGenreIds = nextIds
        val desiredRowIds = OnboardingGenreCatalog
            .filter { it.id in nextIds }
            .flatMap { it.rowIds }
            .map { it.lowercase() }
            .toSet()
        val allManagedGenreRowIds = OnboardingGenreCatalog
            .flatMap { it.rowIds }
            .map { it.lowercase() }
            .toSet()

        scope.launch {
            var updatedRowsForBridge = DefaultAnisuHomeRows
            appPreferences.updateAppCustomizeSettings { current ->
                val merged = mergeMissingDefaultHomeRows(current.anisuRedesign.homeRows)
                val updated = merged.map { row ->
                    val idLow = row.id.lowercase()
                    if (idLow in allManagedGenreRowIds) {
                        row.copy(enabled = idLow in desiredRowIds)
                    } else {
                        row
                    }
                }
                updatedRowsForBridge = updated
                current.copy(anisuRedesign = current.anisuRedesign.copy(homeRows = updated))
            }
            BuiltInCatalogBridge.updateRows(updatedRowsForBridge)
        }
    }

    fun finishOnboarding() {
        if (showReadyOverlay) return
        showReadyOverlay = true
        scope.launch {
            appPreferences.completeOnboarding()
            appPreferences.markTelegramPopupShown(
                versionCode = BuildConfig.VERSION_CODE,
                dontShowAgain = true
            )
            delay(1_150L)
            readyExitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
            onCompleted()
        }
    }

    fun openExternalUrl(url: String, errorLabel: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, errorLabel, Toast.LENGTH_SHORT).show()
        }
    }

    fun addRepositoryUrl(rawUrl: String, starterId: String? = null) {
        scope.launch {
            if (starterId != null) {
                busyRepoIds = busyRepoIds + starterId
            } else {
                isAddingCustomRepo = true
            }
            repoStatusMessage = null
            repoStatusIsError = false

            val result = extensionRepository.addRepository(rawUrl)
            result.onSuccess { repo ->
                repoStatusMessage = "Added ${repo.name} — tap Get below to install providers."
                repoStatusIsError = false
            }.onFailure { err ->
                repoStatusMessage = err.message ?: "Could not load repository. Check URL or connection."
                repoStatusIsError = true
            }

            if (starterId != null) {
                busyRepoIds = busyRepoIds - starterId
            } else {
                isAddingCustomRepo = false
            }
        }
    }

    fun installSinglePlugin(plugin: PluginMetadata) {
        scope.launch {
            busyPluginIds = busyPluginIds + plugin.id
            val result = extensionRepository.installPlugin(plugin.id)
            result.onSuccess {
                repoStatusMessage = "Installed ${plugin.displayName}!"
                repoStatusIsError = false
            }.onFailure { err ->
                repoStatusMessage = err.message ?: "Failed to install ${plugin.displayName}."
                repoStatusIsError = true
            }
            busyPluginIds = busyPluginIds - plugin.id
        }
    }

    fun installAllInRepo(repo: RepoConfig) {
        scope.launch {
            repoStatusMessage = "Installing providers from ${repo.name}..."
            repoStatusIsError = false
            val result = extensionRepository.installAllInRepo(repo.id)
            result.onSuccess { count ->
                repoStatusMessage = "Installed $count provider(s) from ${repo.name}!"
                repoStatusIsError = false
            }.onFailure { err ->
                repoStatusMessage = err.message ?: "Could not install all providers."
                repoStatusIsError = true
            }
        }
    }

    BackHandler(enabled = !showReadyOverlay) {
        if (activePage > 0) {
            navigateToPage(activePage - 1)
        }
    }

    // Horizontal drag accumulator for silky swipe left/right between pages
    var dragDelta by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = readyExitAlpha.value }
            .pointerInput(activePage, isTransitioning, showReadyOverlay) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragDelta += dragAmount
                    },
                    onDragEnd = {
                        if (!isTransitioning && !showReadyOverlay) {
                            when {
                                dragDelta < -120f && activePage < TOTAL_ONBOARDING_PAGES - 1 ->
                                    navigateToPage(activePage + 1)
                                dragDelta > 120f && activePage > 0 ->
                                    navigateToPage(activePage - 1)
                            }
                        }
                        dragDelta = 0f
                    },
                    onDragCancel = { dragDelta = 0f }
                )
            }
    ) {
        when (activePage) {
            0 -> OnboardingPage1Welcome(
                pageKey = pageEnterToken,
                selectedIconId = selectedIconId,
                githubStarred = githubStarred,
                telegramJoined = telegramJoined,
                onSelectAppIcon = { choice ->
                    if (choice.id != selectedIconId) {
                        selectedIconId = choice.id
                        iconPrefs.edit().putString("selected_icon_id", choice.id).apply()
                        Toast.makeText(
                            context,
                            "Switching to ${choice.label} icon — restarting…",
                            Toast.LENGTH_SHORT
                        ).show()
                        applyLauncherIconAndRestart(context, choice.aliasClassName)
                    }
                },
                onStarGithub = {
                    githubStarred = true
                    openExternalUrl(KIZAKU_GITHUB_URL, "Could not open GitHub link")
                },
                onJoinTelegram = {
                    telegramJoined = true
                    openExternalUrl(KIZAKU_TELEGRAM_URL, "Could not open Telegram link")
                },
                onGetStarted = { navigateToPage(1) }
            )

            1 -> OnboardingPage2Genres(
                pageKey = pageEnterToken,
                selectedGenreIds = selectedGenreIds,
                onToggleGenre = { id ->
                    val next = if (id in selectedGenreIds) selectedGenreIds - id else selectedGenreIds + id
                    applyGenreSelection(next)
                },
                onSelectAll = {
                    applyGenreSelection(OnboardingGenreCatalog.map { it.id }.toSet())
                },
                onClearAll = {
                    applyGenreSelection(emptySet())
                },
                onBack = { navigateToPage(0) },
                onSkip = { navigateToPage(2) },
                onNext = { navigateToPage(2) }
            )

            2 -> OnboardingPage3PermissionsAndPath(
                pageKey = pageEnterToken,
                notificationsGranted = notificationsGranted,
                downloadPathLabel = systemDeck.transferVault.vaultDisplayLabel,
                usingCustomFolder = systemDeck.transferVault.vaultDirectoryUri.isNotBlank(),
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        notificationsGranted = true
                        scope.launch {
                            appPreferences.updateNotificationPreferences { it.copy(enabled = true) }
                        }
                    }
                },
                onUseDefaultFolder = {
                    KestrelSystemDeckStore.updateTransferVault {
                        it.copy(
                            vaultDirectoryUri = "",
                            vaultDisplayLabel = "Default (Internal Vault)"
                        )
                    }
                },
                onSelectCustomFolder = {
                    folderPickerLauncher.launch(null)
                },
                onBack = { navigateToPage(1) },
                onSkip = { navigateToPage(3) },
                onNext = { navigateToPage(3) }
            )

            3 -> OnboardingPage4AppStyle(
                pageKey = pageEnterToken,
                selectedHomeStyle = uiStyle.homeStyle,
                selectedPosterScale = customize.anisuRedesign.posterSizeScale,
                selectedSwatch = customize.anisuRedesign.colorSwatch,
                selectedThemeMode = appearance.themeMode,
                onSelectHomeStyle = { style ->
                    AppUiStylePrefsStore.update(uiStyle.copy(homeStyle = style))
                },
                onSelectPosterScale = { scale ->
                    scope.launch {
                        appPreferences.updateAppCustomizeSettings { current ->
                            current.copy(anisuRedesign = current.anisuRedesign.copy(posterSizeScale = scale))
                        }
                    }
                },
                onSelectSwatch = { swatch ->
                    scope.launch {
                        appPreferences.updateAppCustomizeSettings { current ->
                            current.copy(anisuRedesign = current.anisuRedesign.copy(colorSwatch = swatch))
                        }
                    }
                },
                onSelectThemeMode = { mode ->
                    scope.launch {
                        appPreferences.updateAppAppearanceSettings { current ->
                            current.copy(
                                themeMode = mode,
                                amoledBlack = mode == AppThemeMode.BLACK
                            )
                        }
                        appPreferences.updateAppCustomizeSettings { current ->
                            current.copy(
                                anisuRedesign = current.anisuRedesign.copy(
                                    amoledBlack = mode == AppThemeMode.BLACK
                                )
                            )
                        }
                    }
                },
                onBack = { navigateToPage(2) },
                onSkip = { navigateToPage(4) },
                onNext = { navigateToPage(4) }
            )

            else -> OnboardingPage5ReposAndProviders(
                pageKey = pageEnterToken,
                repositories = repositories,
                plugins = plugins,
                busyRepoIds = busyRepoIds,
                busyPluginIds = busyPluginIds,
                isAddingCustomRepo = isAddingCustomRepo,
                statusMessage = repoStatusMessage,
                statusIsError = repoStatusIsError,
                onAddRepoUrl = { url -> addRepositoryUrl(url) },
                onToggleStarterRepo = { pack ->
                    val alreadyAdded = repositories.any {
                        it.url.equals(pack.url, ignoreCase = true) ||
                            it.resolvedUrl.equals(pack.url, ignoreCase = true)
                    }
                    if (!alreadyAdded) {
                        addRepositoryUrl(pack.url, starterId = pack.id)
                    } else {
                        val existing = repositories.firstOrNull {
                            it.url.equals(pack.url, ignoreCase = true) ||
                                it.resolvedUrl.equals(pack.url, ignoreCase = true)
                        }
                        if (existing != null) installAllInRepo(existing)
                    }
                },
                onInstallPlugin = { plugin -> installSinglePlugin(plugin) },
                onInstallAllInRepo = { repo -> installAllInRepo(repo) },
                onBack = { navigateToPage(3) },
                onSkip = { finishOnboarding() },
                onFinish = { finishOnboarding() }
            )
        }

        // Full-screen bespoke wipe transition overlay
        if (isTransitioning) {
            OnboardingTransitionOverlay(
                kind = activeTransitionKind,
                progress = transitionProgress.value,
                isForward = transitionForward
            )
        }

        // Final "Ready!" expressive shape halo celebration (matches reference 00:50–00:51)
        if (showReadyOverlay) {
            OnboardingReadyHaloOverlay()
        }
    }
}

@Composable
private fun OnboardingReadyHaloOverlay() {
    val floatPhase = rememberFloatingPhase(durationMs = 4200)
    val spinSlow = rememberContinuousRotation(durationMs = 14000)
    val pop = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        pop.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = ExpressiveEase)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OnboardingPalette.SageBg)
            .graphicsLayer { alpha = pop.value.coerceIn(0f, 1f) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.46f)
            val p = pop.value
            // Translucent breathing 12-lobe scalloped halo
            rotate(spinSlow * 0.45f, pivot = c) {
                drawPath(
                    buildScallopPath(c, size.minDimension * 0.34f * (0.4f + 0.6f * p), 12, 0.11f),
                    color = OnboardingPalette.SageSoftPill.copy(alpha = 0.80f)
                )
            }
            // Orbiting mini sticker badges
            val orbitR = size.minDimension * 0.39f * p
            val orbitColors = listOf(
                OnboardingPalette.SwatchCyan,
                OnboardingPalette.HotPink,
                OnboardingPalette.YellowBg,
                OnboardingPalette.SwatchViolet,
                OnboardingPalette.SwatchEmerald,
                OnboardingPalette.TangerineBar
            )
            orbitColors.forEachIndexed { i, col ->
                val angle = (i * 60f) * Math.PI.toFloat() / 180f + floatPhase * 0.25f
                val bx = c.x + orbitR * cos(angle)
                val by = c.y + orbitR * sin(angle)
                if (i % 2 == 0) {
                    drawPath(
                        buildScallopPath(Offset(bx, by), 16.dp.toPx(), 8, 0.18f, rotationDeg = spinSlow * 0.8f),
                        color = col
                    )
                } else {
                    drawCircle(color = col, radius = 12.dp.toPx(), center = Offset(bx, by))
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-24).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .graphicsLayer {
                        val s = 0.55f + 0.45f * pop.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(36.dp))
                    .background(OnboardingPalette.IndigoButtonBg),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.kizaku_icon_winter),
                    contentDescription = "KizaKu",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(28.dp))
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Ready",
                    color = OnboardingPalette.SageInk,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.2).sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Everything is set up.",
                    color = OnboardingPalette.SageSubInk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun applyLauncherIconAndRestart(context: Context, targetAliasClassName: String) {
    runCatching {
        val pm = context.packageManager
        val pkg = context.packageName
        // Enable the chosen alias first so there is never a window with zero launcher components
        pm.setComponentEnabledSetting(
            ComponentName(pkg, targetAliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        OnboardingLauncherIcons
            .filterNot { it.aliasClassName == targetAliasClassName }
            .forEach { option ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, option.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        val restartIntent = Intent.makeRestartActivityTask(ComponentName(pkg, targetAliasClassName))
        context.startActivity(restartIntent)
        Runtime.getRuntime().exit(0)
    }
}
