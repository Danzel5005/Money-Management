package com.dompetjatah.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Theme and text size.
 *
 * Separate from the document because these must be readable before the first
 * frame, and separate from the auto-capture preferences because they belong to
 * the UI, not the notification service.
 */
class AppearancePrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("dompet-jatah-appearance", Context.MODE_PRIVATE)

    var theme: String
        get() = prefs.getString(KEY_THEME, "system")?.let {
            if (it == "light" || it == "dark") it else "system"
        } ?: "system"
        set(value) {
            prefs.edit().putString(KEY_THEME, if (value == "light" || value == "dark") value else "system").apply()
        }

    /** One of xs, sm, md, lg, xl — the five steps the web app shipped. */
    var font: String
        get() = prefs.getString(KEY_FONT, "md")?.let {
            if (FONT_SCALES.containsKey(it)) it else "md"
        } ?: "md"
        set(value) {
            prefs.edit().putString(KEY_FONT, if (FONT_SCALES.containsKey(value)) value else "md").apply()
        }

    /** Seeded from the migrated localStorage values on first run only. */
    fun seedIfAbsent(theme: String?, font: String?) {
        val editor = prefs.edit()
        if (!prefs.contains(KEY_THEME) && (theme == "light" || theme == "dark")) editor.putString(KEY_THEME, theme)
        if (!prefs.contains(KEY_FONT) && font != null && FONT_SCALES.containsKey(font)) editor.putString(KEY_FONT, font)
        editor.apply()
    }

    companion object {
        private const val KEY_THEME = "theme"
        private const val KEY_FONT = "font"

        val FONT_SCALES = linkedMapOf("xs" to 0.85, "sm" to 0.93, "md" to 1.0, "lg" to 1.12, "xl" to 1.25)
    }
}
