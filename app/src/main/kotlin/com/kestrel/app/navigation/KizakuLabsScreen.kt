// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.navigation

import com.kestrel.core.designsystem.SourceAppIcon
import com.kestrel.core.designsystem.SourceAppIcons
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kestrel.core.debrid.DebridManager
import com.kestrel.core.debrid.DebridProvider
import com.kestrel.core.transfer.QrExtensionTransferServer
import com.kestrel.data.telegram.TelegramBotMovieSearch
import com.kestrel.data.telegram.TelegramMovieResult
import com.kestrel.feature.home.WweWrestlingStudioScreen
import com.kestrel.pluginhost.wrestling.WatchWrestlingProvider
import com.kestrel.pluginhost.wrestling.WrestlingBrand
import com.kestrel.pluginhost.wrestling.WrestlingMirror
import com.kestrel.pluginhost.wrestling.WrestlingShow
import kotlinx.coroutines.launch
import com.kestrel.data.integrations.DiscordNowPlaying
import com.kestrel.data.integrations.KizakuIntegrationsClient
import com.kestrel.pluginhost.mirutime.MiruTimeLanguageIndex
import com.kestrel.pluginhost.mirutime.MiruTimePlugin
import com.kestrel.pluginhost.mirutime.MiruTimeYamlRepoParser
import okhttp3.OkHttpClient

private fun openLink(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
fun KizakuLabsScreen(onBack: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    val client = remember { OkHttpClient() }
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize(), color = Color(0xFF0E0E12), contentColor = Color.White) {
        Column(Modifier.statusBarsPadding().padding(12.dp)) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onBack) { Text("Back") }
                listOf("Wrestling", "Telegram", "Debrid", "Transfer", "MiruTime", "Accounts").forEachIndexed { i, name ->
                    Button(onClick = { tab = i }, enabled = tab != i) {
                        SourceAppIcons.forName(name)?.let {
                            SourceAppIcon(resId = it, size = 20.dp, modifier = Modifier.padding(end = 6.dp))
                        }
                        Text(name)
                    }
                }
            }
            when (tab) {
                0 -> WrestlingTab(client)
                1 -> TelegramTab(client)
                2 -> DebridTab(client)
                3 -> TransferTab()
                4 -> MiruTimeTab(client)
                else -> AccountsTab(client)
            }
        }
    }
}

