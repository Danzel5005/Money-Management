package com.dompetjatah.app.data

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import com.dompetjatah.app.t
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Profile(val id: Int, val name: String)

/**
 * Who uses the app. Everything one profile saves (document, settings, PIN, capture
 * queue) goes through its own [Context], so the stores never need to know about profiles.
 *
 * The first profile is the app as it was before profiles: same files, same names.
 */
object Profiles {
    const val FIRST = 1

    /** Ids are slots, because res/xml/backup_rules.xml has to name every secret file. */
    const val MAX = 8

    /** The extra on alarms and notifications that says whose they are. */
    const val EXTRA = "profile"
    private const val PREFS = "dompet-jatah-profiles"
    private const val KEY_LIST = "list"
    private const val KEY_ACTIVE = "active"

    /** The app's own context, never a profile's. */
    internal fun app(context: Context): Context =
        context.applicationContext.let { if (it is ProfileContext) it.baseContext else it }

    private fun prefs(context: Context) = app(context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun list(context: Context): List<Profile> {
        val saved = parse(prefs(context).getString(KEY_LIST, null))
        return if (saved.any { it.id == FIRST }) saved else listOf(Profile(FIRST, t("Profil utama"))) + saved
    }

    internal fun parse(raw: String?): List<Profile> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).map { array.getJSONObject(it) }.map { Profile(it.getInt("id"), it.getString("name")) }
            .filter { it.id in FIRST..MAX }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    internal fun write(profiles: List<Profile>): String =
        JSONArray(profiles.map { JSONObject().put("id", it.id).put("name", it.name) }).toString()

    private fun save(context: Context, profiles: List<Profile>) =
        prefs(context).edit().putString(KEY_LIST, write(profiles)).commit()

    fun active(context: Context): Int {
        val id = prefs(context).getInt(KEY_ACTIVE, FIRST)
        return if (list(context).any { it.id == id }) id else FIRST
    }

    fun setActive(context: Context, id: Int) {
        prefs(context).edit().putInt(KEY_ACTIVE, id).commit()
    }

    fun context(context: Context, id: Int): Context = if (id == FIRST) app(context) else ProfileContext(app(context), id)

    @JvmStatic
    fun activeContext(context: Context): Context = context(context, active(context))

    @JvmStatic
    fun allContexts(context: Context): List<Context> = list(context).map { context(context, it.id) }

    /** The profile an alarm belongs to; null when it was deleted since. */
    @JvmStatic
    fun ofIntent(context: Context, intent: Intent): Context? {
        val id = intent.getIntExtra(EXTRA, FIRST)
        return if (list(context).any { it.id == id }) context(context, id) else null
    }

    @JvmStatic
    fun idOf(context: Context): Int = (context as? ProfileContext)?.id ?: FIRST

    /** Keeps the alarms and notices of two profiles apart; the first keeps the numbers it always had. */
    @JvmStatic
    fun slot(context: Context, code: Int): Int = code + (idOf(context) - FIRST) * 100

    /** Says whose reminder it is, once there is more than one profile. */
    @JvmStatic
    fun label(context: Context, title: String): String {
        val profiles = list(context)
        val name = profiles.firstOrNull { it.id == idOf(context) }?.name
        return if (profiles.size < 2 || name == null) title else "$name: $title"
    }

    fun locked(context: Context, id: Int): Boolean = LockPrefs(context(context, id)).enabled

    /** For file names: "Uang Kerja" becomes `uang-kerja`. Null for the first profile, whose names stay as they were. */
    fun slug(context: Context): String? = idOf(context).takeIf { it != FIRST }?.let { id ->
        list(context).firstOrNull { it.id == id }?.let(::slug)
    }

    internal fun slug(profile: Profile): String =
        profile.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "profil${profile.id}" }

    /** What is wrong with [name] for the profile [id] (null for a new one), or null when it is fine. */
    fun problem(profiles: List<Profile>, name: String, id: Int?): String? {
        val candidate = Profile(id ?: 0, name.trim())
        return when {
            candidate.name.isEmpty() -> t("Isi nama profil.")
            // Compared as file names, so two profiles never share the same backups.
            profiles.any { it.id != id && (it.name.equals(candidate.name, true) || slug(it) == slug(candidate)) } ->
                t("Nama ini sudah dipakai profil lain.")
            else -> null
        }
    }

    /** Null when every slot is taken or the phone could not write it. */
    fun create(context: Context, name: String): Int? {
        val profiles = list(context)
        val id = (FIRST..MAX).firstOrNull { slot -> profiles.none { it.id == slot } } ?: return null
        val own = context(context, id)
        // Whatever a half-finished deletion left behind must not show up here.
        clear(own)
        DocumentStore(own).markMigrated()
        // Looks carry over, so an English app does not turn Indonesian; the rest starts fresh.
        val from = AppearancePrefs(activeContext(context))
        AppearancePrefs(own).apply { theme = from.theme; font = from.font; language = from.language; glass = from.glass }
        return if (save(context, profiles + Profile(id, name.trim()))) id else null
    }

    fun rename(context: Context, id: Int, name: String): Boolean =
        save(context, list(context).map { if (it.id == id) it.copy(name = name.trim()) else it })

    /** The first profile cannot go: its files are the app's own. */
    fun delete(context: Context, id: Int): Boolean {
        if (id == FIRST) return false
        if (!save(context, list(context).filterNot { it.id == id })) return false
        clear(context(context, id))
        return true
    }

    private fun clear(own: Context) {
        own.filesDir.deleteRecursively()
        for (name in PREFERENCES) own.deleteSharedPreferences(name)
        own.deleteDatabase(DATABASE)
    }

    private const val DATABASE = "auto_capture.db"

    /** Every preference file a profile can have. ProfilesTest compares this with the source. */
    internal val PREFERENCES = listOf(
        LockPrefs.SECRETS, "auto_capture_prefs", "dompet-jatah-appearance", "dompet-jatah-widget",
        "dompet-jatah-notifications", "dompet-jatah-calendar",
    )

    internal fun fileName(name: String, id: Int) = "$name-p$id"

    private class ProfileContext(base: Context, val id: Int) : ContextWrapper(base) {
        // Stores ask for the application context; it has to stay this profile's.
        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(name: String, mode: Int) = super.getSharedPreferences(fileName(name, id), mode)

        override fun deleteSharedPreferences(name: String) = super.deleteSharedPreferences(fileName(name, id))

        override fun getFilesDir(): File = File(super.getFilesDir(), "profiles/$id").apply { mkdirs() }

        // Outside every backup, like the first profile's database.
        override fun getDatabasePath(name: String): File =
            if (name.startsWith("/")) File(name) else File(super.getNoBackupFilesDir(), "p$id-$name")

        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?): SQLiteDatabase =
            super.openOrCreateDatabase(getDatabasePath(name).path, mode, factory)

        override fun openOrCreateDatabase(
            name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?,
        ): SQLiteDatabase = super.openOrCreateDatabase(getDatabasePath(name).path, mode, factory, errorHandler)

        override fun deleteDatabase(name: String): Boolean = SQLiteDatabase.deleteDatabase(getDatabasePath(name))
    }
}
