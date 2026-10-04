package com.example

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.AppDatabase
import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.TradeType
import com.example.data.repository.QuoteRepository
import com.example.pdf.PdfExportResult
import com.example.pdf.QuotePdfExporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class Phase6PdfInstrumentedTest {

    /**
     * T1: PDF creation on real Android device / emulator
     */
    @Test
    fun testT1_RealPdfCreation_SucceedsAndGeneratesValidPdfFile() = runBlocking {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val db = AppDatabase.getDatabase(appContext)
        val repository = QuoteRepository(db.quoteDao())

        val quote = QuoteEntity(
            id = "instrumented-pdf-${UUID.randomUUID()}",
            title = "Test Plumbing Installation",
            tradeType = TradeType.PLUMBING.name,
            clientName = "Jane Doe",
            clientPhone = "(555) 123-4567",
            laborHours = 3.0,
            laborRate = 110.0,
            markupPercent = 25.0,
            taxPercent = 8.0
        )
        val item = QuoteItemEntity(
            quoteId = quote.id,
            itemType = ItemType.MATERIAL.name,
            name = "Copper Fitting",
            quantity = 2.0,
            unitCost = 15.0
        )

        repository.saveQuote(quote, listOf(item))

        val result = QuotePdfExporter.export(appContext, quote.id)
        assertTrue("Export must succeed", result is PdfExportResult.Success)

        val file = (result as PdfExportResult.Success).file
        assertTrue("File must exist", file.exists())
        assertTrue("File must be > 0 bytes", file.length() > 0)
        assertTrue("File must end with .pdf", file.name.endsWith(".pdf"))

        val headerBytes = file.inputStream().use { input ->
            val buf = ByteArray(5)
            input.read(buf)
            String(buf)
        }
        assertEquals("%PDF-", headerBytes)

        val tmpFile = File(file.parentFile, "${file.name}.tmp")
        assertFalse("No temporary file should remain", tmpFile.exists())
    }
}
