package io.github.jeroenzzx.luxaeris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
