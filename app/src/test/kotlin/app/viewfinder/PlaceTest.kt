package app.viewfinder

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceTest {
    private val now = LocalDateTime.of(2026, 12, 26, 18, 0)
    private val summit = Place(46.5775, 7.9844, 3466.0, 8f, 1_798_300_000_000)
    private val home = Place(-33.8568, 151.2153, null, 12.5f, 1_798_400_000_000)

    @Test
    fun `a place noted at the shot wins over where the phone is now`() {
        assertEquals(summit, placeFor(now.minusDays(3), now, noted = summit, current = home))
    }

    @Test
    fun `only a photo taken in the last minutes gets the current place`() {
        assertEquals(home, placeFor(now.minusMinutes(14), now, null, home))
        assertEquals(null, placeFor(now.minusMinutes(16), now, null, home))
    }

    @Test
    fun `a camera clock slightly ahead is fine, a wrong one is not`() {
        assertEquals(home, placeFor(now.plusMinutes(1), now, null, home))
        assertEquals(null, placeFor(now.plusHours(1), now, null, home))
        assertEquals(null, placeFor(null, now, null, home))
    }

    @Test
    fun `places survive being stored, with and without altitude`() {
        assertEquals("46.5775,7.9844,3466.0,8.0,1798300000000", summit.encode())
        assertEquals(summit, Place.decode("46.5775,7.9844,3466.0,8.0,1798300000000"))
        assertEquals(home, Place.decode("-33.8568,151.2153,,12.5,1798400000000"))
        assertEquals(null, Place.decode("46.5775,7.9844"))
    }
}
