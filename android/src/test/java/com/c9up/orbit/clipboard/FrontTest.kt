package com.c9up.orbit.clipboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whether an empty clipboard on Android 13 reads as a refusal, from what the app's lifecycle says. */
class FrontTest {
    private fun refused(front: Front, windowFocused: Boolean) = ClipText.refused(33, front.focused(windowFocused))

    @Test
    fun takesAnEmptyClipboardUnderTheAppsOwnDialogForEmpty() {
        val front = Front()
        front.onHostResume()
        // The dialog has the focus, the activity's window not; the activity
        // stays resumed and Android lets the app read: nothing to paste.
        assertFalse(refused(front, windowFocused = false))
    }

    @Test
    fun takesAnEmptyClipboardWithAnotherAppInFrontForARefusal() {
        val front = Front()
        front.onHostResume()
        front.onHostPause()
        assertTrue(refused(front, windowFocused = false))
        front.onHostResume()
        front.onHostDestroy()
        assertTrue(refused(front, windowFocused = false))
    }

    @Test
    fun trustsTheWindowFocusOfAnActivityResumedBeforeItWasFollowed() {
        assertFalse(refused(Front(), windowFocused = true))
        assertTrue(refused(Front(), windowFocused = false))
    }
}
