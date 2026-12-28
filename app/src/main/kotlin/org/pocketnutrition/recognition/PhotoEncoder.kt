// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Turns a picked or taken photo into the JPEG sent for analysis.
 *
 * The pixels are decoded, turned upright and re-compressed into a fresh JPEG, so nothing of the
 * original file survives: no EXIF, no GPS location, no camera details. Longest side at most
 * [PHOTO_MAX_SIDE]. Null when the image cannot be read.
 */
object PhotoEncoder {
    private const val QUALITY = 80

    fun jpeg(resolver: ContentResolver, uri: Uri): ByteArray? = runCatching {
        val decoded = decodeSampled({ resolver.openInputStream(uri) }, ::readSize, ::decode) ?: return null
        val rotation = resolver.openInputStream(uri)?.use { rotationDegrees(ExifInterface(it)) } ?: 0
        val (width, height) = photoTargetSize(decoded.width, decoded.height) ?: return null
        val matrix = Matrix().apply {
            postScale(width.toFloat() / decoded.width, height.toFloat() / decoded.height)
            postRotate(rotation.toFloat())
        }
        val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        ByteArrayOutputStream().use { out ->
            upright.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
            out.toByteArray()
        }
    }.getOrNull()

    private fun readSize(stream: InputStream): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(stream, null, bounds)
        return bounds.outWidth to bounds.outHeight
    }

    private fun decode(stream: InputStream, sampleSize: Int): Bitmap? =
        BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })

    private fun rotationDegrees(exif: ExifInterface): Int =
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
}
