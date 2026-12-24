package com.paisaflow.app.data.files

import android.content.ContentResolver
import android.net.Uri
import com.paisaflow.app.domain.csv.CsvFileError
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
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

// The first bytes of spreadsheets and documents people may pick by mistake: xlsx, PDF and xls.
private val NOT_TEXT = listOf("PK\u0003\u0004", "%PDF", "\u00D0\u00CF\u0011\u00E0")

/**
 * UTF-8 or UTF-16, and failing those Windows-1252, which older Excel saves. A file that is not text
 * is refused.
 */
fun decode(bytes: ByteArray): CsvText {
    val start = String(bytes, 0, minOf(bytes.size, 4), Charsets.ISO_8859_1)
    if (NOT_TEXT.any { start.startsWith(it) }) return CsvText.Failed(CsvFileError.NotCsv)
    val wide = wideCharset(bytes)
    val text = if (wide != null) {
        strictly(bytes, wide)
    } else if (bytes.any { it == 0.toByte() }) {
        null
    } else {
        strictly(bytes, Charsets.UTF_8) ?: strictly(bytes, Charset.forName("windows-1252"))
    }
    return if (text == null) CsvText.Failed(CsvFileError.NotCsv) else CsvText.Read(text.removePrefix("\uFEFF"))
}

/** UTF-16, told by its byte order mark or by the zero in every other byte. */
private fun wideCharset(bytes: ByteArray): Charset? {
    if (bytes.size < 2) return null
    val first = bytes[0].toInt() and 0xFF
    val second = bytes[1].toInt() and 0xFF
    return when {
        first == 0xFF && second == 0xFE -> Charsets.UTF_16LE
        first == 0xFE && second == 0xFF -> Charsets.UTF_16BE
        first != 0 && second == 0 -> Charsets.UTF_16LE
        first == 0 && second != 0 -> Charsets.UTF_16BE
        else -> null
    }
}

private fun strictly(bytes: ByteArray, charset: Charset): String? = try {
    charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
} catch (e: CharacterCodingException) {
    null
}
