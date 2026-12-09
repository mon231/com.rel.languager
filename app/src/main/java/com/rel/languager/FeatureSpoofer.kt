package com.rel.languager

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.lang.reflect.Constructor
import java.util.Locale

/**
 * Modern libxposed (API 102) entry point.
 *
 * The language decision is read from framework-managed remote preferences on every hook
 * invocation, so toggling the global language or adding a per-app override in the module app
 * takes effect in already running target processes without a restart or re-hook.
 */
class FeatureSpoofer : XposedModule() {

    companion object {
        private const val TAG = "Languager"
    }

    @Volatile
    private var forcedLocale: Locale? = null

    private lateinit var targetPackage: String

    override fun onPackageReady(param: PackageReadyParam) {
        if (!param.isFirstPackage) return

        targetPackage = param.packageName
        if (targetPackage == moduleApplicationInfo.packageName) return

        val prefs = getRemotePreferences(Constants.PREFS_GROUP)
        updateLocale()
        prefs.registerOnSharedPreferenceChangeListener { _, _ -> updateLocale() }

        installHooks()
    }

    private fun updateLocale() {
        val prefs = getRemotePreferences(Constants.PREFS_GROUP)
        // Per-app override wins; a blank/system-default value means "not configured",
        // in which case the app falls back to the global language.
        val perApp = prefs.getString(targetPackage, null)
        val code = perApp?.takeIf { it.isNotBlank() && it != Constants.DEFAULT_LANGUAGE }
            ?: prefs.getString(Constants.PREF_GLOBAL_LANGUAGE, Constants.DEFAULT_LANGUAGE)
        forcedLocale = if (code.isNullOrBlank() || code == Constants.DEFAULT_LANGUAGE) {
            null
        } else {
            Locale.forLanguageTag(code)
        }
    }

    @Suppress("DEPRECATION")
    private fun installHooks() {
        safeHook("Locale.getDefault()") {
            hook(Locale::class.java.getDeclaredMethod("getDefault")).intercept { chain ->
                forcedLocale ?: chain.proceed()
            }
        }
        safeHook("Locale.getDefault(Category)") {
            hook(Locale::class.java.getDeclaredMethod("getDefault", Locale.Category::class.java))
                .intercept { chain -> forcedLocale ?: chain.proceed() }
        }

        safeHook("Resources.getConfiguration()") {
            hook(Resources::class.java.getDeclaredMethod("getConfiguration")).intercept { chain ->
                val config = chain.proceed() as Configuration
                forcedLocale?.let { config.locale = it }
                config
            }
        }

        safeHook("Resources.updateConfiguration()") {
            hook(
                Resources::class.java.getDeclaredMethod(
                    "updateConfiguration",
                    Configuration::class.java,
                    android.util.DisplayMetrics::class.java
                )
            ).intercept { chain ->
                forcedLocale?.let { (chain.getArg(0) as Configuration).locale = it }
                chain.proceed()
            }
        }

        safeHook("Configuration.setLocale()") {
            hook(
                Configuration::class.java.getDeclaredMethod("setLocale", Locale::class.java)
            ).intercept { chain ->
                val result = chain.proceed()
                forcedLocale?.let { (chain.thisObject as Configuration).locale = it }
                result
            }
        }

        safeHook("Resources.getSystem()") {
            hook(Resources::class.java.getDeclaredMethod("getSystem")).intercept { chain ->
                val resources = chain.proceed() as Resources
                forcedLocale?.let { resources.configuration.locale = it }
                resources
            }
        }

        safeHook("Configuration.<init>()") {
            hook(Configuration::class.java.getDeclaredConstructor()).intercept { chain ->
                val result = chain.proceed()
                forcedLocale?.let { (chain.thisObject as Configuration).locale = it }
                result
            }
        }

        safeHook("Configuration.<init>(Configuration)") {
            val ctor: Constructor<Configuration> =
                Configuration::class.java.getDeclaredConstructor(Configuration::class.java)
            hook(ctor).intercept { chain ->
                val result = chain.proceed()
                forcedLocale?.let { (chain.thisObject as Configuration).locale = it }
                result
            }
        }

        safeHook("Configuration.getLocales()") {
            hook(Configuration::class.java.getDeclaredMethod("getLocales")).intercept { chain ->
                val locale = forcedLocale ?: return@intercept chain.proceed()
                LocaleList(locale)
            }
        }

        safeHook("Configuration.setLocales()") {
            hook(
                Configuration::class.java.getDeclaredMethod(
                    "setLocales",
                    LocaleList::class.java
                )
            ).intercept { chain ->
                val locale = forcedLocale
                if (locale != null) {
                    chain.proceed(arrayOf<Any>(LocaleList(locale)))
                } else {
                    chain.proceed()
                }
            }
        }

        safeHook("LocaleList.getDefault()") {
            hook(LocaleList::class.java.getDeclaredMethod("getDefault")).intercept { chain ->
                val locale = forcedLocale ?: return@intercept chain.proceed()
                LocaleList(locale)
            }
        }

        safeHook("LocaleList.getAdjustedDefault()") {
            hook(LocaleList::class.java.getDeclaredMethod("getAdjustedDefault")).intercept { chain ->
                val locale = forcedLocale ?: return@intercept chain.proceed()
                LocaleList(locale)
            }
        }
    }

    private inline fun safeHook(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "Failed to hook $name", t)
        }
    }
}
