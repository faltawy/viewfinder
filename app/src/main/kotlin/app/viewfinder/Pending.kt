package app.viewfinder

import android.content.Context
import androidx.core.content.edit

/**
 * Files asked to be saved and not saved yet, so a save cut short by a lost connection or a closed app can be
 * picked up later. In a file of its own, which Android's backup leaves out: it's only true on this phone.
 */
class PendingSaves(context: Context) {
    private val prefs = context.getSharedPreferences("pending", Context.MODE_PRIVATE)

    operator fun contains(key: String): Boolean = prefs.contains(key)

    fun add(keys: List<String>) = prefs.edit {
        val now = System.currentTimeMillis()
        // Files deleted with another camera or card reader never come back to be ticked off.
        prefs.all.forEach { (k, at) -> if ((at as? Long ?: 0) < now - KEEP_MS) remove(k) }
        keys.forEach { putLong(it, now) }
    }

    fun forget(keys: List<String>) = prefs.edit { keys.forEach(::remove) }

    private companion object {
        const val KEEP_MS = 30L * 24 * 60 * 60 * 1000
    }
}
