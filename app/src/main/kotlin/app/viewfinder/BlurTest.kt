package app.viewfinder

import app.viewfinder.ptp.PropValue
import kotlin.math.abs

/** The two apertures compared, in the camera's own values (hundredths of an f-number). */
data class BlurPair(val wide: PropValue, val narrow: PropValue)

/**
 * The same picture taken twice, wide open and at about f/11, to see what aperture does to the background. The app
 * only sets the aperture; the person takes both pictures, and the aperture goes back afterwards.
 */
data class BlurTest(
    val pair: BlurPair? = null,
    /** The aperture for the next picture is set. */
    val ready: Boolean = false,
    /** A picture has been taken and hasn't arrived yet. */
    val shooting: Boolean = false,
    val first: PhotoItem? = null,
    val second: PhotoItem? = null,
    /** What's in the way, in words for the person holding the camera. */
    val problem: String? = null,
) {
    val done: Boolean get() = second != null
    val aperture: PropValue? get() = if (first == null) pair?.wide else pair?.narrow

    /** A new file on the card. The second file of a RAW+JPEG shot is not another picture. */
    fun landed(item: PhotoItem): BlurTest = when {
        !ready || done || item.kind == MediaKind.Video || first?.isTwinOf(item) == true -> this
        first == null -> copy(first = item, ready = false, shooting = false)
        else -> copy(second = item, ready = false, shooting = false)
    }
}

/** The widest aperture on offer and the one nearest f/11; null when they're too alike to show a difference. */
fun blurPair(choices: List<PropValue>): BlurPair? {
    val stops = choices.mapNotNull { it.asLong }.filter { it > 0 }
    val wide = stops.minOrNull() ?: return null
    val narrow = stops.minBy { abs(it - F11) }
    return if (narrow < wide * 3 / 2) null else BlurPair(PropValue.Num(wide), PropValue.Num(narrow))
}

private const val F11 = 1100L
