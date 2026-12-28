package com.example.util

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.repository.ImportedSound
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

sealed class SoundImportResult {
    data class Success(val sound: ImportedSound) : SoundImportResult()
    data class Failure(val message: String) : SoundImportResult()
}

/**
 * Zero-permission local audio importer (SAF OpenDocument) that validates MP3, WAV, and OGG
 * files by extension/MIME and binary header magic bytes, copies them into app-private storage
 * so they remain playable offline, and probes audio duration to reject corrupted files.
 */
object SoundImporter {

    const val MAX_FILE_SIZE_BYTES = 25L * 1024L * 1024L // 25 MB safety limit
    private const val DIR_NAME = "imported_sounds"

    val SUPPORTED_EXTENSIONS = setOf("mp3", "wav", "ogg")
    val SUPPORTED_MIME_TYPES = arrayOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/ogg",
        "application/ogg",
        "audio/*"
    )

    fun importFromUri(
        context: Context,
        uri: Uri,
        replaceId: String? = null
    ): SoundImportResult {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val rawName = queryDisplayName(appContext, uri) ?: "Imported Sound"
        val mime = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
        val ext = detectExtension(rawName, mime)
            ?: return SoundImportResult.Failure(
                "Unsupported file format. Please choose an MP3, WAV, or OGG audio file."
            )

        val storageDir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
        val soundId = replaceId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val targetFile = File(storageDir, "$soundId.$ext")
        val tempFile = File(storageDir, "$soundId.tmp")

        return try {
            val bytesCopied = resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FILE_SIZE_BYTES) {
                            throw IllegalArgumentException("File is too large (max 25 MB).")
                        }
                        output.write(buffer, 0, read)
                    }
                    total
                }
            } ?: return SoundImportResult.Failure("Could not read the selected audio file.")

            if (bytesCopied < 16L) {
                tempFile.delete()
                return SoundImportResult.Failure("The selected audio file is empty or corrupted.")
            }

            if (!hasValidHeader(tempFile, ext)) {
                tempFile.delete()
                return SoundImportResult.Failure(
                    "Invalid or corrupted ${ext.uppercase(Locale.ROOT)} file. Please select a valid audio file."
                )
            }

            val durationMs = probeDurationMs(tempFile)
            if (durationMs < 0) {
                tempFile.delete()
                return SoundImportResult.Failure(
                    "Android could not decode this audio file. Try exporting it as standard MP3, WAV, or OGG."
                )
            }

            // Replace old file safely if extension changed
            if (replaceId != null) {
                SUPPORTED_EXTENSIONS.forEach { e ->
                    val oldCandidate = File(storageDir, "$replaceId.$e")
                    if (oldCandidate.exists() && oldCandidate.absolutePath != targetFile.absolutePath) {
                        oldCandidate.delete()
                    }
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val displayName = rawName.substringBeforeLast('.').trim().ifBlank { "Imported Sound" }
            SoundImportResult.Success(
                ImportedSound(
                    id = soundId,
                    displayName = displayName,
                    filePath = targetFile.absolutePath,
                    extension = ext,
                    fileSizeBytes = bytesCopied,
                    durationMs = durationMs,
                    addedAtMs = System.currentTimeMillis()
                )
            )
        } catch (e: IllegalArgumentException) {
            tempFile.delete()
            SoundImportResult.Failure(e.message ?: "Unsupported audio file.")
        } catch (_: Throwable) {
            tempFile.delete()
            SoundImportResult.Failure("Failed to import audio file. Please verify the file and try again.")
        }
    }

    fun deleteFile(sound: ImportedSound) {
        runCatching {
            val file = File(sound.filePath)
            if (file.exists()) file.delete()
        }
    }

    fun detectExtension(fileName: String, mimeType: String): String? {
        val fromName = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (fromName in SUPPORTED_EXTENSIONS) return fromName
        return when {
            mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
            mimeType.contains("wav") || mimeType.contains("wave") -> "wav"
            mimeType.contains("ogg") -> "ogg"
            else -> null
        }
    }

    /** Checks magic bytes so renamed non-audio files are rejected before saving. */
    fun hasValidHeader(file: File, expectedExt: String): Boolean {
        val header = ByteArray(16)
        val read = runCatching {
            file.inputStream().use { it.read(header) }
        }.getOrDefault(0)
        if (read < 12) return false
        return hasValidHeaderBytes(header, read, expectedExt)
    }

    fun hasValidHeaderBytes(header: ByteArray, length: Int, expectedExt: String): Boolean {
        if (length < 4) return false
        return when (expectedExt.lowercase(Locale.ROOT)) {
            "wav" -> {
                length >= 12 &&
                    header[0] == 'R'.code.toByte() &&
                    header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() &&
                    header[3] == 'F'.code.toByte() &&
                    header[8] == 'W'.code.toByte() &&
                    header[9] == 'A'.code.toByte() &&
                    header[10] == 'V'.code.toByte() &&
                    header[11] == 'E'.code.toByte()
            }
            "ogg" -> {
                header[0] == 'O'.code.toByte() &&
                    header[1] == 'g'.code.toByte() &&
                    header[2] == 'g'.code.toByte() &&
                    header[3] == 'S'.code.toByte()
            }
            "mp3" -> {
                val hasId3 = header[0] == 'I'.code.toByte() &&
                    header[1] == 'D'.code.toByte() &&
                    header[2] == '3'.code.toByte()
                val b0 = header[0].toInt() and 0xFF
                val b1 = header[1].toInt() and 0xFF
                val hasFrameSync = b0 == 0xFF && (b1 and 0xE0) == 0xE0
                hasId3 || hasFrameSync
            }
            else -> false
        }
    }

    private fun probeDurationMs(file: File): Int {
        // In local JVM unit tests (Robolectric), MediaMetadataRetriever may return null safely.
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
            -1
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }
}
