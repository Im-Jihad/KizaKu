// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SportsMma
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.core.debrid.DebridManager
import com.kestrel.core.debrid.DebridProvider
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.designsystem.expressiveRubberBandScroll
import com.kestrel.core.designsystem.expressiveScreenTransition
import com.kestrel.core.preferences.KizakuExtrasStore
import com.kestrel.data.integrations.DiscordNowPlaying
import com.kestrel.data.integrations.KizakuIntegrationsClient
import com.kestrel.data.telegram.TelegramBotMovieSearch
import kotlinx.coroutines.launch

/**
 * Redesigned `KizaKu Studio & Cloud` page matching user mockups:
 * - Top bar: circular back arrow + "KizaKu Studio & Cloud" + live "• N Active" status pill
 * - Two side-by-side shortcut cards: "KizaKu Cloud" | "QR TV Transfer" (+ quick tools strip)
 * - Segmented pill tab bar: Debrid | Telegram | Jellyfin | Discord
 * - Embedded Telegram Login right inside the Telegram tab (+ quick button to dockless Telegram Hub)
 * - Compact OTHER INTEGRATIONS rows below
 * - 100% theme-reactive using the user's selected app theme accent color everywhere
 * - ZERO hardcoded Telegram Bot Tokens or API credentials
 */
