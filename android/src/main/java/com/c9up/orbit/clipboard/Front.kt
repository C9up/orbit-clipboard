package com.c9up.orbit.clipboard

import com.c9up.orbit.modules.OrbitLifecycleListener

/**
 * Whether the app is in front, as Android's clipboard asks it from Android 10:
 * a read is let through when any window of the app's uid has focus. A dialog
 * of the app's own takes the focus from the activity's window, so the
 * activity's window focus alone would take it for another app in front; the
 * activity stays resumed under its own dialog, and is paused when another app
 * comes over it.
 */
internal class Front : OrbitLifecycleListener {
    /** An activity of the app is resumed. Set on the UI thread, read on the reader's. */
    @Volatile private var resumed = false

    override fun onHostResume() {
        resumed = true
    }

    override fun onHostPause() {
        resumed = false
    }

    override fun onHostDestroy() {
        resumed = false
    }

    /**
     * Whether the app counts as in focus. `windowFocused` (the activity's
     * window has focus) covers an activity that resumed before orbit's
     * registry started to follow it.
     */
    fun focused(windowFocused: Boolean): Boolean = resumed || windowFocused
}
