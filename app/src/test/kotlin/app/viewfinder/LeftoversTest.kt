package app.viewfinder

import app.viewfinder.ptp.DataType
import app.viewfinder.ptp.PropForm
import app.viewfinder.ptp.PropValue
import app.viewfinder.ptp.PropertyDesc
import app.viewfinder.ptp.camera.CameraProperty
import app.viewfinder.ptp.camera.StandardProps
import org.junit.Assert.assertEquals
import org.junit.Test

class LeftoversTest {
    private fun num(v: Long) = PropValue.Num(v)

    private fun prop(code: Int, current: Long, writable: Boolean = true, vararg choices: Long) = CameraProperty(
        PropertyDesc(
            code, DataType.UINT16, writable, num(0), num(current),
            if (choices.isEmpty()) PropForm.None else PropForm.Enumeration(choices.map(::num)),
        ),
        StandardProps.meta.getValue(code),
    )

    private fun shown(vararg now: CameraProperty, usual: Map<Int, PropValue>) =
        leftovers(now.toList(), usual).map { "${it.now.name}: ${it.now.display}, usually ${it.now.format(it.usual)}" }

    @Test
    fun `only settings that changed are listed, in the remote's order`() {
        assertEquals(
            listOf("ISO: ISO 3200, usually ISO 200", "Exposure compensation: −2, usually ±0"),
            shown(
                prop(0x5010, -2000), prop(0x5005, 2), prop(0x500F, 3200),
                usual = mapOf(0x500F to num(200), 0x5010 to num(0), 0x5005 to num(2)),
            ),
        )
    }

    @Test
    fun `a setting that can't be put back now isn't offered`() {
        val usual = mapOf(0x500F to num(200))
        assertEquals(emptyList<String>(), shown(prop(0x500F, 3200, writable = false), usual = usual))
        assertEquals(emptyList<String>(), shown(prop(0x500F, 3200, true, 1600, 3200), usual = usual))
        assertEquals(listOf("ISO: ISO 3200, usually ISO 200"), shown(prop(0x500F, 3200, true, 200, 3200), usual = usual))
    }
}
