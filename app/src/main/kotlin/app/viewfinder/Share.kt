package app.viewfinder

import kotlin.math.roundToInt

/*
 * What a share sends and how, as plain values and pure functions (no Android), so the rules are unit-tested.
 * The Android side (decoding, encoding, metadata, intents) is in Sharer.
 */

enum class ShareFormat(val label: String, val bulkOnly: Boolean = false) {
    /** The files as they came off the card. */
    Original("Original"),
    Jpeg("JPEG"),
    Heif("HEIF"),
    Webp("WebP"),
    /** All originals in one file. */
    Zip("ZIP", bulkOnly = true),
    /** One PDF with a grid of previews. */
    ContactSheet("Contact sheet", bulkOnly = true),
    ;

    /** Re-encoded into a new image: size, quality, crop and card apply. */
    val rendered: Boolean get() = this == Jpeg || this == Heif || this == Webp
}

enum class ShareSize(val label: String, val longEdge: Int?) { Full("Full", null), Large("2048 px", 2048), Small("1080 px", 1080) }

enum class ShareQuality(val label: String, val jpeg: Int, val webp: Int, val heif: Int) {
    High("High", jpeg = 92, webp = 90, heif = 90),
    Smaller("Smaller", jpeg = 80, webp = 78, heif = 75),
}

/** Fixed frames for social apps; [ratio] is width over height. */
enum class ShareCrop(val label: String, val ratio: Float?) {
    AsShot("As shot", null),
    Portrait("4:5", 4f / 5f),
    Square("1:1", 1f),
    Story("9:16", 9f / 16f),
}

data class ShareOptions(
    val singleFormat: ShareFormat = ShareFormat.Original,
    val bulkFormat: ShareFormat = ShareFormat.Original,
    val size: ShareSize = ShareSize.Full,
    val quality: ShareQuality = ShareQuality.High,
    val crop: ShareCrop = ShareCrop.AsShot,
    val card: Boolean = false,
    val removeLocation: Boolean = true,
    val removeDetails: Boolean = false,
) {
    /** One photo and a selection remember their format apart, so a single photo never inherits ZIP. */
    fun formatFor(count: Int): ShareFormat = if (count > 1) bulkFormat else singleFormat.takeUnless { it.bulkOnly } ?: ShareFormat.Original

    fun withFormat(count: Int, format: ShareFormat): ShareOptions = if (count > 1) copy(bulkFormat = format) else copy(singleFormat = format)
}

/** One file a share sends: as is ([render] false) or re-encoded. */
data class ShareFile(val item: PhotoItem, val render: Boolean)

data class SharePlan(val files: List<ShareFile>, val skippedRaw: Int)

/**
 * Which files go out for [tiles] (gallery tiles, a RAW+JPEG pair being one tile) in [format]:
 * - Original and ZIP send every file, both halves of a pair included.
 * - JPEG, HEIF and WebP re-encode the JPEG of each tile; RAW-only tiles can't be decoded, so they're skipped
 *   and counted. Videos always go as original files.
 * - The contact sheet lists each tile once (from the camera's previews, never downloaded).
 */
fun planShare(tiles: List<PhotoItem>, format: ShareFormat): SharePlan {
    var skipped = 0
    val files = buildList {
        for (tile in tiles) {
            val single = tile.copy(raw = null)
            when (format) {
                ShareFormat.Original, ShareFormat.Zip -> {
                    add(ShareFile(single, render = false))
                    tile.raw?.let { add(ShareFile(it, render = false)) }
                }
                ShareFormat.ContactSheet -> add(ShareFile(single, render = false))
                ShareFormat.Jpeg, ShareFormat.Heif, ShareFormat.Webp -> when (tile.kind) {
                    MediaKind.Jpeg -> add(ShareFile(single, render = true))
                    MediaKind.Video -> add(ShareFile(single, render = false))
                    MediaKind.Raw, MediaKind.Other -> skipped++
                }
            }
        }
    }
    return SharePlan(files, skipped)
}

