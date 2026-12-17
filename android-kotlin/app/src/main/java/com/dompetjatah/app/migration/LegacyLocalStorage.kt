package com.dompetjatah.app.migration

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume

/**
 * Reads the Capacitor build's localStorage out of the WebView still on the device.
 *
 * The web app stored everything under the origin `https://localhost`, so the only
 * way to read it is a WebView on that exact origin. The page it loads is served
 * from this file; every other request is refused, and the app has no INTERNET
 * permission, so nothing can leave the device.
 *
 * The raw result is returned untouched: the caller writes those bytes to disk
 * before it tries to understand them.
 */
object LegacyLocalStorage {

    private const val TAG = "LegacyMigration"
    private const val ORIGIN = "https://localhost/"

    const val KEY_STATE = "dompet-jatah-v1"
    const val KEY_THEME = "dompet-jatah-theme"
    const val KEY_FONT = "dompet-jatah-font"

    /** Distinct from an empty snapshot: a timed-out read must not look like "no data". */
    sealed class Result {
        data class Ok(val state: String?, val theme: String?, val font: String?) : Result()
        data object Unavailable : Result()
    }

    /** Minimal page: no scripts of its own, only the three reads below. */
    private val PAGE = "<!doctype html><html><head><meta charset=\"utf-8\"></head><body></body></html>"

    /**
     * True when the old app's document is physically present in the WebView store.
     *
     * The leveldb files are plain files on disk; the key is stored as text inside
     * them. Searching the bytes answers the exact question that matters: "did the
     * old app ever save a document here?" That is different from "does a WebView
     * profile exist", which is also true after a first launch that saved nothing.
     */
    fun legacyDocumentOnDisk(context: Context): Boolean {
        val levelDb = File(context.dataDir, "app_webview/Default/Local Storage/leveldb")
        val files = levelDb.listFiles() ?: return false
        val needle = KEY_STATE.toByteArray(StandardCharsets.UTF_8)
        for (file in files) {
            if (!file.isFile) continue
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            // A leveldb value can be UTF-16 encoded, so look for both spellings.
            if (contains(bytes, needle) || contains(bytes, toUtf16(KEY_STATE))) return true
        }
        return false
    }

    private fun contains(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (start in 0..haystack.size - needle.size) {
            for (offset in needle.indices) {
                if (haystack[start + offset] != needle[offset]) continue@outer
            }
            return true
        }
        return false
    }

    private fun toUtf16(value: String): ByteArray {
        val out = ByteArray(value.length * 2)
        for ((index, character) in value.withIndex()) {
            out[index * 2] = (character.code and 0xFF).toByte()
            out[index * 2 + 1] = ((character.code shr 8) and 0xFF).toByte()
        }
        return out
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun read(context: Context): Result = withContext(Dispatchers.Main.immediate) {
        readOnMain(context)
    }

    /**
     * WebView can only be created and driven from the main thread, so the whole
     * read runs there. It is bounded by three calls and no rendering, so it does
     * not block on anything the user can see.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun readOnMain(context: Context): Result = suspendCancellableCoroutine { continuation ->
        var resumed = false
        fun finish(value: Result) {
            if (resumed) return
            resumed = true
            if (continuation.isActive) continuation.resume(value)
        }

        val webView = try {
            WebView(context.applicationContext)
        } catch (error: Throwable) {
            Log.w(TAG, "WebView unavailable; legacy data cannot be read on this device.", error)
            finish(Result.Unavailable)
            return@suspendCancellableCoroutine
        }

        webView.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            databaseEnabled = false
            domStorageEnabled = true
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (request.url.host != "localhost") {
                    return WebResourceResponse(
                        "text/plain", "utf-8", 403, "Blocked",
                        mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(ByteArray(0)),
                    )
                }
                return WebResourceResponse(
                    "text/html", "utf-8", 200, "OK",
                    mapOf("Cache-Control" to "no-store"),
                    ByteArrayInputStream(PAGE.toByteArray(StandardCharsets.UTF_8)),
                )
            }

            override fun onPageFinished(view: WebView, url: String?) {
                Log.i(TAG, "onPageFinished: $url")
                if (url == null || !url.startsWith(ORIGIN)) return
                val script = "(function(){try{return JSON.stringify({" +
                    "state:localStorage.getItem('$KEY_STATE')," +
                    "theme:localStorage.getItem('$KEY_THEME')," +
                    "font:localStorage.getItem('$KEY_FONT')" +
                    "});}catch(e){return '{\"error\":true}';}})();"
                view.evaluateJavascript(script) { raw ->
                    Log.i(TAG, "raw length=${raw?.length ?: -1}")
                    val parsed = parse(raw)
                    finish(
                        if (parsed == null) Result.Unavailable
                        else Result.Ok(parsed.first, parsed.second, parsed.third),
                    )
                    view.destroy()
                }
            }

            @Deprecated("Required on API 21-23.")
            override fun shouldOverrideUrlLoading(view: WebView, url: String?): Boolean =
                url == null || !url.startsWith(ORIGIN)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                !request.url.toString().startsWith(ORIGIN)
        }

        webView.loadUrl(ORIGIN)
    }

    /** Returns null when the payload cannot be decoded (a failed read, not "no data"). */
    internal fun parse(raw: String?): Triple<String?, String?, String?>? {
        if (raw == null || raw == "null") return null
        return try {
            // The value is a JSON string that itself contains JSON, so decode twice.
            val decoded = org.json.JSONTokener(raw).nextValue()
            if (decoded !is String) return null
            val json = org.json.JSONObject(decoded)
            if (json.optBoolean("error", false)) return null
            // Field names match the object the injected script builds, not the
            // localStorage keys themselves.
            Triple(
                json.stringOrNull("state"),
                json.stringOrNull("theme"),
                json.stringOrNull("font"),
            )
        } catch (error: Exception) {
            Log.w(TAG, "Legacy localStorage payload could not be decoded", error)
            null
        }
    }

    private fun org.json.JSONObject.stringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key) else null
}
