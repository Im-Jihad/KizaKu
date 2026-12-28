// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Thread-safe bounded registry of per-stream OkHttp [Interceptor] instances supplied by
 * CloudStream plugins (via `MainAPI.getVideoInterceptor(extractorLink)` or
 * `ExtractorApi.getVideoInterceptor(extractorLink)`), e.g. Gotaku's encrypted manifest &
 * AES segment decryption interceptor (`GotakuInterceptor`).
 *
 * Also marks outgoing requests with [HEADER_PLUGIN_OWNED] (stripped before hitting the wire)
 * so [DisguisedHlsMediaInterceptor] never poisons `hostStrategyCache` or interferes with
 * plugin-owned decryption/authentication pipelines, AND exposes [wrapWithInterceptor] so
 * HTTP/1.1 retry clients preserve the exact same plugin interceptor on transient HTTP/2 resets.
 */
object VideoInterceptorRegistry {
    const val HEADER_PLUGIN_OWNED = "X-Kestrel-Plugin-Owned"
    private const val MAX_ENTRIES = 512

    private val lock = Any()
    private val bySourceId = object : LinkedHashMap<String, Interceptor>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Interceptor>?): Boolean =
            size > MAX_ENTRIES
    }
    private val byUrl = object : LinkedHashMap<String, Interceptor>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Interceptor>?): Boolean =
            size > MAX_ENTRIES
    }

    fun register(sourceId: String?, url: String?, interceptor: Interceptor) {
        synchronized(lock) {
            sourceId?.trim()?.takeIf { it.isNotEmpty() }?.let { bySourceId[it] = interceptor }
            url?.trim()?.takeIf { it.isNotEmpty() }?.let { byUrl[it] = interceptor }
        }
    }

    fun find(sourceId: String?, url: String?): Interceptor? = synchronized(lock) {
        sourceId?.trim()?.takeIf { it.isNotEmpty() }?.let { bySourceId[it] }
            ?: url?.trim()?.takeIf { it.isNotEmpty() }?.let { byUrl[it] }
    }

    fun hasInterceptor(sourceId: String?, url: String?): Boolean = find(sourceId, url) != null

    fun isPluginOwnedRequest(request: Request): Boolean =
        request.header(HEADER_PLUGIN_OWNED) == "1"

    fun stripInternalHeader(request: Request): Request =
        if (request.header(HEADER_PLUGIN_OWNED) != null) {
            request.newBuilder().removeHeader(HEADER_PLUGIN_OWNED).build()
        } else {
            request
        }

    /**
     * Installs [interceptor] at index 0 of a derived client (sharing ConnectionPool/Dispatcher)
     * plus a marker tag so downstream interceptors know this stream is plugin-owned.
     */
    fun wrapWithInterceptor(baseClient: OkHttpClient, interceptor: Interceptor?): OkHttpClient {
        if (interceptor == null) return baseClient
        val marker = Interceptor { chain ->
            val tagged = chain.request().newBuilder()
                .header(HEADER_PLUGIN_OWNED, "1")
                .build()
            chain.proceed(tagged)
        }
        return baseClient.newBuilder().apply {
            val list = interceptors()
            list.removeAll { it === interceptor }
            list.add(0, marker)
            list.add(1, interceptor)
        }.build()
    }

    /**
     * Returns [baseClient] untouched when no plugin video interceptor is registered, or a
     * lightweight derived client (sharing the same `ConnectionPool` and `Dispatcher`) with
     * the plugin's interceptor installed so it runs BEFORE header probing, disguised-media
     * sniffing, and Cloudflare bypass.
     */
    fun clientFor(baseClient: OkHttpClient, sourceId: String?, url: String?): OkHttpClient {
        val interceptor = find(sourceId, url) ?: return baseClient
        return wrapWithInterceptor(baseClient, interceptor)
    }

    fun clear() {
        synchronized(lock) {
            bySourceId.clear()
            byUrl.clear()
        }
    }
}
