// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.core.preferences

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

const val KIZAKU_MODULE_TUBE_ID = "kizaku_tube"
private const val MIN_MODULE_VALID_BYTES = 20L * 1024L * 1024L // 20 MB minimum verification
private const val PREFS_NAME = "kizaku_modules_store"
private const val KEY_INSTALLED_PREFIX = "installed_"
private const val KEY_BYTES_PREFIX = "bytes_"
private const val KEY_VERSION_PREFIX = "version_"
private const val KEY_TIME_PREFIX = "time_"
private const val TAG = "KizakuModulesStore"

enum class KizakuModuleStatus {
    NOT_INSTALLED,
    DOWNLOADING,
    INSTALLED,
    ERROR
}

data class KizakuModuleSpec(
    val id: String,
    val name: String,
    val badge: String,
    val categoryLabel: String,
    val description: String,
    val version: String,
    val displaySizeLabel: String,
    val estimatedSizeBytes: Long,
    val accentHex: Long,
    val tags: List<String>,
    val downloadUrl: String,
    val fallbackDownloadUrl: String? = null
)

data class KizakuModuleRuntimeState(
    val spec: KizakuModuleSpec,
    val status: KizakuModuleStatus = KizakuModuleStatus.NOT_INSTALLED,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = spec.estimatedSizeBytes,
    val installedVersion: String? = null,
    val installedAtMs: Long = 0L,
    val errorMessage: String? = null,
    val packageFilePath: String? = null
) {
    val isInstalled: Boolean get() = status == KizakuModuleStatus.INSTALLED
    val isDownloading: Boolean get() = status == KizakuModuleStatus.DOWNLOADING
}

/**
 * Shared registry and real downloader for optional Kizaku Modules (20 MB+ add-on hubs/engines)
 * exposed under Extensions & Repositories -> Kizaku Modules.
 *
 * Modules are downloaded via OkHttp directly into `filesDir/kizaku_modules/<id>/module.pkg`,
 * verified to exceed 20 MB on disk, and can be opened or uninstalled from both Kizaku Modules
 * and Kizaku Downloads.
 */
object KizakuModulesStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadJobs = mutableMapOf<String, Job>()

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun resolveTubePackageForAbi(): Triple<String, String, Long> {
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        return when {
            abis.any { it.contains("arm64", ignoreCase = true) } -> Triple(
                "https://github.com/yashoncode/meetube/releases/download/v3.9.5/MeeTube_3.9.5_arm64-v8a.apk",
                "38.3 MB",
                38_300_000L
            )
            abis.any { it.contains("armeabi", ignoreCase = true) } -> Triple(
                "https://github.com/yashoncode/meetube/releases/download/v3.9.5/MeeTube_3.9.5_armeabi-v7a.apk",
                "36.3 MB",
                36_300_000L
            )
            else -> Triple(
                "https://github.com/yashoncode/meetube/releases/download/v3.9.5/MeeTube_3.9.5_universal.apk",
                "49.9 MB",
                49_900_000L
            )
        }
    }

    private val defaultSpecs: List<KizakuModuleSpec> by lazy {
        val (tubeUrl, tubeSizeLabel, tubeSizeBytes) = resolveTubePackageForAbi()
        listOf(
            KizakuModuleSpec(
                id = KIZAKU_MODULE_TUBE_ID,
                name = "Kizaku YouTube",
                badge = "AD-FREE",
                categoryLabel = "Video · Shorts · Music",
                description = "Full ad-free video, vertical Shorts & Music experience with liquid glass UI, custom player, background audio mode, quality/speed selector & offline saves.",
                version = "3.9.5",
                displaySizeLabel = tubeSizeLabel,
                estimatedSizeBytes = tubeSizeBytes,
                accentHex = 0xFFFF2B55L,
                tags = listOf("Ad-Free", "Shorts", "Music", "Liquid Glass", "1080p/4K"),
                downloadUrl = tubeUrl,
                fallbackDownloadUrl = "https://github.com/yashoncode/meetube/releases/download/v3.9.5/MeeTube_3.9.5_universal.apk"
            )
        )
    }

    private val _modules = MutableStateFlow<Map<String, KizakuModuleRuntimeState>>(
        defaultSpecs.associate { it.id to KizakuModuleRuntimeState(spec = it) }
    )
    val modules: StateFlow<Map<String, KizakuModuleRuntimeState>> = _modules.asStateFlow()

    private val _isTubeInstalled = MutableStateFlow(false)
    val isTubeInstalled: StateFlow<Boolean> = _isTubeInstalled.asStateFlow()

    private val _isTubeOpen = MutableStateFlow(false)
    val isTubeOpen: StateFlow<Boolean> = _isTubeOpen.asStateFlow()

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val refreshed = mutableMapOf<String, KizakuModuleRuntimeState>()
        for (spec in defaultSpecs) {
            val file = modulePackageFile(appCtx, spec.id)
            val savedInstalled = prefs.getBoolean(KEY_INSTALLED_PREFIX + spec.id, false)
            val realFileValid = file.exists() && file.length() >= MIN_MODULE_VALID_BYTES
            val existing = _modules.value[spec.id]
            if (existing?.status == KizakuModuleStatus.DOWNLOADING) {
                refreshed[spec.id] = existing
            } else if (savedInstalled && realFileValid) {
                refreshed[spec.id] = KizakuModuleRuntimeState(
                    spec = spec,
                    status = KizakuModuleStatus.INSTALLED,
                    progress = 1f,
                    downloadedBytes = file.length(),
                    totalBytes = file.length(),
                    installedVersion = prefs.getString(KEY_VERSION_PREFIX + spec.id, spec.version),
                    installedAtMs = prefs.getLong(KEY_TIME_PREFIX + spec.id, file.lastModified()),
                    packageFilePath = file.absolutePath
                )
            } else {
                if (savedInstalled && !realFileValid) {
                    prefs.edit().putBoolean(KEY_INSTALLED_PREFIX + spec.id, false).apply()
                }
                refreshed[spec.id] = KizakuModuleRuntimeState(
                    spec = spec,
                    status = KizakuModuleStatus.NOT_INSTALLED,
                    progress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = spec.estimatedSizeBytes
                )
            }
        }
        _modules.value = refreshed
        _isTubeInstalled.value = refreshed[KIZAKU_MODULE_TUBE_ID]?.isInstalled == true
        initialized = true
    }

    fun ensureInitialized(context: Context) {
        if (!initialized) initialize(context)
    }

    fun moduleList(map: Map<String, KizakuModuleRuntimeState>): List<KizakuModuleRuntimeState> =
        defaultSpecs.mapNotNull { map[it.id] }

    fun modulePackageFile(context: Context, moduleId: String): File {
        val dir = File(context.applicationContext.filesDir, "kizaku_modules/$moduleId")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "module.pkg")
    }

    fun openTube() {
        if (_isTubeInstalled.value) {
            _isTubeOpen.value = true
        }
    }

    fun closeTube() {
        _isTubeOpen.value = false
    }

    fun startDownload(context: Context, moduleId: String) {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val current = _modules.value[moduleId] ?: return
        if (current.isDownloading) return

        downloadJobs[moduleId]?.cancel()
        val job = scope.launch {
            val spec = current.spec
            val targetFile = modulePackageFile(appCtx, moduleId)
            val tempFile = File(targetFile.parentFile, "module.pkg.part")
            if (tempFile.exists()) tempFile.delete()

            updateModule(moduleId) {
                it.copy(
                    status = KizakuModuleStatus.DOWNLOADING,
                    progress = 0.01f,
                    downloadedBytes = 0L,
                    totalBytes = spec.estimatedSizeBytes,
                    errorMessage = null
                )
            }

            val urlsToTry = listOfNotNull(spec.downloadUrl, spec.fallbackDownloadUrl)
            var lastError: Throwable? = null
            var succeeded = false

            for (url in urlsToTry) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Kizaku-Android/0.9.0")
                        .build()
                    downloadClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code} while downloading module")
                        }
                        val body = resp.body ?: throw IllegalStateException("Empty module response")
                        val reportedTotal = body.contentLength()
                        val totalBytes = if (reportedTotal > MIN_MODULE_VALID_BYTES) {
                            reportedTotal
                        } else {
                            spec.estimatedSizeBytes
                        }

                        var downloaded = 0L
                        var lastEmitMs = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    output.write(buf, 0, read)
                                    downloaded += read
                                    val now = System.currentTimeMillis()
                                    if (now - lastEmitMs >= 120L) {
                                        lastEmitMs = now
                                        val frac = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.01f, 0.99f)
                                        updateModule(moduleId) {
                                            it.copy(
                                                status = KizakuModuleStatus.DOWNLOADING,
                                                progress = frac,
                                                downloadedBytes = downloaded,
                                                totalBytes = maxOf(totalBytes, downloaded)
                                            )
                                        }
                                    }
                                }
                                output.flush()
                            }
                        }

                        if (tempFile.length() < MIN_MODULE_VALID_BYTES) {
                            tempFile.delete()
                            throw IllegalStateException(
                                "Module package incomplete (${formatBytes(tempFile.length())}, expected 20 MB+)"
                            )
                        }

                        if (targetFile.exists()) targetFile.delete()
                        if (!tempFile.renameTo(targetFile)) {
                            tempFile.copyTo(targetFile, overwrite = true)
                            tempFile.delete()
                        }

                        val nowMs = System.currentTimeMillis()
                        val finalSize = targetFile.length()
                        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        prefs.edit()
                            .putBoolean(KEY_INSTALLED_PREFIX + moduleId, true)
                            .putLong(KEY_BYTES_PREFIX + moduleId, finalSize)
                            .putString(KEY_VERSION_PREFIX + moduleId, spec.version)
                            .putLong(KEY_TIME_PREFIX + moduleId, nowMs)
                            .apply()

                        updateModule(moduleId) {
                            it.copy(
                                status = KizakuModuleStatus.INSTALLED,
                                progress = 1f,
                                downloadedBytes = finalSize,
                                totalBytes = finalSize,
                                installedVersion = spec.version,
                                installedAtMs = nowMs,
                                errorMessage = null,
                                packageFilePath = targetFile.absolutePath
                            )
                        }
                        if (moduleId == KIZAKU_MODULE_TUBE_ID) {
                            _isTubeInstalled.value = true
                        }
                        succeeded = true
                    }
                    if (succeeded) break
                } catch (ce: CancellationException) {
                    if (tempFile.exists()) tempFile.delete()
                    updateModule(moduleId) {
                        it.copy(
                            status = KizakuModuleStatus.NOT_INSTALLED,
                            progress = 0f,
                            downloadedBytes = 0L,
                            errorMessage = null
                        )
                    }
                    throw ce
                } catch (t: Throwable) {
                    if (tempFile.exists()) tempFile.delete()
                    lastError = t
                    Log.w(TAG, "Module download attempt failed ($url): ${t.message}")
                }
            }

            if (!succeeded) {
                updateModule(moduleId) {
                    it.copy(
                        status = KizakuModuleStatus.ERROR,
                        progress = 0f,
                        downloadedBytes = 0L,
                        errorMessage = lastError?.message ?: "Download failed. Check your connection and try again."
                    )
                }
            }
        }
        downloadJobs[moduleId] = job
    }

    fun cancelDownload(moduleId: String) {
        downloadJobs[moduleId]?.cancel()
        downloadJobs.remove(moduleId)
        updateModule(moduleId) {
            if (it.status == KizakuModuleStatus.DOWNLOADING) {
                it.copy(
                    status = KizakuModuleStatus.NOT_INSTALLED,
                    progress = 0f,
                    downloadedBytes = 0L,
                    errorMessage = null
                )
            } else it
        }
    }

    fun uninstallModule(context: Context, moduleId: String) {
        val appCtx = context.applicationContext
        cancelDownload(moduleId)
        runCatching {
            val file = modulePackageFile(appCtx, moduleId)
            if (file.exists()) file.delete()
            val part = File(file.parentFile, "module.pkg.part")
            if (part.exists()) part.delete()
        }
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_INSTALLED_PREFIX + moduleId, false)
            .remove(KEY_BYTES_PREFIX + moduleId)
            .remove(KEY_VERSION_PREFIX + moduleId)
            .remove(KEY_TIME_PREFIX + moduleId)
            .apply()

        updateModule(moduleId) {
            it.copy(
                status = KizakuModuleStatus.NOT_INSTALLED,
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = it.spec.estimatedSizeBytes,
                installedVersion = null,
                installedAtMs = 0L,
                errorMessage = null,
                packageFilePath = null
            )
        }
        if (moduleId == KIZAKU_MODULE_TUBE_ID) {
            _isTubeInstalled.value = false
            _isTubeOpen.value = false
        }
    }

    private fun updateModule(moduleId: String, transform: (KizakuModuleRuntimeState) -> KizakuModuleRuntimeState) {
        _modules.update { current ->
            val target = current[moduleId] ?: return@update current
            current + (moduleId to transform(target))
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 100.0) {
            String.format(Locale.US, "%.0f MB", mb)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }
}
