package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

private const val TAG = "AvatarStorage"
private const val AVATAR_DIR = "avatars"
private const val TARGET_SIZE_PX = 512
private const val MAX_SYNC_AVATAR_BASE64_CHARS = 60_000

/**
 * Safely copies a photo chosen via Android Photo Picker into app-private internal storage.
 * Requires zero storage permissions and handles rotation cleanly on API 28+.
 * Also supports compact JPEG Base64 encoding/decoding for Firestore multi-device profile sync.
 */
object AvatarStorage {

    fun saveAvatarFromUri(context: Context, uri: Uri, oldPath: String): String? {
        return try {
            val bitmap = decodeBitmap(context, uri) ?: return null
            val cropped = centerCropSquare(bitmap, TARGET_SIZE_PX)

            val dir = File(context.filesDir, AVATAR_DIR).apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "user_avatar_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { stream ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }

            if (bitmap !== cropped) bitmap.recycle()
            cropped.recycle()

            deleteAvatarFile(oldPath)
            outFile.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save custom avatar", e)
            null
        }
    }

    /**
     * Compresses the local custom avatar into a small JPEG Base64 string safe for
     * syncing inside the 900 KB Firestore user document.
     */
    fun encodeAvatarToBase64(path: String): String? {
        val source = loadBitmap(path) ?: return null
        return try {
            val attempts = listOf(160 to 72, 128 to 60, 96 to 50)
            for ((sizePx, quality) in attempts) {
                val scaled = centerCropSquare(source, sizePx)
                val bytes = ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    out.toByteArray()
                }
                if (scaled !== source) scaled.recycle()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (encoded.length <= MAX_SYNC_AVATAR_BASE64_CHARS) {
                    return encoded
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Failed to encode avatar for cloud sync", e)
            null
        } finally {
            source.recycle()
        }
    }

    /**
     * Decodes a synced Base64 JPEG avatar into app-private storage, replacing the old file only on success.
     */
    fun saveAvatarFromBase64(context: Context, base64: String, oldPath: String): String? {
        if (base64.isBlank() || base64.length > MAX_SYNC_AVATAR_BASE64_CHARS * 2) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val dir = File(context.filesDir, AVATAR_DIR).apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "synced_avatar_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { stream ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }
            decoded.recycle()
            if (oldPath != outFile.absolutePath) {
                deleteAvatarFile(oldPath)
            }
            outFile.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Failed to restore synced avatar from cloud", e)
            null
        }
    }

    fun deleteAvatarFile(path: String) {
        if (path.isBlank()) return
        try {
            val file = File(path)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete old avatar file", e)
        }
    }

    fun loadBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        return try {
            val file = File(path)
            if (!file.exists()) null else BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val minSide = minOf(info.size.width, info.size.height)
                if (minSide > TARGET_SIZE_PX * 2) {
                    val scale = (TARGET_SIZE_PX * 2f) / minSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            // Two-pass decode keeps memory usage small on older API 24-27 devices
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val minSide = minOf(bounds.outWidth, bounds.outHeight)
            while (minSide / (sample * 2) >= TARGET_SIZE_PX) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }
    }

    private fun centerCropSquare(src: Bitmap, targetPx: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val square = Bitmap.createBitmap(src, x, y, side, side)
        val scaled = if (side == targetPx) square else Bitmap.createScaledBitmap(square, targetPx, targetPx, true)
        if (square !== src && square !== scaled) square.recycle()
        return scaled
    }
}
