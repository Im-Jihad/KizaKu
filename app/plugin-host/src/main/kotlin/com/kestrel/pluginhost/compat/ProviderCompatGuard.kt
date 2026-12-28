// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.compat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class SourceHealthState {
    HEALTHY,
    SLOW,
    DEGRADED,
    OFFLINE,
    UNSUPPORTED
}

data class ProviderProbeTarget(
    val providerId: String,
    val providerName: String,
    val ecosystem: String,
    val language: String = "EN",
    val url: String,
    val iconUrl: String? = null
)

data class ProviderHealthEntry(
    val providerId: String,
    val providerName: String,
    val ecosystem: String,
    val language: String,
    val logoUrl: String?,
    val state: SourceHealthState = SourceHealthState.HEALTHY,
    val lastLatencyMs: Long = 0L,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val lastError: String? = null,
    val cooldownUntilMs: Long = 0L,
    val lastHttpCode: Int? = null,
    val probeUrl: String? = null,
    val lastCheckedMs: Long = 0L
)

data class ProviderHealthSummary(
    val total: Int = 0,
    val healthy: Int = 0,
    val slow: Int = 0,
    val degraded: Int = 0,
    val offline: Int = 0,
    val unsupported: Int = 0
)

object ProviderCompatGuard {

    private val healthMap = ConcurrentHashMap<String, ProviderHealthEntry>()
    private val _healthFlow = MutableStateFlow<List<ProviderHealthEntry>>(emptyList())
    val healthFlow: StateFlow<List<ProviderHealthEntry>> = _healthFlow.asStateFlow()

    private val _isProbing = MutableStateFlow(false)
    val isProbing: StateFlow<Boolean> = _isProbing.asStateFlow()

    private val REAL_LOGO_MAP = mapOf(
        "netflix" to "https://images.justwatch.com/icon/207360008/s100/netflix.webp",
        "hotstar" to "https://images.justwatch.com/icon/240029443/s100/disneyplus-hotstar.webp",
        "prime" to "https://images.justwatch.com/icon/52449861/s100/amazonprimevideo.webp",
        "cncverse" to "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/icon.png",
        "hicine" to "https://www.google.com/s2/favicons?sz=128&domain=hicine.info",
        "movies4u" to "https://www.google.com/s2/favicons?sz=128&domain=movies4u.foo",
        "mirutime" to "https://raw.githubusercontent.com/HnDK0/MiruTime/main/assets/logo.png",
        "novelsourcery" to "https://raw.githubusercontent.com/NovelSourcery/extensions/main/icon.png",
        "aniyomi" to "https://raw.githubusercontent.com/aniyomiorg/aniyomi/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
        "mihon" to "https://raw.githubusercontent.com/mihonapp/mihon/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
        "lnreader" to "https://raw.githubusercontent.com/LNReader/lnreader/plugins/icon.png"
    )

    val DEFAULT_CORE_PROBE_TARGETS: List<ProviderProbeTarget> = listOf(
        ProviderProbeTarget(
            providerId = "core:cinemeta",
            providerName = "Cinemeta Metadata",
            ecosystem = "CORE",
            language = "EN",
            url = "https://v3-cinemeta.strem.io/manifest.json"
        ),
        ProviderProbeTarget(
            providerId = "core:anilist",
            providerName = "AniList GraphQL",
            ecosystem = "CORE",
            language = "EN",
            url = "https://graphql.anilist.co"
        ),
        ProviderProbeTarget(
            providerId = "core:youtube_wwe",
            providerName = "WWE YouTube Catalogue",
            ecosystem = "YOUTUBE",
            language = "EN",
            url = "https://www.youtube.com/@WWE"
        ),
        ProviderProbeTarget(
            providerId = "core:realdebrid",
            providerName = "Real-Debrid API",
            ecosystem = "DEBRID",
            language = "MULTI",
            url = "https://api.real-debrid.com/rest/1.0/time"
        ),
        ProviderProbeTarget(
            providerId = "core:premiumize",
            providerName = "Premiumize API",
            ecosystem = "DEBRID",
            language = "MULTI",
            url = "https://www.premiumize.me/api/account/info"
        ),
        ProviderProbeTarget(
            providerId = "core:telegram",
            providerName = "Telegram Public Gateway",
            ecosystem = "TELEGRAM",
            language = "MULTI",
            url = "https://t.me/s/telegram"
        ),
        ProviderProbeTarget(
            providerId = "core:cncverse",
            providerName = "CNCVerse Index",
            ecosystem = "CLOUDSTREAM",
            language = "EN",
            url = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/plugins.json"
        ),
        ProviderProbeTarget(
            providerId = "core:mangabaka",
            providerName = "MangaBaka API",
            ecosystem = "TRACKER",
            language = "MULTI",
            url = "https://api.mangabaka.org/v1"
        )
    )

