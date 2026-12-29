package com.example.data.local

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LanguagePreferences {
    const val LANG_ENGLISH = "en"
    const val LANG_HINDI = "hi"
    private const val PREFS_NAME = "save365_lang_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun loadLanguage(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANGUAGE, LANG_ENGLISH)
        return if (saved == LANG_HINDI) LANG_HINDI else LANG_ENGLISH
    }

    fun saveLanguage(context: Context, languageCode: String) {
        val normalized = if (languageCode == LANG_HINDI) LANG_HINDI else LANG_ENGLISH
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, normalized)
            .apply()
    }

    fun wrapContext(base: Context, languageCode: String = loadLanguage(base)): Context {
        val locale = Locale(languageCode)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }
}
