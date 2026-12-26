package app.viewfinder

import app.viewfinder.ptp.PropValue
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class BlurTestTest {
    private fun nums(vararg v: Long) = v.map { PropValue.Num(it) }

    private fun shot(handle: Long, name: String, kind: MediaKind = MediaKind.Jpeg) =
        PhotoItem(handle, name, kind, size = 1000, captured = LocalDateTime.of(2026, 12, 26, 12, 0, 0), width = 6000, height = 4000, saved = false)

    private val aimed = BlurTest(pair = BlurPair(PropValue.Num(350), PropValue.Num(1100)), ready = true, shooting = true)

    @Test
    fun `compares the widest aperture with the one nearest f11`() {
        assertEquals(BlurPair(PropValue.Num(350), PropValue.Num(1100)), blurPair(nums(560, 350, 1100, 2200)))
        assertEquals(BlurPair(PropValue.Num(180), PropValue.Num(1000)), blurPair(nums(180, 800, 1000, 1600)))
    }

    @Test
    fun `a lens without two different enough apertures has nothing to compare`() {
        assertEquals(null, blurPair(nums(800, 1100, 1600)))
        assertEquals(BlurPair(PropValue.Num(630), PropValue.Num(1100)), blurPair(nums(630, 1100, 1600)))
        assertEquals(null, blurPair(emptyList()))
    }

    @Test
    fun `the first picture moves on to the narrow aperture, the second finishes`() {
        val one = aimed.landed(shot(1, "DSC_0001.JPG"))
        assertEquals(listOf(1L, null, false, false, PropValue.Num(1100)), listOf(one.first?.handle, one.second?.handle, one.ready, one.done, one.aperture))
        val two = one.copy(ready = true).landed(shot(2, "DSC_0002.JPG"))
        assertEquals(listOf(1L, 2L, true), listOf(two.first?.handle, two.second?.handle, two.done))
    }

    @Test
    fun `the RAW of the first picture is not the second picture`() {
        val one = aimed.landed(shot(1, "DSC_0001.JPG")).copy(ready = true)
        assertEquals(null, one.landed(shot(2, "DSC_0001.NEF", MediaKind.Raw)).second)
        assertEquals(3L, one.landed(shot(3, "DSC_0002.NEF", MediaKind.Raw)).second?.handle)
    }

    @Test
    fun `a picture taken before the aperture was set doesn't count`() {
        val photo = shot(1, "DSC_0001.JPG")
        assertEquals(null, aimed.copy(ready = false).landed(photo).first)
        assertEquals(1L, aimed.landed(photo).first?.handle)
    }
}
