// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.debrid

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

@Serializable
enum class DebridProvider(val displayName: String, val baseUrl: String) {
    REAL_DEBRID("Real-Debrid", "https://api.real-debrid.com/rest/1.0"),
    ALL_DEBRID("AllDebrid", "https://api.alldebrid.com/v4"),
    PREMIUMIZE("Premiumize", "https://www.premiumize.me/api"),
    TORBOX("TorBox", "https://api.torbox.app/v1/api")
}

@Serializable
data class DebridAccountStatus(
    val provider: DebridProvider,
    val valid: Boolean,
    val username: String = "",
    val tier: String = "",
    val expiresAt: String = "",
    val error: String? = null
)

@Serializable
data class DebridResolvedStream(
    val provider: DebridProvider,
    val filename: String,
    val directUrl: String,
    val fileSizeBytes: Long = 0L,
    val isCached: Boolean = true
)

class DebridManager(
    private val okHttpClient: OkHttpClient
) {
    suspend fun verifyAccount(
        provider: DebridProvider,
        apiKey: String
    ): DebridAccountStatus = withContext(Dispatchers.IO) {
        val token = apiKey.trim()
        if (token.isEmpty()) {
            return@withContext DebridAccountStatus(provider, false, error = "API key is empty")
        }
        runCatching {
            when (provider) {
                DebridProvider.REAL_DEBRID -> verifyRealDebrid(token)
                DebridProvider.ALL_DEBRID -> verifyAllDebrid(token)
                DebridProvider.PREMIUMIZE -> verifyPremiumize(token)
                DebridProvider.TORBOX -> verifyTorBox(token)
            }
        }.getOrElse { err ->
            DebridAccountStatus(provider, false, error = err.message ?: "Verification failed")
        }
    }

    suspend fun resolveMagnet(
        provider: DebridProvider,
        apiKey: String,
        magnetOrHash: String
    ): Result<DebridResolvedStream> = withContext(Dispatchers.IO) {
        val token = apiKey.trim()
        val magnet = if (magnetOrHash.startsWith("magnet:", ignoreCase = true)) {
            magnetOrHash
        } else {
            "magnet:?xt=urn:btih:${magnetOrHash.trim()}"
        }
        runCatching {
            when (provider) {
                DebridProvider.REAL_DEBRID -> resolveRealDebrid(token, magnet)
                DebridProvider.ALL_DEBRID -> resolveAllDebrid(token, magnet)
                DebridProvider.PREMIUMIZE -> resolvePremiumize(token, magnet)
                DebridProvider.TORBOX -> resolveTorBox(token, magnet)
            }
        }
    }

    private fun verifyRealDebrid(token: String): DebridAccountStatus {
        val json = getJson("${DebridProvider.REAL_DEBRID.baseUrl}/user", "Bearer $token")
        return DebridAccountStatus(
            provider = DebridProvider.REAL_DEBRID,
            valid = json.has("username"),
            username = json.optString("username"),
            tier = json.optString("type"),
            expiresAt = json.optString("expiration")
        )
    }

    private fun verifyAllDebrid(token: String): DebridAccountStatus {
        val enc = URLEncoder.encode(token, "UTF-8")
        val json = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/user?agent=KizaKu&apikey=$enc")
        val user = json.optJSONObject("data")?.optJSONObject("user")
            ?: throw IOException(json.optJSONObject("error")?.optString("message") ?: "Invalid AllDebrid key")
        return DebridAccountStatus(
            provider = DebridProvider.ALL_DEBRID,
            valid = true,
            username = user.optString("username"),
            tier = if (user.optBoolean("isPremium")) "premium" else "free",
            expiresAt = user.optString("premiumUntil")
        )
    }

    private fun verifyPremiumize(token: String): DebridAccountStatus {
        val enc = URLEncoder.encode(token, "UTF-8")
        val json = getJson("${DebridProvider.PREMIUMIZE.baseUrl}/account/info?apikey=$enc")
        if (json.optString("status") != "success") {
            throw IOException(json.optString("message", "Invalid Premiumize key"))
        }
        return DebridAccountStatus(
            provider = DebridProvider.PREMIUMIZE,
            valid = true,
            username = json.optString("customer_id"),
            tier = "premium",
            expiresAt = json.optString("premium_until")
        )
    }

    private fun verifyTorBox(token: String): DebridAccountStatus {
        val json = getJson("${DebridProvider.TORBOX.baseUrl}/user/me", "Bearer $token")
        val data = json.optJSONObject("data")
            ?: throw IOException(json.optString("detail", "Invalid TorBox key"))
        return DebridAccountStatus(
            provider = DebridProvider.TORBOX,
            valid = json.optBoolean("success", true),
            username = data.optString("email"),
            tier = "plan-${data.optInt("plan")}",
            expiresAt = data.optString("premium_expires_at")
        )
    }

    private fun resolveRealDebrid(token: String, magnet: String): DebridResolvedStream {
        val addBody = FormBody.Builder().add("magnet", magnet).build()
        val addJson = postForm("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/addMagnet", addBody, "Bearer $token")
        val id = addJson.optString("id").ifBlank { throw IOException("Real-Debrid addMagnet failed") }
        postForm(
            "${DebridProvider.REAL_DEBRID.baseUrl}/torrents/selectFiles/$id",
            FormBody.Builder().add("files", "all").build(),
            "Bearer $token"
        )
        val info = getJson("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/info/$id", "Bearer $token")
        val firstLink = info.optJSONArray("links")?.optString(0).orEmpty()
        if (firstLink.isBlank()) throw IOException("Torrent not cached yet on Real-Debrid")
        val unrestrict = postForm(
            "${DebridProvider.REAL_DEBRID.baseUrl}/unrestrict/link",
            FormBody.Builder().add("link", firstLink).build(),
            "Bearer $token"
        )
        val url = unrestrict.optString("download").ifBlank { throw IOException("Empty RD stream URL") }
        return DebridResolvedStream(
            provider = DebridProvider.REAL_DEBRID,
            filename = unrestrict.optString("filename", "stream.mp4"),
            directUrl = url,
            fileSizeBytes = unrestrict.optLong("filesize")
        )
    }

    private fun resolveAllDebrid(token: String, magnet: String): DebridResolvedStream {
        val encKey = URLEncoder.encode(token, "UTF-8")
        val encMag = URLEncoder.encode(magnet, "UTF-8")
        val json = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/magnet/upload?agent=KizaKu&apikey=$encKey&magnets[]=$encMag")
        val magObj = json.optJSONObject("data")?.optJSONArray("magnets")?.optJSONObject(0)
            ?: throw IOException("AllDebrid upload failed")
        val magId = magObj.optString("id")
        val status = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/magnet/status?agent=KizaKu&apikey=$encKey&id=$magId")
        val link = status.optJSONObject("data")?.optJSONObject("magnets")?.optJSONArray("links")
            ?.optJSONObject(0)?.optString("link").orEmpty()
        if (link.isBlank()) throw IOException("AllDebrid magnet not yet cached")
        val unlock = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/link/unlock?agent=KizaKu&apikey=$encKey&link=${URLEncoder.encode(link, "UTF-8")}")
        val data = unlock.optJSONObject("data") ?: throw IOException("AllDebrid unlock failed")
        return DebridResolvedStream(
            provider = DebridProvider.ALL_DEBRID,
            filename = data.optString("filename", "stream.mp4"),
            directUrl = data.optString("link"),
            fileSizeBytes = data.optLong("filesize")
        )
    }

    private fun resolvePremiumize(token: String, magnet: String): DebridResolvedStream {
        val body = FormBody.Builder()
            .add("apikey", token)
            .add("src", magnet)
            .build()
        val json = postForm("${DebridProvider.PREMIUMIZE.baseUrl}/transfer/directdl", body)
        if (json.optString("status") != "success") {
            throw IOException(json.optString("message", "Premiumize directdl failed"))
        }
        val content = json.optJSONArray("content")
        var bestUrl = ""
        var bestName = "stream.mp4"
        var bestSize = 0L
        if (content != null) {
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                val size = item.optLong("size")
                val link = item.optString("stream_link").ifBlank { item.optString("link") }
                if (link.isNotBlank() && size >= bestSize) {
                    bestSize = size
                    bestUrl = link
                    bestName = item.optString("path", bestName)
                }
            }
        }
        if (bestUrl.isBlank()) throw IOException("No streamable file found in Premiumize transfer")
        return DebridResolvedStream(DebridProvider.PREMIUMIZE, bestName, bestUrl, bestSize)
    }

    private fun resolveTorBox(token: String, magnet: String): DebridResolvedStream {
        val body = FormBody.Builder()
            .add("magnet", magnet)
            .add("seed", "1")
            .build()
        val create = postForm("${DebridProvider.TORBOX.baseUrl}/torrents/createtorrent", body, "Bearer $token")
        val torrentId = create.optJSONObject("data")?.optInt("torrent_id")
            ?: throw IOException(create.optString("detail", "TorBox create failed"))
        val list = getJson("${DebridProvider.TORBOX.baseUrl}/torrents/mylist?id=$torrentId", "Bearer $token")
        val torrent = list.optJSONObject("data") ?: throw IOException("TorBox torrent lookup failed")
        val files = torrent.optJSONArray("files") ?: throw IOException("TorBox torrent has no files yet")
        val firstFile = files.optJSONObject(0) ?: throw IOException("TorBox empty file list")
        val fileId = firstFile.optInt("id")
        val dl = getJson(
            "${DebridProvider.TORBOX.baseUrl}/torrents/requestdl?token=${URLEncoder.encode(token, "UTF-8")}&torrent_id=$torrentId&file_id=$fileId&zip_link=false"
        )
        val url = dl.optString("data").ifBlank { throw IOException("TorBox link generation failed") }
        return DebridResolvedStream(
            provider = DebridProvider.TORBOX,
            filename = firstFile.optString("short_name", "stream.mp4"),
            directUrl = url,
            fileSizeBytes = firstFile.optLong("size")
        )
    }

    private fun getJson(url: String, auth: String? = null): JSONObject {
        val rb = Request.Builder()
            .url(url)
            .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
        if (!auth.isNullOrBlank()) rb.header("Authorization", auth)
        okHttpClient.newCall(rb.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}: ${raw.take(120)}")
            return JSONObject(raw)
        }
    }

    private fun postForm(url: String, body: FormBody, auth: String? = null): JSONObject {
        val rb = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
        if (!auth.isNullOrBlank()) rb.header("Authorization", auth)
        okHttpClient.newCall(rb.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful && resp.code != 204) throw IOException("HTTP ${resp.code}: ${raw.take(120)}")
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }
}
