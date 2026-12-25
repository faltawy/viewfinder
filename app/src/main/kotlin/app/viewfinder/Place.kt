package app.viewfinder

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.edit
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Where the phone was, for a photo's location tag. */
data class Place(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    /** Metres the true position may be off by. */
    val accuracy: Float,
    /** When it was measured, in epoch milliseconds. */
    val time: Long,
) {
    fun encode(): String = "$latitude,$longitude,${altitude ?: ""},$accuracy,$time"

    companion object {
        fun decode(text: String): Place? {
            val p = text.split(",")
            if (p.size != 5) return null
            return Place(
                latitude = p[0].toDoubleOrNull() ?: return null,
                longitude = p[1].toDoubleOrNull() ?: return null,
                altitude = if (p[2].isEmpty()) null else p[2].toDoubleOrNull() ?: return null,
                accuracy = p[3].toFloatOrNull() ?: return null,
                time = p[4].toLongOrNull() ?: return null,
            )
        }
    }
}

/** How long before being saved a photo can have been taken and still count as taken here. */
private val HERE_FOR: Duration = Duration.ofMinutes(15)

/** The camera's clock may run a little ahead of the phone's. */
private val CLOCK_SLACK: Duration = Duration.ofMinutes(2)

/**
 * Where a photo was taken: the place noted as it was shot, or where the phone is now if it was shot in the last
 * few minutes. Older photos get nothing: a holiday photo saved at home must not be tagged with home.
 */
fun placeFor(captured: LocalDateTime?, now: LocalDateTime, noted: Place?, current: Place?): Place? {
    if (noted != null) return noted
    if (captured == null) return null
    return current.takeIf { captured >= now - HERE_FOR && captured <= now + CLOCK_SLACK }
}

/** Follows the phone's location while it's wanted, and only then. */
class PlaceTracker(context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private var last: Location? = null
    private var running = false
    private val listener = LocationListener { if (it.accuracy <= MAX_ERROR_M) last = it }

    /** The latest position, or null when there's none recent and precise enough to put on a photo. */
    val current: Place?
        get() = last?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < FRESH_NS }
            ?.let { Place(it.latitude, it.longitude, if (it.hasAltitude()) it.altitude else null, it.accuracy, it.time) }

    /** Needs precise location already granted; false when the phone's location is switched off or unavailable. */
    @SuppressLint("MissingPermission") // callers check it; a permission taken back since is caught below
    fun start(context: Context): Boolean {
        if (running) return true
        val request = LocationRequest.Builder(INTERVAL_MS).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build()
        running = manager.isLocationEnabled && runCatching {
            manager.requestLocationUpdates(LocationManager.FUSED_PROVIDER, request, context.mainExecutor, listener)
        }.isSuccess
        return running
    }

    fun stop() {
        manager.removeUpdates(listener)
        running = false
        last = null
    }

    private companion object {
        const val INTERVAL_MS = 20_000L
        const val FRESH_NS = 5 * 60 * 1_000_000_000L
        const val MAX_ERROR_M = 500f
    }
}

/**
 * Places noted as photos were shot, waiting for the photos to be saved. In a file of their own, which Android's
 * backup leaves out (data_extraction_rules.xml), so where someone has been stays on this phone.
 */
class NotedPlaces(context: Context) {
    private val prefs = context.getSharedPreferences("places", Context.MODE_PRIVATE)

    operator fun get(key: String): Place? = prefs.getString(key, null)?.let(Place::decode)

    fun note(key: String, place: Place) = prefs.edit {
        val old = System.currentTimeMillis() - KEEP_MS
        prefs.all.forEach { (k, v) -> if ((v as? String)?.let(Place::decode)?.let { it.time < old } != false) remove(k) }
        putString(key, place.encode())
    }

    fun forget(key: String) = prefs.edit { remove(key) }

    fun clear() = prefs.edit { clear() }

    private companion object {
        const val KEEP_MS = 30L * 24 * 60 * 60 * 1000
    }
}

private val gpsDate = DateTimeFormatter.ofPattern("yyyy:MM:dd").withZone(ZoneOffset.UTC)
private val gpsTime = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC)

/** Writes [place] into the JPEG at [uri], pixels untouched. A photo that already carries a location keeps it. */
fun tagJpeg(context: Context, uri: Uri, place: Place) {
    val file = context.contentResolver.openFileDescriptor(uri, "rw") ?: throw IOException("couldn't reopen the photo")
    file.use {
        val exif = ExifInterface(it.fileDescriptor)
        if (exif.latLong != null) return
        exif.setLatLong(place.latitude, place.longitude)
        place.altitude?.let(exif::setAltitude)
        val at = Instant.ofEpochMilli(place.time)
        exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, gpsDate.format(at))
        exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, gpsTime.format(at))
        exif.setAttribute(ExifInterface.TAG_GPS_H_POSITIONING_ERROR, "${(place.accuracy * 100).toLong()}/100")
        exif.saveAttributes()
    }
}
