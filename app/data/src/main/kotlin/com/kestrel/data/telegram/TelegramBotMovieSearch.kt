// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.data.telegram

import com.kestrel.core.network.KestrelHeaderSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale

@Serializable
data class TelegramMovieResult(
    val messageId: Long,
    val title: String,
    val quality: String,
    val sizeLabel: String,
    val streamOrMagnetUrl: String,
    val sourceBot: String,
    val thumbnailUrl: String = "",
    val durationLabel: String = "",
    val viewsLabel: String = "",
    val fileId: String = "",
    val isVideo: Boolean = true
)

@Serializable
data class TelegramBotInfo(
    val valid: Boolean,
    val botId: Long = 0L,
    val username: String = "",
    val firstName: String = "",
    val error: String? = null
)

@Serializable
data class TelegramChannelSnapshot(
    val handle: String,
    val title: String = "",
    val subscribersLabel: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val items: List<TelegramMovieResult> = emptyList(),
    val nextBeforeId: Long? = null,
    val isPrivateOrUnavailable: Boolean = false,
    val errorMessage: String? = null
)

class TelegramBotMovieSearch(
    private val okHttpClient: OkHttpClient
) {
    private val urlRegex = Regex("""(magnet:\?xt=urn:btih:[A-Za-z0-9]+[^\s"'<>]*|https?://[^\s"'<>]+)""")
    private val qualityRegex = Regex("""\b(2160p|4K|1440p|1080p|720p|480p|360p|HDR|WEB-DL|BluRay)\b""", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("""\b(\d+(?:\.\d+)?\s*(?:GB|MB))\b""", RegexOption.IGNORE_CASE)
    private val handleRegex = Regex("""^[A-Za-z][A-Za-z0-9_]{3,63}$""")

    private val channelTitleRegex = Regex("""class="tgme_channel_info_header_title"[^>]*>\s*<span[^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val channelCounterRegex = Regex("""class="tgme_channel_info_counter"[^>]*>\s*<span class="counter_value"[^>]*>(.*?)</span>\s*<span class="counter_type"[^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val channelDescRegex = Regex("""class="tgme_channel_info_description"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val channelAvatarRegex = Regex("class=\"tgme_page_photo_image\"[^>]*>.*?<img[^>]*src=\"([^\"]+)\"", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val postAttrRegex = Regex("data-post=\"[^\"/]+/(\\d+)\"")
    private val msgTextRegex = Regex("""class="tgme_widget_message_text[^"]*"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val videoSrcRegex = Regex("<video[^>]*src=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
    private val thumbBgRegex = Regex("""(?:tgme_widget_message_video_thumb|tgme_widget_message_photo_wrap)[^>]*style="[^"]*background-image:url\('([^']+)'\)""", RegexOption.IGNORE_CASE)
    private val durationRegex = Regex("""class="message_video_duration[^"]*"[^>]*>(.*?)</time>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val viewsRegex = Regex("""class="tgme_widget_message_views"[^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val brTagRegex = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
    private val wsRegex = Regex("""[ \t\r]+""")

    /**
     * Validates a real Telegram Bot API token using `/getMe`.
     */
    suspend fun validateBotToken(botToken: String): TelegramBotInfo = withContext(Dispatchers.IO) {
        val token = botToken.trim()
        if (token.isEmpty()) {
            return@withContext TelegramBotInfo(valid = false, error = "Bot token is empty.")
        }
        runCatching {
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/getMe")
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_MOBILE_UA)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful || json?.optBoolean("ok", false) != true) {
                    val desc = json?.optString("description").orEmpty().ifBlank { "HTTP ${resp.code}" }
                    return@withContext TelegramBotInfo(valid = false, error = "Telegram rejected token: $desc")
                }
                val result = json.optJSONObject("result")
                    ?: return@withContext TelegramBotInfo(valid = false, error = "Invalid /getMe response.")
                TelegramBotInfo(
                    valid = true,
                    botId = result.optLong("id", 0L),
                    username = result.optString("username", ""),
                    firstName = result.optString("first_name", "")
                )
            }
        }.getOrElse { err ->
            TelegramBotInfo(valid = false, error = err.message ?: "Network error contacting Telegram Bot API.")
        }
    }

    /**
     * Resolves a Bot API `file_id` into a direct downloadable/streamable URL via `/getFile`.
     * Note: Telegram's public Bot API enforces a 20 MB limit on `getFile`.
     */
    suspend fun resolveBotFileUrl(botToken: String, fileId: String): Result<String> = withContext(Dispatchers.IO) {
        val token = botToken.trim()
        val id = fileId.trim()
        if (token.isEmpty() || id.isEmpty()) {
            return@withContext Result.failure(IOException("Bot token and file_id are required."))
        }
        runCatching {
            val enc = URLEncoder.encode(id, "UTF-8")
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/getFile?file_id=$enc")
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_MOBILE_UA)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful || json?.optBoolean("ok", false) != true) {
                    val desc = json?.optString("description").orEmpty().ifBlank { "HTTP ${resp.code}" }
                    if (desc.contains("too big", ignoreCase = true)) {
                        throw IOException("Telegram Bot API cannot stream files larger than 20 MB directly.")
                    }
                    throw IOException("Telegram getFile failed: $desc")
                }
                val filePath = json.optJSONObject("result")?.optString("file_path").orEmpty()
                if (filePath.isBlank()) throw IOException("Telegram returned an empty file path.")
                "https://api.telegram.org/file/bot$token/$filePath"
            }
        }
    }

    /**
     * Browses a public Telegram channel via `https://t.me/s/<handle>` without requiring a Bot API token.
     * Honestly reports private, invite-only, or preview-disabled channels.
     */
    suspend fun browsePublicChannel(
        channelInput: String,
        beforeId: Long? = null
    ): Result<TelegramChannelSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val rawInput = channelInput.trim()
            if (rawInput.isEmpty()) {
                throw IOException("Enter a public Telegram channel link or @username.")
            }
            if (rawInput.contains("t.me/+", ignoreCase = true) || rawInput.contains("joinchat/", ignoreCase = true)) {
                return@runCatching TelegramChannelSnapshot(
                    handle = rawInput,
                    isPrivateOrUnavailable = true,
                    errorMessage = "Private invite links cannot be browsed publicly without a Telegram account session."
                )
            }
            val handle = extractChannelHandle(rawInput)
                ?: throw IOException("Invalid Telegram channel handle or URL: $rawInput")

            val url = if (beforeId != null && beforeId > 0L) {
                "https://t.me/s/$handle?before=$beforeId"
            } else {
                "https://t.me/s/$handle"
            }
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            val html = okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Telegram returned HTTP ${resp.code} for @$handle.")
                }
                resp.body?.string().orEmpty()
            }

            if (html.isBlank()) {
                return@runCatching TelegramChannelSnapshot(
                    handle = handle,
                    isPrivateOrUnavailable = true,
                    errorMessage = "Empty response from Telegram for @$handle."
                )
            }

            val hasMessageWrap = html.contains("tgme_widget_message_wrap") || html.contains("tgme_widget_message ")
            if (!hasMessageWrap && html.contains("tgme_page_action")) {
                return@runCatching TelegramChannelSnapshot(
                    handle = handle,
                    title = "@$handle",
                    isPrivateOrUnavailable = true,
                    errorMessage = "@$handle is private, a bot/user profile, or does not have public web preview enabled."
                )
            }

            val title = channelTitleRegex.find(html)?.groupValues?.getOrNull(1)?.let(::cleanHtmlText).orEmpty().ifBlank { "@$handle" }
            val counterMatch = channelCounterRegex.find(html)
            val subscribers = if (counterMatch != null) {
                "${cleanHtmlText(counterMatch.groupValues[1])} ${cleanHtmlText(counterMatch.groupValues[2])}".trim()
            } else {
                ""
            }
            val description = channelDescRegex.find(html)?.groupValues?.getOrNull(1)?.let(::cleanHtmlText).orEmpty()
            val avatar = channelAvatarRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()

            val items = mutableListOf<TelegramMovieResult>()
            var minPostId = Long.MAX_VALUE
            val chunks = html.split("class=\"tgme_widget_message_wrap")
            for (chunkIdx in 1 until chunks.size) {
                val block = chunks[chunkIdx]
                val postId = postAttrRegex.find(block)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: continue
                if (postId < minPostId) minPostId = postId

                val rawBodyHtml = msgTextRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()
                val text = cleanHtmlText(rawBodyHtml)
                val directVideo = videoSrcRegex.find(block)?.groupValues?.getOrNull(1)?.replace("&amp;", "&").orEmpty()
                val linkInText = urlRegex.find(text)?.value.orEmpty()
                val thumb = thumbBgRegex.find(block)?.groupValues?.getOrNull(1)?.replace("&amp;", "&").orEmpty()
                val duration = durationRegex.find(block)?.groupValues?.getOrNull(1)?.let(::cleanHtmlText).orEmpty()
                val views = viewsRegex.find(block)?.groupValues?.getOrNull(1)?.let(::cleanHtmlText).orEmpty()

                val playableUrl = when {
                    directVideo.startsWith("http", ignoreCase = true) -> directVideo
                    linkInText.startsWith("magnet:", ignoreCase = true) -> linkInText
                    linkInText.startsWith("http", ignoreCase = true) -> linkInText
                    else -> "https://t.me/$handle/$postId"
                }

                if (text.isBlank() && directVideo.isBlank() && thumb.isBlank()) continue

                val displayTitle = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(120)
                    ?: if (directVideo.isNotBlank()) "Video #$postId" else "Post #$postId"
                val quality = qualityRegex.find(text)?.value?.uppercase(Locale.US)
                    ?: if (directVideo.isNotBlank()) "VIDEO" else "POST"
                val size = sizeRegex.find(text)?.value?.uppercase(Locale.US).orEmpty().ifBlank {
                    if (directVideo.isNotBlank()) "Direct Stream" else ""
                }
                val isVideoItem = directVideo.isNotBlank() || duration.isNotBlank() ||
                    linkInText.startsWith("magnet:", ignoreCase = true) ||
                    playableUrl.lowercase(Locale.US).let { ".mp4" in it || ".mkv" in it || ".m3u8" in it }

                items += TelegramMovieResult(
                    messageId = postId,
                    title = displayTitle,
                    quality = quality,
                    sizeLabel = size.ifBlank { "Telegram" },
                    streamOrMagnetUrl = playableUrl,
                    sourceBot = "@$handle",
                    thumbnailUrl = thumb,
                    durationLabel = duration,
                    viewsLabel = views,
                    isVideo = isVideoItem
                )
            }

            TelegramChannelSnapshot(
                handle = handle,
                title = title,
                subscribersLabel = subscribers,
                description = description,
                avatarUrl = avatar,
                items = items.reversed(),
                nextBeforeId = if (minPostId != Long.MAX_VALUE && items.size >= 5) minPostId else null,
                isPrivateOrUnavailable = false
            )
        }
    }

    suspend fun searchViaBot(
        botToken: String,
        chatId: String,
        query: String
    ): Result<List<TelegramMovieResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = botToken.trim()
            val targetChat = chatId.trim()
            val q = query.trim()
            if (token.isEmpty()) throw IOException("Telegram Bot API token is required.")
            if (targetChat.isEmpty()) throw IOException("Target chat/channel ID is required for Bot Search.")
            if (q.isEmpty()) throw IOException("Enter a search query.")

            val botInfo = validateBotToken(token)
            if (!botInfo.valid) {
                throw IOException(botInfo.error ?: "Invalid Telegram Bot API token.")
            }

            val sendBody = FormBody.Builder()
                .add("chat_id", targetChat)
                .add("text", q)
                .build()
            val sendReq = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_MOBILE_UA)
                .post(sendBody)
                .build()
            okHttpClient.newCall(sendReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val desc = runCatching { JSONObject(raw).optString("description") }.getOrDefault("")
                    throw IOException("Telegram sendMessage HTTP ${resp.code}${if (desc.isNotBlank()) ": $desc" else ""}")
                }
            }

            val updatesReq = Request.Builder()
                .url("https://api.telegram.org/bot$token/getUpdates?limit=50&timeout=4")
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_MOBILE_UA)
                .build()
            val raw = okHttpClient.newCall(updatesReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val desc = runCatching { JSONObject(body).optString("description") }.getOrDefault("")
                    throw IOException("Telegram getUpdates HTTP ${resp.code}${if (desc.isNotBlank()) ": $desc" else ""}")
                }
                body
            }

            parseUpdates(raw, q, targetChat, botInfo.username)
        }
    }

    private fun parseUpdates(
        rawJson: String,
        query: String,
        targetChatId: String,
        fallbackBotUsername: String
    ): List<TelegramMovieResult> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("result") ?: return emptyList()
        val lowerQ = query.lowercase(Locale.US)
        val out = mutableListOf<TelegramMovieResult>()

        for (i in 0 until arr.length()) {
            val upd = arr.optJSONObject(i) ?: continue
            val msg = upd.optJSONObject("message") ?: upd.optJSONObject("channel_post") ?: continue
            val chatId = msg.optJSONObject("chat")?.optString("id").orEmpty()
            val chatUsername = msg.optJSONObject("chat")?.optString("username").orEmpty()
            val normalizedTarget = targetChatId.removePrefix("@").lowercase(Locale.US)
            if (targetChatId.isNotBlank() &&
                chatId != targetChatId &&
                chatUsername.lowercase(Locale.US) != normalizedTarget
            ) {
                continue
            }

            val videoObj = msg.optJSONObject("video")
            val docObj = msg.optJSONObject("document")
            val docMime = docObj?.optString("mime_type").orEmpty()
            val isVideoDoc = docObj != null && (docMime.startsWith("video/") || docObj.optString("file_name").lowercase(Locale.US).let {
                it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".webm") || it.endsWith(".mov")
            })
            val mediaFileId = videoObj?.optString("file_id").orEmpty()
                .ifBlank { if (isVideoDoc) docObj?.optString("file_id").orEmpty() else "" }
            val mediaFileSize = videoObj?.optLong("file_size", 0L)
                ?: if (isVideoDoc) docObj?.optLong("file_size", 0L) ?: 0L else 0L

            val text = msg.optString("text").ifBlank { msg.optString("caption") }
                .ifBlank { docObj?.optString("file_name").orEmpty() }
            val matchUrl = urlRegex.find(text)?.value.orEmpty()

            if (matchUrl.isBlank() && mediaFileId.isBlank()) continue
            if (lowerQ.length > 2 && text.isNotBlank() && !text.lowercase(Locale.US).contains(lowerQ)) continue

            val title = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(120) ?: query
            val quality = qualityRegex.find(text)?.value?.uppercase(Locale.US)
                ?: if (videoObj != null) {
                    val h = videoObj.optInt("height", 0)
                    if (h > 0) "${h}p" else "VIDEO"
                } else "HD"
            val size = sizeRegex.find(text)?.value?.uppercase(Locale.US)
                ?: if (mediaFileSize > 0L) formatFileSize(mediaFileSize) else "Unknown"
            val duration = videoObj?.optInt("duration", 0)?.takeIf { it > 0 }?.let(::formatDuration).orEmpty()
            val botName = msg.optJSONObject("from")?.optString("username").orEmpty()
                .ifBlank { fallbackBotUsername }
                .ifBlank { "TelegramBot" }

            out += TelegramMovieResult(
                messageId = msg.optLong("message_id"),
                title = title,
                quality = quality,
                sizeLabel = size,
                streamOrMagnetUrl = matchUrl,
                sourceBot = "@$botName",
                durationLabel = duration,
                fileId = mediaFileId,
                isVideo = true
            )
        }
        return out.distinctBy { "${it.streamOrMagnetUrl}|${it.fileId}|${it.messageId}" }
    }

    private fun extractChannelHandle(input: String): String? {
        var clean = input.trim()
        clean = clean.removePrefix("https://").removePrefix("http://")
        clean = clean.removePrefix("www.")
        clean = clean.removePrefix("t.me/s/").removePrefix("t.me/").removePrefix("telegram.me/s/").removePrefix("telegram.me/")
        clean = clean.removePrefix("@").substringBefore('/').substringBefore('?').substringBefore('#').trim()
        return clean.takeIf { handleRegex.matches(it) }
    }

    private fun cleanHtmlText(raw: String): String {
        return raw
            .replace(brTagRegex, "\n")
            .replace(htmlTagRegex, "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#036;", "$")
            .replace("&nbsp;", " ")
            .replace(wsRegex, " ")
            .trim()
    }

    private fun formatFileSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
        else String.format(Locale.US, "%.1f MB", mb)
    }

    private fun formatDuration(totalSec: Int): String {
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }
}