@Composable
fun KizakuCloudStudioRedesign(
    debridManager: DebridManager,
    telegramBotSearch: TelegramBotMovieSearch,
    integrationsClient: KizakuIntegrationsClient,
    onOpenKizakuCloud: () -> Unit,
    onOpenQrTransfer: () -> Unit,
    onOpenMiruTime: () -> Unit,
    onOpenHealthGuard: () -> Unit = {},
    onBack: () -> Unit
) {
    val colors = KestrelTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val studio = LocalKizakuStudioLauncher.current
    val state by KizakuExtrasStore.state.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) } // 0=Debrid, 1=Telegram, 2=Jellyfin, 3=Discord
    val tabs = remember { listOf("Debrid", "Telegram", "Jellyfin", "Discord") }

    var selectedProvider by remember(state.activeDebridProvider) { mutableStateOf(state.activeDebridProvider) }
    var debridKey by remember(selectedProvider, state.debridKeys) { mutableStateOf(state.debridKeys[selectedProvider].orEmpty()) }
    var debridStatus by remember { mutableStateOf("") }

    var tgToken by remember(state.telegramBotToken) { mutableStateOf(state.telegramBotToken) }
    var tgTokenVisible by remember { mutableStateOf(false) }
    var tgChatId by remember(state.telegramChatId) { mutableStateOf(state.telegramChatId) }
    var tgStatus by remember { mutableStateOf("") }

    var jfUrl by remember(state.jellyfin12Url) { mutableStateOf(state.jellyfin12Url) }
    var jfUser by remember(state.jellyfin12Username) { mutableStateOf(state.jellyfin12Username) }
    var jfPass by remember { mutableStateOf("") }
    var jfPassVisible by remember { mutableStateOf(false) }
    var jfStatus by remember { mutableStateOf("") }

    var dcRelay by remember(state.discordRelayUrl) { mutableStateOf(state.discordRelayUrl) }
    var dcToken by remember(state.discordBearerToken) { mutableStateOf(state.discordBearerToken) }
    var dcEnabled by remember(state.discordEnabled) { mutableStateOf(state.discordEnabled) }
    var dcStatus by remember { mutableStateOf("") }

    val activeCount = remember(state) {
        var n = 0
        if (state.debridKeys.values.any { it.isNotBlank() }) n++
        if (state.telegramBotToken.isNotBlank()) n++
        if (state.jellyfin12Url.isNotBlank()) n++
        if (state.discordEnabled && state.discordRelayUrl.isNotBlank()) n++
        n
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accent
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .expressiveRubberBandScroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: <- KizaKu Studio & Cloud [• N Active]
        item(key = "studio_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "KizaKu Studio & Cloud",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = 0.14f))
                            .border(1.dp, colors.accent.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (activeCount > 0) Color(0xFF22C55E) else colors.accent)
                        )
                        Text(
                            text = "$activeCount Active",
                            color = colors.textPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = "Debrid, Telegram Hub, Jellyfin 12, Discord RPC & QR Transfer",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 50.dp)
                )
            }
        }

        // Section Label + 2 side-by-side Studio cards matching mockup
        item(key = "studio_tools") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "KIZAKU TOOLS & STUDIOS",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioGridTile(
                        icon = Icons.Outlined.Cloud,
                        title = "KizaKu Cloud",
                        subtitle = "Cloud sync & WWE",
                        accent = colors.accent,
                        onClick = onOpenKizakuCloud,
                        modifier = Modifier.weight(1f)
                    )
                    StudioGridTile(
                        icon = Icons.Outlined.QrCode2,
                        title = "QR TV Transfer",
                        subtitle = "Phone-to-TV cast",
                        accent = colors.accent,
                        onClick = onOpenQrTransfer,
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        StudioCompactChip(Icons.Outlined.Send, "Telegram Hub", colors.accent, studio.openTelegram)
                    }
                    item {
                        StudioCompactChip(Icons.Outlined.SportsMma, "WWE Studio", colors.accent, studio.openWrestling)
                    }
                    item {
                        StudioCompactChip(Icons.Outlined.Storage, "MiruTime Repos", colors.accent, onOpenMiruTime)
                    }
                    item {
                        StudioCompactChip(Icons.Outlined.HealthAndSafety, "Health Guard", colors.accent, onOpenHealthGuard)
                    }
                }
            }
        }

        // Segmented Pill Tabs: Debrid | Telegram | Jellyfin | Discord
        item(key = "studio_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.surfaceLow)
                    .border(1.dp, colors.borderSubtle, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) colors.accent else Color.Transparent)
                            .clickable { activeTab = idx }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colors.onAccent else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Active Tab Panel
        item(key = "studio_active_panel") {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { expressiveScreenTransition(forward = targetState >= initialState) },
                label = "studio_tab_body"
            ) { tab ->
                when (tab) {
                    0 -> { // Debrid Cloud Streaming card
                        StudioCard {
                            StudioCardHeader(
                                icon = Icons.Outlined.CloudDone,
                                title = "Debrid Cloud Streaming",
                                subtitle = "Instant cached magnet playback",
                                accent = colors.accent
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DebridProvider.entries) { p ->
                                    val active = p == selectedProvider
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (active) colors.accent else colors.canvas.copy(alpha = 0.5f))
                                            .border(1.dp, if (active) colors.accent else colors.borderSubtle, CircleShape)
                                            .clickable {
                                                selectedProvider = p
                                                debridKey = state.debridKeys[p].orEmpty()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Bolt,
                                            contentDescription = null,
                                            tint = if (active) colors.onAccent else colors.textSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = p.displayName,
                                            color = if (active) colors.onAccent else colors.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = debridKey,
                                onValueChange = { debridKey = it },
                                placeholder = { Text("${selectedProvider.displayName} API Key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                        if (pasted.isNotEmpty()) debridKey = pasted
                                    }) {
                                        Icon(Icons.Outlined.ContentPaste, "Paste", tint = colors.textSecondary)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        debridManager.verifyAccount(selectedProvider, debridKey.trim())
                                            .onSuccess { acc ->
                                                KizakuExtrasStore.saveDebridKey(context, selectedProvider, debridKey.trim(), acc.username)
                                                debridStatus = "${acc.username} — ${acc.statusMessage}"
                                            }
                                            .onFailure { err ->
                                                debridStatus = err.message ?: "Verification failed."
                                            }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Verify & Save", fontWeight = FontWeight.Bold)
                            }
                            if (debridStatus.isNotBlank()) {
                                Text(debridStatus, fontSize = 12.sp, color = colors.textSecondary)
                            }
                        }
                    }

                    1 -> { // Telegram Tab: TDLib Login + Bot Search
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val tgLoginSlot = studio.telegramLoginContent
                            if (tgLoginSlot != null) {
                                tgLoginSlot(studio.openTelegram)
                            } else {
                                StudioCard {
                                    StudioCardHeader(
                                        icon = Icons.Outlined.Send,
                                        title = "Telegram Account Hub",
                                        subtitle = "Sign in to stream videos from your channels & groups",
                                        accent = colors.accent
                                    )
                                    Button(
                                        onClick = studio.openTelegram,
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Send, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Telegram Login & Channels", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            StudioCard {
                                StudioCardHeader(
                                    icon = Icons.Outlined.SmartToy,
                                    title = "Telegram Bot Movie Search",
                                    subtitle = "Connect chat for phone & TV search",
                                    accent = colors.accent
                                )
                                OutlinedTextField(
                                    value = tgToken,
                                    onValueChange = { tgToken = it },
                                    label = { Text("Bot Token (@BotFather)") },
                                    singleLine = true,
                                    visualTransformation = if (tgTokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { tgTokenVisible = !tgTokenVisible }) {
                                            Icon(
                                                if (tgTokenVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                "Toggle",
                                                tint = colors.textSecondary
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = tgChatId,
                                    onValueChange = { tgChatId = it },
                                    label = { Text("Chat ID or @channel") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val check = telegramBotSearch.validateBotToken(tgToken)
                                            if (check.valid) {
                                                KizakuExtrasStore.saveTelegramBot(context, tgToken.trim(), tgChatId.trim())
                                                tgStatus = "Connected as @${check.username}"
                                            } else {
                                                tgStatus = check.error ?: "Invalid bot token."
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) {
                                    Icon(Icons.Outlined.Save, null, modifier = Modifier.size(16.dp), tint = colors.accent)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save Bot Config", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                }
                                if (tgStatus.isNotBlank()) Text(tgStatus, fontSize = 12.sp, color = colors.textSecondary)
                            }
                        }
                    }

                    2 -> { // Jellyfin 12 Direct Auth card
                        StudioCard {
                            StudioCardHeader(
                                icon = Icons.Outlined.Dns,
                                title = "Jellyfin 12 Direct Auth",
                                subtitle = "Authenticate directly to a Jellyfin 12 server",
                                accent = colors.accent
                            )
                            OutlinedTextField(
                                value = jfUrl,
                                onValueChange = { jfUrl = it },
                                label = { Text("Server URL (http://192.168.1.x:8096)") },
                                trailingIcon = { Icon(Icons.Outlined.Dns, null, tint = colors.textSecondary) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = jfUser,
                                    onValueChange = { jfUser = it },
                                    label = { Text("Username") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = jfPass,
                                    onValueChange = { jfPass = it },
                                    label = { Text("Password") },
                                    singleLine = true,
                                    visualTransformation = if (jfPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { jfPassVisible = !jfPassVisible }) {
                                            Icon(
                                                if (jfPassVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                "Toggle",
                                                tint = colors.textSecondary
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        jfStatus = "Authenticating..."
                                        integrationsClient.signInJellyfin12(jfUrl.trim(), jfUser.trim(), jfPass)
                                            .onSuccess { sess ->
                                                KizakuExtrasStore.saveJellyfin12Session(
                                                    context = context,
                                                    url = jfUrl.trim(),
                                                    username = jfUser.trim(),
                                                    userId = sess.userId,
                                                    token = sess.accessToken,
                                                    version = sess.serverVersion
                                                )
                                                jfStatus = "Connected to Jellyfin ${sess.serverVersion}"
                                            }
                                            .onFailure { err ->
                                                jfStatus = err.message ?: "Authentication failed."
                                            }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Connect Jellyfin 12", fontWeight = FontWeight.Bold)
                            }
                            if (jfStatus.isNotBlank()) Text(jfStatus, fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }

                    else -> { // Discord "Now Playing" Relay card
                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StudioCardHeader(
                                    icon = Icons.Outlined.SportsMma,
                                    title = "Discord \"Now Playing\" Relay",
                                    subtitle = "Broadcast watching status to a webhook relay",
                                    accent = colors.accent,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = dcEnabled,
                                    onCheckedChange = { dcEnabled = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.onAccent,
                                        checkedTrackColor = colors.accent
                                    )
                                )
                            }
                            OutlinedTextField(
                                value = dcRelay,
                                onValueChange = { dcRelay = it },
                                label = { Text("Relay Endpoint URL") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = dcToken,
                                onValueChange = { dcToken = it },
                                label = { Text("Bearer Token (optional)") },
                                trailingIcon = { Icon(Icons.Outlined.Key, null, tint = colors.textSecondary) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        KizakuExtrasStore.saveDiscordRelay(context, dcRelay.trim(), dcToken.trim(), dcEnabled)
                                        dcStatus = "Discord relay saved."
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.weight(1f).height(46.dp)
                                ) {
                                    Text("Save", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val res = integrationsClient.publishDiscordWebhookPresence(
                                                dcRelay.trim(),
                                                dcToken.trim().ifBlank { null },
                                                DiscordNowPlaying(
                                                    title = "KizaKu Test",
                                                    subtitle = "Discord RPC Relay",
                                                    mediaType = "video",
                                                    positionMs = 0L,
                                                    durationMs = 0L
                                                )
                                            )
                                            dcStatus = res.exceptionOrNull()?.message ?: "Test presence sent!"
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.weight(1f).height(46.dp)
                                ) {
                                    Text("Test RPC", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (dcStatus.isNotBlank()) Text(dcStatus, fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }
                }
            }
        }

        // OTHER INTEGRATIONS compact quick-access rows (matches mockup bottom)
        item(key = "studio_other_integrations") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "OTHER INTEGRATIONS",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                if (activeTab != 1) {
                    OtherIntegrationRow(
                        icon = Icons.Outlined.Send,
                        title = "Telegram Login & Channels",
                        subtitle = "Sign in with phone & stream inside KizaKu",
                        buttonLabel = "Open",
                        accent = colors.accent,
                        onClick = { activeTab = 1 }
                    )
                }
                if (activeTab != 2) {
                    OtherIntegrationRow(
                        icon = Icons.Outlined.Dns,
                        title = "Jellyfin 12 Direct Auth",
                        subtitle = "Authenticate directly to a Jellyfin 12 server",
                        buttonLabel = "Connect",
                        accent = colors.accent,
                        onClick = { activeTab = 2 }
                    )
                }
                if (activeTab != 3) {
                    OtherIntegrationRow(
                        icon = Icons.Outlined.SportsMma,
                        title = "Discord \"Now Playing\" Relay",
                        subtitle = "Broadcast watching status to webhook relay",
                        buttonLabel = "Configure",
                        accent = colors.accent,
                        onClick = { activeTab = 3 }
                    )
                }
                if (activeTab != 0) {
                    OtherIntegrationRow(
                        icon = Icons.Outlined.CloudDone,
                        title = "Debrid Cloud Streaming",
                        subtitle = "Real-Debrid • AllDebrid • Premiumize • TorBox",
                        buttonLabel = "Setup",
                        accent = colors.accent,
                        onClick = { activeTab = 0 }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioCard(content: @Composable () -> Unit) {
    val colors = KestrelTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun StudioCardHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = KestrelTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudioGridTile(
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
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudioCompactChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = KestrelTheme.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(15.dp))
        Text(label, color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun OtherIntegrationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = KestrelTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .border(1.dp, colors.borderSubtle, CircleShape)
                .background(colors.canvas.copy(alpha = 0.45f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(buttonLabel, color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}
