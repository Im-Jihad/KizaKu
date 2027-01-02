// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.telegram

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.designsystem.expressiveRubberBandScroll
import com.kestrel.core.designsystem.expressiveScreenTransition
import java.io.File

/**
 * Full-screen dockless Telegram Hub screen:
 * - NO bottom navigation bar! Exits strictly via the top-left Back/Exit arrow.
 * - Chat list matches user mockup: profile avatar & name, search, public channel discovery (+),
 *   filter chips (All, Channels (N), Groups, Chats, Bots), real circular channel/group photos, badges & star.
 * - Channel view matches user mockup: Videos (2-col poster grid w/ thumbnails, duration/quality pill,
 *   file size & download button), Photos, Files, Downloads tabs.
 * - All videos play inside KizaKu's own native Media3 player via [onPlayVideo].
 */
@Composable
fun TelegramAccountScreen(
    onPlayVideo: (TelegramVideoItem) -> Unit,
    onExit: (() -> Unit)? = null,
    showTopHeader: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = KestrelTheme.colors
    LaunchedEffect(Unit) {
        TdLibTelegramManager.initialize(context)
    }
    val state by TdLibTelegramManager.state.collectAsStateWithLifecycle()

    BackHandler(enabled = state.activeChat != null || onExit != null) {
        if (state.activeChat != null) {
            TdLibTelegramManager.closeChat()
        } else {
            onExit?.invoke()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (showTopHeader) Modifier.background(colors.canvas).statusBarsPadding().navigationBarsPadding() else Modifier)
    ) {
        AnimatedContent(
            targetState = state.stage == TelegramAuthStage.READY,
            transitionSpec = { expressiveScreenTransition(forward = targetState) },
            label = "tg_auth_gate",
            modifier = Modifier.fillMaxSize()
        ) { isReady ->
            if (!isReady) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (showTopHeader) 16.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showTopHeader && onExit != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = onExit,
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.surfaceLow)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Exit", tint = colors.textPrimary)
                            }
                            Column {
                                Text("Telegram", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                Text("Sign in to browse channels & stream videos", color = colors.textSecondary, fontSize = 11.5.sp)
                            }
                        }
                    }
                    TelegramLoginCard(state = state)
                }
            } else {
                val activeChat = state.activeChat
                AnimatedContent(
                    targetState = activeChat,
                    transitionSpec = { expressiveScreenTransition(forward = targetState != null) },
                    label = "tg_chat_videos"
                ) { chat ->
                    if (chat == null) {
                        TelegramChatsListView(
                            state = state,
                            onExit = onExit,
                            onOpenChat = { TdLibTelegramManager.openChat(it) },
                            onRefresh = { TdLibTelegramManager.refreshChats() },
                            onLogout = { TdLibTelegramManager.logout() }
                        )
                    } else {
                        TelegramChannelMediaView(
                            chat = chat,
                            state = state,
                            onBack = { TdLibTelegramManager.closeChat() },
                            onPlay = onPlayVideo
                        )
                    }
                }
            }
        }
    }
}

/**
 * Embedded Telegram login card reusable inside both `TelegramAccountScreen`
 * and `KizaKu Studio & Cloud`'s Telegram tab!
 * Includes Country Code selector to eliminate PHONE_NUMBER_INVALID on local numbers.
 */
