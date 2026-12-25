package com.dompetjatah.app.update

import com.dompetjatah.app.t
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import com.dompetjatah.app.BuildConfig
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UpdateStatus { Idle, Disabled, Checking, Downloading, Ready, Installing, UpToDate, NotPublished, Error }

data class UpdateState(
    val status: UpdateStatus = UpdateStatus.Idle,
    val version: String? = null,
    val percent: Int = 0,
    val error: String? = null,
    /** Wall clock of the last answer from GitHub; 0 before the first one. */
    val checkedAt: Long = 0,
) {
    val busy: Boolean
        get() = status == UpdateStatus.Checking || status == UpdateStatus.Downloading || status == UpdateStatus.Installing
}

/** GitHub was reached and refused, so the connection is fine. */
internal class HttpError(val code: Int) : IOException("HTTP $code")

internal fun afterFailure(state: UpdateState, error: IOException): UpdateState = when {
    // Still checking, so the missing file is latest.json: that release came before this updater.
    error is HttpError && error.code == HttpURLConnection.HTTP_NOT_FOUND && state.status == UpdateStatus.Checking ->
        state.copy(status = UpdateStatus.NotPublished, version = null, error = null)
    error is HttpError ->
        state.copy(status = UpdateStatus.Error, error = t("GitHub sedang bermasalah (kode {0}). Coba lagi nanti.", error.code), percent = 0)
    else ->
        state.copy(status = UpdateStatus.Error, error = t("Pembaruan belum bisa diperiksa atau diunduh. Periksa koneksi internet, lalu coba lagi."), percent = 0)
}

/**
 * Updates from GitHub Releases, the same flow as the DEN POS desktop app: check
 * and download quietly while the app is open, install when the person asks.
 * Unlike the desktop app it never installs on leaving: Play Protect then puts
 * its dialog over whatever the person opened next. How to release: UPDATER.md.
 *
 * Lives as long as the process, not a screen, because the installer answers
 * through [UpdateReceiver].
 */
object Updater {
    private const val CHECK_INTERVAL = 4 * 60 * 60 * 1000L
    private const val TIMEOUT = 20_000
    private const val MAX_MANIFEST = 16 * 1024

    // One thread: the steps of an update never overlap.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(
        // A debug build would be replaced by the released app.
        UpdateState(if (BuildConfig.DEBUG) UpdateStatus.Disabled else UpdateStatus.Idle),
    )
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Volatile
    private var lastCheck = 0L

    @Volatile
    private var apk: File? = null

    /** On every return to the app; asks GitHub at most once per [CHECK_INTERVAL]. */
    fun onAppVisible(context: Context) {
        UpdateReceiver.clearAnnouncement(context)
        val now = SystemClock.elapsedRealtime()
        if (lastCheck == 0L || now - lastCheck >= CHECK_INTERVAL) check(context)
    }

    fun check(context: Context) {
        val before = _state.value
        if (before.busy || before.status == UpdateStatus.Ready || before.status == UpdateStatus.Disabled) return
        lastCheck = SystemClock.elapsedRealtime()
        _state.value = before.copy(status = UpdateStatus.Checking, error = null)
        val folder = File(context.applicationContext.cacheDir, "update")
        scope.launch {
            try {
                val manifest = open(UpdateManifest.URL) { UpdateManifest.parse(readText(it)) }
                    ?: throw IOException("latest.json is not valid")
                _state.update { it.copy(checkedAt = System.currentTimeMillis()) }
                if (manifest.versionCode <= BuildConfig.VERSION_CODE) {
                    folder.deleteRecursively()
                    _state.update { it.copy(status = UpdateStatus.UpToDate, version = null) }
                    return@launch
                }
                _state.update { it.copy(status = UpdateStatus.Downloading, version = manifest.versionName, percent = 0) }
                apk = download(manifest, folder)
                _state.update { it.copy(status = UpdateStatus.Ready, percent = 100) }
            } catch (error: IOException) {
                // The next return to the app tries again.
                lastCheck = 0L
                _state.update { afterFailure(it, error) }
            }
        }
    }

    /** Android asks for the install permission the first time, then may add its own checks. */
    fun install(context: Context) {
        scope.launch { commit(context.applicationContext) }
    }

    private fun commit(context: Context) {
        val file = apk ?: return
        if (_state.value.status != UpdateStatus.Ready) return
        _state.update { it.copy(status = UpdateStatus.Installing) }
        val installer = context.packageManager.packageInstaller
        var id = -1
        try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(file.length())
                // They already pressed "Pasang"; Android 12+ can skip asking a second time.
                if (Build.VERSION.SDK_INT >= 31) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val result = Intent(context, UpdateReceiver::class.java)
                // Mutable: the installer adds its answer to this intent.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                session.commit(PendingIntent.getBroadcast(context, id, result, flags).intentSender)
            }
        } catch (_: IOException) {
            abandon(installer, id)
            // Cache cleared by the phone, or no room left: the next check downloads again.
            apk = null
            fail(t("Pembaruan tidak bisa disiapkan. Periksa ruang penyimpanan, lalu cek lagi."))
        } catch (_: SecurityException) {
            abandon(installer, id)
            fail(t("Android tidak mengizinkan pemasangan ini."))
        }
    }

    private fun abandon(installer: PackageInstaller, id: Int) {
        if (id != -1) runCatching { installer.abandonSession(id) }
    }

    /** Android's dialog is up, or was cancelled: the download stays ready. */
    internal fun onWaiting() = _state.update { it.copy(status = UpdateStatus.Ready, error = null) }

    internal fun fail(message: String) = _state.update { it.copy(status = UpdateStatus.Error, error = message, percent = 0) }

    private fun download(manifest: UpdateManifest, folder: File): File {
        val target = File(folder, "${manifest.versionCode}.apk")
        if (target.length() == manifest.size && target.inputStream().use(::sha256) == manifest.sha256) return target
        folder.deleteRecursively()
        folder.mkdirs()
        val part = File(folder, "part")
        open(manifest.apkUrl) { input ->
            part.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > manifest.size) throw IOException("larger than announced")
                    out.write(buffer, 0, read)
                    val percent = (total * 100 / manifest.size).toInt()
                    if (percent != _state.value.percent) _state.update { it.copy(percent = percent) }
                }
            }
        }
        if (part.inputStream().use(::sha256) != manifest.sha256) throw IOException("checksum differs")
        if (!part.renameTo(target)) throw IOException("cannot keep the download")
        return target
    }

    private fun <T> open(url: String, read: (InputStream) -> T): T {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT
            connection.readTimeout = TIMEOUT
            connection.useCaches = false
            // Android's default names the phone model; GitHub does not need it.
            connection.setRequestProperty("User-Agent", "Dompet-DEN/${BuildConfig.VERSION_NAME}")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw HttpError(connection.responseCode)
            return connection.inputStream.use(read)
        } finally {
            connection.disconnect()
        }
    }

    private fun readText(input: InputStream): String {
        val bytes = ByteArray(MAX_MANIFEST)
        var length = 0
        while (length < bytes.size) {
            val read = input.read(bytes, length, bytes.size - length)
            if (read < 0) break
            length += read
        }
        return String(bytes, 0, length, Charsets.UTF_8)
    }

    internal fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
