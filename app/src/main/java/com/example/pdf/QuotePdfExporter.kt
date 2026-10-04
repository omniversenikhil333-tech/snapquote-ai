package com.example.pdf

import android.content.Context
import android.graphics.pdf.PdfDocument
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.repository.QuoteRepository
import com.example.domain.QuoteCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed class PdfExportError {
    object NotSaved : PdfExportError()
    object IncompleteData : PdfExportError()
    object WriteFailed : PdfExportError()
    object NoShareTarget : PdfExportError()

    fun getUserMessage(): String = when (this) {
        is NotSaved -> "Quote is not saved yet. Please save the quote before exporting."
        is IncompleteData -> "Unable to export quote due to incomplete or corrupted data."
        is WriteFailed -> "Failed to write PDF file to storage. Please try again."
        is NoShareTarget -> "No app available to share PDFs."
    }
}

sealed class PdfExportResult {
    data class Success(val file: File) : PdfExportResult()
    data class Failure(val reason: PdfExportError) : PdfExportResult()
}

object QuotePdfExporter {

    private const val TAG = "QuotePdfExporter"
    private const val CLEANUP_MAX_AGE_MS = 24 * 60 * 60 * 1000L // 24 hours

    suspend fun export(context: Context, quoteId: String): PdfExportResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var document: PdfDocument? = null
        var tempFile: File? = null

        try {
            val repository = QuoteRepository(AppDatabase.getDatabase(appContext).quoteDao())
            val quoteWithItems = repository.getQuoteById(quoteId).firstOrNull()
                ?: return@withContext PdfExportResult.Failure(PdfExportError.NotSaved)

            val quote = quoteWithItems.quote
            val items = quoteWithItems.items
            val breakdown = QuoteCalculator.calculate(quote, items)

            val content = buildQuotePdfContent(quote, items, breakdown)

            val quotesDir = File(appContext.cacheDir, "quotes")
            if (!quotesDir.isDirectory && !quotesDir.mkdirs()) {
                Log.e(TAG, "Failed to create quotes directory in cache")
                return@withContext PdfExportResult.Failure(PdfExportError.WriteFailed)
            }

            // Housekeeping: delete PDF or TMP files older than 24 hours
            cleanupOldExports(quotesDir)

            val sanitizedId = quote.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val finalFile = File(quotesDir, "quote_$sanitizedId.pdf")
            tempFile = File(quotesDir, "quote_$sanitizedId.pdf.tmp")

            if (tempFile.exists()) {
                tempFile.delete()
            }

            document = PdfDocument()
            val coroutineContext = currentCoroutineContext()
            QuotePdfRenderer.render(document, content, coroutineContext)

            FileOutputStream(tempFile).use { fos ->
                document.writeTo(fos)
                fos.flush()
            }

            document.close()
            document = null

            // Atomic rename
            if (finalFile.exists()) {
                finalFile.delete()
            }

            val renamed = tempFile.renameTo(finalFile)
            if (!renamed) {
                Log.e(TAG, "Failed to rename temp PDF to final file")
                tempFile.delete()
                return@withContext PdfExportResult.Failure(PdfExportError.WriteFailed)
            }

            PdfExportResult.Success(finalFile)
        } catch (e: CancellationException) {
            tempFile?.let { if (it.exists()) it.delete() }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "PDF Export failed", e)
            tempFile?.let { if (it.exists()) it.delete() }
            PdfExportResult.Failure(PdfExportError.WriteFailed)
        } finally {
            try {
                document?.close()
            } catch (ignored: Exception) {
            }
        }
    }

    private fun cleanupOldExports(dir: File) {
        try {
            val now = System.currentTimeMillis()
            dir.listFiles()?.forEach { file ->
                if ((file.name.endsWith(".pdf") || file.name.endsWith(".tmp")) &&
                    (now - file.lastModified() > CLEANUP_MAX_AGE_MS)
                ) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to perform export cleanup", e)
        }
    }
}
