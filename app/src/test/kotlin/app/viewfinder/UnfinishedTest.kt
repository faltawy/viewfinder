package app.viewfinder

import org.junit.Assert.assertEquals
import org.junit.Test

class UnfinishedTest {
    private fun item(handle: Long, name: String, kind: MediaKind = MediaKind.Jpeg, saved: Boolean = false, wanted: Boolean = true) =
        PhotoItem(handle, name, kind, size = 1000, captured = null, width = 6000, height = 4000, saved = saved, wanted = wanted)

    private val card = UiState(
        photos = listOf(
            item(1, "DSC_0001.JPG"), item(2, "DSC_0001.NEF", MediaKind.Raw),
            item(3, "DSC_0002.JPG", saved = true), item(4, "DSC_0002.NEF", MediaKind.Raw),
            item(5, "DSC_0003.JPG", wanted = false),
            item(6, "DSC_0004.JPG"),
        ),
    )

    @Test
    fun `files asked for and never saved are left, counted as photos`() {
        assertEquals(setOf(1L, 2L, 4L, 6L), card.unfinished)
        assertEquals(3, card.unfinishedCount)
    }

    @Test
    fun `files being saved again are no longer left`() {
        val resumed = card.copy(saving = mapOf(1L to 0.5f), queued = setOf(2L, 4L))
        assertEquals(setOf(6L), resumed.unfinished)
        assertEquals(1, resumed.unfinishedCount)
    }

    @Test
    fun `nothing is offered until the whole card is read`() {
        assertEquals(0, card.copy(listing = 3 to 6).unfinishedCount)
        assertEquals(3, card.copy(listing = null).unfinishedCount)
    }
}
