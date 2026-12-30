package io.github.jeroenzzx.luxaeris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CutoutTest {
    private val side = 200

    /** Somebody in red before a green wall, from 70 to 130 both ways. */
    private val person = FloatArray(side * side) { if (it % side in 70 until 130 && it / side in 70 until 130) 1f else 0f }
    private val pixels = IntArray(side * side) { if (person[it] > 0f) 0xFFE01010.toInt() else 0xFF208040.toInt() }

    @Test
    fun `behind the person nothing of the person is left`() {
        val cut = cutOut(pixels, side, side, person)
        assertEquals(side / 2 to side / 2, cut.behindWidth to cut.behindHeight)
        cut.behind.forEach { colour ->
            assertTrue(abs((colour shr 16 and 255) - 0x20) <= 2)
            assertTrue(abs((colour shr 8 and 255) - 0x80) <= 2)
            assertTrue(abs((colour and 255) - 0x40) <= 2)
        }
    }

    @Test
    fun `each edge of the mask lies outside the one before`() {
        val mask = cutOut(pixels, side, side, person).mask
        mask.forEach { colour ->
            val exact = colour shr 16 and 255
            val close = colour shr 8 and 255
            val wide = colour and 255
            // What is made up starts where the close edge does, and by then the wide one has to be whole.
            if (exact > 0) assertEquals(255, close)
            if (close > 5) assertEquals(255, wide)
        }
        assertEquals(0, mask[0] and 0xFFFFFF)
    }

    @Test
    fun `a photo with nothing but a person has something behind it too`() {
        val cut = cutOut(pixels, side, side, FloatArray(side * side) { 1f })
        assertTrue(cut.behind.all { it == cut.behind[0] })
    }

    @Test
    fun `somebody is found with room around, and a speck is nobody`() {
        val part = person.around(side, side)
        assertNotNull(part)
        assertEquals(Part(61, 61, 139, 139), part)
        assertNull(FloatArray(side * side) { if (it < 20) 1f else 0f }.around(side, side))
        assertNull(FloatArray(side * side).around(side, side))
    }

    @Test
    fun `the mean of an even plane is that plane`() {
        val plane = FloatArray(30 * 20) { 0.7f }
        box(plane, 30, 20, 6)
        plane.forEach { assertEquals(0.7f, it, 0.001f) }
    }

    @Test
    fun `a soft edge moves to where the photo has its edge`() {
        // The network was a little unsure around the edge.
        val vague = person.copyOf().also { box(it, side, side, 4) }
        val sharp = follow(follow(vague, pixels, side, side), pixels, side, side)
        val before = vague.indices.sumOf { abs(vague[it] - person[it]).toDouble() }
        val after = sharp.indices.sumOf { abs(sharp[it] - person[it]).toDouble() }
        assertTrue("$after against $before", after < before * 0.75)
        assertEquals(1f, sharp[100 * side + 100], 0.02f)
        assertEquals(0f, sharp[10 * side + 10], 0.02f)
    }

    @Test
    fun `without an edge in the photo the soft edge stays as it was`() {
        val vague = person.copyOf().also { box(it, side, side, 4) }
        val same = follow(vague, IntArray(side * side) { 0xFF405060.toInt() }, side, side)
        vague.indices.forEach { assertEquals(vague[it], same[it], 0.02f) }
    }

    @Test
    fun `a clear edge leaves no doubt and a haze does`() {
        assertEquals(0f, person.doubt(), 0f)
        assertTrue(person.copyOf().also { box(it, side, side, 2) }.doubt() < 0.4f)
        assertTrue(FloatArray(side * side) { if (it % 3 == 0) 0.6f else 0.3f }.doubt() > 0.4f)
    }
}
