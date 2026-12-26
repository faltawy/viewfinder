package app.viewfinder

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PairingTest {
    private val noon = LocalDateTime.of(2026, 12, 26, 12, 0, 0)

    private fun item(handle: Long, name: String, kind: MediaKind, captured: LocalDateTime?) =
        PhotoItem(handle, name, kind, size = 1000, captured = captured, width = 6000, height = 4000, saved = false)

    private fun tiles(vararg photos: PhotoItem) = UiState(photos = photos.toList()).visiblePhotos.map { it.handles }

    @Test
    fun `a JPEG and the RAW of the same shot are one tile`() {
        assertEquals(
            listOf(listOf(1L, 2L)),
            tiles(item(1, "DSC_0001.JPG", MediaKind.Jpeg, noon), item(2, "DSC_0001.NEF", MediaKind.Raw, noon.plusSeconds(1))),
        )
    }

    @Test
    fun `a RAW that only shares the name stays on its own, so deleting the JPEG leaves it alone`() {
        assertEquals(
            listOf(listOf(1L), listOf(2L)),
            tiles(item(1, "DSC_0001.JPG", MediaKind.Jpeg, noon), item(2, "DSC_0001.NEF", MediaKind.Raw, noon.minusMonths(2))),
        )
    }

    @Test
    fun `with the name used twice, each JPEG gets its own RAW`() {
        assertEquals(
            listOf(listOf(1L, 2L), listOf(3L, 4L)),
            tiles(
                item(1, "DSC_0001.JPG", MediaKind.Jpeg, noon), item(2, "DSC_0001.NEF", MediaKind.Raw, noon),
                item(3, "DSC_0001.JPG", MediaKind.Jpeg, noon.minusMonths(2)), item(4, "DSC_0001.NEF", MediaKind.Raw, noon.minusMonths(2)),
            ),
        )
    }

    @Test
    fun `files in different folders are never one shot`() {
        val jpeg = item(1, "DSC_0001.JPG", MediaKind.Jpeg, null).copy(folder = 100)
        val raw = item(2, "DSC_0001.NEF", MediaKind.Raw, null)
        assertEquals(listOf(listOf(1L), listOf(2L)), tiles(jpeg, raw.copy(folder = 101)))
        assertEquals(listOf(listOf(1L, 2L)), tiles(jpeg, raw.copy(folder = 100)))
    }

    @Test
    fun `a copy deleted from the phone is no longer saved`() {
        assertEquals(false, stillSaved(id = 7, marked = true, present = setOf(5, 6)))
        assertEquals(true, stillSaved(id = 7, marked = true, present = setOf(5, 6, 7)))
        assertEquals(false, stillSaved(id = null, marked = false, present = setOf(5)))
        // What can't be checked is believed.
        assertEquals(true, stillSaved(id = 7, marked = true, present = null))
        assertEquals(true, stillSaved(id = null, marked = true, present = setOf(5)))
    }
}
