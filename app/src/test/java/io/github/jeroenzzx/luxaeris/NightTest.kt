package io.github.jeroenzzx.luxaeris

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class NightTest {
    private val zone = TimeZone.getTimeZone("Europe/Amsterdam")

    private fun at(hour: Int, minute: Int = 0) = Calendar.getInstance(zone).apply {
        clear()
        set(2026, Calendar.DECEMBER, 30, hour, minute)
    }.timeInMillis

    private fun Night.left(hour: Int, minute: Int = 0) = tone(at(hour, minute), zone).photo

    @Test
    fun `by the clock it lasts past midnight and comes and goes softly`() {
        val night = Night(AtNight.BLACK, bySun = false, from = 22, until = 7)
        for (hour in listOf(8, 12, 21)) assertEquals(1f, night.left(hour), 0f)
        for (hour in listOf(23, 0, 6)) assertEquals(0f, night.left(hour), 0f)
        assertEquals(0.5f, night.left(22, 4), 0.01f)
        assertEquals(0.5f, night.left(6, 55), 0.01f)
        assertEquals(1f, night.left(7), 0f)
    }

    @Test
    fun `from and until the same hour is no night at all`() {
        for (hour in 0..23) assertEquals(1f, Night(AtNight.BLACK, bySun = false, from = 5, until = 5).left(hour), 0f)
    }

    @Test
    fun `with the sun it is dark in the evening and light by day`() {
        val night = Night(AtNight.BLACK)
        assertEquals(1f, night.left(12), 0f)
        assertEquals(1f, night.left(16), 0f)
        assertEquals(0f, night.left(18), 0f)
        assertEquals(0f, night.left(6), 0f)
        assertEquals(Tone(), Night().tone(at(23), zone))
    }
}
