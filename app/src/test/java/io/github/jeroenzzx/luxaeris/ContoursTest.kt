package io.github.jeroenzzx.luxaeris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ContoursTest {
    private val width = 240
    private val height = 200

    private fun picture(colour: (Int, Int) -> Int) = IntArray(width * height) { colour(it % width, it / width) }
    private fun Drawing.at(x: Int, y: Int) = lines[y * width + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }

    @Test
    fun `an upright edge becomes one upright line`() {
        for (detail in DETAILS) {
            val drawing = draw(picture { x, _ -> if (x < 120) 0xFF202020.toInt() else 0xFFE0E0E0.toInt() }, width, height, detail)
            val (near, level, glow) = (117..122).map { drawing.at(it, 100) }.minBy { it.first }
            assertTrue("detail $detail: $near $level $glow", near < 26 && level < 40 && glow > 100)
            assertEquals(255, drawing.at(60, 100).first)
        }
    }

    @Test
    fun `the horizon is level, also between colours that are as light`() {
        val drawing = draw(picture { _, y -> if (y < 100) 0xFFC04040.toInt() else 0xFF407840.toInt() }, width, height, 3)
        val (near, level, _) = (97..102).map { drawing.at(120, it) }.minBy { it.first }
        assertTrue("$near $level", near < 26 && level > 215)
    }

    @Test
    fun `texture and an even plane give no lines`() {
        val random = Random(1)
        for (colour in listOf({ 0xFF808080.toInt() }, { random.nextInt(110, 146).let { (255 shl 24) or (it shl 16) or (it shl 8) or it } })) {
            val drawing = draw(picture { _, _ -> colour() }, width, height, 3)
            assertTrue(drawing.lines.all { it shr 16 and 255 == 255 })
        }
    }

    @Test
    fun `very small and narrow photos can be drawn too`() {
        for ((w, h) in listOf(8 to 8, 8 to 300, 300 to 8)) {
            assertEquals(w * h, draw(IntArray(w * h) { if (it % 7 < 3) -1 else 0xFF000000.toInt() }, w, h, 5).lines.size)
        }
        assertEquals(1067 to 800, drawnSize(4000, 3000))
    }

    @Test
    fun `each style starts with what suits it`() {
        val photo = Photo("x", across = 0.2f)
        assertEquals(Photo("x", 0.8f, 0.2f, line = false, contours = true), photo.styled(true))
        assertEquals(photo, photo.styled(true).styled(false))
    }
}
