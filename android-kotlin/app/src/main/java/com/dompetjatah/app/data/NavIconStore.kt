package com.dompetjatah.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The user's own navigation icons: one small square PNG per page in
 * `filesDir/nav_icons`, its path remembered in [AppearancePrefs].
 *
 * Every function here touches the disk, so call them off the main thread. The
 * files are not part of the JSON backup; a missing file simply means the built-in
 * icon is used.
 */
class NavIconStore(private val context: Context, private val prefs: AppearancePrefs) {

    private val folder get() = folder(context.filesDir)

    /** Copies, crops and shrinks the picked picture. False when it cannot be read. */
    fun save(view: String, source: Uri): Boolean = runCatching {
        val bitmap = decode(source) ?: return false
        val square = squareIcon(bitmap)
        val target = fileFor(context.filesDir, view)
        folder.mkdirs()
        // Written beside the old icon first, so a failure never leaves half a file.
        val draft = File(folder, "$view.tmp")
        draft.outputStream().use { square.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!draft.renameTo(target)) {
            draft.copyTo(target, overwrite = true)
            draft.delete()
        }
        prefs.setNavIconPath(view, target.absolutePath)
        true
    }.getOrDefault(false)

    fun reset(view: String) {
        fileFor(context.filesDir, view).delete()
        prefs.setNavIconPath(view, null)
    }

    /** The icon ready to draw, or null to fall back to the built-in one. */
    fun load(view: String): Bitmap? {
        val file = existing(prefs.navIconPath(view)) ?: return null
        val bitmap = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() ?: return null
        return if (prefs.navIconThemed(view)) silhouette(bitmap) else bitmap
    }

    private fun decode(source: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Applies the photo's rotation by itself.
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sampleFor(info.size.width, info.size.height))
            }
        }
        val bytes = context.contentResolver.openInputStream(source)?.use { it.readBytes() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight) }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val turn = when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn) }, true)
    }

    private fun squareIcon(bitmap: Bitmap): Bitmap {
        val crop = centerCrop(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(bitmap, crop.left, crop.top, crop.side, crop.side)
        val side = min(MAX_SIZE, crop.side)
        return if (side == crop.side) square else Bitmap.createScaledBitmap(square, side, side, true)
    }

    private fun silhouette(bitmap: Bitmap): Bitmap {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return Bitmap.createBitmap(silhouette(pixels, bitmap.width), bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
    }

    data class Crop(val left: Int, val top: Int, val side: Int)

    companion object {
        const val MAX_SIZE = 128
        private const val FOLDER = "nav_icons"

        fun folder(filesDir: File) = File(filesDir, FOLDER)

        fun fileFor(filesDir: File, view: String) = File(folder(filesDir), "$view.png")

        /** File key of a wallet's logo. Hashed, because an id can come from a backup file and must not become a path. */
        fun walletKey(id: String) = "wallet-${UUID.nameUUIDFromBytes(id.toByteArray())}"

        fun existing(path: String?): File? = path?.let(::File)?.takeIf { it.isFile && it.length() > 0 }

        fun centerCrop(width: Int, height: Int): Crop {
            val side = min(width, height)
            return Crop((width - side) / 2, (height - side) / 2, side)
        }

        /** Largest power of two that keeps the short side at or above [MAX_SIZE]. */
        fun sampleFor(width: Int, height: Int): Int {
            var sample = 1
            while (min(width, height) / (sample * 2) >= MAX_SIZE) sample *= 2
            return sample
        }

        /**
         * Pixels whose alpha is the shape, ready to be tinted with one colour. A
         * picture with transparency already is a shape. An opaque one (a photo or a
         * JPG logo) becomes the part that differs from its corner colour; tinting it
         * as is would only give a filled square.
         */
        fun silhouette(pixels: IntArray, width: Int): IntArray {
            if (pixels.any { (it ushr 24) < 250 }) return pixels
            fun luma(p: Int) = ((p shr 16 and 255) * 299 + (p shr 8 and 255) * 587 + (p and 255) * 114) / 1000
            val last = pixels.size - 1
            val corner = listOf(pixels[0], pixels[width - 1], pixels[last - width + 1], pixels[last]).sumOf(::luma) / 4
            val strongest = max(1, pixels.maxOf { abs(luma(it) - corner) })
            return IntArray(pixels.size) { (abs(luma(pixels[it]) - corner) * 255 / strongest shl 24) or 0xFFFFFF }
        }
    }
}
