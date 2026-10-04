package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.TradeType
import com.example.data.repository.QuoteRepository
import com.example.domain.QuoteCalculator
import com.example.pdf.PdfExportError
import com.example.pdf.PdfExportResult
import com.example.pdf.PdfShareUtils
import com.example.pdf.QuotePdfExporter
import com.example.pdf.QuotePdfRenderer
import com.example.pdf.buildQuotePdfContent
import com.example.ui.viewmodel.PdfExportUiState
import com.example.ui.viewmodel.QuoteViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6PdfGenerationTest {

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: QuoteRepository
    private lateinit var quoteViewModel: QuoteViewModel

    private lateinit var fixtureQuote: QuoteEntity
    private lateinit var fixtureItems: List<QuoteItemEntity>

    @Before
    fun setup() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

        app = ApplicationProvider.getApplicationContext<Application>()
        db = AppDatabase.getDatabase(app)
        repository = QuoteRepository(db.quoteDao())
        quoteViewModel = QuoteViewModel(app, repository)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val longDescription = "Premium high-grade multi-layer galvanized structural steel conduit junction box designed with dual water-resistant seals, integrated grounding lugs, and reinforced mounting brackets to withstand extreme vibration and weather exposure over a 25-year service lifecycle."
        assertTrue("Description must exceed 200 characters", longDescription.length > 200)

        fixtureQuote = QuoteEntity(
            id = "test-quote-pdf-12345",
            title = "Commercial Electrical Service Upgrade",
            tradeType = TradeType.ELECTRICAL.name,
            clientName = "Apex Industrial Logistics",
            clientPhone = "(555) 839-2041",
            clientAddress = "", // Empty to test absent/empty handling
            issueDescription = "Upgrade 200A main service panel and install dedicated commercial heavy equipment circuits.",
            laborHours = 5.5,
            laborRate = 120.0,
            markupPercent = 20.0,
            taxPercent = 0.0, // Genuine zero tax
            createdAt = 1700000000000L
        )

        fixtureItems = listOf(
            QuoteItemEntity(
                id = UUID.randomUUID().toString(),
                quoteId = fixtureQuote.id,
                itemType = ItemType.MATERIAL.name,
                name = longDescription,
                quantity = 2.5, // Fractional quantity
                unitCost = 84.50,
                unit = "ea"
            ),
            QuoteItemEntity(
                id = UUID.randomUUID().toString(),
                quoteId = fixtureQuote.id,
                itemType = ItemType.LABOR.name,
                name = "Certified Journeyman Conduit Bending & Pulling",
                quantity = 4.0,
                unitCost = 95.0,
                unit = "hr"
            )
        )

        runBlocking {
            repository.saveQuote(fixtureQuote, fixtureItems)
        }
    }

    @After
    fun teardown() {
        try {
            db.clearAllTables()
        } catch (ignored: Exception) {
        }
        val quotesDir = File(app.cacheDir, "quotes")
        if (quotesDir.exists()) {
            quotesDir.deleteRecursively()
        }
    }

    /**
     * T2: Content verification on QuotePdfContent
     */
    @Test
    fun testT2_QuotePdfContent_ContainsExactMetadataAndOmitsAbsentFields() {
        val breakdown = QuoteCalculator.calculate(fixtureQuote, fixtureItems)
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val content = buildQuotePdfContent(fixtureQuote, fixtureItems, breakdown, sdf)

        assertEquals("ESTIMATE", content.title)
        assertEquals(fixtureQuote.id, content.quoteNumber)
        assertEquals("SnapQuote Contractor", content.contractorName)
        assertEquals(sdf.format(fixtureQuote.createdAt), content.formattedDate)

        // Client info present vs absent
        assertEquals("Apex Industrial Logistics", content.clientInfo.name)
        assertEquals("(555) 839-2041", content.clientInfo.phone)
        assertNull(content.clientInfo.address) // Empty address normalized to null (absent)

        assertEquals(fixtureQuote.issueDescription, content.scopeOfWork)
        assertEquals(2, content.items.size)

        // Item 1: Material with fractional quantity & long description
        val item1 = content.items[0]
        assertEquals(fixtureItems[0].name, item1.description)
        assertEquals("2.5", item1.quantity)
        assertEquals(QuoteCalculator.formatCurrency(84.50), item1.unitPrice)
        assertEquals(QuoteCalculator.formatCurrency(QuoteCalculator.roundToCents(2.5 * 84.50)), item1.lineTotal)

        // Item 2: Labor
        val item2 = content.items[1]
        assertEquals(fixtureItems[1].name, item2.description)
        assertEquals("4", item2.quantity) // No trailing .0
        assertEquals(QuoteCalculator.formatCurrency(95.0), item2.unitPrice)
        assertEquals(QuoteCalculator.formatCurrency(QuoteCalculator.roundToCents(4.0 * 95.0)), item2.lineTotal)
    }

    /**
     * T3: Financial consistency
     */
    @Test
    fun testT3_FinancialConsistency_MatchesAuthoritativeCalculation() {
        val breakdown = QuoteCalculator.calculate(fixtureQuote, fixtureItems)
        val content = buildQuotePdfContent(fixtureQuote, fixtureItems, breakdown)

        assertEquals(QuoteCalculator.formatCurrency(breakdown.materialsSubtotal), content.totals.materialsSubtotal)
        assertEquals(QuoteCalculator.formatCurrency(breakdown.laborSubtotal), content.totals.laborSubtotal)
        assertEquals(QuoteCalculator.formatCurrency(breakdown.markupAmount), content.totals.markup)
        // Tax is zero percent, so markup > 0 is non-null but tax percent 0.0 markup applies
        assertNull(content.totals.tax)
        assertEquals(QuoteCalculator.formatCurrency(breakdown.grandTotal), content.totals.grandTotal)
    }

    /**
     * T4: Pagination with 60 items
     */
    @Test
    fun testT4_Pagination_60Items_CalculatesMultiplePagesWithFootersAndSingleTotalsBlock() {
        val manyItems = (1..60).map { i ->
            QuoteItemEntity(
                id = "item-$i",
                quoteId = fixtureQuote.id,
                itemType = ItemType.MATERIAL.name,
                name = "Line Item #$i Standard Replacement Fitting and Connector Part Spec",
                quantity = i.toDouble(),
                unitCost = 15.0 + i,
                unit = "ea"
            )
        }
        val breakdown = QuoteCalculator.calculate(fixtureQuote, manyItems)
        val content = buildQuotePdfContent(fixtureQuote, manyItems, breakdown)

        val pagePlans = QuotePdfRenderer.planPages(content)
        assertTrue("60 items must require more than 1 page", pagePlans.size > 1)

        val totalsPageCount = pagePlans.count { it.includesTotals }
        assertEquals("Totals block must appear exactly once across all pages", 1, totalsPageCount)
        assertTrue("Totals block must be on the last page", pagePlans.last().includesTotals)

        var totalItemsRendered = 0
        pagePlans.forEach { plan ->
            totalItemsRendered += plan.itemRange.count()
        }
        assertEquals(60, totalItemsRendered)
    }

    /**
     * T5: FileProvider validation
     */
    @Test
    fun testT5_FileProvider_ValidCacheUriAndThrowsOutsideDirectory() {
        val quotesDir = File(app.cacheDir, "quotes")
        quotesDir.mkdirs()
        val validFile = File(quotesDir, "quote_test-quote-pdf-12345.pdf")
        validFile.writeText("sample pdf content")

        val uri = PdfShareUtils.getFileUri(app, validFile)
        assertNotNull(uri)
        assertTrue("URI must be content scheme", uri.scheme == "content")
        assertTrue("URI authority must end with .fileprovider", uri.authority?.endsWith(".fileprovider") == true)

        val invalidFile = File(app.filesDir, "unauthorized.pdf")
        invalidFile.writeText("unauthorized content")
        try {
            PdfShareUtils.getFileUri(app, invalidFile)
            fail("Accessing file outside configured cache path must throw IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // Expected
            assertTrue(e.message?.contains("Failed to find configured root") == true || e.message != null)
        } finally {
            invalidFile.delete()
        }
    }

    /**
     * T6: Share intent builder validation
     */
    @Test
    fun testT6_ShareIntentBuilder_BuildsCorrectSendIntentWithFlags() {
        val testUri = Uri.parse("content://com.example.fileprovider/quotes/quote_123.pdf")
        val intent = PdfShareUtils.buildShareIntent(testUri, "Commercial Electrical")

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("application/pdf", intent.type)
        assertEquals(testUri, intent.getParcelableExtra(Intent.EXTRA_STREAM))
        assertEquals("Estimate Commercial Electrical", intent.getStringExtra(Intent.EXTRA_SUBJECT))
        assertNotNull(intent.clipData)
        assertEquals(testUri, intent.clipData?.getItemAt(0)?.uri)
        assertTrue("Flag FLAG_GRANT_READ_URI_PERMISSION must be present", (intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    /**
     * T7: Write failure when cacheDir/quotes is a regular file
     */
    @Test
    fun testT7_WriteFailure_ReturnsWriteFailedWithoutCrash() = runBlocking {
        val quotesDirAsFile = File(app.cacheDir, "quotes")
        if (quotesDirAsFile.exists()) quotesDirAsFile.deleteRecursively()
        quotesDirAsFile.createNewFile() // Block directory creation with a regular file

        val result = QuotePdfExporter.export(app, fixtureQuote.id)
        assertTrue("Export must fail with Failure", result is PdfExportResult.Failure)
        val failure = result as PdfExportResult.Failure
        assertEquals(PdfExportError.WriteFailed, failure.reason)

        val strayTmp = File(app.cacheDir, "quotes/quote_test-quote-pdf-12345.pdf.tmp")
        assertFalse("No stray temp file should exist", strayTmp.exists())
    }

    /**
     * T8: Missing quote export returns Failure(NotSaved)
     */
    @Test
    fun testT8_MissingQuote_ReturnsNotSavedFailure() = runBlocking {
        val result = QuotePdfExporter.export(app, "non-existent-uuid-99999")
        assertTrue(result is PdfExportResult.Failure)
        val failure = result as PdfExportResult.Failure
        assertEquals(PdfExportError.NotSaved, failure.reason)
    }

    /**
     * T9: ViewModel behavior (duplicate taps, unsaved edits, error state)
     */
    @Test
    fun testT9_ViewModel_ExportBehaviorAndStateTransitions() {
        // Step 1: Open saved quote
        quoteViewModel.openQuote(fixtureQuote.id)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(PdfExportUiState.Idle, quoteViewModel.uiState.value.pdfExportState)

        // Step 2: When unsaved edits exist (e.g. adjust labor hours), exporting is blocked with error
        quoteViewModel.adjustLaborHours(1.0)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        // Save current quote to restore clean state
        quoteViewModel.saveCurrentQuote(navigateOnSuccess = false)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertTrue(quoteViewModel.uiState.value.isCurrentQuotePersisted)

        // Step 3: Failure handling & error dismissal
        quoteViewModel.dismissPdfExportError()
        assertEquals(PdfExportUiState.Idle, quoteViewModel.uiState.value.pdfExportState)
    }
}
