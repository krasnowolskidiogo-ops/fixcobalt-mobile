package com.fixcobalt.app.net

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class SavedMedia(
    val displayName: String,
    val relativeFolder: String,
    val uri: Uri,
    val sizeBytes: Long,
)

/**
 * Baixa a mídia direto para as coleções públicas do MediaStore:
 *  - vídeos  -> Movies/FixCobalt (aparecem na galeria)
 *  - imagens -> Pictures/FixCobalt
 *  - áudios  -> Music/FixCobalt
 *  - .m3u8 / outros -> Download/FixCobalt
 * Não precisa de permissão de armazenamento (minSdk 29 / scoped storage).
 */
object Downloader {
    private const val FOLDER = "FixCobalt"

    private data class Destination(val collection: Uri, val relativePath: String, val label: String)

    suspend fun download(
        context: Context,
        url: String,
        filename: String,
        ext: String,
        kind: String,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): SavedMedia = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val cleanExt = ext.lowercase().filter { it.isLetterOrDigit() }.take(5).ifBlank { "mp4" }
        val destination = destinationFor(kind, cleanExt)
        val mime = mimeTypeFor(cleanExt)
        val connection = Http.open(url, readTimeoutMs = 90_000)
        var downloadedTotal = 0L
        var createdUri: Uri? = null

        try {
            val total = connection.contentLengthLong
            val displayName = uniqueDisplayName(resolver, destination, sanitizeDisplayName(filename, cleanExt))

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, destination.relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(destination.collection, values)
                ?: throw IOException("Não foi possível criar o arquivo na pasta ${destination.label}.")
            createdUri = uri

            resolver.openOutputStream(uri)?.use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var lastReport = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloadedTotal += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastReport >= 180 || (total > 0 && downloadedTotal >= total)) {
                            lastReport = now
                            withContext(Dispatchers.Main) { onProgress(downloadedTotal, total) }
                        }
                    }
                    output.flush()
                    withContext(Dispatchers.Main) { onProgress(downloadedTotal, total) }
                }
            } ?: throw IOException("Não foi possível abrir o arquivo para escrita.")

            if (downloadedTotal <= 0L) {
                throw IOException("O servidor entregou um arquivo vazio.")
            }

            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            SavedMedia(displayName, destination.label, uri, downloadedTotal)
        } catch (t: Throwable) {
            createdUri?.let { uri -> runCatching { resolver.delete(uri, null, null) } }
            throw t
        } finally {
            connection.disconnect()
        }
    }

    private fun destinationFor(kind: String, ext: String): Destination {
        val base = Environment.DIRECTORY_MOVIES.takeIf { kind == "video" && ext != "m3u8" }
            ?: Environment.DIRECTORY_PICTURES.takeIf { kind == "image" }
            ?: Environment.DIRECTORY_MUSIC.takeIf { kind == "audio" }
            ?: Environment.DIRECTORY_DOWNLOADS
        val collection = when (base) {
            Environment.DIRECTORY_MOVIES -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            Environment.DIRECTORY_PICTURES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            Environment.DIRECTORY_MUSIC -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
        }
        val folderLabel = "$base/$FOLDER"
        return Destination(collection, "$folderLabel/", folderLabel)
    }

    private fun mimeTypeFor(ext: String): String = when (ext) {
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "mkv" -> "video/x-matroska"
        "m3u8" -> "application/vnd.apple.mpegurl"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "aac" -> "audio/aac"
        "flac" -> "audio/flac"
        else -> "application/octet-stream"
    }

    private fun sanitizeDisplayName(filename: String, ext: String): String {
        val raw = filename.trim().ifEmpty { "fixcobalt_${System.currentTimeMillis()}.$ext" }
        val dot = raw.lastIndexOf('.')
        val base = if (dot > 0) raw.substring(0, dot) else raw
        val safeBase = buildString {
            for (ch in base) {
                if (length >= 75) break
                append(if ((ch.isLetterOrDigit() && ch.code < 128) || ch == '_' || ch == '-') ch else '_')
            }
        }.ifBlank { "fixcobalt" }
        val safeExt = ext.filter { it.isLetterOrDigit() }.lowercase().take(5).ifBlank { "mp4" }
        return "$safeBase.$safeExt"
    }

    private fun uniqueDisplayName(resolver: ContentResolver, destination: Destination, filename: String): String {
        val dot = filename.lastIndexOf('.')
        val base = if (dot > 0) filename.substring(0, dot) else filename
        val ext = if (dot > 0) filename.substring(dot) else ""
        var candidate = filename
        var counter = 2
        while (exists(resolver, destination, candidate) && counter <= 60) {
            candidate = "${base}_$counter$ext"
            counter++
        }
        return candidate
    }

    private fun exists(resolver: ContentResolver, destination: Destination, displayName: String): Boolean {
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        return try {
            resolver.query(
                destination.collection,
                projection,
                selection,
                arrayOf(displayName, destination.relativePath),
                null,
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        } catch (_: Exception) {
            false
        }
    }

    /** Nome de arquivo no mesmo padrão do app de PC: base sanitizada + índice + extensão. */
    fun buildFilename(filenameBase: String, index: Int, ext: String): String {
        val safeBase = buildString {
            for (ch in filenameBase) {
                if (length >= 75) break
                append(if ((ch.isLetterOrDigit() && ch.code < 128) || ch == '_' || ch == '-') ch else '_')
            }
        }.ifBlank { "fixcobalt" }
        val safeExt = ext.filter { it.isLetterOrDigit() }.lowercase().take(5).ifBlank { "mp4" }
        return "${safeBase}_${index + 1}.$safeExt"
    }
}
