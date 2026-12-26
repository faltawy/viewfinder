package app.viewfinder

import android.content.Context
import androidx.core.content.edit
import app.viewfinder.ptp.PropValue
import app.viewfinder.ptp.camera.CameraProperty

/** A setting that isn't how it usually is on this camera. */
data class Leftover(val now: CameraProperty, val usual: PropValue)

/**
 * The [watched] settings that differ from the [usual] ones and can be put back: the current mode lets them be
 * changed and the camera offers the usual value.
 */
fun leftovers(watched: Collection<CameraProperty>, usual: Map<Int, PropValue>): List<Leftover> = watched.mapNotNull { p ->
    val was = usual[p.code] ?: return@mapNotNull null
    val offered = p.desc.choices.isEmpty() || was in p.desc.choices
    Leftover(p, was).takeIf { p.editable && offered && p.desc.current != was }
}.sortedBy { it.now.meta.deckOrder ?: Int.MAX_VALUE }

/** How each camera (by serial number) is usually set up. Only changes when the user says so. */
class UsualSettings(context: Context) {
    private val prefs = context.getSharedPreferences("usual", Context.MODE_PRIVATE)

    fun of(serial: String): Map<Int, PropValue> = prefs.all.mapNotNull { (key, value) ->
        if (key.substringBeforeLast('/') != serial || value !is Long) null else key.substringAfterLast('/').toInt() to PropValue.Num(value)
    }.toMap()

    /** Takes the settings not known yet as usual. A locked one shows the mode's choice, not the user's, so it waits. */
    fun learn(serial: String, props: List<CameraProperty>) {
        val known = of(serial)
        keep(serial, props.filter { it.editable && it.code !in known })
    }

    fun keep(serial: String, props: List<CameraProperty>) = prefs.edit {
        props.forEach { p -> p.desc.current.asLong?.let { putLong("$serial/${p.code}", it) } }
    }
}