@Composable
fun TelegramLoginCard(
    state: TelegramUiState,
    onOpenFullHub: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = KestrelTheme.colors
    var apiId by remember(state.apiId) { mutableStateOf(state.apiId) }
    var apiHash by remember(state.apiHash) { mutableStateOf(state.apiHash) }
    var selectedCountry by remember { mutableStateOf(TELEGRAM_COUNTRY_CODES.first()) }
    var countryExpanded by remember { mutableStateOf(false) }
    var localPhone by remember(state.phoneNumber) {
        val cleaned = if (state.phoneNumber.startsWith(selectedCountry.dialCode)) {
            state.phoneNumber.removePrefix(selectedCountry.dialCode)
        } else {
            state.phoneNumber
        }
        mutableStateOf(cleaned)
    }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    if (state.stage == TelegramAuthStage.READY && onOpenFullHub != null) {
        val user = state.currentUser
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surfaceLow)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarCircle(
                    localPath = user?.photoLocalPath,
                    fallbackLabel = user?.fullName?.firstOrNull()?.uppercase() ?: "T",
                    accentColor = colors.accent,
                    sizeDp = 46
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.fullName ?: "Telegram Connected",
                        color = colors.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.chats.count { it.isChannel }} channels • ${state.chats.count { it.isGroup }} groups synced",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Button(
                onClick = onOpenFullHub,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.Send, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Telegram Channels", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { TdLibTelegramManager.logout() },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(16.dp), tint = colors.textSecondary)
                Spacer(Modifier.width(6.dp))
                Text("Disconnect Account", color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Send,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "Telegram Login",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Stream videos from channels & groups in KizaKu player",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
            }
        }

        if (state.stage == TelegramAuthStage.WAIT_CODE) {
            Text(
                text = "Enter the login code Telegram sent to ${state.phoneNumber}.",
                color = colors.textSecondary,
                fontSize = 12.5.sp
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Verification Code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
            Button(
                onClick = { TdLibTelegramManager.submitCode(code) },
                enabled = !state.busy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), colors.onAccent, strokeWidth = 2.dp)
                else Text("Verify Code", fontWeight = FontWeight.Bold)
            }
        } else if (state.stage == TelegramAuthStage.WAIT_PASSWORD) {
            Text(
                text = "Your account uses 2-step verification. Enter your cloud password.",
                color = colors.textSecondary,
                fontSize = 12.5.sp
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("2FA Cloud Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
            Button(
                onClick = { TdLibTelegramManager.submitPassword(password) },
                enabled = !state.busy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), colors.onAccent, strokeWidth = 2.dp)
                else Text("Unlock Account", fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedTextField(
                value = apiId,
                onValueChange = { apiId = it },
                label = { Text("Telegram API ID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
            OutlinedTextField(
                value = apiHash,
                onValueChange = { apiHash = it },
                label = { Text("Telegram API Hash") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )

            // Country code picker + local phone number input
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .height(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                            .background(colors.canvas.copy(alpha = 0.45f))
                            .clickable { countryExpanded = true }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${selectedCountry.iso} ${selectedCountry.dialCode}",
                            color = colors.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(Icons.Outlined.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(
                        expanded = countryExpanded,
                        onDismissRequest = { countryExpanded = false }
                    ) {
                        TELEGRAM_COUNTRY_CODES.forEach { cc ->
                            DropdownMenuItem(
                                text = { Text("${cc.iso}  ${cc.name}  (${cc.dialCode})") },
                                onClick = {
                                    selectedCountry = cc
                                    countryExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = localPhone,
                    onValueChange = { localPhone = it },
                    label = { Text("Phone Number") },
                    placeholder = { Text("1898507298") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
            }

            val previewE164 = remember(selectedCountry, localPhone) {
                normalizeTelegramE164(selectedCountry.dialCode, localPhone)
            }
            if (previewE164.length >= 8) {
                Text(
                    text = "Will send code to $previewE164",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
            }

            Button(
                onClick = {
                    val e164 = normalizeTelegramE164(selectedCountry.dialCode, localPhone)
                    if (state.stage == TelegramAuthStage.WAIT_PHONE) {
                        TdLibTelegramManager.submitPhoneNumber(e164)
                    } else {
                        TdLibTelegramManager.startWithCredentials(apiId, apiHash, e164)
                    }
                },
                enabled = !state.busy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), colors.onAccent, strokeWidth = 2.dp)
                else Text("Send Verification Code", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://my.telegram.org/apps")))
                    }.onFailure {
                        Toast.makeText(context, "Open https://my.telegram.org/apps", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(15.dp), tint = colors.textPrimary)
                Spacer(Modifier.width(6.dp))
                Text("Get API ID & Hash (my.telegram.org)", fontSize = 12.sp, color = colors.textPrimary)
            }
        }

        if (!state.error.isNullOrBlank()) {
            Text(
                text = state.error,
                color = colors.statusError,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun TelegramChatsListView(
    state: TelegramUiState,
    onExit: (() -> Unit)?,
    onOpenChat: (TelegramChatItem) -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = KestrelTheme.colors
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Channels, 2=Groups, 3=Chats, 4=Bots
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showPublicDialog by remember { mutableStateOf(false) }

    val channelCount = remember(state.chats) { state.chats.count { it.kind == TelegramChatKind.CHANNEL } }
    val groupCount = remember(state.chats) { state.chats.count { it.kind == TelegramChatKind.GROUP } }

    val filtered = remember(state.chats, filterMode, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.chats.filter { ch ->
            val okType = when (filterMode) {
                1 -> ch.kind == TelegramChatKind.CHANNEL
                2 -> ch.kind == TelegramChatKind.GROUP
                3 -> ch.kind == TelegramChatKind.CHAT
                4 -> ch.kind == TelegramChatKind.BOT
                else -> true
            }
            val okSearch = q.isEmpty() || ch.title.lowercase().contains(q)
            okType && okSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header matching mockup: Exit <- | KizaKu Telegram | Search | + (Public) | User Profile Avatar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onExit != null) {
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.surfaceLow)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Exit", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Telegram",
                    color = colors.textPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Text(
                    text = state.currentUser?.let { "${it.fullName} • ${state.chats.size} chats" }
                        ?: "${state.chats.size} channels & groups",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { searchExpanded = !searchExpanded },
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.surfaceLow)
            ) {
                Icon(Icons.Outlined.Search, "Search", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = { showPublicDialog = true },
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.surfaceLow)
            ) {
                Icon(Icons.Outlined.Add, "Public Channels", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Box(contentAlignment = Alignment.BottomEnd) {
                AvatarCircle(
                    localPath = state.currentUser?.photoLocalPath,
                    fallbackLabel = state.currentUser?.fullName?.firstOrNull()?.uppercase() ?: "U",
                    accentColor = colors.accent,
                    sizeDp = 36
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                        .border(1.5.dp, colors.canvas, CircleShape)
                )
            }
        }

        AnimatedVisibility(visible = searchExpanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter joined channels & groups...") },
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = colors.textSecondary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, null, tint = colors.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
        }

        // User Profile & Public Search Quick Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceLow)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvatarCircle(
                localPath = state.currentUser?.photoLocalPath,
                fallbackLabel = state.currentUser?.fullName?.firstOrNull()?.uppercase() ?: "T",
                accentColor = colors.accent,
                sizeDp = 38
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.currentUser?.fullName ?: "Connected Account",
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$channelCount channels • $groupCount groups synced",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Refresh, "Refresh", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onLogout, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Logout, "Logout", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
        }

        // Filter Chips: All | Channels (N) | Groups | Chats | Bots
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                Triple(0, "All", state.chats.size),
                Triple(1, "Channels", channelCount),
                Triple(2, "Groups", groupCount),
                Triple(3, "Chats", state.chats.count { it.kind == TelegramChatKind.CHAT }),
                Triple(4, "Bots", state.chats.count { it.kind == TelegramChatKind.BOT })
            )
            chips.forEach { (idx, label, count) ->
                val active = filterMode == idx
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) colors.accent else colors.surfaceLow)
                        .border(1.dp, if (active) colors.accent else colors.borderSubtle, CircleShape)
                        .clickable { filterMode = idx }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.onAccent else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (count > 0 && idx <= 2) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) colors.onAccent.copy(alpha = 0.2f)
                                    else colors.textSecondary.copy(alpha = 0.18f)
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = count.toString(),
                                color = if (active) colors.onAccent else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (state.loadingChats && filtered.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = colors.accent)
                    Text("Loading all joined channels & groups...", color = colors.textSecondary, fontSize = 12.5.sp)
                }
            }
        } else if (filtered.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No chats match this filter.", color = colors.textSecondary, fontSize = 13.5.sp)
                    OutlinedButton(onClick = { showPublicDialog = true }) {
                        Icon(Icons.Outlined.Search, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Search Public Channels")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { chat ->
                    val photoPath = chat.photoFileId?.let { state.filePaths[it] }
                    TelegramChatRow(
                        chat = chat,
                        photoLocalPath = photoPath,
                        onClick = { onOpenChat(chat) },
                        onToggleStar = { TdLibTelegramManager.toggleStarChat(chat.id) }
                    )
                }
            }
        }
    }

    if (showPublicDialog) {
        PublicChannelSearchDialog(
            state = state,
            onDismiss = {
                TdLibTelegramManager.clearPublicSearch()
                showPublicDialog = false
            },
            onOpenChat = { chat ->
                TdLibTelegramManager.clearPublicSearch()
                showPublicDialog = false
                onOpenChat(chat)
            }
        )
    }
}

@Composable
private fun TelegramChatRow(
    chat: TelegramChatItem,
    photoLocalPath: String?,
    onClick: () -> Unit,
    onToggleStar: () -> Unit
) {
    val colors = KestrelTheme.colors
    val badgeText = when (chat.kind) {
        TelegramChatKind.CHANNEL -> "CHANNEL"
        TelegramChatKind.GROUP -> "GROUP"
        TelegramChatKind.BOT -> "BOT"
        TelegramChatKind.CHAT -> "CHAT"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvatarCircle(
            localPath = photoLocalPath,
            fallbackLabel = chat.title.firstOrNull()?.uppercase() ?: "#",
            accentColor = colors.accent,
            sizeDp = 46,
            fallbackIcon = when (chat.kind) {
                TelegramChatKind.CHANNEL -> Icons.Outlined.Send
                TelegramChatKind.GROUP -> Icons.Outlined.Groups
                TelegramChatKind.BOT -> Icons.Outlined.SmartToy
                TelegramChatKind.CHAT -> Icons.Outlined.Person
            }
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = chat.title,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (chat.isPublicResult) "Public $badgeText • Tap to browse media" else "Tap to browse videos, photos & files",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    color = colors.accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Icon(
                imageVector = if (chat.isStarred) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                contentDescription = "Star",
                tint = if (chat.isStarred) Color(0xFFF5C518) else colors.textSecondary.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onToggleStar)
            )
        }
    }
}

@Composable
private fun PublicChannelSearchDialog(
    state: TelegramUiState,
    onDismiss: () -> Unit,
    onOpenChat: (TelegramChatItem) -> Unit
) {
    val colors = KestrelTheme.colors
    var query by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.canvas)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Search Public Channels", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, "Close", tint = colors.textSecondary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("@username or keyword") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                Button(
                    onClick = { TdLibTelegramManager.searchPublicChats(query) },
                    enabled = !state.searchingPublic && query.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    if (state.searchingPublic) CircularProgressIndicator(Modifier.size(16.dp), colors.onAccent, strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Search, null)
                }
            }
            if (state.publicSearchResults.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.publicSearchResults, key = { it.id }) { ch ->
                        val photoPath = ch.photoFileId?.let { state.filePaths[it] }
                        TelegramChatRow(
                            chat = ch,
                            photoLocalPath = photoPath,
                            onClick = { onOpenChat(ch) },
                            onToggleStar = { TdLibTelegramManager.toggleStarChat(ch.id) }
                        )
                    }
                }
            } else if (!state.searchingPublic) {
                Text(
                    text = "Search any public Telegram channel by name or @handle to browse & watch its videos.",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun TelegramChannelMediaView(
    chat: TelegramChatItem,
    state: TelegramUiState,
    onBack: () -> Unit,
    onPlay: (TelegramVideoItem) -> Unit
) {
    val colors = KestrelTheme.colors
    var mediaTab by remember { mutableIntStateOf(0) } // 0=Videos, 1=Photos, 2=Files, 3=Downloads
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header matching channel mockup
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.surfaceLow)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chat.title,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.videos.size} Videos • ${state.photos.size} Photos • ${state.files.size} Files",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = { searchExpanded = !searchExpanded },
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.surfaceLow)
            ) {
                Icon(Icons.Outlined.Search, "Search", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { TdLibTelegramManager.toggleStarChat(chat.id) },
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.surfaceLow)
            ) {
                Icon(
                    imageVector = if (chat.isStarred) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Star",
                    tint = if (chat.isStarred) Color(0xFFF5C518) else colors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = searchExpanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter media by title or filename...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
        }

        // Segmented pill tabs: Videos | Photos | Files | Downloads
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Videos", "Photos", "Files", "Downloads").forEachIndexed { idx, label ->
                val active = mediaTab == idx
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) colors.accent else colors.surfaceLow)
                        .border(1.dp, if (active) colors.accent else colors.borderSubtle, CircleShape)
                        .clickable { mediaTab = idx }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.onAccent else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        val q = searchQuery.trim().lowercase()
        when (mediaTab) {
            0 -> { // 2-column poster grid matching mockup!
                val list = remember(state.videos, q) {
                    if (q.isEmpty()) state.videos else state.videos.filter {
                        it.title.lowercase().contains(q) || it.fileName.lowercase().contains(q)
                    }
                }
                if (state.loadingVideos) {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                } else if (list.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No videos found in this channel.", color = colors.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.messageId }) { video ->
                            val thumbPath = video.thumbFileId?.let { state.filePaths[it] }
                            val prog = state.fileProgress[video.fileId]
                            TelegramVideoGridCard(
                                video = video,
                                thumbLocalPath = thumbPath,
                                progress = prog,
                                onPlay = { onPlay(video) },
                                onToggleDownload = { TdLibTelegramManager.toggleDownloadFile(video.fileId) }
                            )
                        }
                    }
                }
            }
            1 -> { // Photos grid
                val list = remember(state.photos, q) {
                    if (q.isEmpty()) state.photos else state.photos.filter { it.caption.lowercase().contains(q) }
                }
                if (state.loadingPhotos) {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                } else if (list.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No photos found in this channel.", color = colors.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(list, key = { it.messageId }) { photo ->
                            val path = state.filePaths[photo.fileId]
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceLow),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!path.isNullOrBlank()) {
                                    AsyncImage(
                                        model = File(path),
                                        contentDescription = photo.caption,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Outlined.Image, null, tint = colors.textSecondary.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }
            2 -> { // Files list
                val list = remember(state.files, q) {
                    if (q.isEmpty()) state.files else state.files.filter {
                        it.fileName.lowercase().contains(q) || it.caption.lowercase().contains(q)
                    }
                }
                if (state.loadingFiles) {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                } else if (list.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No documents found in this channel.", color = colors.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(list, key = { it.messageId }) { fileItem ->
                            val prog = state.fileProgress[fileItem.fileId]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceLow)
                                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Description, null, tint = colors.accent, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = fileItem.fileName,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOf(fileItem.sizeLabel, fileItem.mimeType.substringAfter('/').uppercase())
                                            .filter { it.isNotBlank() }.joinToString(" • "),
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                    if (prog?.isActive == true) {
                                        LinearProgressIndicator(
                                            progress = { prog.fraction },
                                            color = colors.accent,
                                            trackColor = colors.borderSubtle,
                                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { TdLibTelegramManager.toggleDownloadFile(fileItem.fileId) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, colors.borderSubtle, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            prog?.isCompleted == true -> Icons.Outlined.Check
                                            prog?.isActive == true -> Icons.Outlined.Pause
                                            else -> Icons.Outlined.Download
                                        },
                                        contentDescription = "Download",
                                        tint = if (prog?.isCompleted == true) Color(0xFF22C55E) else colors.textPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> { // Downloads tab showing active/completed videos in this channel
                val downloadedVideos = remember(state.videos, state.fileProgress) {
                    state.videos.filter { state.fileProgress[it.fileId]?.let { p -> p.isActive || p.isCompleted || p.downloadedBytes > 0L } == true }
                }
                if (downloadedVideos.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No active or completed downloads yet.", color = colors.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(downloadedVideos, key = { it.messageId }) { video ->
                            val thumbPath = video.thumbFileId?.let { state.filePaths[it] }
                            val prog = state.fileProgress[video.fileId]
                            TelegramVideoGridCard(
                                video = video,
                                thumbLocalPath = thumbPath,
                                progress = prog,
                                onPlay = { onPlay(video) },
                                onToggleDownload = { TdLibTelegramManager.toggleDownloadFile(video.fileId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramVideoGridCard(
    video: TelegramVideoItem,
    thumbLocalPath: String?,
    progress: TelegramFileProgress?,
    onPlay: () -> Unit,
    onToggleDownload: () -> Unit
) {
    val colors = KestrelTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceLow)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(
                    Brush.linearGradient(
                        listOf(colors.accent.copy(alpha = 0.25f), Color(0xFF0E1117))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!thumbLocalPath.isNullOrBlank()) {
                AsyncImage(
                    model = File(thumbLocalPath),
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            // Duration • Quality overlay pill (matches mockup bottom-right corner)
            val pill = listOf(video.durationLabel, video.qualityBadge)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            if (pill.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = pill,
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = video.title,
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                lineHeight = 15.sp,
                overflow = TextOverflow.Ellipsis
            )

            if (progress != null && progress.isActive) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    color = colors.accent,
                    trackColor = colors.borderSubtle,
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val sizeText = if (progress?.isActive == true && progress.totalBytes > 0L) {
                    val pct = (progress.fraction * 100f).toInt()
                    "${video.sizeLabel} • $pct%"
                } else {
                    video.sizeLabel.ifBlank { video.mimeType.substringAfter('/').uppercase() }
                }
                Text(
                    text = sizeText,
                    color = colors.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .border(1.dp, if (progress?.isActive == true) colors.accent else colors.borderSubtle, CircleShape)
                        .clickable(onClick = onToggleDownload),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            progress?.isCompleted == true -> Icons.Outlined.Check
                            progress?.isActive == true -> Icons.Outlined.Pause
                            else -> Icons.Outlined.ArrowDownward
                        },
                        contentDescription = "Download",
                        tint = when {
                            progress?.isCompleted == true -> Color(0xFF22C55E)
                            progress?.isActive == true -> colors.accent
                            else -> colors.textPrimary
                        },
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AvatarCircle(
    localPath: String?,
    fallbackLabel: String,
    accentColor: Color,
    sizeDp: Int,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
    ) {
        if (!localPath.isNullOrBlank()) {
            AsyncImage(
                model = File(localPath),
                contentDescription = fallbackLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (fallbackIcon != null) {
            Icon(fallbackIcon, null, tint = accentColor, modifier = Modifier.size((sizeDp * 0.44f).dp))
        } else {
            Text(
                text = fallbackLabel,
                color = accentColor,
                fontSize = (sizeDp * 0.38f).sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
