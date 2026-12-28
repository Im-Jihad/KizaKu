// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.network

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Automatic CloudStream-style (CS3) Cloudflare / Turnstile interceptor:
 * - Detects `cf-mitigated: challenge` and interstitial HTML titles without touching JSON/video segments.
 * - Serializes solves per host with a Mutex so 15 parallel provider calls don't spawn 15 WebViews.
 * - Syncs solved `cf_clearance` cookies AND sanitized WebView User-Agent into [KestrelCookieJar].
 * - Applies a short negative cooldown if a host refuses headless WebView solving so UI never freezes.
 */
class KestrelCloudflareAutoBypass(
    private val appContext: Context,
    private val cookieJar: KestrelCookieJar,
    private val solveTimeoutMs: Long = 16_000L
) : Interceptor {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val hostLocks = ConcurrentHashMap<String, Mutex>()
    private val hostCooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val solvedAtMs = ConcurrentHashMap<String, Long>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        // Never intercept explicit bypass-skip calls (e.g., direct media segment fetches).
        if (original.header(HEADER_SKIP_CF) == "1") {
            return chain.proceed(original.newBuilder().removeHeader(HEADER_SKIP_CF).build())
        }

        val url = original.url.toString()
        val sanitizedReqBuilder = original.newBuilder()
        KestrelHeaderSanitizer.sanitizeMap(
            original.headers.toMultimap().mapValues { it.value.firstOrNull().orEmpty() }
        ).forEach { (k, v) ->
            sanitizedReqBuilder.header(k, v)
        }
        val firstReq = sanitizedReqBuilder.build()
        val firstResp = chain.proceed(firstReq)

        if (!isChallengeResponse(firstResp)) {
            return firstResp
        }

        val host = firstReq.url.host.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val cooldownEnd = hostCooldownUntilMs[host] ?: 0L
        if (now < cooldownEnd) {
            return firstResp
        }

        firstResp.close()

        val solved = runBlocking {
            val mutex = hostLocks.getOrPut(host) { Mutex() }
            mutex.withLock {
                val recentSolve = solvedAtMs[host] ?: 0L
                if (System.currentTimeMillis() - recentSolve < 8_000L) {
                    return@withLock true
                }
                val result = solveInWebView(url)
                if (result) {
                    solvedAtMs[host] = System.currentTimeMillis()
                    hostCooldownUntilMs.remove(host)
                } else {
                    hostCooldownUntilMs[host] = System.currentTimeMillis() + HOST_FAIL_COOLDOWN_MS
                }
                result
            }
        }

        if (!solved) {
            return chain.proceed(
                firstReq.newBuilder().header(HEADER_SKIP_CF, "1").build()
            )
        }

        val resolvedUa = KestrelHeaderSanitizer.sanitizeUserAgent(
            cookieJar.getUserAgentForHost(url),
            KestrelHeaderSanitizer.CHROME_MOBILE_UA
        )
        val retryCookies = CookieManager.getInstance().getCookie(url).orEmpty()
        val retryBuilder = firstReq.newBuilder()
            .header("User-Agent", resolvedUa)
        if (retryCookies.isNotBlank()) {
            retryBuilder.header("Cookie", KestrelHeaderSanitizer.sanitizeValue(retryCookies))
        }
        return chain.proceed(retryBuilder.build())
    }

    private fun isChallengeResponse(response: Response): Boolean {
        val code = response.code
        if (code !in setOf(403, 503, 429)) return false
        if (response.header("cf-mitigated").equals("challenge", ignoreCase = true)) return true
        val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
        if (!contentType.contains("text/html") && !contentType.contains("application/xhtml")) {
            return false
        }
        val server = response.header("Server").orEmpty().lowercase(Locale.US)
        val preview = runCatching { response.peekBody(12_288L).string() }.getOrDefault("")
        if (preview.isBlank()) return false
        if (server.contains("cloudflare") || server.contains("ddos-guard")) {
            if (KestrelCookieJar.isCloudflareOrWafHtml(preview)) return true
        }
        return KestrelCookieJar.isCloudflareOrWafHtml(preview) ||
            preview.contains("cf-turnstile", ignoreCase = true) ||
            preview.contains("/cdn-cgi/challenge-platform/", ignoreCase = true) ||
            preview.contains("Checking your browser", ignoreCase = true) ||
            preview.contains("Just a moment...", ignoreCase = true)
    }

    private suspend fun solveInWebView(targetUrl: String): Boolean {
        val result = withTimeoutOrNull(solveTimeoutMs) {
            suspendCancellableCoroutine { cont ->
                var webViewRef: WebView? = null
                var finished = false
                val pollRunnable = object : Runnable {
                    override fun run() {
                        if (finished) return
                        val cookies = runCatching {
                            CookieManager.getInstance().getCookie(targetUrl).orEmpty()
                        }.getOrDefault("")
                        if (cookies.contains("cf_clearance=") || cookies.contains("__cf_bm=")) {
                            cookieJar.syncFromWebView(targetUrl)
                            finished = true
                            cleanup(webViewRef)
                            if (cont.isActive) cont.resume(true)
                            return
                        }
                        mainHandler.postDelayed(this, 450L)
                    }
                }

                mainHandler.post {
                    try {
                        val wv = createSolverWebView()
                        webViewRef = wv
                        val cleanUa = KestrelHeaderSanitizer.sanitizeUserAgent(
                            wv.settings.userAgentString,
                            KestrelHeaderSanitizer.CHROME_MOBILE_UA
                        )
                        wv.settings.userAgentString = cleanUa
                        cookieJar.setUserAgentForHost(targetUrl, cleanUa)
                        wv.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (finished) return
                                val checkUrl = url ?: targetUrl
                                val cookies = CookieManager.getInstance().getCookie(checkUrl).orEmpty()
                                val title = view?.title.orEmpty().lowercase(Locale.US)
                                val stillChallenged = title.contains("just a moment") ||
                                    title.contains("attention required") ||
                                    title.contains("ddos-guard")
                                if (!stillChallenged && (cookies.contains("cf_clearance=") || title.isNotBlank())) {
                                    cookieJar.syncFromWebView(checkUrl)
                                    finished = true
                                    mainHandler.removeCallbacks(pollRunnable)
                                    cleanup(webViewRef)
                                    if (cont.isActive) cont.resume(true)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true && !finished) {
                                    finished = true
                                    mainHandler.removeCallbacks(pollRunnable)
                                    cleanup(webViewRef)
                                    if (cont.isActive) cont.resume(false)
                                }
                            }
                        }
                        wv.loadUrl(targetUrl)
                        mainHandler.postDelayed(pollRunnable, 900L)
                    } catch (_: Throwable) {
                        if (!finished) {
                            finished = true
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                }

                cont.invokeOnCancellation {
                    finished = true
                    mainHandler.removeCallbacks(pollRunnable)
                    mainHandler.post { cleanup(webViewRef) }
                }
            }
        }
        return result == true
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createSolverWebView(): WebView {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        return WebView(appContext).apply {
            cm.setAcceptThirdPartyCookies(this, true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = false
            settings.blockNetworkImage = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Force a clean non-WebView Chrome token so Turnstile doesn't instant-reject `; wv`.
            val baseUa = settings.userAgentString.orEmpty()
                .replace("; wv", "")
                .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
            settings.userAgentString = KestrelHeaderSanitizer.sanitizeUserAgent(
                baseUa,
                KestrelHeaderSanitizer.CHROME_MOBILE_UA
            )
        }
    }

    private fun cleanup(wv: WebView?) {
        if (wv == null) return
        runCatching {
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.clearHistory()
            wv.destroy()
        }
    }

    fun clearHostCooldowns() {
        hostCooldownUntilMs.clear()
        solvedAtMs.clear()
    }

    companion object {
        const val HEADER_SKIP_CF = "X-Kestrel-Skip-Cf"
        private const val HOST_FAIL_COOLDOWN_MS = 45_000L
    }
}
