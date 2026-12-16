package com.c9up.orbit.clipboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

/** An endless stream of `x`, counting what was read from it. */
private class Endless : InputStream() {
  var read = 0L

  override fun read(): Int {
    read++
    return 'x'.code
  }

  override fun read(b: ByteArray, off: Int, len: Int): Int {
    b.fill('x'.code.toByte(), off, off + len)
    read += len
    return len
  }
}

class ClipTextTest {
  private fun utf8(text: String) = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

  @Test
  fun readsTextUpToTheLimit() {
    assertEquals("safety 42 é😀", ClipText.read(utf8("safety 42 é😀")))
    assertEquals("", ClipText.read(utf8("")))
    val full = "y".repeat(ClipText.MAX_CHARS)
    assertEquals(full, ClipText.read(utf8(full)))
  }

  @Test
  fun refusesAStreamPastTheLimit() {
    assertThrows(ClipText.TooLarge::class.java) { ClipText.read(utf8("y".repeat(ClipText.MAX_CHARS + 1))) }
    assertThrows(ClipText.TooLarge::class.java) { ClipText.read(utf8("abcdef"), max = 5) }
  }

  @Test
  fun stopsReadingAnEndlessStreamAtTheLimit() {
    // A provider's file of any size, or a stream that never ends: read no
    // further than the limit, never into one string of all of it.
    val stream = Endless()
    assertThrows(ClipText.TooLarge::class.java) { ClipText.read(stream) }
    assertTrue("read ${stream.read} bytes", stream.read < ClipText.MAX_CHARS + 64 * 1024)
  }

  @Test
  fun standsForAnUnopenedUriAsCoerceToTextDoes() {
    assertEquals("", ClipText.unopened("content", "content://media/external/file/12"))
    assertEquals("", ClipText.unopened("file", "file:///sdcard/a.txt"))
    assertEquals("", ClipText.unopened("android.resource", "android.resource://pkg/1"))
    assertEquals("https://example.com/a", ClipText.unopened("https", "https://example.com/a"))
  }

    @Test
    fun takesAnEmptyClipboardOutOfFocusForARefusal() {
        // Android 13, another app in front: the system hands back no clip.
        assertTrue(ClipText.refused(33, focused = false))
        assertTrue(ClipText.refused(29, focused = false))
        // In focus, or before Android 10 (which threw instead): just empty.
        assertFalse(ClipText.refused(33, focused = true))
        assertFalse(ClipText.refused(28, focused = false))
    }
}
