// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.app.telegram

import android.content.Context
import android.os.Build
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

enum class TelegramAuthStage {
    IDLE,
    WAIT_PARAMS,
    WAIT_PHONE,
    WAIT_CODE,
    WAIT_PASSWORD,
    READY,
    ERROR
}

data class TelegramChatItem(
    val id: Long,
    val title: String,
    val isChannel: Boolean,
    val isGroup: Boolean,
    val hasProtectedContent: Boolean
)

data class TelegramVideoItem(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val title: String,
    val fileName: String,
    val caption: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val durationSec: Int,
    val sizeBytes: Long,
    val supportsStreaming: Boolean
) {
    val qualityBadge: String
        get() = when {
            height >= 2000 || width >= 3500 -> "4K"
            height >= 1000 || width >= 1800 -> "1080p"
            height >= 680 || width >= 1200 -> "720p"
            height >= 440 -> "480p"
            else -> "SD"
        }

    val durationLabel: String
        get() {
            if (durationSec <= 0) return ""
            val h = durationSec / 3600
            val m = (durationSec % 3600) / 60
            val s = durationSec % 60
            return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
            else String.format(Locale.US, "%d:%02d", m, s)
        }

    val sizeLabel: String
        get() = when {
            sizeBytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", sizeBytes / 1_073_741_824.0)
            sizeBytes >= 1_048_576L -> String.format(Locale.US, "%.0f MB", sizeBytes / 1_048_576.0)
            sizeBytes > 0L -> String.format(Locale.US, "%.0f KB", sizeBytes / 1024.0)
            else -> ""
        }
}

data class TelegramUiState(
    val stage: TelegramAuthStage = TelegramAuthStage.IDLE,
    val busy: Boolean = false,
    val error: String? = null,
    val apiId: String = "",
    val apiHash: String = "",
    val phoneNumber: String = "",
    val chats: List<TelegramChatItem> = emptyList(),
    val loadingChats: Boolean = false,
    val activeChat: TelegramChatItem? = null,
    val videos: List<TelegramVideoItem> = emptyList(),
    val loadingVideos: Boolean = false,
    val hasSavedSession: Boolean = false
)

/**
 * Real TDLib (org.drinkless.tdlib.Client) session manager enabling:
 * - Phone number + verification code + optional 2FA cloud password login
 * - Persistent session in filesDir/kizaku_tdlib
 * - Loading user's Channels & Groups
 * - Listing video messages with metadata (title, caption, quality, duration, size, MIME/audio hint)
 * - Progressive HTTP 206 Range streaming proxy on localhost for ExoPlayer inside KizaKu
 */
object TdLibTelegramManager {
    private const val PREFS = "kizaku_tdlib_cfg"
    private const val KEY_API_ID = "api_id"
    private const val KEY_API_HASH = "api_hash"
    private const val KEY_PHONE = "phone"
    private const val KEY_LOGGED_IN = "logged_in"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var client: Client? = null

    @Volatile
    private var streamServer: TelegramLocalStreamServer? = null

    private val fileCache = ConcurrentHashMap<Int, TdApi.File>()
    private val _state = MutableStateFlow(TelegramUiState())
    val state: StateFlow<TelegramUiState> = _state.asStateFlow()

    fun initialize(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val savedApiId = sp.getString(KEY_API_ID, "").orEmpty()
        val savedApiHash = sp.getString(KEY_API_HASH, "").orEmpty()
        val savedPhone = sp.getString(KEY_PHONE, "").orEmpty()
        val wasLoggedIn = sp.getBoolean(KEY_LOGGED_IN, false)

        if (_state.value.stage == TelegramAuthStage.IDLE) {
            _state.value = _state.value.copy(
                apiId = savedApiId,
                apiHash = savedApiHash,
                phoneNumber = savedPhone,
                hasSavedSession = wasLoggedIn
            )
            if (savedApiId.isNotBlank() && savedApiHash.isNotBlank() && wasLoggedIn) {
                ensureClientStarted(savedApiId.toIntOrNull() ?: 0, savedApiHash)
            }
        }
    }

    fun startWithCredentials(apiIdRaw: String, apiHashRaw: String, phoneRaw: String) {
        val ctx = appContext ?: return
        val apiId = apiIdRaw.trim().toIntOrNull()
        val apiHash = apiHashRaw.trim()
        val phone = phoneRaw.trim()
        if (apiId == null || apiId <= 0 || apiHash.length < 16) {
            _state.value = _state.value.copy(
                error = "Enter a valid Telegram API ID and API Hash from my.telegram.org/apps"
            )
            return
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_API_ID, apiId.toString())
            .putString(KEY_API_HASH, apiHash)
            .putString(KEY_PHONE, phone)
            .apply()

        _state.value = _state.value.copy(
            apiId = apiId.toString(),
            apiHash = apiHash,
            phoneNumber = phone,
            busy = true,
            error = null
        )

        ensureClientStarted(apiId, apiHash)
        if (_state.value.stage == TelegramAuthStage.WAIT_PHONE && phone.isNotBlank()) {
            submitPhoneNumber(phone)
        }
    }

