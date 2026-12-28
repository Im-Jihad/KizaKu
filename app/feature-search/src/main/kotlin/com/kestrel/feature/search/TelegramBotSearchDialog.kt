// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kestrel.core.debrid.DebridManager
import com.kestrel.core.designsystem.KestrelTheme
import com.kestrel.core.designsystem.tvFocusable
import com.kestrel.core.preferences.KizakuExtrasStore
import com.kestrel.data.telegram.TelegramBotMovieSearch
import com.kestrel.data.telegram.TelegramMovieResult
import com.kestrel.domain.model.MediaDetails
import com.kestrel.domain.model.MediaType
import com.kestrel.domain.model.ResolvedLinks
import com.kestrel.domain.model.StreamFormat
import com.kestrel.domain.model.StreamSource
import com.kestrel.domain.playback.PlaybackSession
import com.kestrel.domain.playback.PlaybackSessionManager
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

@Composable
fun TelegramBotSearchDialog(
    initialQuery: String,
    okHttpClient: OkHttpClient,
    playbackSessionManager: PlaybackSessionManager,
    onPlayReady: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = KestrelTheme.colors
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val extrasState by KizakuExtrasStore.state.collectAsState()

    val saved = remember(context) { KizakuExtrasStore.get(context) }
    var botToken by remember(saved.telegramBotToken) { mutableStateOf(saved.telegramBotToken) }
    var chatId by remember(saved.telegramChatId) { mutableStateOf(saved.telegramChatId) }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var showConfig by remember { mutableStateOf(saved.telegramBotToken.isBlank() || saved.telegramChatId.isBlank()) }
    var isSearching by remember { mutableStateOf(false) }
    var isResolvingPlay by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<TelegramMovieResult>>(emptyList()) }

    val botSearch = remember(okHttpClient) { TelegramBotMovieSearch(okHttpClient) }

    fun runSearch() {
        KizakuExtrasStore.saveTelegramBot(context, botToken, chatId)
        scope.launch {
            isSearching = true
            statusMessage = null
            botSearch.searchViaBot(botToken, chatId, query)
                .onSuccess { list ->
                    results = list
                    statusMessage = if (list.isEmpty()) "No matching results returned from bot updates." else null
                }
                .onFailure { err ->
                    statusMessage = err.message ?: "Telegram bot search failed"
                }
            isSearching = false
        }
    }

    fun playResult(item: TelegramMovieResult) {
        scope.launch {
            isResolvingPlay = true
            statusMessage = null
            var playUrl = item.streamOrMagnetUrl
            val isMagnet = playUrl.startsWith("magnet:", ignoreCase = true)
            if (isMagnet) {
                val activeDebrid = extrasState.activeDebridProviderWithKey()
                if (activeDebrid != null) {
                    val resolved = DebridManager(okHttpClient)
                        .resolveMagnet(activeDebrid.first, activeDebrid.second, playUrl)
                        .getOrNull()
                    if (resolved != null && resolved.directUrl.startsWith("http", ignoreCase = true)) {
                        playUrl = resolved.directUrl
                    }
                }
            }
            val lower = playUrl.lowercase()
            val format = when {
                ".m3u8" in lower -> StreamFormat.HLS
                ".mpd" in lower -> StreamFormat.DASH
                ".mp4" in lower -> StreamFormat.MP4
                else -> StreamFormat.OTHER
            }
            val source = StreamSource(
                id = "tg_${item.messageId}_${playUrl.hashCode()}",
                providerId = "telegram_bot",
                providerName = "Telegram Bot",
                extractorName = "${item.sourceBot} · ${item.quality} (${item.sizeLabel})",
                url = playUrl,
                qualityLabel = item.quality,
                format = format,
                isTorrent = playUrl.startsWith("magnet:", ignoreCase = true)
            )
            val details = MediaDetails(
                id = "tg_${item.messageId}",
                providerId = "telegram_bot",
                providerName = "Telegram Bot",
                title = item.title,
                url = item.streamOrMagnetUrl,
                type = MediaType.MOVIE,
                playDataUrl = item.streamOrMagnetUrl
            )
            playbackSessionManager.startSession(
                PlaybackSession(
                    details = details,
                    selectedEpisode = null,
                    selectedSource = source,
                    links = ResolvedLinks(streams = listOf(source)),
                    isManuallySelected = true
                )
            )
            isResolvingPlay = false
            onDismiss()
            onPlayReady()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 640.dp)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surfaceLow)
                .border(1.dp, colors.borderStrong, RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.accentDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Telegram Bot Movie Search",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Search your movie/torrent Telegram bot directly inside KizaKu",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showConfig = !showConfig }) {
                        Text(if (showConfig) "Hide Config" else "Bot Config", color = colors.accent, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.textSecondary)
                    }
                }
            }

            if (showConfig) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = botToken,
                        onValueChange = { botToken = it },
                        label = { Text("Bot Token (from @BotFather)") },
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
                        value = chatId,
                        onValueChange = { chatId = it },
                        label = { Text("Target Chat ID (e.g. -100... or user ID)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Movie or series title...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                Button(
                    onClick = { runSearch() },
                    enabled = !isSearching && !isResolvingPlay,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.onAccent)
                    } else {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Search", fontWeight = FontWeight.Bold)
                }
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(results, key = { "${it.messageId}_${it.streamOrMagnetUrl}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .tvFocusable(
                                shape = RoundedCornerShape(14.dp),
                                focusedScale = 1.015f,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.borderSubtle,
                                onClick = { playResult(item) }
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = item.title,
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.quality} · ${item.sizeLabel} · ${item.sourceBot}",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(item.streamOrMagnetUrl))
                                statusMessage = "Copied link to clipboard"
                            }
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = colors.textSecondary)
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable { playResult(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Play", tint = colors.onAccent)
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}
