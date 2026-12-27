// SPDX-License-Identifier: GPL-3.0-or-later
package com.kestrel.pluginhost.cloudstream

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import java.lang.ref.WeakReference
import java.security.MessageDigest
import java.util.Locale

/**
 * Global guard against dynamically loaded plugin promo/Telegram/Donate bottom sheets (e.g.
 * AllForU sheets packaged inside dozens of `.cs3` plugins from the same repository):
 *
 * - Ensures any promo/Telegram/Donate sheet is shown AT MOST ONCE ever (persisted across
 *   restarts, catalog scrolling, and settings visits).
 * - Deduplicates identical promos across multiple plugins by content/brand signature so
 *   installing 10+ plugins from the same repo never floods the screen with repeated sheets.
 * - Never allows two plugin promo sheets to stack simultaneously.
 * - Never touches built-in Kizaku dialogs or real plugin settings forms (forms containing
 *   EditText, Switch, CheckBox, RadioButton, SeekBar, or Spinner are always preserved).
 * - Dismisses duplicate/stale sheets safely with `dismissAllowingStateLoss()` inside `runCatching`
 *   so `BadTokenException` or `IllegalStateException` can never crash the app.
 */
object PluginPromoDialogGuard {
    private const val TAG = "PluginPromoGuard"
    private const val PREFS_NAME = "kizaku_plugin_promo_guard"
    private const val KEY_SHOWN_SIGNATURES = "shown_promo_signatures"

    private val PROMO_KEYWORDS = listOf(
        "telegram",
        "t.me/",
        "donate",
        "monthly support",
        "support goal",
        "community-funded",
        "supporters",
        "maybe later",
        "not affiliated with",
        "premium streaming plugins",
        "join our",
        "join channel",
        "allforu",
        "discord.gg/"
    )

    private val TG_HANDLE_REGEX = Regex("""t\.me/([a-zA-Z0-9_]{3,})""", RegexOption.IGNORE_CASE)
    private val INSTALLED_ACTIVITIES = mutableSetOf<Int>()
    private val LOCK = Any()

    @Volatile
    private var cachedShownSignatures: MutableSet<String>? = null

    @Volatile
    private var activePromoRef: WeakReference<DialogFragment>? = null

    @Volatile
    private var activePromoSignature: String? = null

    fun install(activity: FragmentActivity) {
        val key = System.identityHashCode(activity)
        synchronized(LOCK) {
            if (!INSTALLED_ACTIVITIES.add(key)) return
        }
        val appCtx = activity.applicationContext
        ensureLoaded(appCtx)

        val callbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
                inspectAndGuard(activity, appCtx, f)
            }