    private fun ensureClientStarted(apiId: Int, apiHash: String) {
        if (client != null) {
            sendTdlibParams(apiId, apiHash)
            return
        }
        val created = runCatching {
            val c = Client.create(
                { obj -> handleUpdate(obj) },
                null,
                null
            )
            c.send(TdApi.SetLogVerbosityLevel(1), null)
            c
        }.getOrElse { err ->
            _state.value = _state.value.copy(
                stage = TelegramAuthStage.ERROR,
                busy = false,
                error = "TDLib native library unavailable: ${err.message}"
            )
            return
        }
        client = created
        sendTdlibParams(apiId, apiHash)
    }

    private fun sendTdlibParams(apiId: Int, apiHash: String) {
        val ctx = appContext ?: return
        val dbDir = File(ctx.filesDir, "kizaku_tdlib/db").apply { mkdirs() }
        val filesDir = File(ctx.filesDir, "kizaku_tdlib/files").apply { mkdirs() }
        val params = TdApi.SetTdlibParameters(
            false,
            dbDir.absolutePath,
            filesDir.absolutePath,
            ByteArray(0),
            true,
            true,
            true,
            false,
            apiId,
            apiHash,
            "en",
            "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android ${Build.VERSION.RELEASE}",
            "KizaKu"
        )
        client?.send(params) { obj ->
            if (obj is TdApi.Error) {
                _state.value = _state.value.copy(busy = false, error = obj.message)
            }
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthState(obj.authorizationState)
            is TdApi.UpdateFile -> fileCache[obj.file.id] = obj.file
        }
    }

