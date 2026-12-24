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

    val apkUrl: String get() = "$REPOSITORY/releases/download/v$versionName/Dompet-DEN-$versionName.apk"

    companion object {
        const val REPOSITORY = "https://github.com/Danzel5005/Money-Management"
        const val URL = "$REPOSITORY/releases/latest/download/latest.json"

        /** The APK is about 4 MB; anything near this is not our file. */
        private const val MAX_SIZE = 100L * 1024 * 1024
        private val VERSION = Regex("""\d+\.\d+\.\d+""")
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
