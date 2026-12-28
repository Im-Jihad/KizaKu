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

@Serializable
data class TelegramMovieResult(
    val messageId: Long,
    val title: String,
    val quality: String,
    val sizeLabel: String,
    val streamOrMagnetUrl: String,
    val sourceBot: String
)

class TelegramBotMovieSearch(
    private val okHttpClient: OkHttpClient
) {
    private val urlRegex = Regex("""(magnet:\?xt=urn:btih:[A-Za-z0-9]+[^\s]*|https?://[^\s"'<>]+)""")
    private val qualityRegex = Regex("""\b(2160p|4K|1440p|1080p|720p|480p|HDR|WEB-DL|BluRay)\b""", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("""\b(\d+(?:\.\d+)?\s*(?:GB|MB))\b""", RegexOption.IGNORE_CASE)

    suspend fun searchViaBot(
        botToken: String,
        chatId: String,
        query: String
    ): Result<List<TelegramMovieResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = botToken.trim()
            val targetChat = chatId.trim()
            val q = query.trim()
            if (token.isEmpty() || targetChat.isEmpty() || q.isEmpty()) {
                throw IOException("Bot token, chat ID, and search query are required")
            }

            // 1. Send search command to the configured bot chat.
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
                if (!resp.isSuccessful) throw IOException("Telegram sendMessage HTTP ${resp.code}")
            }

            // 2. Read matching results from getUpdates.
            val updatesReq = Request.Builder()
                .url("https://api.telegram.org/bot$token/getUpdates?limit=40&timeout=4")
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_MOBILE_UA)
                .build()
            val raw = okHttpClient.newCall(updatesReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Telegram getUpdates HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }

            parseUpdates(raw, q, targetChat)
        }
    }

    private fun parseUpdates(rawJson: String, query: String, targetChatId: String): List<TelegramMovieResult> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("result") ?: return emptyList()
        val lowerQ = query.lowercase()
        val out = mutableListOf<TelegramMovieResult>()

        for (i in 0 until arr.length()) {
            val upd = arr.optJSONObject(i) ?: continue
            val msg = upd.optJSONObject("message") ?: upd.optJSONObject("channel_post") ?: continue
            val chatId = msg.optJSONObject("chat")?.optString("id").orEmpty()
            if (targetChatId.isNotBlank() && chatId != targetChatId) continue

            val text = msg.optString("text").ifBlank { msg.optString("caption") }
            if (text.isBlank()) continue
            val matchUrl = urlRegex.find(text)?.value ?: continue
            if (!text.lowercase().contains(lowerQ) && lowerQ.length > 3) continue

            val title = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(120) ?: query
            val quality = qualityRegex.find(text)?.value?.uppercase() ?: "HD"
            val size = sizeRegex.find(text)?.value?.uppercase() ?: "Unknown"
            val botName = msg.optJSONObject("from")?.optString("username").orEmpty().ifBlank { "TelegramBot" }

            out += TelegramMovieResult(
                messageId = msg.optLong("message_id"),
                title = title,
                quality = quality,
                sizeLabel = size,
                streamOrMagnetUrl = matchUrl,
                sourceBot = "@$botName"
            )
        }
        return out.distinctBy { it.streamOrMagnetUrl }
    }
}
