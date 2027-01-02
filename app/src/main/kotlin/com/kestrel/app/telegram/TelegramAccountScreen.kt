// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.telegram

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.designsystem.expressiveRubberBandScroll
import com.kestrel.core.designsystem.expressiveScreenTransition

@Composable
fun TelegramAccountScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = KestrelTheme.colors
    LaunchedEffect(Unit) {
        TdLibTelegramManager.initialize(context)
    }
    val state by TdLibTelegramManager.state.collectAsStateWithLifecycle()
    var playingVideo by remember { mutableStateOf<TelegramVideoItem?>(null) }

    AnimatedContent(
        targetState = state.stage == TelegramAuthStage.READY,
        transitionSpec = { expressiveScreenTransition(forward = targetState) },
        label = "tg_auth_gate",
        modifier = modifier.fillMaxSize()
    ) { isReady ->
        if (!isReady) {
            TelegramLoginCard(state = state)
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
                        onOpenChat = { TdLibTelegramManager.openChat(it) },
                        onRefresh = { TdLibTelegramManager.refreshChats() },
                        onLogout = { TdLibTelegramManager.logout() }
                    )
                } else {
                    TelegramChatVideosView(
                        chat = chat,
                        state = state,
                        onBack = { TdLibTelegramManager.closeChat() },
                        onPlay = { video -> playingVideo = video }
                    )
                }
            }
        }
    }

    val activeVideo = playingVideo
    if (activeVideo != null) {
        TelegramInAppVideoPlayerDialog(
            video = activeVideo,
            onDismiss = { playingVideo = null }
        )
    }
}

@Composable
private fun TelegramLoginCard(state: TelegramUiState) {
    val context = LocalContext.current
    val colors = KestrelTheme.colors
    var apiId by remember(state.apiId) { mutableStateOf(state.apiId) }
    var apiHash by remember(state.apiHash) { mutableStateOf(state.apiHash) }
    var phone by remember(state.phoneNumber) { mutableStateOf(state.phoneNumber) }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .expressiveRubberBandScroll()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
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
                        .clip(CircleShape)
                        .background(Color(0xFF2AABEE).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Send,
                        contentDescription = null,
                        tint = Color(0xFF2AABEE),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Telegram Account",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Sign in with phone & code to watch channel videos",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            if (state.stage == TelegramAuthStage.WAIT_CODE) {
                Text(
                    text = "Enter the login code Telegram sent to your app or SMS.",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Verification Code") },
                    singleLine = true,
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
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2AABEE), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), Color.White, strokeWidth = 2.dp)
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
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2AABEE), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), Color.White, strokeWidth = 2.dp)
                    else Text("Unlock Account", fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedTextField(
                    value = apiId,
                    onValueChange = { apiId = it },
                    label = { Text("Telegram API ID") },
                    singleLine = true,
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
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (+country code)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://my.telegram.org/apps")))
                            }.onFailure {
                                Toast.makeText(context, "Open https://my.telegram.org/apps", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Get API Key", fontSize = 12.5.sp)
                    }
                    Button(
                        onClick = {
                            if (state.stage == TelegramAuthStage.WAIT_PHONE) {
                                TdLibTelegramManager.submitPhoneNumber(phone)
                            } else {
                                TdLibTelegramManager.startWithCredentials(apiId, apiHash, phone)
                            }
                        },
                        enabled = !state.busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2AABEE), contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), Color.White, strokeWidth = 2.dp)
                        else Text("Send Code", fontWeight = FontWeight.Bold)
                    }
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
}

@Composable
private fun TelegramChatsListView(
    state: TelegramUiState,
    onOpenChat: (TelegramChatItem) -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = KestrelTheme.colors
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Channels, 2=Groups
    var search by remember { mutableStateOf("") }

    val filtered = remember(state.chats, filterMode, search) {
        val q = search.trim().lowercase()
        state.chats.filter { ch ->
            val okType = when (filterMode) {
                1 -> ch.isChannel
                2 -> ch.isGroup
                else -> true
            }
            val okSearch = q.isEmpty() || ch.title.lowercase().contains(q)
            okType && okSearch
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Channels", "Groups").forEachIndexed { idx, label ->
                    val active = filterMode == idx
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.accent else colors.surfaceLow)
                            .clickable { filterMode = idx }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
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
            Row {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, "Refresh", tint = colors.textPrimary)
                }
                IconButton(onClick = onLogout) {
                    Icon(Icons.Outlined.Logout, "Logout", tint = colors.textSecondary)
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search channels or groups") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.borderSubtle,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            )
        )

        if (state.loadingChats && filtered.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { chat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceLow)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                            .clickable { onOpenChat(chat) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2AABEE).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (chat.isChannel) Icons.Outlined.Send else Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = Color(0xFF2AABEE),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat.title,
                                color = colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (chat.isChannel) "Channel • Tap to browse videos" else "Group • Tap to browse videos",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Icon(Icons.Outlined.VideoLibrary, null, tint = colors.accent, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramChatVideosView(
    chat: TelegramChatItem,
    state: TelegramUiState,
    onBack: () -> Unit,
    onPlay: (TelegramVideoItem) -> Unit
) {
    val colors = KestrelTheme.colors
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.surfaceLow)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chat.title,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.videos.size} video(s) found",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
            }
        }

        if (state.loadingVideos) {
            Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
        } else if (state.videos.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "No videos found in this chat yet.",
                    color = colors.textSecondary,
                    fontSize = 13.5.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).expressiveRubberBandScroll(),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.videos, key = { it.messageId }) { video ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceLow)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                            .clickable { onPlay(video) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.PlayArrow, "Play", tint = colors.accent, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = video.title,
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOf(
                                video.qualityBadge,
                                video.durationLabel,
                                video.sizeLabel,
                                video.mimeType.substringAfter('/').uppercase()
                            ).filter { it.isNotBlank() }.joinToString(" • ")
                            Text(
                                text = meta,
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramInAppVideoPlayerDialog(
    video: TelegramVideoItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val streamUrl = remember(video.fileId) { TdLibTelegramManager.buildStreamUrl(video) }
    val exoPlayer = remember(streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${video.qualityBadge} • ${video.sizeLabel} • Streaming via TDLib",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}