    private fun handleAuthState(authState: TdApi.AuthorizationState) {
        val ctx = appContext
        when (authState) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val id = _state.value.apiId.toIntOrNull()
                val hash = _state.value.apiHash
                if (id != null && id > 0 && hash.isNotBlank()) {
                    sendTdlibParams(id, hash)
                } else {
                    _state.value = _state.value.copy(stage = TelegramAuthStage.WAIT_PARAMS, busy = false)
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _state.value = _state.value.copy(stage = TelegramAuthStage.WAIT_PHONE, busy = false)
                val pendingPhone = _state.value.phoneNumber.trim()
                if (pendingPhone.isNotBlank() && !_state.value.hasSavedSession) {
                    // Wait for explicit button press if user just navigated back
                }
            }
            is TdApi.AuthorizationStateWaitCode -> {
                _state.value = _state.value.copy(stage = TelegramAuthStage.WAIT_CODE, busy = false, error = null)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _state.value = _state.value.copy(stage = TelegramAuthStage.WAIT_PASSWORD, busy = false, error = null)
            }
            is TdApi.AuthorizationStateReady -> {
                ctx?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
                    ?.putBoolean(KEY_LOGGED_IN, true)
                    ?.apply()
                ensureStreamServer()
                _state.value = _state.value.copy(
                    stage = TelegramAuthStage.READY,
                    busy = false,
                    error = null,
                    hasSavedSession = true
                )
                refreshChats()
            }
            is TdApi.AuthorizationStateClosed -> {
                client = null
            }
            else -> Unit
        }
    }

    fun submitPhoneNumber(phone: String) {
        val clean = phone.trim()
        if (clean.isBlank()) {
            _state.value = _state.value.copy(error = "Enter your phone number including country code (e.g. +880...)")
            return
        }
        _state.value = _state.value.copy(phoneNumber = clean, busy = true, error = null)
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY_PHONE, clean)
            ?.apply()
        client?.send(TdApi.SetAuthenticationPhoneNumber(clean, null)) { obj ->
            if (obj is TdApi.Error) {
                _state.value = _state.value.copy(busy = false, error = obj.message)
            }
        }
    }

    fun submitCode(code: String) {
        val clean = code.trim()
        if (clean.isBlank()) {
            _state.value = _state.value.copy(error = "Enter the verification code sent to Telegram")
            return
        }
        _state.value = _state.value.copy(busy = true, error = null)
        client?.send(TdApi.CheckAuthenticationCode(clean)) { obj ->
            if (obj is TdApi.Error) {
                _state.value = _state.value.copy(busy = false, error = obj.message)
            }
        }
    }

    fun submitPassword(password: String) {
        if (password.isEmpty()) {
            _state.value = _state.value.copy(error = "Enter your Telegram 2FA cloud password")
            return
        }
        _state.value = _state.value.copy(busy = true, error = null)
        client?.send(TdApi.CheckAuthenticationPassword(password)) { obj ->
            if (obj is TdApi.Error) {
                _state.value = _state.value.copy(busy = false, error = obj.message)
            }
        }
    }

    fun logout() {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean(KEY_LOGGED_IN, false)
            ?.apply()
        client?.send(TdApi.LogOut()) {
            _state.value = TelegramUiState(
                stage = TelegramAuthStage.IDLE,
                apiId = _state.value.apiId,
                apiHash = _state.value.apiHash,
                hasSavedSession = false
            )
        }
    }

    fun refreshChats() {
        val c = client ?: return
        _state.value = _state.value.copy(loadingChats = true, error = null)
        c.send(TdApi.GetChats(TdApi.ChatListMain(), 100)) { obj ->
            if (obj !is TdApi.Chats) {
                val msg = (obj as? TdApi.Error)?.message ?: "Could not load chats"
                _state.value = _state.value.copy(loadingChats = false, error = msg)
                return@send
            }
            val ids = obj.chatIds
            if (ids.isEmpty()) {
                _state.value = _state.value.copy(loadingChats = false, chats = emptyList())
                return@send
            }
            val items = ConcurrentHashMap<Long, TelegramChatItem>()
            val remaining = java.util.concurrent.atomic.AtomicInteger(ids.size)
            ids.forEach { chatId ->
                c.send(TdApi.GetChat(chatId)) { chatObj ->
                    if (chatObj is TdApi.Chat) {
                        val type = chatObj.type
                        val isChannel = type is TdApi.ChatTypeSupergroup && type.isChannel
                        val isGroup = (type is TdApi.ChatTypeSupergroup && !type.isChannel) || type is TdApi.ChatTypeBasicGroup
                        if (isChannel || isGroup) {
                            items[chatObj.id] = TelegramChatItem(
                                id = chatObj.id,
                                title = chatObj.title.ifBlank { "Untitled Chat" },
                                isChannel = isChannel,
                                isGroup = isGroup,
                                hasProtectedContent = chatObj.hasProtectedContent
                            )
                        }
                    }
                    if (remaining.decrementAndGet() == 0) {
                        val sorted = items.values.sortedWith(
                            compareByDescending<TelegramChatItem> { it.isChannel }
                                .thenBy { it.title.lowercase(Locale.US) }
                        )
                        _state.value = _state.value.copy(loadingChats = false, chats = sorted)
                    }
                }
            }
        }
    }

    fun openChat(chat: TelegramChatItem) {
        val c = client ?: return
        _state.value = _state.value.copy(activeChat = chat, videos = emptyList(), loadingVideos = true, error = null)
        c.send(
            TdApi.SearchChatMessages(
                chat.id,
                null,
                "",
                null,
                0L,
                0,
                50,
                TdApi.SearchMessagesFilterVideo()
            )
        ) { obj ->
            if (obj !is TdApi.FoundChatMessages) {
                val msg = (obj as? TdApi.Error)?.message ?: "Could not load channel videos"
                _state.value = _state.value.copy(loadingVideos = false, error = msg)
                return@send
            }
            val parsed = obj.messages.mapNotNull { msg ->
                val mv = msg.content as? TdApi.MessageVideo ?: return@mapNotNull null
                val v = mv.video ?: return@mapNotNull null
                val f = v.video ?: return@mapNotNull null
                fileCache[f.id] = f
                val captionText = mv.caption?.text.orEmpty().trim()
                val rawName = v.fileName.orEmpty().trim()
                val displayTitle = captionText.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: rawName.substringBeforeLast('.').replace('.', ' ').replace('_', ' ').ifBlank { "Video #${msg.id}" }
                TelegramVideoItem(
                    chatId = chat.id,
                    messageId = msg.id,
                    fileId = f.id,
                    title = displayTitle.take(96),
                    fileName = rawName.ifBlank { "video_${msg.id}.mp4" },
                    caption = captionText,
                    mimeType = v.mimeType.ifBlank { "video/mp4" },
                    width = v.width,
                    height = v.height,
                    durationSec = v.duration,
                    sizeBytes = if (f.size > 0L) f.size else f.expectedSize,
                    supportsStreaming = v.supportsStreaming
                )
            }
            _state.value = _state.value.copy(loadingVideos = false, videos = parsed)
        }
    }

    fun closeChat() {
        _state.value = _state.value.copy(activeChat = null, videos = emptyList(), loadingVideos = false)
    }

    fun buildStreamUrl(video: TelegramVideoItem): String {
        val srv = ensureStreamServer()
        val port = srv.listeningPort
        return "http://127.0.0.1:$port/stream/${video.fileId}?mime=${java.net.URLEncoder.encode(video.mimeType, "UTF-8")}"
    }

    private fun ensureStreamServer(): TelegramLocalStreamServer {
        streamServer?.let { return it }
        return synchronized(this) {
            streamServer ?: TelegramLocalStreamServer(::readFileChunkBlocking).also { srv ->
                runCatching { srv.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false) }
                streamServer = srv
            }
        }
    }

    /**
     * Ensures TDLib downloads the requested byte range starting at [offset] and returns
     * the local file backing path once enough bytes are available.
     */
    private fun readFileChunkBlocking(fileId: Int, offset: Long, minBytes: Long): File? {
        val c = client ?: return null
        val known = fileCache[fileId]
        val existingPath = known?.local?.path
        if (!existingPath.isNullOrBlank()) {
            val f = File(existingPath)
            if (f.exists() && known.local.isDownloadingCompleted) return f
        }

        val deferred = CompletableDeferred<TdApi.File?>()
        c.send(TdApi.DownloadFile(fileId, 32, offset.coerceAtLeast(0L), minBytes.coerceAtLeast(512_000L), false)) { res ->
            if (res is TdApi.File) {
                fileCache[res.id] = res
                deferred.complete(res)
            } else {
                deferred.complete(null)
            }
        }

        val initial = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(4_000L) { deferred.await() }
        } ?: fileCache[fileId]

        val deadline = System.currentTimeMillis() + 10_000L
        while (System.currentTimeMillis() < deadline) {
            val cur = fileCache[fileId] ?: initial
            val path = cur?.local?.path
            if (!path.isNullOrBlank()) {
                val f = File(path)
                val readyBytes = cur.local.downloadedPrefixSize
                if (f.exists() && (cur.local.isDownloadingCompleted || readyBytes > offset || f.length() > offset)) {
                    return f
                }
            }
            Thread.sleep(150L)
        }
        return fileCache[fileId]?.local?.path?.let { File(it) }?.takeIf { it.exists() }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    suspend fun getFileMeta(fileId: Int): TdApi.File? = withContext(Dispatchers.IO) {
        fileCache[fileId]
    }
}

