package com.c9up.orbit.clipboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import com.c9up.orbit.modules.OrbitContext
import com.c9up.orbit.modules.OrbitLifecycleListener
import com.c9up.orbit.modules.OrbitMethod
import com.c9up.orbit.modules.OrbitModule
import com.c9up.orbit.modules.OrbitPromise
import java.io.FileNotFoundException
import java.util.concurrent.Executors

/**
 * The system clipboard, as `@c9up/orbit-clipboard` reads and writes it on a
 * phone: plain text only. Android lets an app read the clipboard only while it
 * has focus (10+) and tells the user when it reads what another app copied
 * (12+), as a browser asks.
 */
class OrbitClipboardModule(context: OrbitContext) : OrbitModule(context), OrbitLifecycleListener {
    /** Where reads run, one after another. */
    private val reader = Executors.newSingleThreadExecutor { Thread(it, "orbit-clipboard").apply { isDaemon = true } }

    /** Whether the app is in front, which tells a refused read from an empty clipboard. */
    private val front = Front()

    init {
        // The registry drops this listener with the module (OrbitModules.reset).
        context.addLifecycleListener(this)
    }

    override fun onHostResume() = front.onHostResume()

    override fun onHostPause() = front.onHostPause()

    override fun onHostDestroy() = front.onHostDestroy()

    private fun manager(): ClipboardManager? =
        context.applicationContext.getSystemService(ClipboardManager::class.java)

    @OrbitMethod
    fun writeText(text: String, promise: OrbitPromise) {
        // Some vendors' clipboard services expect the main thread.
        context.runOnUiThread {
            val clipboard = manager()
            if (clipboard == null) {
                promise.reject(UNAVAILABLE, "this device has no clipboard service")
                return@runOnUiThread
            }
            try {
                clipboard.setPrimaryClip(ClipData.newPlainText("text", text))
                promise.resolve(null)
            } catch (error: SecurityException) {
                promise.reject(DENIED, error.message ?: "writing the clipboard was refused", error)
            }
        }
    }

    @OrbitMethod
    fun readText(promise: OrbitPromise) {
        // Off the UI thread, and off the modules' thread every module shares:
        // an item may be a content:// URI whose stream is slow, or never ends.
        reader.execute {
            val clipboard = manager()
            if (clipboard == null) {
                promise.reject(UNAVAILABLE, "this device has no clipboard service")
                return@execute
            }
            try {
                val clip = clipboard.primaryClip
                if (clip == null || clip.itemCount == 0) {
                    // Out of focus, Android 10+ hands back no clip, not an error.
                    val focused = front.focused(context.currentActivity?.hasWindowFocus() == true)
                    if (ClipText.refused(Build.VERSION.SDK_INT, focused)) {
                        promise.reject(DENIED, "reading the clipboard was refused: the app is not in focus")
                    } else {
                        promise.resolve("")
                    }
                } else {
                    promise.resolve(text(clip.getItemAt(0)))
                }
            } catch (error: SecurityException) {
                // Read refused with an exception (some vendors, older systems).
                promise.reject(DENIED, error.message ?: "reading the clipboard was refused", error)
            } catch (error: ClipText.TooLarge) {
                promise.reject(TOO_LARGE, error.message, error)
            } catch (error: Exception) {
                // A clip larger than binder passes (about 1 MB) fails the
                // system's reply: DeadSystemException. A provider's stream may
                // fail too. Neither may end the app.
                promise.reject(UNAVAILABLE, "the clipboard could not be read (${error.javaClass.simpleName})", error)
            }
        }
    }

    /**
     * An item as text, as `ClipData.Item.coerceToText` makes it, except that a
     * URI's stream is read only up to [ClipText.MAX_CHARS]: coerceToText reads
     * it whole, so any app could put a huge file on the clipboard and end ours.
     */
    private fun text(item: ClipData.Item): String {
        item.text?.let { return it.toString() }
        val uri = item.uri
        if (uri != null) {
            val descriptor =
                try {
                    context.applicationContext.contentResolver.openTypedAssetFileDescriptor(uri, "text/*", null)
                } catch (error: FileNotFoundException) {
                    null
                } catch (error: SecurityException) {
                    null
                }
            return descriptor?.use { ClipText.read(it.createInputStream()) } ?: ClipText.unopened(uri.scheme, uri.toString())
        }
        return item.intent?.toUri(Intent.URI_INTENT_SCHEME) ?: ""
    }

    companion object {
        const val NAME = "OrbitClipboard"
        const val UNAVAILABLE = "E_ORBIT_CLIPBOARD_UNAVAILABLE"
        const val DENIED = "E_ORBIT_CLIPBOARD_DENIED"
        const val TOO_LARGE = "E_ORBIT_CLIPBOARD_TOO_LARGE"
    }
}
