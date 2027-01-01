package io.github.jeroenzzx.luxaeris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TintTest {
    private val red = 0xFFE03020.toInt()
    private val blue = 0xFF2060E0.toInt()
    private val white = 0xFFFFFFFF.toInt()

    private fun picture(vararg parts: Pair<Int, Int>) = parts.flatMap { (colour, count) -> List(count) { colour } }.toIntArray()

    private fun near(one: Int, two: Int) = (0..2).all { kotlin.math.abs((one shr 8 * it and 255) - (two shr 8 * it and 255)) <= 2 }

    @Test fun `the colours stand out, not the white around them`() {
        val found = coloursOf(picture(white to 8000, red to 500, blue to 1500))
        assertEquals(2, found.all.size)
        assertTrue(near(found.all[0], red))
        assertTrue(near(found.all[1], blue))
        assertTrue(near(found.main, blue))
    }

    @Test fun `a trace of a colour is left out`() = assertEquals(1, coloursOf(picture(red to 1000, blue to 50)).all.size)

    @Test fun `without colour it is a soft white`() {
        listOf(picture(white to 100), picture(0xFF000000.toInt() to 100), picture(0 to 100), picture(0x20FF0000 to 100), IntArray(0)).forEach {
            val found = coloursOf(it)
            assertEquals(listOf(found.main), found.all)
            assertEquals(0xFFCDD4DE.toInt(), found.main)
        }
    }

    @Test fun `never more than four colours`() {
        val many = listOf(0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF).map { it.toInt() to 100 }
        assertEquals(4, coloursOf(picture(*many.toTypedArray())).all.size)
    }

    @Test fun `one corner always stays`() {
        val tint = Tint(corners = 8)
        assertEquals(8, tint.turned(3).corners)
        assertEquals(9, tint.turned(0).corners)
        assertEquals(1, tint.turned(0).turned(3).corners)
        assertEquals(3, tint.turned(0).main)
        assertEquals(0, Tint(corners = 1).main)
    }

    @Test
    fun `an app with a new start screen keeps the icon that most of its others have`() {
        assertEquals("claude", usual(listOf("claude")))
        assertEquals("mail", usual(listOf("mail", "notes", "mail")))
        assertEquals(null, usual(listOf("phone", "contacts")))
        assertEquals(null, usual(emptyList()))
    }
}
