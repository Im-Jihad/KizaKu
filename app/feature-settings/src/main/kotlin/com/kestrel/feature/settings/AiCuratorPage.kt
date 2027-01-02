// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.hilt.navigation.compose.hiltViewModel
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.designsystem.WithoutPlatformOverscroll
import com.kestrel.core.designsystem.kestrelNavClearance
import com.kestrel.core.designsystem.kestrelSettingsGlass
import com.kestrel.core.designsystem.onPrimaryColor
import com.kestrel.core.designsystem.primaryColor
import com.kestrel.core.designsystem.rememberKestrelFling
import com.kestrel.domain.model.AiProviderConfig
import com.kestrel.domain.model.AiProviderType

@Composable
fun AiCuratorPage(
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenSearchForPick: (String) -> Unit,
    viewModel: KestrelNextViewModel = hiltViewModel()
) = RepoThemeScopeHost { headerTextColor, headerSubtextColor ->
    val prefs by viewModel.aiPreferences.collectAsState()
    val messages by viewModel.aiChatMessages.collectAsState()
    val picks by viewModel.aiLatestPicks.collectAsState()
    val ui by viewModel.aiUi.collectAsState()
    val context = LocalContext.current
    val colors = KestrelTheme.colors
    val liquid = KestrelTheme.liquidGlass
    // Theme-reactive accent everywhere (replaces hardcoded orange!)
    val accent = colors.accent
    val onAccent = colors.onAccent
    val navClearance = kestrelNavClearance()

    var showApiSetup by remember { mutableStateOf(false) }
    var promptInput by remember { mutableStateOf("") }
    val activeConfig = prefs.providers.firstOrNull { it.provider == prefs.activeProvider }
        ?: AiProviderConfig(prefs.activeProvider)
    val isConfigured = activeConfig.provider == AiProviderType.OLLAMA_LOCAL || activeConfig.apiKey.isNotBlank()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    if (showApiSetup) {
        AiApiConfigurationScreen(
            prefs = prefs,
            headerTextColor = headerTextColor,
            headerSubtextColor = headerSubtextColor,
            onBack = { showApiSetup = false },
            onOpenUrl = { openExternalUrl(context, it) },
            onSaveConfig = { cfg ->
                viewModel.saveAiProviderConfig(cfg)
                showApiSetup = false
            },
            onSetProactive = { enabled, hours -> viewModel.setProactiveNotifications(enabled, hours) }
        )
        return@RepoThemeScopeHost
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.canvas,
                        accent.copy(alpha = if (colors.isLightTheme) 0.04f else 0.07f),
                        colors.canvas
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = if (isTv) 32.dp else 16.dp)
            .padding(bottom = (navClearance - 2.dp).coerceAtLeast(10.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Redesigned Top Header: [<-] AI Curator    [✦ For You]  [tune]
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceLow)
                        .border(1.dp, colors.borderSubtle, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = "AI Curator",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // Glowing For You pill button matching reference mockup
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                        .clickable(enabled = !ui.isGeneratingPicks) {
                            if (!isConfigured) showApiSetup = true
                            else viewModel.triggerProactivePicksNow()
                        }
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (ui.isGeneratingPicks) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = accent)
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = accent, modifier = Modifier.size(15.dp))
                    }
                    Text("For You", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                IconButton(
                    onClick = { showApiSetup = true },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceLow)
                        .border(1.dp, colors.borderSubtle, CircleShape)
                ) {
                    Icon(Icons.Outlined.Tune, "AI API Settings", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                }
            }
            Text(
                text = "${activeConfig.provider.displayName} • ${activeConfig.model}",
                fontSize = 12.5.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(start = 2.dp)
            )
        }

        if (!ui.notice.isNullOrBlank()) {
            KestrelBannerAlert(ui.notice!!, isError = false, onDismiss = viewModel::clearAiBanner)
        }
        if (!ui.error.isNullOrBlank()) {
            KestrelBannerAlert(ui.error!!, isError = true, onDismiss = viewModel::clearAiBanner)
        }

        // Scrollable Onboarding Card + Centered Welcome + 2x2 Quick Prompt Grid / Chat Stream
        WithoutPlatformOverscroll {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                flingBehavior = rememberKestrelFling(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                // Inline Free API Setup Card whenever no API key is configured yet
                if (!isConfigured) {
                    item(key = "ai_setup_banner") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(colors.surfaceLow.copy(alpha = 0.88f))
                                .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                                }
                                Text(
                                    text = "Connect an AI API in 30 Seconds",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.textPrimary
                                )
                            }
                            Text(
                                text = "Google Gemini & Groq offer free API keys. Create a key, then paste it into AI API Settings.",
                                fontSize = 12.5.sp,
                                color = colors.textSecondary,
                                lineHeight = 18.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AiOutlinedKeyPill(
                                    label = "Free Gemini Key",
                                    onClick = { openExternalUrl(context, "https://aistudio.google.com/apikey") },
                                    modifier = Modifier.weight(1f)
                                )
                                AiOutlinedKeyPill(
                                    label = "Free Groq Key",
                                    onClick = { openExternalUrl(context, "https://console.groq.com/keys") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = { showApiSetup = true },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Key, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Configure AI API Key", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }

                // Latest Proactive "Maybe you'll like..." Picks Row
                if (picks.isNotEmpty()) {
                    item(key = "ai_picks_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Maybe You'll Like", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = headerTextColor)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(picks, key = { "${it.title}_${it.year ?: 0}_${it.mediaType}" }) { pick ->
                                    Column(
                                        modifier = Modifier
                                            .size(width = 215.dp, height = 118.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(colors.surfaceLow)
                                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
                                            .clickable { onOpenSearchForPick(pick.title) }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(pick.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(pick.reason, fontSize = 11.5.sp, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text("${pick.mediaType} • Tap to Watch >", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accent)
                                    }
                                }
                            }
                        }
                    }
                }

                // Empty State Hero + 2x2 Quick Prompt Cards matching mockup identically
                if (messages.isEmpty()) {
                    item(key = "ai_welcome") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.06f))
                                        )
                                    )
                                    .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = "Ask KizaKu AI anything",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Ask for trending anime, hidden-gem movies, light novels, or tap For You for personalized picks.",
                                fontSize = 13.sp,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    item(key = "ai_prompt_grid") {
                        val onPromptTap: (String) -> Unit = { qp ->
                            if (!isConfigured) showApiSetup = true
                            else viewModel.sendAiChat(qp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AiPromptGridCard(
                                    icon = Icons.Outlined.LocalFireDepartment,
                                    title = "Trending This Week",
                                    subtitle = "Best new movies & series",
                                    accent = accent,
                                    onClick = { onPromptTap("Best new movies & series this week") },
                                    modifier = Modifier.weight(1f)
                                )
                                AiPromptGridCard(
                                    icon = Icons.Outlined.AutoAwesome,
                                    title = "Hidden-Gem Anime",
                                    subtitle = "Underrated shows to watch",
                                    accent = accent,
                                    onClick = { onPromptTap("Hidden-gem anime like Solo Leveling") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AiPromptGridCard(
                                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                                    title = "Light Novels",
                                    subtitle = "Similar to your favorites",
                                    accent = accent,
                                    onClick = { onPromptTap("Top web novels & manga to read tonight") },
                                    modifier = Modifier.weight(1f)
                                )
                                AiPromptGridCard(
                                    icon = Icons.Outlined.WorkspacePremium,
                                    title = "Personalized Picks",
                                    subtitle = "Curated just for your taste",
                                    accent = accent,
                                    onClick = { onPromptTap("Surprise me based on my taste") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.isUser
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (isUser) accent.copy(alpha = 0.16f) else colors.surfaceLow)
                                    .border(
                                        1.dp,
                                        if (isUser) accent.copy(alpha = 0.45f) else colors.borderSubtle,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isUser) "You" else "${activeConfig.provider.displayName} AI",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUser) accent else colors.textSecondary
                                )
                                Text(
                                    text = msg.text,
                                    fontSize = 13.5.sp,
                                    color = colors.textPrimary,
                                    lineHeight = 19.sp
                                )
                                if (msg.picks.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(msg.picks, key = { "${it.title}_${it.year ?: 0}_${it.mediaType}" }) { pick ->
                                            KestrelGlassChip(
                                                label = "Watch: ${pick.title}",
                                                selected = true,
                                                onClick = { onOpenSearchForPick(pick.title) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (ui.isSending) {
                    item(key = "ai_typing") {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            Text("${activeConfig.provider.displayName} is thinking...", fontSize = 12.5.sp, color = colors.textSecondary)
                        }
                    }
                }
            }
        }

        // Docked Bottom Clean Theme-Reactive Pill Composer Bar (matches mockup!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(colors.surfaceLow)
                .border(1.dp, colors.borderSubtle, CircleShape)
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (messages.isNotEmpty()) {
                KestrelOrbIconButton(
                    icon = Icons.Outlined.DeleteSweep,
                    contentDescription = "Clear Chat",
                    size = 38.dp,
                    onClick = viewModel::clearAiChat
                )
            }
            TextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                placeholder = {
                    Text(
                        if (isConfigured) "Ask AI what to watch or read..." else "Configure AI API key first...",
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.weight(1f),
                maxLines = 3,
                textStyle = TextStyle(fontSize = 14.sp, color = colors.textPrimary),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = accent
                )
            )
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .clickable(enabled = !ui.isSending) {
                        if (!isConfigured) {
                            showApiSetup = true
                        } else if (promptInput.isNotBlank()) {
                            val q = promptInput
                            promptInput = ""
                            viewModel.sendAiChat(q)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Send",
                    tint = onAccent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun AiApiConfigurationScreen(
    prefs: com.kestrel.domain.model.AiCuratorPreferences,
    headerTextColor: Color,
    headerSubtextColor: Color,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSaveConfig: (AiProviderConfig) -> Unit,
    onSetProactive: (Boolean, Int) -> Unit
) {
    val colors = KestrelTheme.colors
    val liquid = KestrelTheme.liquidGlass
    // Theme-reactive accent everywhere (replaces hardcoded orange!)
    val accent = colors.accent
    val onAccent = colors.onAccent
    val navClearance = kestrelNavClearance()
    var selectedProvider by remember { mutableStateOf(prefs.activeProvider) }
    val current = prefs.providers.firstOrNull { it.provider == selectedProvider }
        ?: AiProviderConfig(selectedProvider)
    var apiKey by remember(selectedProvider, current.apiKey) { mutableStateOf(current.apiKey) }
    var model by remember(selectedProvider, current.model) { mutableStateOf(current.model) }
    var baseUrl by remember(selectedProvider, current.baseUrl) { mutableStateOf(current.baseUrl) }

    val (portalUrl, guideSteps) = aiProviderGuide(selectedProvider)

    WithoutPlatformOverscroll {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            flingBehavior = rememberKestrelFling(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navClearance + 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ai_cfg_header") {
                KestrelSubPageHeader(
                    title = "AI API Settings",
                    subtitle = "Connect Gemini, Groq, OpenRouter, OpenAI, Claude or Local Ollama",
                    headerTextColor = headerTextColor,
                    headerSubtextColor = headerSubtextColor,
                    onBack = onBack
                )
            }

            item(key = "ai_cfg_providers") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiProviderType.entries, key = { it.name }) { p ->
                        KestrelGlassChip(
                            label = p.displayName,
                            selected = selectedProvider == p,
                            onClick = { selectedProvider = p }
                        )
                    }
                }
            }

            item(key = "ai_cfg_guide") {
                KestrelSetupGuideCard(
                    title = "How to get a ${selectedProvider.displayName} API Key",
                    steps = guideSteps,
                    portalUrl = portalUrl,
                    portalButtonLabel = "Open ${selectedProvider.displayName} API Key Page",
                    onOpenUrl = onOpenUrl
                )
            }

            item(key = "ai_cfg_form") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .kestrelSettingsGlass(tokens = liquid, cornerRadius = 20.dp, elevated = true)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selectedProvider != AiProviderType.OLLAMA_LOCAL) {
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text("${selectedProvider.displayName} API Key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.borderSubtle,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            )
                        )
                    }
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )
                    KestrelGlassPillButton(
                        label = "Save & Activate ${selectedProvider.displayName}",
                        icon = Icons.Outlined.Key,
                        filled = true,
                        onClick = {
                            onSaveConfig(
                                current.copy(
                                    apiKey = apiKey.trim(),
                                    model = model.trim().ifBlank { selectedProvider.defaultModel },
                                    baseUrl = baseUrl.trim().ifBlank { selectedProvider.defaultBaseUrl },
                                    isEnabled = true
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "ai_cfg_proactive") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .kestrelSettingsGlass(tokens = liquid, cornerRadius = 20.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Proactive 'Maybe you'll like' Notifications", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("AI checks new releases and notifies you with personalized picks", fontSize = 12.sp, color = colors.textSecondary)
                        }
                        Switch(
                            checked = prefs.proactiveNotificationsEnabled,
                            onCheckedChange = { onSetProactive(it, prefs.checkIntervalHours) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 12, 24).forEach { hrs ->
                            KestrelGlassChip(
                                label = "Every ${hrs}h",
                                selected = prefs.checkIntervalHours == hrs,
                                onClick = { onSetProactive(prefs.proactiveNotificationsEnabled, hrs) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun aiProviderGuide(provider: AiProviderType): Pair<String, List<String>> = when (provider) {
    AiProviderType.GEMINI -> "https://aistudio.google.com/apikey" to listOf(
        "Tap 'Open Google Gemini API Key Page' below and sign in with your Google account.",
        "Tap 'Create API Key' (free tier included — no credit card required).",
        "Copy the key starting with AIza... and paste it below, then tap Save."
    )
    AiProviderType.GROQ -> "https://console.groq.com/keys" to listOf(
        "Tap 'Open Groq API Key Page' below and sign in for a free ultra-fast Llama 3.3 key.",
        "Tap 'Create API Key', copy the key starting with gsk_..., and paste it below."
    )
    AiProviderType.OPENROUTER -> "https://openrouter.ai/keys" to listOf(
        "Tap 'Open OpenRouter API Key Page' below to access 100+ free & paid AI models.",
        "Create a key (sk-or-...) and paste it below."
    )
    AiProviderType.OPENAI -> "https://platform.openai.com/api-keys" to listOf(
        "Open OpenAI Platform -> API Keys -> Create new secret key.",
        "Paste your sk-... key below and choose gpt-4o-mini or gpt-4o."
    )
    AiProviderType.ANTHROPIC -> "https://console.anthropic.com/settings/keys" to listOf(
        "Open Anthropic Console -> API Keys -> Create Key.",
        "Paste your sk-ant-... key below."
    )
    AiProviderType.OLLAMA_LOCAL -> "https://ollama.com/download" to listOf(
        "Install Ollama on your PC on the same Wi-Fi and run: OLLAMA_HOST=0.0.0.0 ollama serve",
        "Set Base URL to http://YOUR-PC-IP:11434 and choose any pulled model (e.g. llama3.2). No API key needed!"
    )
}

@Composable
private fun AiOutlinedKeyPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KestrelTheme.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.canvas.copy(alpha = 0.55f))
            .border(1.dp, colors.borderSubtle, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(5.dp))
        Icon(
            Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun AiPromptGridCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KestrelTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceLow.copy(alpha = 0.90f))
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f))
                .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
