package app.viewfinder

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiNeededTest {

    private fun needed(on: Boolean, name: String, address: String) =
        UiState(wifiOn = on, wifiName = name, cameraAddress = address).wifiNeeded

    @Test
    fun `with Wi-Fi off, only a typed address without a network name can still connect`() {
        assertEquals(true, needed(on = false, name = "D5600_1234567", address = ""))
        assertEquals(true, needed(on = false, name = "", address = ""))
        assertEquals(true, needed(on = false, name = "D5600_1234567", address = "192.168.1.1"))
        assertEquals(false, needed(on = false, name = "", address = "192.168.1.1"))
    }

    @Test
    fun `with Wi-Fi on, nothing asks for it`() {
        assertEquals(false, needed(on = true, name = "D5600_1234567", address = ""))
        // The same form does ask once Wi-Fi is off.
        assertEquals(true, needed(on = false, name = "D5600_1234567", address = ""))
    }
}
