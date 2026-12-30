package io.github.jeroenzzx.luxaeris

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpringTest {
    private val goal = Offset(1f, -0.5f)

    @Test
    fun `it arrives, comes to rest and never swings past`() {
        val spring = Spring(120f, Offset.Zero)
        var frames = 0
        while (spring.step(goal, 1 / 60f)) {
            assertTrue(spring.place.x in 0f..1f)
            assertTrue("still moving after two seconds", ++frames < 120)
        }
        assertEquals(goal, spring.place)
    }

    @Test
    fun `the number of frames makes no difference`() {
        val often = Spring(60f, Offset.Zero)
        val seldom = Spring(60f, Offset.Zero)
        repeat(30) { often.step(goal, 1 / 120f) }
        repeat(5) { seldom.step(goal, 1 / 20f) }
        assertEquals(often.place.x, seldom.place.x, 0.001f)
    }
}
