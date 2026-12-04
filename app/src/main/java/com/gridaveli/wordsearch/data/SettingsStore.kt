package com.gridaveli.wordsearch.data

import android.content.Context
import com.gridaveli.wordsearch.core.Language
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val puzzleLanguage: Language,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val sound: Boolean = true,
    val haptics: Boolean = true,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        puzzleLanguage = Language.fromCode(prefs.getString(KEY_LANG, null))
            ?: Language.fromCode(Locale.getDefault().toLanguageTag())
            ?: Language.ENGLISH,
        theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
        sound = prefs.getBoolean(KEY_SOUND, true),
        haptics = prefs.getBoolean(KEY_HAPTICS, true),
    )

    fun save(s: Settings) {
        prefs.edit()
            .putString(KEY_LANG, s.puzzleLanguage.code)
            .putString(KEY_THEME, s.theme.name)
            .putBoolean(KEY_SOUND, s.sound)
            .putBoolean(KEY_HAPTICS, s.haptics)
            .commit() // synchronous: survives an immediate process kill
    }

    private companion object {
        const val KEY_LANG = "puzzle_language"
        const val KEY_THEME = "theme"
        const val KEY_SOUND = "sound"
        const val KEY_HAPTICS = "haptics"
    }
}
