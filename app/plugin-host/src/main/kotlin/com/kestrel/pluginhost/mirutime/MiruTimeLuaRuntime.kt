// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.mirutime

import com.kestrel.core.network.KestrelHeaderSanitizer
import com.kestrel.domain.model.MediaSummary
import com.kestrel.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.lib.OneArgFunction
import org.luaj.vm2.lib.TwoArgFunction
import org.luaj.vm2.lib.jse.JsePlatform
import java.io.File

/**
 * Pure-JVM LuaJ runtime bridge for MiruTime v2 `.lua` extensions (AllHentai, Bookhamster, etc.).
 * Provides sandboxed `http.get`, `html.select`, and safe table extraction without arbitrary OS shell access.
 */
class MiruTimeLuaRuntime(
    private val okHttpClient: OkHttpClient
) {
    private fun newSandboxedGlobals(): Globals {
        val globals = JsePlatform.standardGlobals()
        // Strip dangerous Java reflection / OS / file IO globals.
        globals.set("os", LuaValue.NIL)
        globals.set("io", LuaValue.NIL)
        globals.set("luajava", LuaValue.NIL)
        globals.set("package", LuaValue.NIL)

        val httpTable = LuaTable()
        httpTable.set("get", object : TwoArgFunction() {
            override fun call(urlArg: LuaValue, headersArg: LuaValue): LuaValue {
                val url = urlArg.checkjstring().trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    return LuaValue.valueOf("")
                }
                val rb = Request.Builder()
                    .url(url)
                    .header("User-Agent", KestrelHeaderSanitizer.CHROME_DESKTOP_UA)
                if (headersArg.istable()) {
                    val tbl = headersArg.checktable()
                    for (k in tbl.keys()) {
                        rb.header(k.tojstring(), tbl.get(k).tojstring())
                    }
                }
                return runCatching {
                    okHttpClient.newCall(rb.build()).execute().use { resp ->
                        resp.body?.string().orEmpty()
                    }
                }.map { LuaValue.valueOf(it) }.getOrDefault(LuaValue.valueOf(""))
            }
        })
        globals.set("http", httpTable)

        val htmlTable = LuaTable()
        htmlTable.set("text", object : TwoArgFunction() {
            override fun call(htmlArg: LuaValue, cssArg: LuaValue): LuaValue {
                val doc = Jsoup.parse(htmlArg.optjstring(""))
                return LuaValue.valueOf(doc.select(cssArg.optjstring("")).text())
            }
        })
        htmlTable.set("attr", object : OneArgFunction() {
            override fun call(arg: LuaValue): LuaValue = LuaValue.valueOf("")
        })
        globals.set("html", htmlTable)
        return globals
    }

    suspend fun loadCatalog(
        luaFile: File,
        sourceId: String,
        sourceName: String,
        mode: String = "popular",
        page: Int = 1,
        query: String = ""
    ): Result<List<MediaSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!luaFile.exists() || luaFile.length() < 8L) {
                throw IllegalStateException("$sourceName .lua script is missing on disk.")
            }
            val code = luaFile.readText(Charsets.UTF_8)
            val globals = newSandboxedGlobals()
            globals.load(code, luaFile.name).call()

            val fnName = when (mode.lowercase()) {
                "search" -> listOf("search", "Search")
                "latest" -> listOf("latest", "getLatest", "Latest")
                else -> listOf("popular", "getPopular", "Popular")
            }.firstOrNull { globals.get(it).isfunction() }
                ?: throw IllegalStateException(
                    "$sourceName uses a MiruTime v2 API entrypoint not yet mapped in LuaJ bridge."
                )

            val fn = globals.get(fnName)
            val rawResult = if (mode.equals("search", ignoreCase = true)) {
                fn.call(LuaValue.valueOf(query), LuaValue.valueOf(page))
            } else {
                fn.call(LuaValue.valueOf(page))
            }
            if (!rawResult.istable()) return@runCatching emptyList()
            val list = mutableListOf<MediaSummary>()
            val tbl = rawResult.checktable()
            for (i in 1..tbl.length()) {
                val item = tbl.get(i)
                if (!item.istable()) continue
                val row = item.checktable()
                val title = row.get("title").optjstring("").ifBlank { row.get("name").optjstring("") }.trim()
                val url = row.get("url").optjstring("").ifBlank { row.get("link").optjstring("") }.trim()
                if (title.isBlank() || url.isBlank()) continue
                val cover = row.get("cover").optjstring("").ifBlank { row.get("thumbnail").optjstring("") }.ifBlank { null }
                list += MediaSummary(
                    id = "$sourceId:$url",
                    providerId = sourceId,
                    providerName = sourceName,
                    title = title,
                    url = url,
                    posterUrl = cover,
                    type = MediaType.OTHER
                )
            }
            list
        }
    }
}