private class TelegramLocalStreamServer(
    private val resolveFile: (fileId: Int, offset: Long, minBytes: Long) -> File?
) : NanoHTTPD("127.0.0.1", 0) {

    override fun serve(session: IHTTPSession): Response {
        val path = session.uri ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        if (!path.startsWith("/stream/")) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        }
        val fileId = path.removePrefix("/stream/").substringBefore('/').toIntOrNull()
            ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Bad file id")
        val mime = session.parameters["mime"]?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "video/mp4"

        val rangeHeader = session.headers["range"]
        var start = 0L
        var end = -1L
        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
            start = spec.substringBefore('-').toLongOrNull() ?: 0L
            end = spec.substringAfter('-', "").toLongOrNull() ?: -1L
        }

        val localFile = resolveFile(fileId, start, 1_500_000L)
            ?: return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Buffering from Telegram")
        val totalLen = localFile.length()
        if (totalLen <= 0L) {
            return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Buffering")
        }
        if (end < 0L || end >= totalLen) end = totalLen - 1L
        if (start > end) start = 0L
        val contentLen = (end - start + 1L).coerceAtLeast(1L)

        val fis = FileInputStream(localFile)
        if (start > 0L) fis.skip(start)
        val bounded: InputStream = object : FilterInputStream(fis) {
            private var remaining = contentLen
            override fun read(): Int {
                if (remaining <= 0L) return -1
                val b = super.read()
                if (b >= 0) remaining--
                return b
            }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0L) return -1
                val toRead = min(len.toLong(), remaining).toInt()
                val n = super.read(b, off, toRead)
                if (n > 0) remaining -= n
                return n
            }
        }

        val status = if (!rangeHeader.isNullOrBlank()) Response.Status.PARTIAL_CONTENT else Response.Status.OK
        val resp = newFixedLengthResponse(status, mime, bounded, contentLen)
        resp.addHeader("Accept-Ranges", "bytes")
        resp.addHeader("Content-Length", contentLen.toString())
        if (!rangeHeader.isNullOrBlank()) {
            resp.addHeader("Content-Range", "bytes $start-$end/$totalLen")
        }
        return resp
    }
}
