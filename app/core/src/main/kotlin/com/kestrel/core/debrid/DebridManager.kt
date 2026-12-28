// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.debrid

import com.kestrel.core.network.KestrelHeaderSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
    companion object {
        private val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "avi", "mov", "webm", "ts", "m2ts", "wmv", "flv")
        private const val RD_POLL_ATTEMPTS = 8
        private const val RD_POLL_DELAY_MS = 750L
    }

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
        if (token.isEmpty()) {
            return@withContext Result.failure(IOException("${provider.displayName} API key is not configured"))
        }
        val cleanInput = magnetOrHash.trim()
        if (cleanInput.isEmpty()) {
            return@withContext Result.failure(IOException("Magnet link or infoHash is empty"))
        }
        val magnet = if (cleanInput.startsWith("magnet:", ignoreCase = true)) {
            cleanInput
        } else {
            "magnet:?xt=urn:btih:$cleanInput"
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
        val json = getJson("${DebridProvider.REAL_DEBRID.baseUrl}/user", "Bearer $token", "Real-Debrid")
        if (json.has("error")) {
            val msg = json.optString("error").ifBlank { "Invalid Real-Debrid API key" }
            return DebridAccountStatus(DebridProvider.REAL_DEBRID, false, error = msg)
        }
        val username = json.optString("username").trim()
        if (username.isEmpty()) {
            return DebridAccountStatus(DebridProvider.REAL_DEBRID, false, error = "Invalid Real-Debrid response (missing username)")
        }
        val type = json.optString("type").lowercase(Locale.US).ifBlank { "free" }
        val premiumSeconds = json.optLong("premium", 0L)
        val expiration = json.optString("expiration").trim()
        val isPremium = type == "premium" || premiumSeconds > 0L
        return DebridAccountStatus(
            provider = DebridProvider.REAL_DEBRID,
            valid = true,
            username = username,
            tier = if (isPremium) "premium" else "free (premium required for streaming)",
            expiresAt = expiration
        )
    }

    private fun verifyAllDebrid(token: String): DebridAccountStatus {
        val enc = URLEncoder.encode(token, "UTF-8")
        val json = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/user?agent=KizaKu&apikey=$enc", providerLabel = "AllDebrid")
        val user = json.optJSONObject("data")?.optJSONObject("user")
            ?: throw IOException(json.optJSONObject("error")?.optString("message") ?: "Invalid AllDebrid API key")
        val isPremium = user.optBoolean("isPremium", false)
        val untilEpoch = user.optLong("premiumUntil", 0L)
        return DebridAccountStatus(
            provider = DebridProvider.ALL_DEBRID,
            valid = true,
            username = user.optString("username"),
            tier = if (isPremium) "premium" else "free",
            expiresAt = formatEpochSeconds(untilEpoch)
        )
    }

    private fun verifyPremiumize(token: String): DebridAccountStatus {
        val enc = URLEncoder.encode(token, "UTF-8")
        val json = getJson("${DebridProvider.PREMIUMIZE.baseUrl}/account/info?apikey=$enc", providerLabel = "Premiumize")
        if (json.optString("status") != "success") {
            throw IOException(json.optString("message").ifBlank { "Invalid Premiumize API key" })
        }
        val premiumUntil = json.optLong("premium_until", 0L)
        val nowSec = System.currentTimeMillis() / 1000L
        val isActivePremium = premiumUntil > nowSec
        val tierLabel = if (isActivePremium) {
            "premium"
        } else if (premiumUntil > 0L) {
            "expired"
        } else {
            "free"
        }
        return DebridAccountStatus(
            provider = DebridProvider.PREMIUMIZE,
            valid = true,
            username = json.optString("customer_id").ifBlank { "Premiumize User" },
            tier = tierLabel,
            expiresAt = formatEpochSeconds(premiumUntil)
        )
    }

    private fun verifyTorBox(token: String): DebridAccountStatus {
        val json = getJson("${DebridProvider.TORBOX.baseUrl}/user/me", "Bearer $token", "TorBox")
        if (!json.optBoolean("success", true)) {
            throw IOException(json.optString("detail").ifBlank { "Invalid TorBox API key" })
        }
        val data = json.optJSONObject("data")
            ?: throw IOException(json.optString("detail").ifBlank { "Invalid TorBox API key" })
        val plan = data.optInt("plan", 0)
        return DebridAccountStatus(
            provider = DebridProvider.TORBOX,
            valid = true,
            username = data.optString("email"),
            tier = if (plan > 0) "plan-$plan" else "free",
            expiresAt = data.optString("premium_expires_at")
        )
    }

    private suspend fun resolveRealDebrid(token: String, magnet: String): DebridResolvedStream {
        val auth = "Bearer $token"
        val addBody = FormBody.Builder().add("magnet", magnet).build()
        val addJson = postForm("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/addMagnet", addBody, auth, "Real-Debrid")
        val id = addJson.optString("id").trim()
        if (id.isEmpty()) {
            throw IOException(addJson.optString("error").ifBlank { "Real-Debrid addMagnet failed" })
        }

        // 1. Fetch torrent file list first so we select only the largest playable video file (avoids .nfo/sample at index 0)
        val initialInfo = getJson("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/info/$id", auth, "Real-Debrid")
        val files = initialInfo.optJSONArray("files")
        val bestFileId = pickBestVideoFileId(files)
        val selectParam = bestFileId?.toString() ?: "all"

        runCatching {
            postForm(
                "${DebridProvider.REAL_DEBRID.baseUrl}/torrents/selectFiles/$id",
                FormBody.Builder().add("files", selectParam).build(),
                auth,
                "Real-Debrid"
            )
        }.onFailure { err ->
            if (selectParam != "all") {
                postForm(
                    "${DebridProvider.REAL_DEBRID.baseUrl}/torrents/selectFiles/$id",
                    FormBody.Builder().add("files", "all").build(),
                    auth,
                    "Real-Debrid"
                )
            } else {
                deleteQuietly("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/delete/$id", auth)
                throw err
            }
        }

        // 2. Poll /torrents/info/$id briefly — RD often takes 0.5-3s to populate cached links after selectFiles
        var latestInfo = initialInfo
        var selectedLink = ""
        for (attempt in 0 until RD_POLL_ATTEMPTS) {
            latestInfo = getJson("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/info/$id", auth, "Real-Debrid")
            val status = latestInfo.optString("status").lowercase(Locale.US)
            val links = latestInfo.optJSONArray("links")
            if (links != null && links.length() > 0) {
                selectedLink = pickBestRdLink(links, latestInfo.optJSONArray("files"))
                if (selectedLink.isNotBlank()) break
            }
            if (status in setOf("magnet_error", "error", "virus", "dead")) {
                deleteQuietly("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/delete/$id", auth)
                throw IOException("Real-Debrid rejected torrent (status: $status)")
            }
            if (status == "waiting_files_selection" && attempt == 0) {
                runCatching {
                    postForm(
                        "${DebridProvider.REAL_DEBRID.baseUrl}/torrents/selectFiles/$id",
                        FormBody.Builder().add("files", "all").build(),
                        auth,
                        "Real-Debrid"
                    )
                }
            }
            if (attempt < RD_POLL_ATTEMPTS - 1) {
                delay(RD_POLL_DELAY_MS)
            }
        }

        if (selectedLink.isBlank()) {
            val status = latestInfo.optString("status").ifBlank { "uncached" }
            deleteQuietly("${DebridProvider.REAL_DEBRID.baseUrl}/torrents/delete/$id", auth)
            throw IOException("Torrent is not cached on Real-Debrid yet (status: $status)")
        }

        // 3. Unrestrict selected video link into a direct HTTPS playback URL
        val unrestrict = postForm(
            "${DebridProvider.REAL_DEBRID.baseUrl}/unrestrict/link",
            FormBody.Builder().add("link", selectedLink).build(),
            auth,
            "Real-Debrid"
        )
        val url = unrestrict.optString("download").trim()
        if (!url.startsWith("http", ignoreCase = true)) {
            throw IOException(unrestrict.optString("error").ifBlank { "Real-Debrid returned an empty or invalid stream URL" })
        }
        return DebridResolvedStream(
            provider = DebridProvider.REAL_DEBRID,
            filename = unrestrict.optString("filename", "stream.mp4"),
            directUrl = url,
            fileSizeBytes = unrestrict.optLong("filesize", 0L),
            isCached = true
        )
    }

    private suspend fun resolveAllDebrid(token: String, magnet: String): DebridResolvedStream {
        val encKey = URLEncoder.encode(token, "UTF-8")
        val encMag = URLEncoder.encode(magnet, "UTF-8")
        val json = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/magnet/upload?agent=KizaKu&apikey=$encKey&magnets[]=$encMag", providerLabel = "AllDebrid")
        val magObj = json.optJSONObject("data")?.optJSONArray("magnets")?.optJSONObject(0)
            ?: throw IOException(json.optJSONObject("error")?.optString("message") ?: "AllDebrid upload failed")
        val magId = magObj.optString("id").ifBlank { throw IOException("AllDebrid returned empty magnet id") }

        var chosenLink = ""
        for (attempt in 0 until 5) {
            val status = getJson("${DebridProvider.ALL_DEBRID.baseUrl}/magnet/status?agent=KizaKu&apikey=$encKey&id=$magId", providerLabel = "AllDebrid")
            val links = status.optJSONObject("data")?.optJSONObject("magnets")?.optJSONArray("links")
            chosenLink = pickBestAllDebridLink(links)
            if (chosenLink.isNotBlank()) break
            if (attempt < 4) delay(700L)
        }
        if (chosenLink.isBlank()) throw IOException("AllDebrid magnet is not cached yet")

        val unlock = getJson(
            "${DebridProvider.ALL_DEBRID.baseUrl}/link/unlock?agent=KizaKu&apikey=$encKey&link=${URLEncoder.encode(chosenLink, "UTF-8")}",
            providerLabel = "AllDebrid"
        )
        val data = unlock.optJSONObject("data")
            ?: throw IOException(unlock.optJSONObject("error")?.optString("message") ?: "AllDebrid unlock failed")
        val directUrl = data.optString("link").trim()
        if (!directUrl.startsWith("http", ignoreCase = true)) {
            throw IOException("AllDebrid returned an empty or invalid stream URL")
        }
        return DebridResolvedStream(
            provider = DebridProvider.ALL_DEBRID,
            filename = data.optString("filename", "stream.mp4"),
            directUrl = directUrl,
            fileSizeBytes = data.optLong("filesize", 0L)
        )
    }

    private fun resolvePremiumize(token: String, magnet: String): DebridResolvedStream {
        val body = FormBody.Builder()
            .add("apikey", token)
            .add("src", magnet)
            .build()
        val json = postForm("${DebridProvider.PREMIUMIZE.baseUrl}/transfer/directdl", body, providerLabel = "Premiumize")
        if (json.optString("status") != "success") {
            val msg = json.optString("message").ifBlank { "Premiumize directdl failed (check API key or cache status)" }
            throw IOException(msg)
        }
        val content = json.optJSONArray("content")
        var bestVideoUrl = ""
        var bestVideoName = "stream.mp4"
        var bestVideoSize = -1L
        var fallbackUrl = ""
        var fallbackName = "stream.mp4"
        var fallbackSize = -1L
        if (content != null) {
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                val path = item.optString("path", "")
                val size = item.optLong("size", 0L)
                val streamLink = item.optString("stream_link").trim()
                val directLink = item.optString("link").trim()
                val link = when {
                    directLink.startsWith("http", ignoreCase = true) && isVideoFilename(path) -> directLink
                    streamLink.startsWith("http", ignoreCase = true) -> streamLink
                    directLink.startsWith("http", ignoreCase = true) -> directLink
                    else -> ""
                }
                if (link.isBlank()) continue
                if (isVideoFilename(path) && !isSampleFilename(path)) {
                    if (size >= bestVideoSize) {
                        bestVideoSize = size
                        bestVideoUrl = link
                        bestVideoName = path.ifBlank { bestVideoName }
                    }
                } else if (size >= fallbackSize) {
                    fallbackSize = size
                    fallbackUrl = link
                    fallbackName = path.ifBlank { fallbackName }
                }
            }
        }
        val finalUrl = bestVideoUrl.ifBlank { fallbackUrl }
        val finalName = if (bestVideoUrl.isNotBlank()) bestVideoName else fallbackName
        val finalSize = if (bestVideoUrl.isNotBlank()) bestVideoSize.coerceAtLeast(0L) else fallbackSize.coerceAtLeast(0L)
        if (finalUrl.isBlank()) {
            throw IOException("Torrent is not cached or has no streamable video on Premiumize")
        }
        return DebridResolvedStream(DebridProvider.PREMIUMIZE, finalName, finalUrl, finalSize)
    }

    private fun resolveTorBox(token: String, magnet: String): DebridResolvedStream {
        val body = FormBody.Builder()
            .add("magnet", magnet)
            .add("seed", "1")
            .build()
        val create = postForm("${DebridProvider.TORBOX.baseUrl}/torrents/createtorrent", body, "Bearer $token", "TorBox")
        val torrentId = create.optJSONObject("data")?.optInt("torrent_id")
            ?: throw IOException(create.optString("detail").ifBlank { "TorBox create failed" })
        val list = getJson("${DebridProvider.TORBOX.baseUrl}/torrents/mylist?id=$torrentId", "Bearer $token", "TorBox")
        val torrent = list.optJSONObject("data") ?: throw IOException("TorBox torrent lookup failed")
        val files = torrent.optJSONArray("files") ?: throw IOException("TorBox torrent has no files yet")
        var chosenFile: JSONObject? = null
        var bestSize = -1L
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val name = f.optString("short_name", f.optString("name", ""))
            val size = f.optLong("size", 0L)
            if (isVideoFilename(name) && !isSampleFilename(name) && size > bestSize) {
                bestSize = size
                chosenFile = f
            }
        }
        val finalFile = chosenFile ?: files.optJSONObject(0) ?: throw IOException("TorBox empty file list")
        val fileId = finalFile.optInt("id")
        val dl = getJson(
            "${DebridProvider.TORBOX.baseUrl}/torrents/requestdl?token=${URLEncoder.encode(token, "UTF-8")}&torrent_id=$torrentId&file_id=$fileId&zip_link=false",
            providerLabel = "TorBox"
        )
        val url = dl.optString("data").trim()
        if (!url.startsWith("http", ignoreCase = true)) {
            throw IOException(dl.optString("detail").ifBlank { "TorBox download link not ready yet" })
        }
        return DebridResolvedStream(
            provider = DebridProvider.TORBOX,
            filename = finalFile.optString("short_name", finalFile.optString("name", "stream.mp4")),
            directUrl = url,
            fileSizeBytes = finalFile.optLong("size", 0L)
        )
    }

    private fun pickBestVideoFileId(files: JSONArray?): Int? {
        if (files == null || files.length() == 0) return null
        var bestVideoId: Int? = null
        var bestVideoSize = -1L
        var fallbackId: Int? = null
        var fallbackSize = -1L
        for (i in 0 until files.length()) {
            val obj = files.optJSONObject(i) ?: continue
            val id = obj.optInt("id", -1)
            if (id <= 0) continue
            val path = obj.optString("path", "")
            val bytes = obj.optLong("bytes", 0L)
            if (isVideoFilename(path) && !isSampleFilename(path)) {
                if (bytes > bestVideoSize) {
                    bestVideoSize = bytes
                    bestVideoId = id
                }
            }
            if (bytes > fallbackSize) {
                fallbackSize = bytes
                fallbackId = id
            }
        }
        return bestVideoId ?: fallbackId
    }

    private fun pickBestRdLink(links: JSONArray, files: JSONArray?): String {
        if (links.length() == 1) return links.optString(0).orEmpty()
        if (files != null && files.length() > 0) {
            val selectedFiles = mutableListOf<JSONObject>()
            for (i in 0 until files.length()) {
                val obj = files.optJSONObject(i) ?: continue
                if (obj.optInt("selected", 0) == 1) selectedFiles.add(obj)
            }
            if (selectedFiles.size == links.length()) {
                var bestIdx = 0
                var bestBytes = -1L
                for (i in selectedFiles.indices) {
                    val f = selectedFiles[i]
                    val path = f.optString("path", "")
                    val bytes = f.optLong("bytes", 0L)
                    if (isVideoFilename(path) && !isSampleFilename(path) && bytes > bestBytes) {
                        bestBytes = bytes
                        bestIdx = i
                    }
                }
                val candidate = links.optString(bestIdx).orEmpty()
                if (candidate.isNotBlank()) return candidate
            }
        }
        return links.optString(0).orEmpty()
    }

    private fun pickBestAllDebridLink(links: JSONArray?): String {
        if (links == null || links.length() == 0) return ""
        var bestLink = ""
        var bestSize = -1L
        for (i in 0 until links.length()) {
            val obj = links.optJSONObject(i) ?: continue
            val filename = obj.optString("filename", "")
            val size = obj.optLong("size", 0L)
            val link = obj.optString("link").trim()
            if (link.isBlank()) continue
            if (isVideoFilename(filename) && !isSampleFilename(filename) && size > bestSize) {
                bestSize = size
                bestLink = link
            }
        }
        return bestLink.ifBlank { links.optJSONObject(0)?.optString("link").orEmpty() }
    }

    private fun isVideoFilename(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in VIDEO_EXTENSIONS
    }

    private fun isSampleFilename(name: String): Boolean {
        val lower = name.substringAfterLast('/').lowercase(Locale.US)
        return lower.contains("sample") && !lower.contains("sampler")
    }

    private fun formatEpochSeconds(epochSec: Long): String {
        if (epochSec <= 0L) return ""
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.format(Date(epochSec * 1000L))
        }.getOrDefault("")
    }

    private fun mapHttpError(providerLabel: String, code: Int, rawBody: String): String {
        val jsonMsg = runCatching {
            val j = JSONObject(rawBody)
            j.optString("error").ifBlank {
                j.optString("message").ifBlank {
                    j.optString("detail")
                }
            }
        }.getOrDefault("")
        return when (code) {
            401 -> "$providerLabel authentication failed (invalid or revoked API key)."
            403 -> "$providerLabel access denied (account may require active premium). ${jsonMsg.take(100)}".trim()
            429 -> "$providerLabel rate limit reached. Please retry in a moment."
            451 -> "$providerLabel unavailable for legal reasons (HTTP 451)."
            else -> "$providerLabel HTTP $code${if (jsonMsg.isNotBlank()) ": ${jsonMsg.take(140)}" else ""}"
        }
    }

    private fun deleteQuietly(url: String, auth: String) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .delete()
                .header("Authorization", auth)
                .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
                .build()
            okHttpClient.newCall(req).execute().close()
        }
    }

    private fun getJson(url: String, auth: String? = null, providerLabel: String = "Debrid"): JSONObject {
        val rb = Request.Builder()
            .url(url)
            .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
            .header("Accept", "application/json")
        if (!auth.isNullOrBlank()) rb.header("Authorization", auth)
        okHttpClient.newCall(rb.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException(mapHttpError(providerLabel, resp.code, raw))
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    private fun postForm(url: String, body: FormBody, auth: String? = null, providerLabel: String = "Debrid"): JSONObject {
        val rb = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
            .header("Accept", "application/json")
        if (!auth.isNullOrBlank()) rb.header("Authorization", auth)
        okHttpClient.newCall(rb.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful && resp.code != 204) throw IOException(mapHttpError(providerLabel, resp.code, raw))
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }
}

