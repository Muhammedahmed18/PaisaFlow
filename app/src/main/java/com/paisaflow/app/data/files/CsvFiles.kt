package com.paisaflow.app.data.files

import android.content.ContentResolver
import android.net.Uri
import com.paisaflow.app.domain.csv.CsvFileError
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The largest file an import opens. */
private const val MAX_CSV_BYTES = 20 * 1024 * 1024

sealed interface CsvText {
    data class Read(val text: String) : CsvText
    data class Failed(val error: CsvFileError) : CsvText
}

/** Reads and writes the files the user picked with the system file picker. No permission is needed. */
class CsvFiles(private val resolver: ContentResolver) {
    suspend fun read(uri: Uri): CsvText = withContext(Dispatchers.IO) {
        try {
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (out.size() <= MAX_CSV_BYTES) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            } ?: return@withContext CsvText.Failed(CsvFileError.Unreadable)
            if (bytes.size > MAX_CSV_BYTES) return@withContext CsvText.Failed(CsvFileError.TooLarge)
            decode(bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // File providers belong to other apps and fail in their own ways.
            CsvText.Failed(CsvFileError.Unreadable)
        }
    }

    /** Throws if the file cannot be written. */
    suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        // "wt" empties a file that is being replaced.
        val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open the file")
        output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}

/** Refuses anything that is not UTF-8, so that no name or note is silently damaged. */
fun decode(bytes: ByteArray): CsvText = try {
    CsvText.Read(Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString())
} catch (e: CharacterCodingException) {
    CsvText.Failed(CsvFileError.NotCsv)
}
