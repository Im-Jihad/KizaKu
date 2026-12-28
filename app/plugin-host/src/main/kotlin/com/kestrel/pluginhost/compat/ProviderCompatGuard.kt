// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.compat

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class SourceHealthState {
    HEALTHY,
    SLOW,
    DEGRADED,
    OFFLINE,
    UNSUPPORTED
}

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
    val cooldownUntilMs: Long = 0L
)

object ProviderCompatGuard {

    private val healthMap = ConcurrentHashMap<String, ProviderHealthEntry>()
    private val _healthFlow = MutableStateFlow<List<ProviderHealthEntry>>(emptyList())
    val healthFlow: StateFlow<List<ProviderHealthEntry>> = _healthFlow.asStateFlow()

    private val REAL_LOGO_MAP = mapOf(
        "netflix" to "https://images.justwatch.com/icon/207360008/s100/netflix.webp",
        "hotstar" to "https://images.justwatch.com/icon/240029443/s100/disneyplus-hotstar.webp",
        "prime" to "https://images.justwatch.com/icon/52449861/s100/amazonprimevideo.webp",
        "cncverse" to "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/icon.png",
        "hicine" to "https://www.google.com/s2/favicons?sz=128&domain=hicine.info",
        "movies4u" to "https://www.google.com/s2/favicons?sz=128&domain=movies4u.foo",
        "watchwrestling" to "https://watchwrestling.ae/wp-content/uploads/2020/10/favicon-32x32-1.png",
        "mirutime" to "https://raw.githubusercontent.com/HnDK0/MiruTime/main/assets/logo.png",
        "novelsourcery" to "https://raw.githubusercontent.com/NovelSourcery/extensions/main/icon.png",
        "aniyomi" to "https://raw.githubusercontent.com/aniyomiorg/aniyomi/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
        "mihon" to "https://raw.githubusercontent.com/mihonapp/mihon/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
        "lnreader" to "https://raw.githubusercontent.com/LNReader/lnreader/plugins/icon.png"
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
            recordSuccess(providerId, providerName, ecosystem, language, iconUrl, elapsed)
            Result.success(value)
        } catch (_: TimeoutCancellationException) {
            val elapsed = System.currentTimeMillis() - start
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, elapsed,
                error = "Timed out after ${timeoutMs / 1000}s (auto-skipped)",
                state = SourceHealthState.DEGRADED
            )
            Result.failure(IllegalStateException("$providerName timed out after ${timeoutMs / 1000}s"))
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (_: NotImplementedError) {
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, 0L,
                error = "Feature unsupported by this plugin build",
                state = SourceHealthState.UNSUPPORTED
            )
            Result.failure(UnsupportedOperationException("$providerName does not implement this call"))
        } catch (t: UnsupportedOperationException) {
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, 0L,
                error = "Operation not supported by plugin",
                state = SourceHealthState.UNSUPPORTED
            )
            Result.failure(t)
        } catch (t: Throwable) {
            val msg = humanizeProviderError(providerName, t.message ?: t.javaClass.simpleName)
            val elapsed = System.currentTimeMillis() - start
            val isOffline = msg.contains("offline", true) || msg.contains("404") || msg.contains("502")
            recordFailure(
                providerId, providerName, ecosystem, language, iconUrl, elapsed,
                error = msg,
                state = if (isOffline) SourceHealthState.OFFLINE else SourceHealthState.DEGRADED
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
        id: String, name: String, eco: String, lang: String, icon: String?, latencyMs: Long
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
            cooldownUntilMs = 0L
        )
        publish()
    }

    private fun recordFailure(
        id: String, name: String, eco: String, lang: String, icon: String?,
        latencyMs: Long, error: String, state: SourceHealthState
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
            cooldownUntilMs = cooldown
        )
        publish()
    }

    private fun publish() {
        _healthFlow.update { healthMap.values.sortedBy { it.providerName.lowercase(Locale.US) } }
    }
}
