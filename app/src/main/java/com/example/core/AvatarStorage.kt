package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object AvatarStorage {
    fun savePickedAvatarLocally(context: Context, uid: String, sourceUri: Uri): String? {
        if (uid.isBlank()) return null
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val maxDim = 512
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            var sampleSize = 1
            if (srcW > maxDim || srcH > maxDim) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while ((halfW / sampleSize) >= maxDim && (halfH / sampleSize) >= maxDim) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
                val ratio = maxDim.toFloat() / max(decoded.width, decoded.height).toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val dir = File(context.filesDir, "avatars").apply { mkdirs() }
            val dest = File(dir, "avatar_${uid}_${System.currentTimeMillis()}.jpg")
            dir.listFiles()?.forEach { old ->
                if (old.name.startsWith("avatar_${uid}_") && old.absolutePath != dest.absolutePath) {
                    old.delete()
                }
            }
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (!scaled.isRecycled) scaled.recycle()
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }

    fun savePickedBannerLocally(context: Context, prefix: String, sourceUri: Uri): String? {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val maxDim = 1024
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            var sampleSize = 1
            if (srcW > maxDim || srcH > maxDim) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while ((halfW / sampleSize) >= maxDim && (halfH / sampleSize) >= maxDim) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
                val ratio = maxDim.toFloat() / max(decoded.width, decoded.height).toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "banner" }
            val dir = File(context.filesDir, "banners").apply { mkdirs() }
            val dest = File(dir, "${safePrefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (!scaled.isRecycled) scaled.recycle()
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }

    fun encodePickedProofAsDataUri(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val maxDim = 1080
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            var sampleSize = 1
            if (srcW > maxDim || srcH > maxDim) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while ((halfW / sampleSize) >= maxDim && (halfH / sampleSize) >= maxDim) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
                val ratio = maxDim.toFloat() / max(decoded.width, decoded.height).toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val baos = java.io.ByteArrayOutputStream()
            var quality = 82
            var bytes: ByteArray
            do {
                baos.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 10
            } while (bytes.size > 95_000 && quality >= 32)
            if (!scaled.isRecycled) scaled.recycle()

            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        }.getOrNull() ?: savePickedBannerLocally(context, "proof", sourceUri)
    }

    fun encodePickedBannerAsDataUri(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val maxDim = 900
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            var sampleSize = 1
            if (srcW > maxDim || srcH > maxDim) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while ((halfW / sampleSize) >= maxDim && (halfH / sampleSize) >= maxDim) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            var working = if (decoded.width > maxDim || decoded.height > maxDim) {
                val ratio = maxDim.toFloat() / max(decoded.width, decoded.height).toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val baos = java.io.ByteArrayOutputStream()
            var quality = 82
            var bytes: ByteArray
            do {
                baos.reset()
                working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 8
            } while (bytes.size > 85_000 && quality >= 34)

            if (bytes.size > 85_000) {
                val reducedW = (working.width * 0.65f).roundToInt().coerceAtLeast(1)
                val reducedH = (working.height * 0.65f).roundToInt().coerceAtLeast(1)
                val smaller = Bitmap.createScaledBitmap(working, reducedW, reducedH, true)
                if (smaller != working && !working.isRecycled) {
                    working.recycle()
                }
                working = smaller
                var q2 = 58
                do {
                    baos.reset()
                    working.compress(Bitmap.CompressFormat.JPEG, q2, baos)
                    bytes = baos.toByteArray()
                    q2 -= 10
                } while (bytes.size > 85_000 && q2 >= 28)
            }

            if (!working.isRecycled) working.recycle()
            if (bytes.size > 105_000) return null

            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        }.getOrNull()
    }

    fun isLocalFileReadable(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        if (!uriString.startsWith("file://")) return false
        val path = Uri.parse(uriString).path ?: return false
        val file = File(path)
        return file.exists() && file.length() > 0L
    }
}