@Composable
private fun WrestlingTab(client: OkHttpClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val provider = remember { WatchWrestlingProvider(client) }
    var brand by remember { mutableStateOf(WrestlingBrand.ALL) }
    var shows by remember { mutableStateOf<List<WrestlingShow>>(emptyList()) }
    var mirrors by remember { mutableStateOf<List<WrestlingMirror>>(emptyList()) }
    var active by remember { mutableStateOf<WrestlingShow?>(null) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(brand) {
        loading = true
        active = null
        mirrors = emptyList()
        val result = provider.fetchShows(brand)
        shows = result.getOrDefault(emptyList())
        status = result.exceptionOrNull()?.message ?: if (shows.isEmpty()) "No shows found" else ""
        loading = false
    }

    if (status.isNotEmpty()) Text(status)
    WweWrestlingStudioScreen(
        shows = shows,
        selectedBrand = brand,
        isLoading = loading,
        mirrors = mirrors,
        activeShow = active,
        onSelectBrand = { brand = it },
        onOpenShow = { show ->
            active = show
            mirrors = emptyList()
            scope.launch {
                val found = provider.extractMirrors(show.pageUrl).getOrDefault(emptyList())
                if (active == show) mirrors = found
            }
        },
        onPlayMirror = { _, mirror -> openLink(context, mirror.url) },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun Field(value: String, label: String, secret: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TelegramTab(client: OkHttpClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val search = remember { TelegramBotMovieSearch(client) }
    var token by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TelegramMovieResult>>(emptyList()) }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        Field(token, "Bot token", secret = true) { token = it }
        Field(chat, "Chat ID") { chat = it }
        Field(query, "Movie name") { query = it }
        Button(onClick = {
            status = "Searching..."
            scope.launch {
                val result = search.searchViaBot(token, chat, query)
                results = result.getOrDefault(emptyList())
                status = result.exceptionOrNull()?.message ?: "${results.size} results"
            }
        }) { Text("Search") }
        Text(status)
        results.forEach { item ->
            OutlinedButton(onClick = { openLink(context, item.streamOrMagnetUrl) }) {
                Text("${item.title}  ${item.quality}  ${item.sizeLabel}")
            }
        }
    }
}

@Composable
private fun DebridTab(client: OkHttpClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { DebridManager(client) }
    var provider by remember { mutableStateOf(DebridProvider.REAL_DEBRID) }
    var key by remember { mutableStateOf("") }
    var magnet by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        DebridProvider.values().forEach { p ->
            Button(onClick = { provider = p }, enabled = p != provider) { Text(p.displayName) }
        }
        Field(key, "API key", secret = true) { key = it }
        Button(onClick = {
            status = "Checking..."
            scope.launch {
                val account = manager.verifyAccount(provider, key)
                status = if (account.valid) "OK: ${account.username} ${account.tier}"
                else account.error ?: "Invalid key"
            }
        }) { Text("Verify account") }
        Field(magnet, "Magnet link or hash") { magnet = it }
        Button(onClick = {
            status = "Resolving..."
            scope.launch {
                manager.resolveMagnet(provider, key, magnet)
                    .onSuccess {
                        status = it.filename
                        openLink(context, it.directUrl)
                    }
                    .onFailure { status = it.message ?: "Failed" }
            }
        }) { Text("Play") }
        Text(status)
    }
}

@Composable
private fun TransferTab() {
    val server = remember { QrExtensionTransferServer() }
    val payloads by server.receivedPayloads.collectAsStateWithLifecycle()
    DisposableEffect(server) {
        server.start { }
        onDispose { server.stop() }
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text("Open this on a phone on the same Wi-Fi:")
        androidx.compose.foundation.text.selection.SelectionContainer {
            Column {
                Text(server.pairingUrl)
                payloads.forEach { p -> p.repoUrls.forEach { Text(it) } }
            }
        }
    }
}

@Composable
private fun MiruTimeTab(client: OkHttpClient) {
    val scope = rememberCoroutineScope()
    val parser = remember { MiruTimeYamlRepoParser(client) }
    var languages by remember { mutableStateOf<List<MiruTimeLanguageIndex>>(emptyList()) }
    var plugins by remember { mutableStateOf<List<MiruTimePlugin>>(emptyList()) }
    var status by remember { mutableStateOf("Loading...") }

    LaunchedEffect(Unit) {
        val result = parser.fetchRootManifest()
        languages = result.getOrNull()?.languages.orEmpty()
        status = result.exceptionOrNull()?.message ?: "Pick a language"
    }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            languages.forEach { language ->
                OutlinedButton(onClick = {
                    status = "Loading..."
                    scope.launch {
                        val result = parser.fetchLanguagePlugins(language)
                        plugins = result.getOrDefault(emptyList())
                        status = result.exceptionOrNull()?.message ?: "${plugins.size} sources"
                    }
                }) { Text(language.name) }
            }
        }
        Text(status)
        plugins.forEach { Text("${it.name}  v${it.version}  (${it.contentType})") }
    }
}

@Composable
private fun AccountsTab(client: OkHttpClient) {
    val scope = rememberCoroutineScope()
    val integrations = remember { KizakuIntegrationsClient(client) }
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var relay by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(status)
        Field(server, "Jellyfin server URL") { server = it }
        Field(user, "Username") { user = it }
        Field(password, "Password", secret = true) { password = it }
        Button(onClick = {
            status = "Signing in..."
            scope.launch {
                val result = integrations.signInJellyfin12(server, user, password)
                status = result.exceptionOrNull()?.message ?: "Jellyfin sign-in OK"
            }
        }) { Text("Test Jellyfin sign-in") }
        Field(relay, "Discord relay URL") { relay = it }
        Field(title, "Now watching") { title = it }
        Button(onClick = {
            status = "Sending..."
            scope.launch {
                val result = integrations.publishDiscordWebhookPresence(
                    relay, null,
                    DiscordNowPlaying(title = title, subtitle = "", mediaType = "video", positionMs = 0L, durationMs = 0L)
                )
                status = result.exceptionOrNull()?.message ?: "Sent"
            }
        }) { Text("Send to Discord") }
    }
}
