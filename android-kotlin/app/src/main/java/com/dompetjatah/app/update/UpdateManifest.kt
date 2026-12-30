package com.dompetjatah.app.update

import org.json.JSONException
import org.json.JSONObject

/**
 * `latest.json`, written by the release workflow and attached to every release.
 *
 * It names a version, not a link: the APK address is built from [REPOSITORY], so
 * the file can never send the app to another site.
 */
data class UpdateManifest(val versionCode: Long, val versionName: String, val size: Long, val sha256: String) {

    val isBeta: Boolean get() = isBetaVersion(versionName)

    val apkUrl: String get() = "$REPOSITORY/releases/download/v$versionName/Dompet-DEN-$versionName.apk"

    companion object {
        const val REPOSITORY = "https://github.com/Danzel5005/Money-Management"
        const val URL = "$REPOSITORY/releases/latest/download/latest.json"

        /**
         * The newest beta's `latest.json`. GitHub's "latest" skips prereleases, so the
         * workflow keeps a copy on one release whose tag never changes.
         */
        const val BETA_URL = "$REPOSITORY/releases/download/jalur-beta/latest.json"

        /** The APK is about 4 MB; anything near this is not our file. */
        private const val MAX_SIZE = 100L * 1024 * 1024
        private val VERSION = Regex("""\d{1,4}\.\d{1,4}\.\d{1,4}(-beta\.\d{1,4})?""")
        private val SHA256 = Regex("[0-9a-f]{64}")

        /** Null when any field is missing or malformed. */
        fun parse(text: String): UpdateManifest? = try {
            val json = JSONObject(text)
            UpdateManifest(
                versionCode = json.getLong("versionCode"),
                versionName = json.getString("versionName"),
                size = json.getLong("size"),
                sha256 = json.getString("sha256"),
            ).takeIf {
                it.versionCode > 0 && it.size in 1..MAX_SIZE &&
                    VERSION.matches(it.versionName) && SHA256.matches(it.sha256)
            }
        } catch (_: JSONException) {
            null
        }
    }
}

fun isBetaVersion(name: String): Boolean = "-beta." in name

/** "2.5.0-beta.1" as people read it. */
fun versionLabel(name: String?): String = name.orEmpty().replace("-beta.", " beta ")

/** Like semantic versions: every beta of 2.5.0 comes before 2.5.0. */
internal fun compareVersions(a: String, b: String): Int {
    fun parts(name: String): List<Int> {
        val (core, beta) = name.split("-beta.").let { it[0] to it.getOrNull(1) }
        return core.split('.').map { it.toIntOrNull() ?: 0 } + (beta?.toIntOrNull() ?: Int.MAX_VALUE)
    }
    return parts(a).zip(parts(b)).firstOrNull { (x, y) -> x != y }?.let { (x, y) -> x.compareTo(y) } ?: 0
}

/**
 * The release to offer, or null when this phone is up to date.
 *
 * Android only looks at the version code, so whoever left the beta gets the first stable
 * release with a higher one. Whoever is still in it must not: a fix such as 2.4.1, released
 * after 2.5.0 beta 1, would take the beta's features away again.
 */
internal fun pickUpdate(
    stable: UpdateManifest,
    beta: UpdateManifest?,
    onBeta: Boolean,
    installedCode: Long,
    installedName: String,
): UpdateManifest? = listOfNotNull(stable.takeUnless { it.isBeta }, beta?.takeIf { onBeta })
    .filter { it.versionCode > installedCode && (!onBeta || compareVersions(it.versionName, installedName) > 0) }
    .maxWithOrNull { a, b -> compareVersions(a.versionName, b.versionName) }
