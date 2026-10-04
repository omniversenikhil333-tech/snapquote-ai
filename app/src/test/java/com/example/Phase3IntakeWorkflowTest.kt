package com.example

import android.app.Application
import android.graphics.Bitmap
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.TradeType
import com.example.data.repository.QuoteRepository
import com.example.ui.viewmodel.IntakeStep
import com.example.ui.viewmodel.IntakeViewModel
import com.example.ui.viewmodel.JobCaptureInput
import com.example.ui.viewmodel.QuoteViewModel
import com.example.ui.viewmodel.ScreenTab
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3IntakeWorkflowTest {

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: QuoteRepository
    private lateinit var intakeViewModel: IntakeViewModel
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
        intakeViewModel = IntakeViewModel()
        quoteViewModel = QuoteViewModel(app, repository)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
    }

    @After
    fun teardown() {
        db.close()
    }

    /**
     * Requirement 2: Customer input validation.
     * Client Name is required; cannot proceed without a valid name.
     */
    @Test
    fun testCustomerInputValidation_RequiresCustomerName() {
        // Starts at step 1: CUSTOMER_DETAILS
        assertEquals(IntakeStep.CUSTOMER_DETAILS, intakeViewModel.currentStep.value)

        // Try proceeding with blank name
        intakeViewModel.updateCustomerDetails("", "(555) 000-1111", "123 Elm St")
        val successWithoutName = intakeViewModel.goToNextStep()

        // Progression must be rejected and error set
        assertFalse(successWithoutName)
        assertEquals(IntakeStep.CUSTOMER_DETAILS, intakeViewModel.currentStep.value)
        assertNotNull(intakeViewModel.captureInput.value.nameValidationError)

        // Enter valid customer name
        intakeViewModel.updateCustomerDetails("Robert Vance", "(555) 000-1111", "123 Elm St")
        val successWithName = intakeViewModel.goToNextStep()

        // Progression allowed to step 2: CAPTURE_JOB
        assertTrue(successWithName)
        assertEquals(IntakeStep.CAPTURE_JOB, intakeViewModel.currentStep.value)
        assertEquals(null, intakeViewModel.captureInput.value.nameValidationError)
    }

    /**
     * Requirement 8 & 9: Navigation & state preservation.
     * Back navigation must not discard user-entered customer info, media, or description.
     */
    @Test
    fun testNavigationAndStatePreservation_BackwardAndForwardMaintainsState() {
        // Step 1: Customer Details
        intakeViewModel.updateCustomerDetails("Sarah Connor", "(555) 345-6789", "404 Skynet Ave")
        assertTrue(intakeViewModel.goToNextStep())
        assertEquals(IntakeStep.CAPTURE_JOB, intakeViewModel.currentStep.value)

        // Step 2: Media
        val mockBitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        intakeViewModel.setMediaBitmap(mockBitmap)
        assertTrue(intakeViewModel.goToNextStep())
        assertEquals(IntakeStep.DESCRIBE_WORK, intakeViewModel.currentStep.value)

        // Step 3: Describe Work
        intakeViewModel.setTrade(TradeType.ELECTRICAL)
        intakeViewModel.updateWorkDescription("Burned circuit breaker needs urgent replacement")
        intakeViewModel.toggleVoiceChip("OSHA Lockout required")

        // Step back to Step 2
        assertTrue(intakeViewModel.goToPreviousStep())
        assertEquals(IntakeStep.CAPTURE_JOB, intakeViewModel.currentStep.value)
        // Media still intact
        assertNotNull(intakeViewModel.captureInput.value.mediaBitmap)

        // Step back to Step 1
        assertTrue(intakeViewModel.goToPreviousStep())
        assertEquals(IntakeStep.CUSTOMER_DETAILS, intakeViewModel.currentStep.value)
        // Customer details still intact
        assertEquals("Sarah Connor", intakeViewModel.captureInput.value.customerName)
        assertEquals("(555) 345-6789", intakeViewModel.captureInput.value.customerPhone)
        assertEquals("404 Skynet Ave", intakeViewModel.captureInput.value.customerAddress)

        // Step forward again to Step 3
        assertTrue(intakeViewModel.goToNextStep()) // to Step 2
        assertTrue(intakeViewModel.goToNextStep()) // to Step 3
        assertEquals(IntakeStep.DESCRIBE_WORK, intakeViewModel.currentStep.value)

        // Description and voice chip still intact
        assertTrue(intakeViewModel.captureInput.value.workDescription.contains("Burned circuit breaker"))
        assertTrue(intakeViewModel.captureInput.value.selectedVoiceChips.contains("OSHA Lockout required"))
    }

    /**
     * Requirement 5, 8 & 9: Prevention of Premature Quote Persistence.
     * Merely reaching the AI generation step and entering the editor MUST NOT persist a quote into Room.
     * Only explicit saving persists to the database.
     */
    @Test
    fun testPreventionOfPrematureQuoteEntityPersistence() = runBlocking {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // Initial database must have 0 quotes
        assertEquals(0, repository.countQuotes())

        val captureInput = JobCaptureInput(
            customerName = "David Miller",
            customerPhone = "(555) 888-9999",
            customerAddress = "99 Willow Lane",
            tradeType = TradeType.PLUMBING,
            workDescription = "Burst 3/4 inch copper pipe in crawlspace"
        )

        // Trigger generation
        quoteViewModel.generateEstimateFromIntake(captureInput)

        // Wait for background Dispatchers.IO estimation work to complete
        var attempts = 0
        while ((quoteViewModel.uiState.value.isGenerating || quoteViewModel.uiState.value.currentTab != ScreenTab.QUOTE_EDITOR) && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // Verification 1: In-memory active quote has been prepared
        val uiState = quoteViewModel.uiState.value
        assertEquals(ScreenTab.QUOTE_EDITOR, uiState.currentTab)
        assertNotNull(uiState.activeQuote)
        assertEquals("David Miller", uiState.activeQuote?.customer_name)
        assertFalse(uiState.activeItems.isEmpty())
        assertFalse(uiState.isCurrentQuotePersisted)

        // Verification 2: CRITICAL — Room Database STILL has 0 quotes!
        assertEquals(0, repository.countQuotes())

        // Now user explicitly saves the quote
        quoteViewModel.saveCurrentQuote()
        var saveAttempts = 0
        while (!quoteViewModel.uiState.value.isCurrentQuotePersisted && saveAttempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            saveAttempts++
        }

        // Verification 3: Quote is now persisted in Room
        assertTrue(quoteViewModel.uiState.value.isCurrentQuotePersisted)
        assertEquals(1, repository.countQuotes())
    }

    /**
     * Exact 8-step workflow validation:
     * 1. Dashboard -> Tap New Quote
     * 2. Test Client Name validation. Enter customer details -> Continue.
     * 3. Take/select a photo -> Verify preview -> Continue.
     * 4. Enter description -> Tap Generate Estimate.
     * 5. Visual loading state appears.
     * 6. Successful generation reaches QuoteEditor.
     * 7. Navigate backward through the flow and verify previously entered data remains intact.
     * 8. Verify no completed QuoteEntity was persisted in Room prematurely.
     */
    @Test
    fun testExactWorkflowSteps() = runBlocking {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // Step 1: Dashboard -> Tap New Quote
        quoteViewModel.startNewQuoteIntake()
        intakeViewModel.reset()
        assertEquals(ScreenTab.NEW_QUOTE, quoteViewModel.uiState.value.currentTab)
        assertEquals(IntakeStep.CUSTOMER_DETAILS, intakeViewModel.currentStep.value)

        // Step 2: Test Client Name validation. Enter customer details -> Continue
        assertFalse(intakeViewModel.goToNextStep()) // Blocked because blank
        intakeViewModel.updateCustomerDetails("Eleanor Vance", "(555) 789-0123", "24 Redwood Blvd")
        assertTrue(intakeViewModel.goToNextStep()) // Advances to Step 2
        assertEquals(IntakeStep.CAPTURE_JOB, intakeViewModel.currentStep.value)

        // Step 3: Take/select a photo -> Verify preview -> Continue
        val testPhoto = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        intakeViewModel.setMediaBitmap(testPhoto)
        assertNotNull(intakeViewModel.captureInput.value.mediaBitmap)
        assertTrue(intakeViewModel.goToNextStep()) // Advances to Step 3
        assertEquals(IntakeStep.DESCRIBE_WORK, intakeViewModel.currentStep.value)

        // Step 4 & 5: Enter description -> Tap Generate Estimate
        intakeViewModel.updateWorkDescription("Pinhole leak on bathroom water supply line")
        val input = intakeViewModel.captureInput.value

        quoteViewModel.generateEstimateFromIntake(input)
        var attempts = 0
        while ((quoteViewModel.uiState.value.isGenerating || quoteViewModel.uiState.value.currentTab != ScreenTab.QUOTE_EDITOR) && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // Step 6: Successful generation reaches QuoteEditor
        assertEquals(ScreenTab.QUOTE_EDITOR, quoteViewModel.uiState.value.currentTab)
        assertEquals("Eleanor Vance", quoteViewModel.uiState.value.activeQuote?.customer_name)

        // Step 7: Navigate backward through the intake flow and verify previously entered data remains intact
        assertTrue(intakeViewModel.goToPreviousStep())
        assertEquals(IntakeStep.CAPTURE_JOB, intakeViewModel.currentStep.value)
        assertNotNull(intakeViewModel.captureInput.value.mediaBitmap)

        assertTrue(intakeViewModel.goToPreviousStep())
        assertEquals(IntakeStep.CUSTOMER_DETAILS, intakeViewModel.currentStep.value)
        assertEquals("Eleanor Vance", intakeViewModel.captureInput.value.customerName)
        assertEquals("(555) 789-0123", intakeViewModel.captureInput.value.customerPhone)
        assertEquals("24 Redwood Blvd", intakeViewModel.captureInput.value.customerAddress)

        // Step 8: Verify no completed QuoteEntity was persisted in Room prematurely
        assertEquals(0, repository.countQuotes())
    }
}