    fun resolveProviderLogo(providerName: String, fallbackIcon: String?): String? {
        if (!fallbackIcon.isNullOrBlank() && fallbackIcon.startsWith("http")) return fallbackIcon
        val lower = providerName.lowercase(Locale.US)
        return REAL_LOGO_MAP.entries.firstOrNull { lower.contains(it.key) }?.value
    }

    /**
     * QuickJS polyfill injected into Nuvio / Vega / CNCVerse / Movies4U JS scrapers
     * so missing helpers (e.g. `metadata failed: not a function`, `Array.prototype.flat`,
     * `Array.prototype.flatMap`) return safe values instead of crashing the provider lookup.
     */
    const val QUICKJS_SAFE_POLYFILL: String = """
        (function() {
          if (typeof globalThis.fetchMetadata !== 'function') {
            globalThis.fetchMetadata = async function() { return {}; };
          }
          if (typeof globalThis.getMetadata !== 'function') {
            globalThis.getMetadata = async function() { return {}; };
          }
          if (typeof globalThis.metadata !== 'function') {
            globalThis.metadata = async function() { return {}; };
          }
          if (typeof globalThis.atob !== 'function') {
            globalThis.atob = function(s) { return s ? String(s) : ''; };
          }
          if (typeof globalThis.btoa !== 'function') {
            globalThis.btoa = function(s) { return s ? String(s) : ''; };
          }
          if (typeof Array.prototype.flat !== 'function') {
            Object.defineProperty(Array.prototype, 'flat', {
              configurable: true,
              value: function(depth) {
                var d = depth === undefined ? 1 : Number(depth) || 0;
                return (function flatten(arr, cur) {
                  return arr.reduce(function(acc, val) {
                    if (Array.isArray(val) && cur > 0) {
                      return acc.concat(flatten(val, cur - 1));
                    }
                    acc.push(val);
                    return acc;
                  }, []);
                })(this, d);
              }
            });
          }
          if (typeof Array.prototype.flatMap !== 'function') {
            Object.defineProperty(Array.prototype, 'flatMap', {
              configurable: true,
              value: function(fn, thisArg) {
                return this.map(fn, thisArg).flat(1);
              }
            });
          }
        })();
    """

    fun summarize(entries: List<ProviderHealthEntry> = _healthFlow.value): ProviderHealthSummary {
        var healthy = 0
        var slow = 0
        var degraded = 0
        var offline = 0
        var unsupported = 0
        for (e in entries) {
            when (e.state) {
                SourceHealthState.HEALTHY -> healthy++
                SourceHealthState.SLOW -> slow++
                SourceHealthState.DEGRADED -> degraded++
                SourceHealthState.OFFLINE -> offline++
                SourceHealthState.UNSUPPORTED -> unsupported++
            }
        }
        return ProviderHealthSummary(
            total = entries.size,
            healthy = healthy,
            slow = slow,
            degraded = degraded,
            offline = offline,
            unsupported = unsupported
        )
    }

