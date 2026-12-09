package com.rel.languager

import java.util.Locale

object LanguageUtils {

    fun getAvailableLanguages(): List<Locale> {
        val localeList = Locale.getAvailableLocales().toMutableList()

        // Filter out locales with empty language tags and sort by display name
        val filteredList =
            localeList.filter { it.toLanguageTag().isNotEmpty() && it.toLanguageTag() != "und" }
                .sortedBy { it.getDisplayName(Locale.getDefault()) }

        // Add default locale at the beginning
        val resultList = mutableListOf<Locale>()
        resultList.add(Locale.getDefault())
        resultList.addAll(filteredList)

        return resultList.distinct().toMutableList()
    }

    /** Human readable label for a stored language tag, or the system-default text for [Constants.DEFAULT_LANGUAGE]. */
    fun getLanguageDisplayLabel(code: String?, systemDefaultLabel: String): String {
        if (code.isNullOrBlank() || code == Constants.DEFAULT_LANGUAGE) {
            return systemDefaultLabel
        }
        val locale = Locale.forLanguageTag(code)
        return "${locale.displayName} ($code)"
    }
}
