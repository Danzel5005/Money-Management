package com.dompetjatah.app.native

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.dompetjatah.app.backup.AutoBackup
import com.dompetjatah.app.data.Profiles
import java.io.File
import java.io.IOException

/**
 * Puts a finished file in Download/Dompet DEN, where the phone's file manager
 * shows it and where it stays when the app is removed.
 */
object Downloads {
    const val FOLDER = "Dompet DEN"

    /** Android 10+ lets an app add its own files; before that the user has to allow it. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 29 &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    /** Copies [source] and returns the name it got (a taken name gets a number), or null when it failed. */
    fun save(context: Context, source: File, mime: String): String? = try {
        if (Build.VERSION.SDK_INT >= 29) saveToMediaStore(context, source, mime) else saveToFolder(context, source, mime)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalStateException) {
        // MediaStore throws this when it has run out of free names.
        null
    } finally {
        source.delete()
    }

    @RequiresApi(29)
    private fun saveToMediaStore(context: Context, source: File, mime: String): String? {
        val resolver = context.contentResolver
        val uri = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            },
        ) ?: return null
        var saved = false
        try {
            val output = resolver.openOutputStream(uri) ?: return null
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            // Hidden from other apps until it is complete.
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            saved = true
        } finally {
            if (!saved) resolver.delete(uri, null, null)
        }
        return nameOf(context, uri) ?: source.name
    }

    /** Removes automatic backups beyond the newest seven. Only this app's own files are visible to it. */
    fun pruneBackups(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT < 29) {
                val names = legacyFolder().list().orEmpty().toList()
                AutoBackup.expired(names, Profiles.slug(context)).forEach { File(legacyFolder(), it).delete() }
                return
            }
            val files = HashMap<String, Uri>()
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf("${Environment.DIRECTORY_DOWNLOADS}/$FOLDER/"),
                null,
            )?.use {
                while (it.moveToNext()) files[it.getString(1)] = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, it.getLong(0))
            }
            AutoBackup.expired(files.keys.toList(), Profiles.slug(context)).forEach { context.contentResolver.delete(files.getValue(it), null, null) }
        }
    }

    @Suppress("DEPRECATION")
    private fun legacyFolder() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)

    private fun nameOf(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun saveToFolder(context: Context, source: File, mime: String): String {
        val folder = legacyFolder()
        folder.mkdirs()
        val target = freeName(folder, source.name)
        try {
            source.copyTo(target)
        } catch (error: IOException) {
            target.delete()
            throw error
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(mime), null)
        return target.name
    }

    fun freeName(folder: File, name: String): File {
        val base = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.')
        return generateSequence(0) { it + 1 }
            .map { File(folder, if (it == 0) name else "$base ($it).$extension") }
            .first { !it.exists() }
    }
}