            override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
                inspectAndGuard(activity, appCtx, f)
            }

            override fun onFragmentStopped(fm: FragmentManager, f: Fragment) {
                clearActiveIfMatches(f)
            }

            override fun onFragmentDestroyed(fm: FragmentManager, f: Fragment) {
                clearActiveIfMatches(f)
            }
        }
        runCatching {
            activity.supportFragmentManager.registerFragmentLifecycleCallbacks(callbacks, true)
        }
        activity.lifecycle.addObserver(
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_DESTROY) {
                    synchronized(LOCK) { INSTALLED_ACTIVITIES.remove(key) }
                    runCatching {
                        activity.supportFragmentManager.unregisterFragmentLifecycleCallbacks(callbacks)
                    }
                }
            }
        )
    }

    private fun clearActiveIfMatches(f: Fragment) {
        synchronized(LOCK) {
            val current = activePromoRef?.get()
            if (current === f) {
                activePromoRef = null
                activePromoSignature = null
            }
        }
    }

    private fun isPluginDialogFragment(activity: FragmentActivity, f: Fragment): Boolean {
        if (f !is DialogFragment) return false
        val clsName = f.javaClass.name
        if (clsName.startsWith("com.kestrel.")) return false
        return f.javaClass.classLoader !== activity.classLoader || !clsName.startsWith("androidx.")
    }

    private fun inspectAndGuard(activity: FragmentActivity, appCtx: Context, f: Fragment) {
        if (!isPluginDialogFragment(activity, f)) return
        val dialogFragment = f as DialogFragment
        val dialog = dialogFragment.dialog ?: return
        val rootView = runCatching {
            dialog.findViewById<View>(android.R.id.content) ?: dialog.window?.decorView
        }.getOrNull() ?: return

        val collectedText = StringBuilder()
        var hasSettingsControl = false

        fun walk(view: View, depth: Int) {
            if (depth > 18 || hasSettingsControl) return
            if (view is EditText ||
                view is Switch ||
                view is SwitchCompat ||
                view is CheckBox ||
                view is RadioButton ||
                view is SeekBar ||
                view is Spinner
            ) {
                hasSettingsControl = true
                return
            }
            if (view is TextView) {
                val t = view.text?.toString()?.trim()
                if (!t.isNullOrEmpty() && collectedText.length < 1_800) {
                    collectedText.append(t).append('\n')
                }
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val child = view.getChildAt(i) ?: continue
                    walk(child, depth + 1)
                }
            }
        }

        walk(rootView, 0)
        if (hasSettingsControl) return

        val fullText = collectedText.toString()
        val lowerText = fullText.lowercase(Locale.US)
        val clsLower = dialogFragment.javaClass.name.lowercase(Locale.US)
        val matchCount = PROMO_KEYWORDS.count { kw -> kw in lowerText || kw in clsLower }
        val isPromo = matchCount >= 2 ||
            "allforu" in lowerText ||
            "allforu" in clsLower ||
            "t.me/" in lowerText ||
            "monthly support goal" in lowerText ||
            ("telegram" in lowerText && ("donate" in lowerText || "maybe later" in lowerText || "join" in lowerText)) ||
            ("promo" in clsLower && "dialog" in clsLower)

        if (!isPromo) return

        val signature = buildPromoSignature(lowerText, clsLower)
        val shouldDismiss: Boolean
        synchronized(LOCK) {
            val active = activePromoRef?.get()
            if (active === dialogFragment) {
                // Already approved once for this exact dialog instance.
                return
            }
            val shown = ensureLoaded(appCtx)
            if (signature in shown || (active != null && active.isAdded)) {
                shouldDismiss = true
            } else {
                // First time ever seeing this promo across all plugins -> show ONCE and remember forever.
                shown.add(signature)
                persistSignatures(appCtx, shown)
                activePromoRef = WeakReference(dialogFragment)
                activePromoSignature = signature
                shouldDismiss = false
            }
        }

        if (shouldDismiss) {
            Log.i(TAG, "Suppressed duplicate/repeat plugin promo sheet ($signature)")
            runCatching { dialog.window?.decorView?.alpha = 0f }
            runCatching { dialog.hide() }
            rootView.post {
                runCatching { dialog.dismiss() }
                runCatching { dialogFragment.dismissAllowingStateLoss() }
            }
        }
    }

    private fun buildPromoSignature(lowerText: String, clsLower: String): String {
        if ("allforu" in lowerText || "allforu" in clsLower) {
            return "brand:allforu"
        }
        TG_HANDLE_REGEX.find(lowerText)?.groupValues?.getOrNull(1)?.lowercase(Locale.US)?.let { handle ->
            return "tg:$handle"
        }
        // Normalize digits so live donation progress counters ($8.04 -> $12.00) don't re-trigger popups.
        val normalizedWords = lowerText
            .replace(Regex("""[^a-z\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 3 }
            .distinct()
            .take(12)
            .joinToString("_")
        val seed = normalizedWords.ifBlank { clsLower.substringAfterLast('.') }
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        return "hash:" + digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun ensureLoaded(appCtx: Context): MutableSet<String> {
        cachedShownSignatures?.let { return it }
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = prefs.getStringSet(KEY_SHOWN_SIGNATURES, emptySet()).orEmpty().toMutableSet()
        cachedShownSignatures = loaded
        return loaded
    }

    private fun persistSignatures(appCtx: Context, set: Set<String>) {
        runCatching {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_SHOWN_SIGNATURES, HashSet(set))
                .apply()
        }
    }
}
