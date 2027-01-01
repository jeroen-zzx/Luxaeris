package io.github.jeroenzzx.luxaeris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class PhotoTest {
    private val screens = listOf(1080 to 2520, 1968 to 2184, 2520 to 1080)
    private val sizes = listOf(4000 to 3000, 3000 to 4000, 300 to 200, 1000 to 1000)

    @Test
    fun `a photo always fills the screen, wherever it is moved`() {
        for ((width, height) in screens) for ((w, h) in sizes) for (part in listOf(0f, 0.5f, 1f)) {
            val fit = Photo("x", across = part, down = part).on(width, height, w, h)
            assertTrue(fit.left <= 0.5f && fit.top <= 0.5f)
            assertTrue(fit.left + w * fit.zoom >= width - 0.5f && fit.top + h * fit.zoom >= height - 0.5f)
        }
    }

    @Test
    fun `moving to the ends shows the edges of the photo`() {
        assertEquals(0f, Photo("x", across = 0f).on(1080, 2520, 4000, 3000).left, 0.01f)
        assertEquals(1080f - 3360f, Photo("x", across = 1f).on(1080, 2520, 4000, 3000).left, 0.01f)
    }

    @Test
    fun `a large photo is kept smaller and a small one as it is`() {
        assertEquals(3360 to 2520, keptSize(8000, 6000))
        assertEquals(800 to 600, keptSize(800, 600))
        assertEquals(5040 to 504, keptSize(20000, 2000))
    }

    @Test
    fun `a tap on the screen comes out at the same place in the photo`() {
        for ((width, height) in screens) for ((w, h) in sizes) {
            val photo = Photo("x", across = 0.3f, down = 0.8f)
            val fit = photo.on(width, height, w, h)
            val (across, down) = photo.under(width * 0.4f, height * 0.6f, width, height, w, h)
            assertEquals(width * 0.4f, fit.left + across * w * fit.zoom, 0.5f)
            assertEquals(height * 0.6f, fit.top + down * h * fit.zoom, 0.5f)
        }
    }

    @Test
    fun `the spot goes around the face and stays within bounds`() {
        val spot = spotAround(400f, 300f, 60f, 800, 1200)
        val (wide, high) = spot.reach(800, 1200)
        assertTrue(spot.down * 1200 - high < 300 - 2 * 60 && wide > 2 * 60)
        for (eyes in listOf(1f, 5000f)) assertTrue(spotAround(799f, 1199f, eyes, 800, 1200).run { size in SPOTS && across <= 1f && down <= 1f })
    }

    @Test
    fun `only the screen that was not asked for is pointed out`() {
        val both = OnScreens(Shown.MOVING, Shown.MOVING)
        assertEquals(Where.LOCK, both.unasked(Where.HOME))
        assertEquals(Where.HOME, both.unasked(Where.LOCK))
        assertEquals(null, both.unasked(Where.BOTH))
        assertEquals(null, OnScreens(Shown.MOVING, Shown.STILL).unasked(Where.HOME))
    }

    @Test
    fun `the lock only decides when the wallpaper is on both screens`() {
        for (locked in listOf(true, false)) {
            assertEquals(locked, onLock(forHome = true, forLock = true, locked))
            assertEquals(true, onLock(forHome = false, forLock = true, locked))
            assertEquals(false, onLock(forHome = true, forLock = false, locked))
        }
    }

    /** How often the file is made when [before] is what is in it, or null if it is not there. */
    private fun made(before: String?, after: String = "whole"): Int {
        val file = File.createTempFile("kept", null)
        var times = 0
        try {
            if (before == null) file.delete() else file.writeText(before)
            val got = kept(listOf(file), { times++; file.writeText(after) }) { file.readText().also { if (it != "whole") throw IOException(it) } }
            assertEquals("whole", got)
        } finally {
            file.delete()
        }
        return times
    }

    @Test
    fun `a kept picture is made when it is missing or broken, and otherwise left alone`() {
        assertEquals(0, made("whole"))
        assertEquals(1, made(null))
        assertEquals(1, made(""))
        assertEquals(1, made("who"))
    }

    @Test(expected = IOException::class)
    fun `a picture that stays broken is not made over and over`() {
        made("", after = "")
    }
}
