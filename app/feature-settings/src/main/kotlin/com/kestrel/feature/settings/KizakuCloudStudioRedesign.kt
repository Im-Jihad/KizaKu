// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SportsMma
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestrel.core.debrid.DebridManager
import com.kestrel.core.debrid.DebridProvider
import com.kestrel.core.designsystem.KizakuMintPalette
import com.kestrel.core.preferences.KizakuExtrasStore
import com.kestrel.data.integrations.KizakuIntegrationsClient
import com.kestrel.data.telegram.TelegramBotMovieSearch
import kotlinx.coroutines.launch

/**
 * Redesigned `KizaKu Studio & Cloud` page.
 * - WWE Wrestling Studio button restored under Kizaku Tools & Studios.
 * - Clear Telegram public-channel, BotFather, and 20 MB limit instructions.
 * - ZERO hardcoded Telegram Bot Tokens or Chat IDs (always masked & user-entered).
 */
@Composable
fun KizakuCloudStudioRedesign(
    debridManager: DebridManager,
    telegramBotSearch: TelegramBotMovieSearch,
    integrationsClient: KizakuIntegrationsClient,
    onOpenKizakuCloud: () -> Unit,
    onOpenQrTransfer: () -> Unit,
    onOpenMiruTime: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studio = LocalKizakuStudioLauncher.current
    val state by KizakuExtrasStore.state.collectAsState()

    var selectedProvider by remember(state.activeDebridProvider) { mutableStateOf(state.activeDebridProvider) }
    var debridKey by remember(selectedProvider, state.debridKeys) { mutableStateOf(state.debridKeys[selectedProvider].orEmpty()) }
    var debridStatus by remember { mutableStateOf("") }

    var tgToken by remember(state.telegramBotToken) { mutableStateOf(state.telegramBotToken) }
    var tgChatId by remember(state.telegramChatId) { mutableStateOf(state.telegramChatId) }
    var tgStatus by remember { mutableStateOf("") }

    var jfUrl by remember(state.jellyfin12Url) { mutableStateOf(state.jellyfin12Url) }
    var jfUser by remember(state.jellyfin12Username) { mutableStateOf(state.jellyfin12Username) }
    var jfPass by remember { mutableStateOf("") }
    var jfStatus by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(KizakuMintPalette.LightCanvas).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ModernSettingsTopBar("KizaKu Studio & Cloud", onBack = onBack, isLight = true)
            Text(
                "Debrid, Telegram Hub, Jellyfin 12, WWE Studio, QR Transfer & MiruTime",
                fontSize = 13.sp,
                color = KizakuMintPalette.InkSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 1. Tools & Studios (WWE Wrestling Studio restored)
        item {
            ModernSettingsGroupCard(isLight = true) {
                Text(
                    "Kizaku Tools & Studios",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = KizakuMintPalette.InkPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        StudioPillButton(Icons.Outlined.Cloud, "KizaKu Cloud", primary = true, onClick = onOpenKizakuCloud)
                    }
                    item {
                        StudioPillButton(Icons.Outlined.SportsMma, "WWE Wrestling Studio", primary = true, onClick = studio.openWrestling)
                    }
                    item {
                        StudioPillButton(Icons.Outlined.QrCode2, "QR Phone-to-TV Transfer", primary = false, onClick = onOpenQrTransfer)
                    }
                    item {
                        StudioPillButton(Icons.Outlined.Storage, "MiruTime Repos", primary = false, onClick = onOpenMiruTime)
                    }
                }
            }
        }

        // 2. Debrid Cloud Streaming
        item {
            ModernSettingsGroupCard(isLight = true) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Debrid Cloud Streaming", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                    Text(
                        "Real-Debrid • AllDebrid • Premiumize • TorBox instant cached magnet playback",
                        fontSize = 12.sp,
                        color = KizakuMintPalette.InkSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DebridProvider.entries) { p ->
                            val active = p == selectedProvider
                            StudioPillButton(Icons.Outlined.Bolt, p.displayName, primary = active) {
                                selectedProvider = p
                                debridKey = state.debridKeys[p].orEmpty()
                            }
                        }
                    }
                    OutlinedTextField(
                        value = debridKey,
                        onValueChange = { debridKey = it },
                        label = { Text("${selectedProvider.displayName} API Key") },
                        placeholder = { Text("Enter ${selectedProvider.displayName} API Key...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(18.dp),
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
                        colors = ButtonDefaults.buttonColors(containerColor = KizakuMintPalette.ForestAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Save")
                    }
                    if (debridStatus.isNotBlank()) Text(debridStatus, fontSize = 12.sp, color = KizakuMintPalette.InkSecondary)
                }
            }
        }

        // 3. Telegram Bot Movie Search (NO hardcoded credentials)
        item {
            ModernSettingsGroupCard(isLight = true) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.SmartToy, null, tint = KizakuMintPalette.ForestAccent, modifier = Modifier.size(20.dp))
                        Text("Telegram Bot Movie Search", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                    }
                    Text("Used by the Telegram button inside Search (Phone & TV)", fontSize = 12.sp, color = KizakuMintPalette.InkSecondary)
                    OutlinedTextField(
                        value = tgToken,
                        onValueChange = { tgToken = it },
                        label = { Text("Bot Token") },
                        placeholder = { Text("Enter your own @BotFather token") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tgChatId,
                        onValueChange = { tgChatId = it },
                        label = { Text("Chat / Channel ID") },
                        placeholder = { Text("e.g. -1001234567890 or @channel") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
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
                        colors = ButtonDefaults.buttonColors(containerColor = KizakuMintPalette.ForestAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Save Bot Config")
                    }
                    if (tgStatus.isNotBlank()) Text(tgStatus, fontSize = 12.sp, color = KizakuMintPalette.InkSecondary)
                    Text(
                        text = "How Telegram works in KizaKu:\n" +
                            "• Public channels (e.g. @channelname or t.me/channelname) work WITHOUT any Bot Token.\n" +
                            "• Private channels / bots: create a bot via @BotFather, add it as Admin in your channel (or forward videos to it), then save your Bot Token + Chat ID.\n" +
                            "• Telegram's hosted Bot API only streams direct files ≤ 20 MB; larger videos open in Telegram or require a self-hosted telegram-bot-api / WebStream proxy URL.",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = KizakuMintPalette.InkSecondary
                    )
                }
            }
        }

        // 4. Jellyfin 12 Direct Auth
        item {
            ModernSettingsGroupCard(isLight = true) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Jellyfin 12 Direct Auth", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KizakuMintPalette.InkPrimary)
                    Text("Authenticate directly to a Jellyfin 12 server", fontSize = 12.sp, color = KizakuMintPalette.InkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = jfUrl,
                            onValueChange = { jfUrl = it },
                            label = { Text("Server URL") },
                            placeholder = { Text("http://192.168.1.x:8096") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = jfUser,
                            onValueChange = { jfUser = it },
                            label = { Text("Username") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = jfPass,
                        onValueChange = { jfPass = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        colors = ButtonDefaults.buttonColors(containerColor = KizakuMintPalette.ForestAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Outlined.Key, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Authenticate")
                    }
                    if (jfStatus.isNotBlank()) Text(jfStatus, fontSize = 12.sp, color = KizakuMintPalette.InkSecondary)
                }
            }
        }
    }
}

@Composable
private fun StudioPillButton(
    icon: ImageVector,
    label: String,
    primary: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (primary) KizakuMintPalette.ForestAccent else KizakuMintPalette.LightCardStrong)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = if (primary) Color.White else KizakuMintPalette.InkPrimary, modifier = Modifier.size(16.dp))
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (primary) Color.White else KizakuMintPalette.InkPrimary)
    }
}