    /**
     * Executes real concurrent HTTP reachability checks against core endpoints and any
     * registered/installed provider URLs, publishing live latency and HTTP status updates.
     */
    suspend fun probeEndpoints(
        okHttpClient: OkHttpClient,
        extraTargets: List<ProviderProbeTarget> = emptyList(),
        maxConcurrency: Int = 6
    ): ProviderHealthSummary = withContext(Dispatchers.IO) {
        if (_isProbing.value) return@withContext summarize()
        _isProbing.value = true
        try {
            val probeClient = okHttpClient.newBuilder()
                .connectTimeout(7, TimeUnit.SECONDS)
                .readTimeout(9, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()

            val existingTargets = healthMap.values.mapNotNull { entry ->
                entry.probeUrl?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { url ->
                    ProviderProbeTarget(
                        providerId = entry.providerId,
                        providerName = entry.providerName,
                        ecosystem = entry.ecosystem,
                        language = entry.language,
                        url = url,
                        iconUrl = entry.logoUrl
                    )
                }
            }

            val targets = (extraTargets + existingTargets + DEFAULT_CORE_PROBE_TARGETS)
                .filter { it.url.startsWith("http", ignoreCase = true) }
                .distinctBy { it.providerId }

            val semaphore = Semaphore(maxConcurrency.coerceIn(1, 10))
            coroutineScope {
                targets.map { target ->
                    async {
                        semaphore.withPermit {
                            probeSingle(probeClient, target)
                        }
                    }
                }.awaitAll()
            }
            summarize()
        } finally {
            _isProbing.value = false
        }
    }

    private fun probeSingle(client: OkHttpClient, target: ProviderProbeTarget) {
        val start = System.currentTimeMillis()
        try {
            val headReq = Request.Builder()
                .url(target.url)
                .head()
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) KizaKu/1.0")
                .build()
            var code: Int
            var message: String
            client.newCall(headReq).execute().use { resp ->
                code = resp.code
                message = resp.message
            }
            if (code == 405 || code == 400 || code == 501) {
                val getReq = Request.Builder()
                    .url(target.url)
                    .get()
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) KizaKu/1.0")
                    .header("Range", "bytes=0-1023")
                    .build()
                client.newCall(getReq).execute().use { resp ->
                    code = resp.code
                    message = resp.message
                }
            }
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            when {
                code in 200..399 -> {
                    recordSuccess(
                        id = target.providerId,
                        name = target.providerName,
                        eco = target.ecosystem,
                        lang = target.language,
                        icon = target.iconUrl,
                        latencyMs = elapsed,
                        httpCode = code,
                        probeUrl = target.url
                    )
                }
                // Endpoints like /account/info or GraphQL return 400/401/403 without auth token — server IS reachable!
                code in setOf(401, 403) && target.ecosystem in setOf("DEBRID", "TRACKER", "CORE") -> {
                    recordSuccess(
                        id = target.providerId,
                        name = target.providerName,
                        eco = target.ecosystem,
                        lang = target.language,
                        icon = target.iconUrl,
                        latencyMs = elapsed,
                        httpCode = code,
                        probeUrl = target.url
                    )
                }
                code in setOf(403, 429) || code in 500..599 -> {
                    recordFailure(
                        id = target.providerId,
                        name = target.providerName,
                        eco = target.ecosystem,
                        lang = target.language,
                        icon = target.iconUrl,
                        latencyMs = elapsed,
                        error = "HTTP $code ${message.ifBlank { "" }}".trim(),
                        state = SourceHealthState.DEGRADED,
                        httpCode = code,
                        probeUrl = target.url
                    )
                }
                else -> {
                    recordFailure(
                        id = target.providerId,
                        name = target.providerName,
                        eco = target.ecosystem,
                        lang = target.language,
                        icon = target.iconUrl,
                        latencyMs = elapsed,
                        error = "HTTP $code ${message.ifBlank { "unreachable" }}".trim(),
                        state = SourceHealthState.OFFLINE,
                        httpCode = code,
                        probeUrl = target.url
                    )
                }
            }
        } catch (e: UnknownHostException) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            recordFailure(
                target.providerId, target.providerName, target.ecosystem, target.language, target.iconUrl,
                elapsed, "DNS lookup failed (offline or blocked)", SourceHealthState.OFFLINE, null, target.url
            )
        } catch (e: ConnectException) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            recordFailure(
                target.providerId, target.providerName, target.ecosystem, target.language, target.iconUrl,
                elapsed, "Connection refused", SourceHealthState.OFFLINE, null, target.url
            )
        } catch (e: SocketTimeoutException) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            recordFailure(
                target.providerId, target.providerName, target.ecosystem, target.language, target.iconUrl,
                elapsed, "Request timed out", SourceHealthState.DEGRADED, null, target.url
            )
        } catch (e: IOException) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            recordFailure(
                target.providerId, target.providerName, target.ecosystem, target.language, target.iconUrl,
                elapsed, e.message?.take(120) ?: "Network error", SourceHealthState.OFFLINE, null, target.url
            )
        } catch (t: Throwable) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            recordFailure(
                target.providerId, target.providerName, target.ecosystem, target.language, target.iconUrl,
                elapsed, t.message?.take(120) ?: t.javaClass.simpleName, SourceHealthState.DEGRADED, null, target.url
            )
        }
    }

    suspend fun <T> executeGuarded(
        providerId: String,
        providerName: String,
        ecosystem: String,
        language: String,
        iconUrl: String? = null,
        timeoutMs: Long = defaultTimeoutFor(providerName, ecosystem),
        block: suspend () -> T
    ): Result<T> {
        val now = System.currentTimeMillis()
        val existing = healthMap[providerId]
        if (existing != null && existing.state == SourceHealthState.OFFLINE && now < existing.cooldownUntilMs) {
            return Result.failure(IllegalStateException("$providerName cooling down (${existing.lastError ?: "offline"})"))
        }

        val start = System.currentTimeMillis()
        return try {
            val value = withTimeout(timeoutMs) { block() }
            val elapsed = System.currentTimeMillis() - start
            recordSuccess(providerId, providerName, ecosystem, language, iconUrl, elapsed, null, existing?.probeUrl)
            Result.success(value)
        } catch (_: TimeoutCancellationException) {
            val elapsed = System.currentTimeMillis() - start
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, elapsed,
                error = "Timed out after ${timeoutMs / 1000}s (auto-skipped)",
                state = SourceHealthState.DEGRADED,
                httpCode = null,
                probeUrl = existing?.probeUrl
            )
            Result.failure(IllegalStateException("$providerName timed out after ${timeoutMs / 1000}s"))
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (_: NotImplementedError) {
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, 0L,
                error = "Feature unsupported by this plugin build",
                state = SourceHealthState.UNSUPPORTED,
                httpCode = null,
                probeUrl = existing?.probeUrl
            )
            Result.failure(UnsupportedOperationException("$providerName does not implement this call"))
        } catch (t: UnsupportedOperationException) {
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, 0L,
                error = "Operation not supported by plugin",
                state = SourceHealthState.UNSUPPORTED,
                httpCode = null,
                probeUrl = existing?.probeUrl
            )
            Result.failure(t)
        } catch (t: Throwable) {
            val msg = humanizeProviderError(providerName, t.message ?: t.javaClass.simpleName)
            val elapsed = System.currentTimeMillis() - start
            val isOffline = msg.contains("offline", true) || msg.contains("404") || msg.contains("502")
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, elapsed,
                error = msg,
                state = if (isOffline) SourceHealthState.OFFLINE else SourceHealthState.DEGRADED,
                httpCode = null,
                probeUrl = existing?.probeUrl
            )
            Result.failure(IllegalStateException(msg, t))
        }
    }

    fun groupByLanguage(entries: List<ProviderHealthEntry>): Map<String, List<ProviderHealthEntry>> =
        entries
            .groupBy { it.language.ifBlank { "Multi" }.uppercase(Locale.US) }
            .toSortedMap()

    fun resetCooldowns() {
        healthMap.replaceAll { _, e -> e.copy(cooldownUntilMs = 0L, state = SourceHealthState.HEALTHY) }
        publish()
    }

    private fun defaultTimeoutFor(name: String, ecosystem: String): Long {
        val lower = name.lowercase(Locale.US)
        return when {
            "netflix" in lower || "hotstar" in lower || "cnc" in lower || "prime" in lower -> 40_000L
            ecosystem.equals("CLOUDSTREAM", true) -> 35_000L
            ecosystem.equals("SKYSTREAM", true) -> 35_000L
            ecosystem.equals("HIKARI", true) -> 35_000L
            ecosystem.equals("NUVIO", true) -> 28_000L
            else -> 24_000L
        }
    }

    private fun humanizeProviderError(provider: String, raw: String): String {
        val lower = raw.lowercase(Locale.US)
        return when {
            "not a function" in lower -> "$provider JS metadata helper incompatible (polyfill retry applied)"
            "0x435" in lower -> "$provider sent corrupted non-ASCII User-Agent (sanitized)"
            "offline" in lower -> "$provider host servers offline for this title"
            "timeout" in lower || "timed out" in lower -> "$provider timed out"
            "not implemented" in lower -> "$provider does not support this lookup"
            else -> raw.take(120)
        }
    }

    private fun recordSuccess(
        id: String,
        name: String,
        eco: String,
        lang: String,
        icon: String?,
        latencyMs: Long,
        httpCode: Int? = null,
        probeUrl: String? = null
    ) {
        val prev = healthMap[id]
        val state = if (latencyMs > 8_500L) SourceHealthState.SLOW else SourceHealthState.HEALTHY
        healthMap[id] = ProviderHealthEntry(
            providerId = id,
            providerName = name,
            ecosystem = eco,
            language = lang,
            logoUrl = resolveProviderLogo(name, icon),
            state = state,
            lastLatencyMs = latencyMs,
            successCount = (prev?.successCount ?: 0) + 1,
            failureCount = prev?.failureCount ?: 0,
            lastError = null,
            cooldownUntilMs = 0L,
            lastHttpCode = httpCode ?: prev?.lastHttpCode,
            probeUrl = probeUrl ?: prev?.probeUrl,
            lastCheckedMs = System.currentTimeMillis()
        )
        publish()
    }

    private fun recordFailure(
        id: String,
        name: String,
        eco: String,
        lang: String,
        icon: String?,
        latencyMs: Long,
        error: String,
        state: SourceHealthState,
        httpCode: Int? = null,
        probeUrl: String? = null
    ) {
        val prev = healthMap[id]
        val fails = (prev?.failureCount ?: 0) + 1
        val cooldown = if (fails >= 3 || state == SourceHealthState.OFFLINE) {
            System.currentTimeMillis() + 45_000L
        } else 0L
        healthMap[id] = ProviderHealthEntry(
            providerId = id,
            providerName = name,
            ecosystem = eco,
            language = lang,
            logoUrl = resolveProviderLogo(name, icon),
            state = state,
            lastLatencyMs = latencyMs,
            successCount = prev?.successCount ?: 0,
            failureCount = fails,
            lastError = error,
            cooldownUntilMs = cooldown,
            lastHttpCode = httpCode ?: prev?.lastHttpCode,
            probeUrl = probeUrl ?: prev?.probeUrl,
            lastCheckedMs = System.currentTimeMillis()
        )
        publish()
    }

    private fun publish() {
        _healthFlow.update { healthMap.values.sortedBy { it.providerName.lowercase(Locale.US) } }
    }
}

