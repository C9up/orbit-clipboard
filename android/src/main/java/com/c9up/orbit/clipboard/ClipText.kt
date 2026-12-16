package com.c9up.orbit.clipboard

import java.io.InputStream
import java.io.InputStreamReader

/**
 * The rules of a clipboard read that need no phone: how much text a
 * `content://` item may stream, what stands for one that does not open, and
 * when an empty clipboard is a refusal.
 */
internal object ClipText {
    /**
     * The most characters a read returns. Any app can put on the clipboard a
     * `content://` URI to a file of any size; `ClipData.Item.coerceToText`
     * would read it whole into one string (a 200 MB file ran the app out of
     * memory). A text item never gets near this: the system cannot pass more
     * than about 1 MB through binder.
     */
    const val MAX_CHARS = 1 shl 20

    /** The stream holds more than [MAX_CHARS] characters. */
    class TooLarge(max: Int) : Exception("the clipboard holds more than $max characters of text")

    /** `stream` as UTF-8 text, refused past `max` characters without reading further. */
    fun read(stream: InputStream, max: Int = MAX_CHARS): String {
        val text = StringBuilder()
        val buffer = CharArray(8192)
        InputStreamReader(stream, Charsets.UTF_8).use { reader ->
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                if (text.length + count > max) throw TooLarge(max)
                text.append(buffer, 0, count)
            }
        }
        return text.toString()
    }

    /**
     * What stands for a URI item that does not open as text, as
     * `coerceToText` does: nothing for a local scheme (its name says nothing
     * to the user), else the URI itself.
     */
    fun unopened(scheme: String?, uri: String): String =
        if (scheme == "content" || scheme == "android.resource" || scheme == "file") "" else uri

    /**
     * Whether an empty clipboard is Android refusing the read. From Android 10
     * the system answers an app out of focus with no clip rather than an
     * exception; an app in focus with no clip just has nothing to paste.
     */
    fun refused(sdk: Int, focused: Boolean): Boolean = sdk >= ANDROID_10 && !focused

    private const val ANDROID_10 = 29
}