/** A rectangle in pixels. */
data class Box(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * The largest [ratio] (width / height) frame inside a [width] × [height] image. [focusX] and [focusY]
 * (0..1) slide it within the room left over: 0.5 centres it. Null ratio keeps the whole image.
 */
fun cropBox(width: Int, height: Int, ratio: Float?, focusX: Float = 0.5f, focusY: Float = 0.5f): Box {
    if (ratio == null) return Box(0, 0, width, height)
    val (w, h) = if (width.toFloat() / height > ratio) (height * ratio).roundToInt() to height else width to (width / ratio).roundToInt()
    val left = ((width - w) * focusX.coerceIn(0f, 1f)).roundToInt()
    val top = ((height - h) * focusY.coerceIn(0f, 1f)).roundToInt()
    return Box(left, top, w.coerceAtMost(width), h.coerceAtMost(height))
}

/** [width] × [height] shrunk so the long edge is at most [longEdge]; never enlarged. */
fun fitSize(width: Int, height: Int, longEdge: Int?): Pair<Int, Int> {
    val long = maxOf(width, height)
    if (longEdge == null || long <= longEdge) return width to height
    val scale = longEdge.toFloat() / long
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

/** The photo card's caption, e.g. "D5600 · 35 mm · f/1.8 · 1/250 s · ISO 200"; missing values are left out. */
fun cardCaption(model: String?, focalMm: Double?, fNumber: Double?, exposureSec: Double?, iso: Int?): String =
    listOfNotNull(
        model?.trim()?.removePrefix("NIKON ")?.takeIf { it.isNotEmpty() },
        focalMm?.takeIf { it > 0 }?.let { "${trimNumber(it)} mm" },
        fNumber?.takeIf { it > 0 }?.let { "f/${trimNumber(it)}" },
        exposureSec?.takeIf { it > 0 }?.let(::exposureLabel),
        iso?.takeIf { it > 0 }?.let { "ISO $it" },
    ).joinToString(" · ")

/** 0.004 → "1/250 s", 0.5 → "1/2 s", 2.0 → "2 s", 1.3 → "1.3 s". */
fun exposureLabel(seconds: Double): String =
    if (seconds < 1) "1/${(1 / seconds).roundToInt()} s" else "${trimNumber(seconds)} s"

/** 8.0 → "8", 5.6 → "5.6": numbers as a camera prints them. */
fun trimNumber(v: Double): String {
    val r = (v * 10).roundToInt() / 10.0
    return if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
}

/** "photo" or "photos", for counts in messages and buttons. */
fun photos(n: Int): String = if (n == 1) "1 photo" else "$n photos"

private class JpegSegment(val marker: Int, val start: Int, val end: Int)

/** The segments of a JPEG, the image data last, or null for anything that isn't a well-formed one. */
private fun jpegSegments(jpeg: ByteArray): List<JpegSegment>? {
    if (jpeg.size < 4 || jpeg[0] != 0xFF.toByte() || jpeg[1] != 0xD8.toByte()) return null
    val out = mutableListOf<JpegSegment>()
    var i = 2
    while (i + 3 < jpeg.size) {
        if (jpeg[i] != 0xFF.toByte()) return null
        val marker = jpeg[i + 1].toInt() and 0xFF
        if (marker == 0xFF) { i++; continue }   // fill byte
        if (marker in 0xD0..0xD9 || marker == 0x01) return null   // these have no place before the image data
        val length = ((jpeg[i + 2].toInt() and 0xFF) shl 8) or (jpeg[i + 3].toInt() and 0xFF)
        if (length < 2 || i + 2 + length > jpeg.size) return null
        if (marker == 0xDA) return out + JpegSegment(marker, i, jpeg.size)   // start of scan: the rest is the image
        out += JpegSegment(marker, i, i + 2 + length)
        i += 2 + length
    }
    return null
}

private fun ByteArray.text(s: JpegSegment) = String(this, s.start + 4, s.end - s.start - 4, Charsets.ISO_8859_1)

private fun isExif(jpeg: ByteArray, s: JpegSegment) = s.marker == 0xE1 && jpeg.text(s).startsWith("Exif\u0000")

private fun dropSegments(jpeg: ByteArray, drop: (JpegSegment) -> Boolean): ByteArray? {
    val segments = jpegSegments(jpeg) ?: return null
    val out = java.io.ByteArrayOutputStream(jpeg.size)
    out.write(jpeg, 0, 2)
    segments.filterNot(drop).forEach { out.write(jpeg, it.start, it.end - it.start) }
    return out.toByteArray()
}

/**
 * A JPEG without its metadata segments (EXIF and XMP in APP1, Photoshop/IPTC in APP13, comments), every
 * other byte kept as is: colour profile (APP2), tables and the compressed image itself. Null when the file
 * can't be read as a JPEG, since then nothing proves the metadata is gone.
 */
fun stripJpegMetadata(jpeg: ByteArray): ByteArray? = dropSegments(jpeg) { it.marker == 0xE1 || it.marker == 0xED || it.marker == 0xFE }

/** A JPEG keeping its EXIF but not XMP and IPTC, which can both name a place. Null as for [stripJpegMetadata]. */
fun stripJpegXmp(jpeg: ByteArray): ByteArray? = dropSegments(jpeg) { (it.marker == 0xE1 && !isExif(jpeg, it)) || it.marker == 0xED }

/** True when a JPEG names a place outside its EXIF, or can't be read to tell. */
fun jpegMayNamePlace(jpeg: ByteArray): Boolean = jpegSegments(jpeg)?.any { s ->
    s.marker == 0xED || (s.marker == 0xE1 && !isExif(jpeg, s) && jpeg.text(s).let { mayNamePlace(it) || it.startsWith(XMP_EXTENSION) })
} ?: true

/** XMP keeps coordinates in exif:GPS… and places in Iptc4xmpExt:Location…, photoshop:City and the like. */
fun mayNamePlace(xmp: String): Boolean = listOf("GPS", "Location", ":City", ":Country").any { it in xmp }

private const val XMP_EXTENSION = "http://ns.adobe.com/xmp/extension/"
