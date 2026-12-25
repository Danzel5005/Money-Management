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

    /** id or en. Indonesian for everyone until they choose otherwise, whatever the phone speaks. */
    var language: String
        get() = if (prefs.getString(KEY_LANGUAGE, "id") == "en") "en" else "id"
        set(value) { prefs.edit().putString(KEY_LANGUAGE, value).apply() }

    /** Whether the expense and income forms ask for a date. */
    var pickDate: Boolean
        get() = prefs.getBoolean(KEY_PICK_DATE, true)
        set(value) { prefs.edit().putBoolean(KEY_PICK_DATE, value).apply() }

    /** Whether a new debt is paid back in fixed monthly instalments. */
    var debtInstalments: Boolean
        get() = prefs.getBoolean(KEY_DEBT_INSTALMENTS, false)
        set(value) { prefs.edit().putBoolean(KEY_DEBT_INSTALMENTS, value).apply() }

    /** liquid, hyper or off: the glass every bar, sheet and picker draws. */
    var glass: String
        get() = prefs.getString(KEY_GLASS, "liquid")?.takeIf { it in GLASS_MODES } ?: "liquid"
        set(value) {
            prefs.edit().putString(KEY_GLASS, if (value in GLASS_MODES) value else "liquid").apply()
        }

    /** Custom navigation icon of one page; null means the built-in one. */
    fun navIconPath(view: String): String? = prefs.getString(KEY_NAV_ICON + view, null)

    fun setNavIconPath(view: String, path: String?) {
        val editor = prefs.edit()
        if (path == null) editor.remove(KEY_NAV_ICON + view) else editor.putString(KEY_NAV_ICON + view, path)
        editor.apply()
    }

    /** True paints the icon in the bar's own colour, false keeps the picture's. */
    fun navIconThemed(view: String): Boolean = prefs.getBoolean(KEY_NAV_THEMED + view, true)

    fun setNavIconThemed(view: String, themed: Boolean) {
        prefs.edit().putBoolean(KEY_NAV_THEMED + view, themed).apply()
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
        private const val KEY_LANGUAGE = "language"
        private const val KEY_DEBT_INSTALMENTS = "debt-instalments"
        private const val KEY_PICK_DATE = "pick-date"
        private const val KEY_GLASS = "glass"
        val GLASS_MODES = setOf("liquid", "hyper", "off")
        private const val KEY_NAV_ICON = "nav-icon-"
        private const val KEY_NAV_THEMED = "nav-icon-themed-"

        val FONT_SCALES = linkedMapOf("xs" to 0.85, "sm" to 0.93, "md" to 1.0, "lg" to 1.12, "xl" to 1.25)
    }
}
