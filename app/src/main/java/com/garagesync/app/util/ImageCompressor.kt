package com.garagesync.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

private const val MAX_DIMENSION = 1280
private const val TARGET_IMAGE_BYTES = 650_000
private const val MAX_PDF_BYTES = 700_000L

sealed class AttachmentResult {
    data class Success(val base64: String, val sizeBytes: Long, val mimeType: String) : AttachmentResult()
    object TooLarge : AttachmentResult()
    object Unsupported : AttachmentResult()
    object Failed : AttachmentResult()
}

/**
 * Reads the file at [uri] and prepares it as a base64 string small enough to fit as one
 * field in a Firestore document (1 MiB document limit). Images are downscaled and
 * JPEG-compressed; PDFs are stored as-is if they already fit under the size cap.
 */
fun prepareAttachment(context: Context, uri: Uri): AttachmentResult {
    val mimeType = context.contentResolver.getType(uri) ?: return AttachmentResult.Unsupported
    return when {
        mimeType.startsWith("image/") -> {
            val bitmap = decodeSampledBitmap(context, uri) ?: return AttachmentResult.Failed
            val bytes = compressToTarget(bitmap)
            bitmap.recycle()
            AttachmentResult.Success(Base64.encodeToString(bytes, Base64.NO_WRAP), bytes.size.toLong(), "image/jpeg")
        }
        mimeType == "application/pdf" -> {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull() ?: return AttachmentResult.Failed
            if (bytes.size > MAX_PDF_BYTES) return AttachmentResult.TooLarge
            AttachmentResult.Success(Base64.encodeToString(bytes, Base64.NO_WRAP), bytes.size.toLong(), "application/pdf")
        }
        else -> AttachmentResult.Unsupported
    }
}

private fun decodeSampledBitmap(context: Context, uri: Uri): Bitmap? {
    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOptions) }

    var sampleSize = 1
    val width = boundsOptions.outWidth
    val height = boundsOptions.outHeight
    while (width / (sampleSize * 2) >= MAX_DIMENSION || height / (sampleSize * 2) >= MAX_DIMENSION) {
        sampleSize *= 2
    }

    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, decodeOptions)
    }
}

private fun compressToTarget(bitmap: Bitmap): ByteArray {
    var quality = 85
    var bytes: ByteArray
    do {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        bytes = stream.toByteArray()
        quality -= 15
    } while (bytes.size > TARGET_IMAGE_BYTES && quality > 20)
    return bytes
}
