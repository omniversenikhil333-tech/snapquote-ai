package com.example

import android.app.Application
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.repository.QuoteRepository
import com.example.domain.QuoteCalculator
import com.example.ui.viewmodel.QuoteViewModel
import com.example.ui.viewmodel.ScreenTab
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4EstimateReviewTest {

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: QuoteRepository
    private lateinit var quoteViewModel: QuoteViewModel

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    db.execSQL("PRAGMA foreign_keys=ON;")
                }
            })
            .build()
        db.openHelper.writableDatabase.execSQL("PRAGMA foreign_keys=ON;")

        repository = QuoteRepository(db.quoteDao())
        quoteViewModel = QuoteViewModel(app, repository)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
    }

    @After
    fun teardown() {
        db.close()
    }

    /**
     * Requirement 8: Realistic Calculation Test Scenario
     * - MAT 1: 2-inch PVC Pipe (10ft), Qty: 1, Price: $18.50
     * - MAT 2: PVC Primer & Cement, Qty: 1, Price: $9.99
     * - LABOR: Hours: 2.5, Rate: $110.00
     *
     * Verify materials subtotal, labor subtotal, direct cost, markup, tax, and final grand total.
     * Verify immediate updates when values change.
     */
    @Test
    fun testRealisticCalculationTestScenario() {
        val quoteId = UUID.randomUUID().toString()
        val quote = QuoteEntity(
            id = quoteId,
            customer_name = "Frank Gallagher",
            labor_hours = 2.5,
            labor_rate = 110.0,
            markup = 20.0,
            tax_rate = 8.25
        )

        val mat1 = QuoteItemEntity(
            quoteId = quoteId,
            itemType = ItemType.MATERIAL.name,
            name = "2-inch PVC Pipe (10ft)",
            quantity = 1.0,
            unitCost = 18.50
        )

        val mat2 = QuoteItemEntity(
            quoteId = quoteId,
            itemType = ItemType.MATERIAL.name,
            name = "PVC Primer & Cement",
            quantity = 1.0,
            unitCost = 9.99
        )

        val breakdown = QuoteCalculator.calculate(quote, listOf(mat1, mat2))

        // Materials: 18.50 + 9.99 = 28.49
        assertEquals(28.49, breakdown.materialsSubtotal, 0.001)

        // Labor: 2.5 * 110.00 = 275.00
        assertEquals(275.00, breakdown.laborSubtotal, 0.001)

        // Direct Cost: 28.49 + 275.00 = 303.49
        assertEquals(303.49, breakdown.directCostTotal, 0.001)

        // Markup (20%): 303.49 * 0.20 = 60.70
        assertEquals(60.70, breakdown.markupAmount, 0.001)

        // Subtotal with Markup: 303.49 + 60.70 = 364.19
        assertEquals(364.19, breakdown.subtotalWithMarkup, 0.001)

        // Tax (8.25%): 364.19 * 0.0825 = 30.05
        assertEquals(30.05, breakdown.taxAmount, 0.001)

        // Grand Total: 364.19 + 30.05 = 394.24
        assertEquals(394.24, breakdown.grandTotal, 0.001)

        // Instant update verification: Change MAT 1 quantity to 2
        val mat1Updated = mat1.copy(quantity = 2.0)
        val updatedBreakdown = QuoteCalculator.calculate(quote, listOf(mat1Updated, mat2))

        // Updated Materials: 2 * 18.50 + 9.99 = 37.00 + 9.99 = 46.99
        assertEquals(46.99, updatedBreakdown.materialsSubtotal, 0.001)
        // Updated Direct Cost: 46.99 + 275.00 = 321.99
        assertEquals(321.99, updatedBreakdown.directCostTotal, 0.001)
        // Updated Markup (20%): 321.99 * 0.20 = 64.40
        assertEquals(64.40, updatedBreakdown.markupAmount, 0.001)
        // Updated Subtotal: 321.99 + 64.40 = 386.39
        assertEquals(386.39, updatedBreakdown.subtotalWithMarkup, 0.001)
        // Updated Tax (8.25%): 386.39 * 0.0825 = 31.88
        assertEquals(31.88, updatedBreakdown.taxAmount, 0.001)
        // Updated Grand Total: 386.39 + 31.88 = 418.27
        assertEquals(418.27, updatedBreakdown.grandTotal, 0.001)
    }

    /**
     * Requirement 2 & 5: AI Output Uncertainty & Financial Safety
     * Unknown/missing values MUST NOT silently become 0.
     * Save Quote MUST BE BLOCKED while any value is marked "requires confirmation".
     */
    @Test
    fun testUnconfirmedMissingData_BlocksSaveQuoteUntilResolved() = runBlocking {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(0, repository.countQuotes())

        // Set up in-memory draft with one unconfirmed price
        val quoteId = UUID.randomUUID().toString()
        val quote = QuoteEntity(id = quoteId, customer_name = "Unconfirmed Test")
        val confirmedItem = QuoteItemEntity(
            id = "item-1",
            quoteId = quoteId,
            name = "Standard Flange",
            quantity = 1.0,
            unitCost = 22.0,
            requiresConfirmation = false
        )
        val unconfirmedItem = QuoteItemEntity(
            id = "item-2",
            quoteId = quoteId,
            name = "Custom Brass Fitting",
            quantity = 1.0,
            unitCost = 0.0,
            requiresConfirmation = true,
            unconfirmedReason = "Price requires confirmation"
        )

        // Set up in-memory draft via intake
        val input = com.example.ui.viewmodel.JobCaptureInput(
            customerName = "Unconfirmed Test",
            workDescription = "Inspect leaking joint"
        )
        quoteViewModel.generateEstimateFromIntake(input)
        var initAttempts = 0
        while ((quoteViewModel.uiState.value.isGenerating || quoteViewModel.uiState.value.currentTab != ScreenTab.QUOTE_EDITOR) && initAttempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            initAttempts++
        }

        // Add an item that requires price confirmation
        quoteViewModel.addNewItem(ItemType.MATERIAL, "Custom Brass Fitting", 1.0, "ea", 0.0)
        val itemsWithUnconfirmed = quoteViewModel.uiState.value.activeItems.map {
            if (it.description == "Custom Brass Fitting") it.copy(requiresConfirmation = true, unconfirmedReason = "Price requires confirmation") else it
        }
        itemsWithUnconfirmed.forEach { quoteViewModel.updateItem(it) }

        // Attempt to save -> MUST RETURN FALSE AND NOT PERSIST DUE TO UNRESOLVED ITEM
        val saveResult = quoteViewModel.saveCurrentQuote()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(saveResult)
        assertEquals(0, repository.countQuotes())
        assertNotNull(quoteViewModel.uiState.value.errorMessage)
        assertTrue(quoteViewModel.uiState.value.errorMessage!!.contains("require"))

        // Now resolve the item by updating price
        val resolvedItem = itemsWithUnconfirmed.first { it.description == "Custom Brass Fitting" }
            .copy(unit_price = 45.0, requiresConfirmation = false, unconfirmedReason = null, isUserEdited = true)
        quoteViewModel.updateItem(resolvedItem)

        // Attempt save again -> MUST SUCCEED ATOMICALLY
        val secondSaveResult = quoteViewModel.saveCurrentQuote()
        var attempts = 0
        while (!quoteViewModel.uiState.value.isCurrentQuotePersisted && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        assertTrue(secondSaveResult)
        assertTrue(quoteViewModel.uiState.value.isCurrentQuotePersisted)
        assertEquals(1, repository.countQuotes())
    }

    /**
     * Requirement 1: Discard Unsaved Estimate
     * If user chooses Discard, the draft is cleared and NO QuoteEntity is written to Room.
     */
    @Test
    fun testDiscardUnsavedEstimate_DoesNotPersistToRoom() = runBlocking {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(0, repository.countQuotes())

        // Start intake and create active temporary draft
        quoteViewModel.startNewQuoteIntake()
        quoteViewModel.addNewItem(ItemType.MATERIAL, "Temporary Pipe", 2.0, "ea", 15.0)

        // Call discard
        quoteViewModel.discardCurrentQuote()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // Verify draft was cleared and 0 rows written to database
        assertNull(quoteViewModel.uiState.value.activeQuote)
        assertEquals(0, quoteViewModel.uiState.value.activeItems.size)
        assertEquals(ScreenTab.DASHBOARD, quoteViewModel.uiState.value.currentTab)
        assertEquals(0, repository.countQuotes())
    }
}
