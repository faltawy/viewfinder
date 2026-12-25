package app.viewfinder

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkTest {
    private val connected = Connection.Connected("D5600", "Nikon")

    @Test
    fun `a batch counts finished, failed, current and waiting files`() {
        val work = UiState(connection = connected, batchDone = 2, batchFailed = 1, saving = mapOf(4L to 0.5f), queued = setOf(5L, 6L, 7L, 8L)).work
        assertEquals(Work(done = 3, total = 8, fraction = 0.4375f), work)
        assertEquals("Saving 4 of 8 files", work?.title)
    }

    @Test
    fun `saves keep the app going after the camera is gone, auto-save does not`() {
        val lost = UiState(connection = Connection.Failed("gone"), autoSave = true, tagLocation = true)
        assertEquals(null, lost.work)
        assertEquals("Saving 1 file", lost.copy(queued = setOf(1L)).work?.title)
    }

    @Test
    fun `a connected camera is watched only for auto-save or location`() {
        val idle = UiState(connection = connected)
        assertEquals(null, idle.work)
        assertEquals("Saving new shots as you take them", idle.copy(autoSave = true, tagLocation = true).work?.title)
        assertEquals("Adding location to new shots", idle.copy(tagLocation = true).work?.title)
    }

    @Test
    fun `the result says what was and wasn't saved`() {
        assertEquals("Saved 1 file", batchResult(1, 0))
        assertEquals("Saved 12 files", batchResult(12, 0))
        assertEquals("Couldn't save 1 file", batchResult(0, 1))
        assertEquals("Saved 3 files, couldn't save 5", batchResult(3, 5))
    }
}
