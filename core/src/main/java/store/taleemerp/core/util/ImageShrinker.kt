package store.taleemerp.core.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Makes a phone photo small enough to send on a slow connection while keeping
 * writing readable: longest side 2400 px (a full A4 page at about 200 dpi, so
 * small print and handwriting stay sharp), JPEG quality 82, turned the right way
 * up (EXIF orientation), with location and other photo details left out.
 * A 4 MB camera photo usually becomes 500–900 KB.
 */
object ImageShrinker {
    const val MAX_SIDE = 2400
    const val QUALITY = 82

    /** Largest power-of-two step that still keeps the longest side at least [maxSide]. */
    fun sampleSize(width: Int, height: Int, maxSide: Int = MAX_SIDE): Int {
        var s = 1
        while (max(width, height) / (s * 2) >= maxSide) s *= 2
        return s
    }

    /** Final size: the longest side becomes [maxSide] (never enlarged). */
    fun target(width: Int, height: Int, maxSide: Int = MAX_SIDE): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= maxSide) return width to height
        val f = maxSide.toFloat() / longest
        return (width * f).roundToInt().coerceAtLeast(1) to (height * f).roundToInt().coerceAtLeast(1)
    }

    fun rotation(exifOrientation: Int): Float = when (exifOrientation) {
        ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90f
        ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180f
        ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270f
        else -> 0f
    }

    /**
     * Reads the image three times through [open] (size, orientation, pixels),
     * so it works with content:// streams that cannot be rewound.
     * Returns false if the picture cannot be read.
     */
    fun shrink(open: () -> InputStream?, out: File, maxSide: Int = MAX_SIDE, quality: Int = QUALITY): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val orientation = runCatching { open()?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) } }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSide) }
        val decoded = open()?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
        val (w, h) = target(decoded.width, decoded.height, maxSide)
        val matrix = Matrix().apply {
            postScale(w.toFloat() / decoded.width, h.toFloat() / decoded.height)
            val r = rotation(orientation)
            if (r != 0f) postRotate(r)
            if (orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) postScale(-1f, 1f)
        }
        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val tmp = File(out.parentFile, out.name + ".tmp")
        val ok = tmp.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        if (result !== decoded) result.recycle()
        decoded.recycle()
        return ok && tmp.renameTo(out)
    }
}
