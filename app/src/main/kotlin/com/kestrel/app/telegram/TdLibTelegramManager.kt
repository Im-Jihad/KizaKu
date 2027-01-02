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
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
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

enum class TelegramChatKind { CHANNEL, GROUP, CHAT, BOT }

data class CountryDialCode(
    val iso: String,
    val name: String,
    val dialCode: String
)

val TELEGRAM_COUNTRY_CODES: List<CountryDialCode> = listOf(
    CountryDialCode("BD", "Bangladesh", "+880"),
    CountryDialCode("IN", "India", "+91"),
    CountryDialCode("PK", "Pakistan", "+92"),
    CountryDialCode("US", "United States", "+1"),
    CountryDialCode("GB", "United Kingdom", "+44"),
    CountryDialCode("ID", "Indonesia", "+62"),
    CountryDialCode("MY", "Malaysia", "+60"),
    CountryDialCode("SG", "Singapore", "+65"),
    CountryDialCode("AE", "UAE", "+971"),
    CountryDialCode("SA", "Saudi Arabia", "+966"),
    CountryDialCode("NP", "Nepal", "+977"),
    CountryDialCode("LK", "Sri Lanka", "+94"),
    CountryDialCode("PH", "Philippines", "+63"),
    CountryDialCode("TR", "Turkey", "+90"),
    CountryDialCode("DE", "Germany", "+49"),
    CountryDialCode("FR", "France", "+33"),
    CountryDialCode("CA", "Canada", "+1"),
    CountryDialCode("AU", "Australia", "+61"),
    CountryDialCode("JP", "Japan", "+81"),
    CountryDialCode("KR", "South Korea", "+82"),
    CountryDialCode("BR", "Brazil", "+55"),
    CountryDialCode("RU", "Russia", "+7")
)

fun normalizeTelegramE164(countryDialCode: String, rawNumber: String): String {
    val trimmed = rawNumber.trim()
    if (trimmed.startsWith("+")) {
        return "+" + trimmed.drop(1).filter { it.isDigit() }
    }
    val digits = trimmed.filter { it.isDigit() }
    if (digits.isBlank()) return ""
    val dialDigits = countryDialCode.filter { it.isDigit() }
    val local = if (digits.startsWith(dialDigits) && digits.length > dialDigits.length + 6) {
        digits.removePrefix(dialDigits)
    } else {
        digits.trimStart('0')
    }
    return if (dialDigits.isNotBlank()) "+$dialDigits$local" else "+$local"
}

data class TelegramUserProfile(
    val id: Long,
    val fullName: String,
    val username: String,
    val photoFileId: Int? = null,
    val photoLocalPath: String? = null
)

data class TelegramChatItem(
    val id: Long,
    val title: String,
    val kind: TelegramChatKind,
    val hasProtectedContent: Boolean,
    val photoFileId: Int? = null,
    val isPublicResult: Boolean = false,
    val isStarred: Boolean = false,
    val unreadCount: Int = 0
) {
    val isChannel: Boolean get() = kind == TelegramChatKind.CHANNEL
    val isGroup: Boolean get() = kind == TelegramChatKind.GROUP
    val isBot: Boolean get() = kind == TelegramChatKind.BOT
}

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
    val supportsStreaming: Boolean,
    val thumbFileId: Int? = null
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
        get() = formatBytes(sizeBytes)
}

