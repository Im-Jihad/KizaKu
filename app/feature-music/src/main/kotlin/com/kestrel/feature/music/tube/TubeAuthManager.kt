// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.feature.music.tube

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

/**
 * Manages real YouTube Google Account sign-in via WebView (identical to MeeTube's
 * "This is Google's own page" flow). Stores session cookies locally and builds
 * official SAPISIDHASH authorization headers so personalized Home, Subscriptions,
 * History, Liked Videos, Subscribe, Like, and Comment sync directly with YouTube.
 */
object TubeAuthManager {
    private const val PREFS_NAME = "kizaku_tube_auth"
    private const val KEY_COOKIE = "yt_cookie"
    private const val KEY_NAME = "yt_name"
    private const val KEY_HANDLE = "yt_handle"
    private const val KEY_AVATAR = "yt_avatar"
    private const val ORIGIN = "https://www.youtube.com"

    private val _accountState = MutableStateFlow(TubeAccountInfo())
    val accountState: StateFlow<TubeAccountInfo> = _accountState.asStateFlow()

    @Volatile
    private var cachedCookie: String = ""

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cachedCookie = prefs.getString(KEY_COOKIE, "").orEmpty()
        val signedIn = extractSapisid(cachedCookie) != null
        _accountState.value = TubeAccountInfo(
            isSignedIn = signedIn,
            displayName = prefs.getString(KEY_NAME, if (signedIn) "YouTube Account" else "Kizaku YouTube").orEmpty(),
            handle = prefs.getString(KEY_HANDLE, "").orEmpty(),
            avatarUrl = prefs.getString(KEY_AVATAR, null)
        )
    }

    val isSignedIn: Boolean get() = extractSapisid(cachedCookie) != null

    fun saveSessionCookie(context: Context, cookieHeader: String) {
        val clean = cookieHeader.trim()
        if (extractSapisid(clean) == null) return
        cachedCookie = clean
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COOKIE, clean)
            .apply()
        _accountState.value = _accountState.value.copy(
            isSignedIn = true,
            displayName = _accountState.value.displayName.takeIf { it.isNotBlank() && it != "Kizaku YouTube" }
                ?: "YouTube Account"
        )
    }

    fun updateProfile(context: Context, name: String, handle: String, avatarUrl: String?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_NAME, name)
            .putString(KEY_HANDLE, handle)
            .putString(KEY_AVATAR, avatarUrl)
            .apply()
        _accountState.value = _accountState.value.copy(
            isSignedIn = true,
            displayName = name.ifBlank { "YouTube Account" },
            handle = handle,
            avatarUrl = avatarUrl
        )
    }

    fun signOut(context: Context) {
        cachedCookie = ""
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
        _accountState.value = TubeAccountInfo(isSignedIn = false, displayName = "Kizaku YouTube")
    }

    /** Returns Cookie + official SAPISIDHASH Authorization headers when signed in. */
    fun authHeaders(origin: String = ORIGIN): Map<String, String> {
        val cookie = cachedCookie
        val sapisid = extractSapisid(cookie) ?: return emptyMap()
        val ts = System.currentTimeMillis() / 1000L
        val digest = sha1("$ts $sapisid $origin")
        return mapOf(
            "Cookie" to cookie,
            "Authorization" to "SAPISIDHASH ${ts}_$digest",
            "X-Origin" to origin,
            "Origin" to origin,
            "X-Goog-AuthUser" to "0"
        )
    }

    fun extractSapisid(cookieHeader: String): String? {
        if (cookieHeader.isBlank()) return null
        val pairs = cookieHeader.split(";").map { it.trim() }
        for (key in listOf("__Secure-3PAPISID", "SAPISID", "__Secure-1PAPISID")) {
            val hit = pairs.firstOrNull { it.startsWith("$key=") }?.substringAfter("=")?.trim()
            if (!hit.isNullOrBlank()) return hit
        }
        return null
    }

    private fun sha1(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Full-screen Google Sign-In dialog modeled after MeeTube's sign-in screen:
 * "This is Google's own page. Kizaku never sees your password."
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun TubeGoogleSignInDialog(
    onSignedIn: (cookieHeader: String) -> Unit,
    onDismiss: () -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var captured by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0B0E))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Sign in to YouTube", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "This is Google's own page. Kizaku never sees your password.",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 11.5.sp
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                loading = true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                val u = url.orEmpty()
                                val ytCookies = cm.getCookie("https://www.youtube.com").orEmpty()
                                val mCookies = cm.getCookie("https://m.youtube.com").orEmpty()
                                val merged = mergeCookieStrings(ytCookies, mCookies)
                                if (!captured && TubeAuthManager.extractSapisid(merged) != null &&
                                    (u.contains("youtube.com", ignoreCase = true) || u.contains("myaccount.google.com", ignoreCase = true))
                                ) {
                                    captured = true
                                    cm.flush()
                                    onSignedIn(merged)
                                }
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                return false
                            }
                        }
                        loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&hl=en&continue=https%3A%2F%2Fwww.youtube.com%2F")
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                        Text("Opening Google…", color = Color.White.copy(alpha = 0.85f), fontSize = 13.5.sp)
                    }
                }
            }
        }
    }
}

private fun mergeCookieStrings(first: String, second: String): String {
    val map = LinkedHashMap<String, String>()
    listOf(first, second).forEach { raw ->
        raw.split(";").forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                map[trimmed.substring(0, eq).trim()] = trimmed.substring(eq + 1).trim()
            }
        }
    }
    return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
}
