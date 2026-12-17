package com.rel.languager

object Constants {
    /** Remote preferences group shared with the Xposed framework. */
    const val PREFS_GROUP = "languager_prefs"

    /** Key holding the language tag applied to every app that has no per-app override. */
    const val PREF_GLOBAL_LANGUAGE = "pref_global_language"

    /** "Follow the system locale" sentinel. */
    const val DEFAULT_LANGUAGE = "SYS"
}