data class TelegramPhotoItem(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val caption: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

data class TelegramFileItem(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val fileName: String,
    val caption: String,
    val mimeType: String,
    val sizeBytes: Long,
    val thumbFileId: Int? = null
) {
    val sizeLabel: String get() = formatBytes(sizeBytes)
}

data class TelegramFileProgress(
    val fileId: Int,
    val localPath: String?,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val isActive: Boolean,
    val isCompleted: Boolean
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

private fun formatBytes(sizeBytes: Long): String = when {
    sizeBytes >= 1_073_741_824L -> String.format(Locale.US, "%.1f GB", sizeBytes / 1_073_741_824.0)
    sizeBytes >= 1_048_576L -> String.format(Locale.US, "%.0f MB", sizeBytes / 1_048_576.0)
    sizeBytes > 0L -> String.format(Locale.US, "%.0f KB", sizeBytes / 1024.0)
    else -> ""
}

data class TelegramUiState(
    val stage: TelegramAuthStage = TelegramAuthStage.IDLE,
    val busy: Boolean = false,
    val error: String? = null,
    val apiId: String = "",
    val apiHash: String = "",
    val phoneNumber: String = "",
    val currentUser: TelegramUserProfile? = null,
    val chats: List<TelegramChatItem> = emptyList(),
    val publicSearchResults: List<TelegramChatItem> = emptyList(),
    val searchingPublic: Boolean = false,
    val loadingChats: Boolean = false,
    val activeChat: TelegramChatItem? = null,
    val videos: List<TelegramVideoItem> = emptyList(),
    val photos: List<TelegramPhotoItem> = emptyList(),
    val files: List<TelegramFileItem> = emptyList(),
    val loadingVideos: Boolean = false,
    val loadingPhotos: Boolean = false,
    val loadingFiles: Boolean = false,
    val filePaths: Map<Int, String> = emptyMap(),
    val fileProgress: Map<Int, TelegramFileProgress> = emptyMap(),
    val starredChatIds: Set<Long> = emptySet(),
    val hasSavedSession: Boolean = false
)

/**
 * Full TDLib (org.drinkless.tdlib.Client) session manager:
 * - Phone + Country Code (E.164 normalization) + Verification Code + 2FA Cloud Password
 * - Persistent session in filesDir/kizaku_tdlib
 * - Loads ALL joined channels, groups, chats & bots via LoadChats(Main & Archive) loop until 404
 * - Public channel/group search via SearchPublicChats
 * - Profile avatar/name (GetMe), real chat photos & video/file thumbnails downloaded reactively
 * - Videos / Photos / Files / Downloads per chat
 * - Progressive HTTP 206 Range localhost proxy feeding KizaKu's own Media3 PlayerScreen
 */
object TdLibTelegramManager {
    private const val PREFS = "kizaku_tdlib_cfg"
    private const val KEY_API_ID = "api_id"
    private const val KEY_API_HASH = "api_hash"
    private const val KEY_PHONE = "phone"
    private const val KEY_LOGGED_IN = "logged_in"
    private const val KEY_STARRED = "starred_chats"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var client: Client? = null

    @Volatile
    private var streamServer: TelegramLocalStreamServer? = null

    private val fileCache = ConcurrentHashMap<Int, TdApi.File>()
    private val thumbRequested = ConcurrentHashMap.newKeySet<Int>()
    private val refreshInFlight = AtomicBoolean(false)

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
        val starred = sp.getStringSet(KEY_STARRED, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            .orEmpty()

        if (_state.value.stage == TelegramAuthStage.IDLE) {
            _state.value = _state.value.copy(
                apiId = savedApiId,
                apiHash = savedApiHash,
                phoneNumber = savedPhone,
                starredChatIds = starred,
                hasSavedSession = wasLoggedIn
            )
            if (savedApiId.isNotBlank() && savedApiHash.isNotBlank() && wasLoggedIn) {
                ensureClientStarted(savedApiId.toIntOrNull() ?: 0, savedApiHash)
            }
        }
    }

    fun startWithCredentials(apiIdRaw: String, apiHashRaw: String, e164Phone: String) {
        val ctx = appContext ?: return
        val apiId = apiIdRaw.trim().toIntOrNull()
        val apiHash = apiHashRaw.trim()
        val phone = e164Phone.trim()
        if (apiId == null || apiId <= 0 || apiHash.length < 16) {
            _state.value = _state.value.copy(
                error = "Enter a valid Telegram API ID and API Hash from my.telegram.org/apps"
            )
            return
        }
        if (phone.isBlank() || !phone.startsWith("+") || phone.length < 8) {
            _state.value = _state.value.copy(
                error = "Select your country code and enter a valid phone number."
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
        if (_state.value.stage == TelegramAuthStage.WAIT_PHONE) {
            submitPhoneNumber(phone)
        }
    }

    private fun ensureClientStarted(apiId: Int, apiHash: String) {
        if (client != null) {
            if (_state.value.stage == TelegramAuthStage.WAIT_PARAMS) {
                sendTdlibParams(apiId, apiHash)
            }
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
            is TdApi.UpdateFile -> recordFileUpdate(obj.file)
        }
    }

    private fun recordFileUpdate(file: TdApi.File) {
        fileCache[file.id] = file
        val local = file.local
        val path = local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
        val total = if (file.size > 0L) file.size else file.expectedSize
        val downloaded = local?.downloadedSize ?: 0L
        val active = local?.isDownloadingActive == true
        val completed = local?.isDownloadingCompleted == true

        val cur = _state.value
        val needsPathUpdate = path != null && cur.filePaths[file.id] != path
        val prevProg = cur.fileProgress[file.id]
        val meaningfulProgressChange = active || completed || (prevProg != null && prevProg.isActive != active)
        if (needsPathUpdate || meaningfulProgressChange) {
            val nextPaths = if (needsPathUpdate) cur.filePaths + (file.id to path!!) else cur.filePaths
            val nextProg = if (meaningfulProgressChange) {
                cur.fileProgress + (file.id to TelegramFileProgress(file.id, path, downloaded, total, active, completed))
            } else {
                cur.fileProgress
            }
            val nextUser = if (needsPathUpdate && cur.currentUser?.photoFileId == file.id) {
                cur.currentUser.copy(photoLocalPath = path)
            } else {
                cur.currentUser
            }
            _state.value = cur.copy(
                filePaths = nextPaths,
                fileProgress = nextProg,
                currentUser = nextUser
            )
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
                fetchMe()
                refreshChats()
            }
            is TdApi.AuthorizationStateClosed -> {
                client = null
            }
            else -> Unit
        }
    }

    fun submitPhoneNumber(e164Phone: String) {
        val clean = e164Phone.trim()
        if (clean.isBlank() || !clean.startsWith("+") || clean.length < 8) {
            _state.value = _state.value.copy(
                error = "Select your country code and enter a valid phone number."
            )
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
        thumbRequested.clear()
        client?.send(TdApi.LogOut()) {
            _state.value = TelegramUiState(
                stage = TelegramAuthStage.IDLE,
                apiId = _state.value.apiId,
                apiHash = _state.value.apiHash,
                starredChatIds = _state.value.starredChatIds,
                hasSavedSession = false
            )
        }
    }

    private fun fetchMe() {
        val c = client ?: return
        c.send(TdApi.GetMe()) { obj ->
            if (obj is TdApi.User) {
                val full = listOf(obj.firstName, obj.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Telegram User" }
                val uname = obj.usernames?.activeUsernames?.firstOrNull()
                    ?: obj.usernames?.editableUsername.orEmpty()
                val photoFile = obj.profilePhoto?.small
                if (photoFile != null) {
                    recordFileUpdate(photoFile)
                    requestThumbnailDownload(photoFile)
                }
                val existingPath = photoFile?.id?.let { _state.value.filePaths[it] }
                _state.value = _state.value.copy(
                    currentUser = TelegramUserProfile(
                        id = obj.id,
                        fullName = full,
                        username = uname,
                        photoFileId = photoFile?.id,
                        photoLocalPath = existingPath
                    )
                )
            }
        }
    }

    /**
     * Loads EVERY joined channel, group, chat & bot by calling LoadChats repeatedly
     * on BOTH ChatListMain and ChatListArchive until TDLib responds with 404 (all loaded),
     * then reads up to 500 chats from each list.
     */
    fun refreshChats() {
        val c = client ?: return
        if (!refreshInFlight.compareAndSet(false, true)) return
        _state.value = _state.value.copy(loadingChats = true, error = null)

        fun drainList(chatList: TdApi.ChatList, attemptsLeft: Int, onDone: () -> Unit) {
            if (attemptsLeft <= 0) {
                onDone()
                return
            }
            c.send(TdApi.LoadChats(chatList, 100)) { obj ->
                if (obj is TdApi.Ok) {
                    drainList(chatList, attemptsLeft - 1, onDone)
                } else {
                    // Error 404 means all chats in this list have been loaded
                    onDone()
                }
            }
        }

        drainList(TdApi.ChatListMain(), 25) {
            drainList(TdApi.ChatListArchive(), 12) {
                val allIds = LinkedHashSet<Long>()
                c.send(TdApi.GetChats(TdApi.ChatListMain(), 500)) { mainObj ->
                    if (mainObj is TdApi.Chats) {
                        mainObj.chatIds.forEach { allIds.add(it) }
                    }
                    c.send(TdApi.GetChats(TdApi.ChatListArchive(), 500)) { archObj ->
                        if (archObj is TdApi.Chats) {
                            archObj.chatIds.forEach { allIds.add(it) }
                        }
                        if (allIds.isEmpty()) {
                            refreshInFlight.set(false)
                            _state.value = _state.value.copy(loadingChats = false, chats = emptyList())
                            return@send
                        }
                        val items = ConcurrentHashMap<Long, TelegramChatItem>()
                        val remaining = AtomicInteger(allIds.size)
                        val starred = _state.value.starredChatIds
                        allIds.forEach { chatId ->
                            c.send(TdApi.GetChat(chatId)) { chatObj ->
                                if (chatObj is TdApi.Chat) {
                                    mapChat(chatObj, starred, isPublic = false)?.let { mapped ->
                                        items[chatObj.id] = mapped
                                    }
                                }
                                if (remaining.decrementAndGet() == 0) {
                                    refreshInFlight.set(false)
                                    val sorted = items.values.sortedWith(
                                        compareByDescending<TelegramChatItem> { it.isStarred }
                                            .thenByDescending { it.kind == TelegramChatKind.CHANNEL }
                                            .thenByDescending { it.kind == TelegramChatKind.GROUP }
                                            .thenBy { it.title.lowercase(Locale.US) }
                                    )
                                    _state.value = _state.value.copy(loadingChats = false, chats = sorted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun mapChat(chatObj: TdApi.Chat, starred: Set<Long>, isPublic: Boolean): TelegramChatItem? {
        val type = chatObj.type
        val title = chatObj.title.ifBlank { "Untitled Chat" }
        val kind = when (type) {
            is TdApi.ChatTypeSupergroup -> if (type.isChannel) TelegramChatKind.CHANNEL else TelegramChatKind.GROUP
            is TdApi.ChatTypeBasicGroup -> TelegramChatKind.GROUP
            is TdApi.ChatTypePrivate -> if (title.endsWith("bot", ignoreCase = true) || title.contains(" bot", ignoreCase = true)) {
                TelegramChatKind.BOT
            } else {
                TelegramChatKind.CHAT
            }
            else -> TelegramChatKind.CHAT
        }
        val photoSmall = chatObj.photo?.small
        if (photoSmall != null) {
            recordFileUpdate(photoSmall)
            requestThumbnailDownload(photoSmall)
        }
        return TelegramChatItem(
            id = chatObj.id,
            title = title,
            kind = kind,
            hasProtectedContent = chatObj.hasProtectedContent,
            photoFileId = photoSmall?.id,
            isPublicResult = isPublic,
            isStarred = chatObj.id in starred,
            unreadCount = 0
        )
    }

    fun searchPublicChats(query: String) {
        val c = client ?: return
        val clean = query.trim().removePrefix("@")
        if (clean.length < 2) {
            _state.value = _state.value.copy(publicSearchResults = emptyList(), searchingPublic = false)
            return
        }
        _state.value = _state.value.copy(searchingPublic = true, error = null)
        c.send(TdApi.SearchPublicChats(clean)) { obj ->
            if (obj !is TdApi.Chats) {
                val msg = (obj as? TdApi.Error)?.message
                _state.value = _state.value.copy(searchingPublic = false, publicSearchResults = emptyList(), error = msg)
                return@send
            }
            val ids = obj.chatIds
            if (ids.isEmpty()) {
                _state.value = _state.value.copy(searchingPublic = false, publicSearchResults = emptyList())
                return@send
            }
            val found = ConcurrentHashMap<Long, TelegramChatItem>()
            val remaining = AtomicInteger(ids.size)
            val starred = _state.value.starredChatIds
            ids.forEach { chatId ->
                c.send(TdApi.GetChat(chatId)) { chatObj ->
                    if (chatObj is TdApi.Chat) {
                        mapChat(chatObj, starred, isPublic = true)?.let { found[chatObj.id] = it }
                    }
                    if (remaining.decrementAndGet() == 0) {
                        val ordered = ids.toList().mapNotNull { found[it] }
                        _state.value = _state.value.copy(searchingPublic = false, publicSearchResults = ordered)
                    }
                }
            }
        }
    }

    fun clearPublicSearch() {
        _state.value = _state.value.copy(publicSearchResults = emptyList(), searchingPublic = false)
    }

    fun toggleStarChat(chatId: Long) {
        val cur = _state.value.starredChatIds
        val next = if (chatId in cur) cur - chatId else cur + chatId
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putStringSet(KEY_STARRED, next.map { it.toString() }.toSet())
            ?.apply()
        val updatedChats = _state.value.chats.map {
            if (it.id == chatId) it.copy(isStarred = chatId in next) else it
        }.sortedWith(
            compareByDescending<TelegramChatItem> { it.isStarred }
                .thenByDescending { it.kind == TelegramChatKind.CHANNEL }
                .thenByDescending { it.kind == TelegramChatKind.GROUP }
                .thenBy { it.title.lowercase(Locale.US) }
        )
        val updatedActive = _state.value.activeChat?.let {
            if (it.id == chatId) it.copy(isStarred = chatId in next) else it
        }
        _state.value = _state.value.copy(starredChatIds = next, chats = updatedChats, activeChat = updatedActive)
    }

    fun openChat(chat: TelegramChatItem) {
        val c = client ?: return
        _state.value = _state.value.copy(
            activeChat = chat,
            videos = emptyList(),
            photos = emptyList(),
            files = emptyList(),
            loadingVideos = true,
            loadingPhotos = true,
            loadingFiles = true,
            error = null
        )
        c.send(TdApi.OpenChat(chat.id), null)

        // Videos
        c.send(
            TdApi.SearchChatMessages(chat.id, null, "", null, 0L, 0, 60, TdApi.SearchMessagesFilterVideo())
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
                recordFileUpdate(f)
                val thumbFile = v.thumbnail?.file ?: mv.cover?.sizes?.lastOrNull()?.photo
                if (thumbFile != null) {
                    recordFileUpdate(thumbFile)
                    requestThumbnailDownload(thumbFile)
                }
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
                    supportsStreaming = v.supportsStreaming,
                    thumbFileId = thumbFile?.id
                )
            }
            _state.value = _state.value.copy(loadingVideos = false, videos = parsed)
        }

        // Photos
        c.send(
            TdApi.SearchChatMessages(chat.id, null, "", null, 0L, 0, 60, TdApi.SearchMessagesFilterPhoto())
        ) { obj ->
            if (obj !is TdApi.FoundChatMessages) {
                _state.value = _state.value.copy(loadingPhotos = false)
                return@send
            }
            val parsed = obj.messages.mapNotNull { msg ->
                val mp = msg.content as? TdApi.MessagePhoto ?: return@mapNotNull null
                val best = mp.photo?.sizes?.lastOrNull() ?: return@mapNotNull null
                val pf = best.photo ?: return@mapNotNull null
                recordFileUpdate(pf)
                requestThumbnailDownload(pf)
                TelegramPhotoItem(
                    chatId = chat.id,
                    messageId = msg.id,
                    fileId = pf.id,
                    caption = mp.caption?.text.orEmpty().trim(),
                    width = best.width,
                    height = best.height,
                    sizeBytes = if (pf.size > 0L) pf.size else pf.expectedSize
                )
            }
            _state.value = _state.value.copy(loadingPhotos = false, photos = parsed)
        }

        // Files / Documents
        c.send(
            TdApi.SearchChatMessages(chat.id, null, "", null, 0L, 0, 60, TdApi.SearchMessagesFilterDocument())
        ) { obj ->
            if (obj !is TdApi.FoundChatMessages) {
                _state.value = _state.value.copy(loadingFiles = false)
                return@send
            }
            val parsed = obj.messages.mapNotNull { msg ->
                val md = msg.content as? TdApi.MessageDocument ?: return@mapNotNull null
                val doc = md.document ?: return@mapNotNull null
                val df = doc.document ?: return@mapNotNull null
                recordFileUpdate(df)
                val thumbFile = doc.thumbnail?.file
                if (thumbFile != null) {
                    recordFileUpdate(thumbFile)
                    requestThumbnailDownload(thumbFile)
                }
                TelegramFileItem(
                    chatId = chat.id,
                    messageId = msg.id,
                    fileId = df.id,
                    fileName = doc.fileName.ifBlank { "file_${msg.id}" },
                    caption = md.caption?.text.orEmpty().trim(),
                    mimeType = doc.mimeType.ifBlank { "application/octet-stream" },
                    sizeBytes = if (df.size > 0L) df.size else df.expectedSize,
                    thumbFileId = thumbFile?.id
                )
            }
            _state.value = _state.value.copy(loadingFiles = false, files = parsed)
        }
    }

    fun joinChat(chatId: Long) {
        val c = client ?: return
        c.send(TdApi.JoinChat(chatId)) { obj ->
            if (obj is TdApi.Ok) {
                refreshChats()
            } else if (obj is TdApi.Error) {
                _state.value = _state.value.copy(error = obj.message)
            }
        }
    }

    private fun requestThumbnailDownload(file: TdApi.File) {
        val localPath = file.local?.path
        if (!localPath.isNullOrBlank() && File(localPath).exists()) return
        if (!thumbRequested.add(file.id)) return
        client?.send(TdApi.DownloadFile(file.id, 8, 0L, 0L, false)) { res ->
            if (res is TdApi.File) recordFileUpdate(res)
        }
    }

    fun toggleDownloadFile(fileId: Int) {
        val c = client ?: return
        val existing = _state.value.fileProgress[fileId]
        if (existing?.isActive == true) {
            c.send(TdApi.CancelDownloadFile(fileId, false), null)
        } else {
            c.send(TdApi.DownloadFile(fileId, 24, 0L, 0L, false)) { res ->
                if (res is TdApi.File) recordFileUpdate(res)
            }
        }
    }

    fun closeChat() {
        _state.value = _state.value.copy(
            activeChat = null,
            videos = emptyList(),
            photos = emptyList(),
            files = emptyList(),
            loadingVideos = false,
            loadingPhotos = false,
            loadingFiles = false
        )
    }

    fun buildStreamUrl(video: TelegramVideoItem): String {
        val srv = ensureStreamServer()
        val port = srv.listeningPort
        val ext = when {
            video.mimeType.contains("matroska", true) || video.fileName.endsWith(".mkv", true) -> "mkv"
            video.mimeType.contains("webm", true) || video.fileName.endsWith(".webm", true) -> "webm"
            video.mimeType.contains("quicktime", true) || video.fileName.endsWith(".mov", true) -> "mov"
            else -> "mp4"
        }
        return "http://127.0.0.1:$port/stream/${video.fileId}/video.$ext?mime=${java.net.URLEncoder.encode(video.mimeType, "UTF-8")}"
    }

    private fun ensureStreamServer(): TelegramLocalStreamServer {
        streamServer?.let { return it }
        return synchronized(this) {
            streamServer ?: TelegramLocalStreamServer(
                fileMeta = { id -> fileCache[id] },
                ensureRange = ::ensureRangeDownloadedBlocking
            ).also { srv ->
                runCatching { srv.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false) }
                streamServer = srv
            }
        }
    }

    /**
     * Checks if byte [offset] is already downloaded in TDLib's local file.
     * If not, prioritizes downloading a chunk starting right at [offset] (priority 32)
     * and waits until TDLib writes at least 1 byte at [offset] (or [timeoutMs] expires).
     */
    private fun ensureRangeDownloadedBlocking(
        fileId: Int,
        offset: Long,
        chunkBytes: Long,
        timeoutMs: Long = 22_000L
    ): TdApi.File? {
        val safeOffset = offset.coerceAtLeast(0L)
        val c = client ?: return fileCache[fileId]
        val fastCheck = fileCache[fileId]
        if (fastCheck != null && isOffsetDownloaded(fastCheck, safeOffset)) {
            val p = fastCheck.local?.path
            if (!p.isNullOrBlank() && File(p).exists()) return fastCheck
        }

        val reqLen = chunkBytes.coerceAtLeast(524_288L)
        val deferred = CompletableDeferred<TdApi.File?>()
        c.send(TdApi.DownloadFile(fileId, 32, safeOffset, reqLen, false)) { res ->
            if (res is TdApi.File) {
                recordFileUpdate(res)
                deferred.complete(res)
            } else {
                deferred.complete(null)
            }
        }

        val initial = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(3_500L) { deferred.await() }
        } ?: fileCache[fileId]

        val deadline = System.currentTimeMillis() + timeoutMs
        var lastReissue = System.currentTimeMillis()
        while (System.currentTimeMillis() < deadline) {
            val cur = fileCache[fileId] ?: initial
            if (cur != null && isOffsetDownloaded(cur, safeOffset)) {
                val p = cur.local?.path
                if (!p.isNullOrBlank() && File(p).exists()) return cur
            }
            val now = System.currentTimeMillis()
            if (now - lastReissue >= 4_500L) {
                lastReissue = now
                c.send(TdApi.DownloadFile(fileId, 32, safeOffset, reqLen, false)) { res ->
                    if (res is TdApi.File) recordFileUpdate(res)
                }
            }
            try {
                Thread.sleep(100L)
            } catch (_: InterruptedException) {
                break
            }
        }
        return fileCache[fileId]
    }

    internal fun isOffsetDownloaded(file: TdApi.File, offset: Long): Boolean {
        val local = file.local ?: return false
        if (local.isDownloadingCompleted) return true
        val start = local.downloadOffset
        val prefix = local.downloadedPrefixSize
        return prefix > 0L && offset >= start && offset < start + prefix
    }

    internal fun availableBytesAt(file: TdApi.File, offset: Long): Long {
        val local = file.local ?: return 0L
        if (local.isDownloadingCompleted) {
            val total = maxOf(file.size, file.expectedSize)
            return if (total > offset) total - offset else 0L
        }
        val start = local.downloadOffset
        val prefixEnd = start + local.downloadedPrefixSize
        return if (local.downloadedPrefixSize > 0L && offset >= start && offset < prefixEnd) {
            prefixEnd - offset
        } else {
            0L
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    suspend fun getFileMeta(fileId: Int): TdApi.File? = withContext(Dispatchers.IO) {
        fileCache[fileId]
    }
}

private class TelegramLocalStreamServer(
    private val fileMeta: (fileId: Int) -> TdApi.File?,
    private val ensureRange: (fileId: Int, offset: Long, chunkBytes: Long, timeoutMs: Long) -> TdApi.File?
) : NanoHTTPD("127.0.0.1", 0) {

    override fun serve(session: IHTTPSession): Response {
        val path = session.uri ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        if (!path.startsWith("/stream/")) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        }
        val fileId = path.removePrefix("/stream/").substringBefore('/').toIntOrNull()
            ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Bad file id")
        val mimeParam = session.parameters["mime"]?.firstOrNull()?.takeIf { it.isNotBlank() }
        val mime = when {
            path.endsWith(".mkv", true) || mimeParam?.contains("matroska", true) == true -> "video/x-matroska"
            path.endsWith(".webm", true) || mimeParam?.contains("webm", true) == true -> "video/webm"
            mimeParam != null && mimeParam.startsWith("video/", true) -> mimeParam
            else -> "video/mp4"
        }

        // Know true full Telegram file length BEFORE serving any byte range (never partial localFile.length!)
        val meta = fileMeta(fileId) ?: ensureRange(fileId, 0L, 1_048_576L, 12_000L)
            ?: return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Buffering from Telegram")
        val existingLocalLen = meta.local?.path?.takeIf { it.isNotBlank() }?.let { File(it).takeIf { f -> f.exists() }?.length() } ?: 0L
        val totalLen = maxOf(meta.size, meta.expectedSize, existingLocalLen)
        if (totalLen <= 0L) {
            return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Unknown file size")
        }

        if (session.method == Method.HEAD) {
            val headResp = newFixedLengthResponse(Response.Status.OK, mime, "")
            headResp.addHeader("Accept-Ranges", "bytes")
            headResp.addHeader("Content-Length", totalLen.toString())
            return headResp
        }

        val rangeHeader = session.headers["range"]
        var start = 0L
        var end = totalLen - 1L
        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
            val startStr = spec.substringBefore('-')
            val endStr = spec.substringAfter('-', "")
            if (startStr.isBlank() && endStr.isNotBlank()) {
                // Suffix range: bytes=-500
                val suffix = endStr.toLongOrNull()?.coerceAtLeast(1L) ?: 0L
                start = (totalLen - suffix).coerceAtLeast(0L)
                end = totalLen - 1L
            } else {
                start = startStr.toLongOrNull() ?: 0L
                val parsedEnd = endStr.toLongOrNull()
                if (parsedEnd != null && parsedEnd < totalLen) end = parsedEnd
            }
        }

        // CRITICAL: Never silently reset out-of-bounds seeks back to 0!
        if (start < 0L || start >= totalLen || start > end) {
            val r416 = newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Range Not Satisfiable")
            r416.addHeader("Content-Range", "bytes */$totalLen")
            return r416
        }

        // Ensure first bytes at the requested seek offset are actually downloaded (never sparse zeros!)
        val readyMeta = ensureRange(fileId, start, 2_097_152L, 22_000L)
            ?: return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Buffering from Telegram")
        val localPath = readyMeta.local?.path?.takeIf { it.isNotBlank() }
            ?: return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Buffering from Telegram")
        val localFile = File(localPath)
        if (!localFile.exists()) {
            return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "text/plain", "Buffering from Telegram")
        }

        val contentLen = (end - start + 1L).coerceAtLeast(1L)
        val stream = TdLibStreamingInputStream(
            fileId = fileId,
            file = localFile,
            startOffset = start,
            endInclusive = end,
            fileMeta = fileMeta,
            ensureRange = ensureRange
        )

        val status = if (!rangeHeader.isNullOrBlank()) Response.Status.PARTIAL_CONTENT else Response.Status.OK
        val resp = newFixedLengthResponse(status, mime, stream, contentLen)
        resp.addHeader("Accept-Ranges", "bytes")
        resp.addHeader("Content-Length", contentLen.toString())
        if (!rangeHeader.isNullOrBlank()) {
            resp.addHeader("Content-Range", "bytes $start-$end/$totalLen")
        }
        return resp
    }
}

/**
 * Chunk-aware InputStream backed by RandomAccessFile that NEVER feeds un-downloaded sparse zero
 * bytes to ExoPlayer and NEVER terminates prematurely before [endInclusive].
 */
private class TdLibStreamingInputStream(
    private val fileId: Int,
    private val file: File,
    startOffset: Long,
    private val endInclusive: Long,
    private val fileMeta: (fileId: Int) -> TdApi.File?,
    private val ensureRange: (fileId: Int, offset: Long, chunkBytes: Long, timeoutMs: Long) -> TdApi.File?
) : InputStream() {
    private val raf = RandomAccessFile(file, "r")
    private var cursor = startOffset
    private var closed = false
    private val oneByte = ByteArray(1)

    init {
        raf.seek(startOffset)
    }

    override fun read(): Int {
        val n = read(oneByte, 0, 1)
        return if (n <= 0) -1 else (oneByte[0].toInt() and 0xFF)
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (closed || cursor > endInclusive) return -1
        if (len <= 0) return 0

        val remainingInRange = (endInclusive - cursor + 1L)
        var meta = fileMeta(fileId)
        var avail = if (meta != null) TdLibTelegramManager.availableBytesAt(meta, cursor) else 0L
        if (avail <= 0L) {
            // Prioritize next 2 MB window directly at current cursor (handles seeks & progressive reads)
            meta = ensureRange(fileId, cursor, 2_097_152L, 22_000L)
            avail = if (meta != null) TdLibTelegramManager.availableBytesAt(meta, cursor) else 0L
            if (avail <= 0L) {
                return -1
            }
        }
        val toRead = minOf(len.toLong(), remainingInRange, avail).toInt().coerceAtLeast(1)
        raf.seek(cursor)
        val n = raf.read(b, off, toRead)
        if (n > 0) {
            cursor += n.toLong()
        }
        return n
    }

    override fun close() {
        closed = true
        runCatching { raf.close() }
    }
}
