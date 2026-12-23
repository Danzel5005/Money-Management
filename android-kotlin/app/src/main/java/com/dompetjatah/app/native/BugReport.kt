package com.dompetjatah.app.native

import java.net.URLEncoder

/**
 * A bug report as a prefilled "new issue" page on GitHub.
 *
 * The app has no internet permission and holds no GitHub token (anyone could take
 * it out of the APK), so the browser sends the report, from the user's own account.
 * It carries the user's words, the app version and the phone model. No wallets,
 * amounts or notes.
 */
object BugReport {
    private const val NEW_ISSUE = "https://github.com/Danzel5005/Money-Management/issues/new"
    private const val TITLE_LENGTH = 70

    /** Long enough to explain a bug, short enough for a link GitHub still accepts. */
    const val MAX_LENGTH = 1000

    data class Device(val appVersion: String, val android: String, val phone: String)

    fun title(description: String): String {
        val line = description.trim().lineSequence().first().trim()
        val short = if (line.length <= TITLE_LENGTH) line else line.take(TITLE_LENGTH).trimEnd() + "..."
        return "Bug: $short"
    }

    fun body(description: String, device: Device): String = """
        |### Apa yang terjadi
        |
        |${description.trim()}
        |
        |### Perangkat
        |
        |- Dompet DEN ${device.appVersion}
        |- Android ${device.android}
        |- ${device.phone}
        |
    """.trimMargin()

    fun url(description: String, device: Device): String =
        "$NEW_ISSUE?title=${encode(title(description))}&body=${encode(body(description, device))}"

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
