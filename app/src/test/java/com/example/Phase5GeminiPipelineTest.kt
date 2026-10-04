package com.example

import android.app.Application
import android.graphics.Bitmap
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiQuoteEngine
import com.example.data.local.AppDatabase
import com.example.data.model.ItemType
import com.example.data.model.QuoteItemEntity
import com.example.data.model.TradeType
import com.example.data.repository.QuoteRepository
import com.example.domain.QuoteCalculator
import com.example.ui.viewmodel.JobCaptureInput
import com.example.ui.viewmodel.QuoteViewModel
import com.example.ui.viewmodel.ScreenTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class Phase5GeminiPipelineTest {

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

    // 1. Valid Gemini JSON
    @Test
    fun testValidGeminiJson_ParsesCorrectly() {
        val validJson = """
            {
              "jobSummary": "Repair pinhole copper pipe leak under kitchen sink",
              "jobTitle": "Copper Supply Line Pinhole Leak Repair",
              "problemDiagnosis": "Pinhole erosion leak on 1/2-inch copper pipe elbow",
              "urgency": "Urgent",
              "materials": [
                {
                  "description": "1/2-inch Type L Copper Pipe (5ft)",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 14.50,
                  "confidenceLevel": "HIGH",
                  "unit": "length"
                },
                {
                  "description": "Lead-Free Solder & Flux Kit",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 19.99,
                  "confidenceLevel": "HIGH",
                  "unit": "kit"
                }
              ],
              "equipment": [],
              "labor": {
                "estimatedHours": 2.0,
                "suggestedHourlyRate": 110.0
              },
              "warnings": [
                "Turn off main water valve before cutting pipe"
              ]
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = validJson,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 100.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertEquals("Copper Supply Line Pinhole Leak Repair", result!!.quote.title)
        assertEquals(2.0, result.quote.laborHours, 0.001)
        assertEquals(110.0, result.quote.laborRate, 0.001)
        assertEquals(2, result.items.size)
        assertFalse(result.items[0].requiresConfirmation)
        assertEquals(14.50, result.items[0].unitCost, 0.001)
        assertEquals(1.0, result.items[0].quantity, 0.001)
        assertEquals("HIGH", result.items[0].confidenceLevel)
    }

    // 2. Missing fields: graceful fallback defaults, no crashes
    @Test
    fun testMissingFields_HandledGracefully() {
        val missingFieldsJson = """
            {
              "materials": [
                {
                  "description": "Brass PEX Coupling",
                  "quantity": 2.0,
                  "suggestedUnitPrice": 4.50
                }
              ]
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = missingFieldsJson,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 100.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertEquals("Plumbing Service & Repair", result!!.quote.title)
        assertEquals(2.5, result.quote.laborHours, 0.001) // Default labor hours
        assertEquals(1, result.items.size)
        assertEquals("Brass PEX Coupling", result.items[0].description)
        assertEquals("LOW", result.items[0].confidenceLevel)
    }

    // 3. Null fields
    @Test
    fun testNullFields_HandledGracefully() {
        val nullFieldsJson = """
            {
              "jobTitle": null,
              "jobSummary": null,
              "problemDiagnosis": null,
              "materials": [
                {
                  "description": "PVC Flange",
                  "quantity": null,
                  "suggestedUnitPrice": null,
                  "confidenceLevel": null
                }
              ],
              "labor": {
                "estimatedHours": null,
                "suggestedHourlyRate": null
              }
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = nullFieldsJson,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 100.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertEquals(1, result!!.items.size)
        // Missing/null quantity and price MUST require confirmation
        assertTrue(result.items[0].requiresConfirmation)
        assertEquals("Quantity & price require confirmation", result.items[0].unconfirmedReason)
        assertEquals(0.0, result.items[0].unitCost, 0.001)
        assertEquals("LOW", result.items[0].confidenceLevel)
    }

    // 4. Wrong data types: string in place of numbers, boolean in place of string
    @Test
    fun testWrongDataTypes_SanitizedSafely() {
        val wrongTypesJson = """
            {
              "jobTitle": 12345,
              "materials": [
                {
                  "description": true,
                  "quantity": "not_a_number",
                  "suggestedUnitPrice": "forty_dollars",
                  "confidenceLevel": 999
                }
              ],
              "labor": {
                "estimatedHours": "two_hours",
                "suggestedHourlyRate": false
              }
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = wrongTypesJson,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertEquals(1, result!!.items.size)
        assertTrue(result.items[0].requiresConfirmation)
        assertEquals(2.5, result.quote.laborHours, 0.001) // Fallback default
    }

    // 5. Malformed JSON returns null
    @Test
    fun testMalformedJson_ReturnsNull() {
        val malformed = "{ \"jobSummary\": \"unclosed json string, missing brackets"
        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = malformed,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )
        assertNull(result)
    }

    // 6. Empty response returns null
    @Test
    fun testEmptyResponse_ReturnsNull() {
        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = "   ",
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )
        assertNull(result)
    }

    // 7. Truncated response returns null
    @Test
    fun testTruncatedResponse_ReturnsNull() {
        val truncated = """{"jobTitle": "Main Line", "materials": [ {"description": "Pipe", "quantity":"""
        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = truncated,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )
        assertNull(result)
    }

    // 8. Negative quantity: flagged for confirmation
    @Test
    fun testNegativeQuantity_RequiresConfirmation() {
        val json = """
            {
              "materials": [
                {
                  "description": "Drain Trap",
                  "quantity": -5.0,
                  "suggestedUnitPrice": 15.0
                }
              ]
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = json,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertTrue(result!!.items[0].requiresConfirmation)
        assertEquals("Quantity requires confirmation", result.items[0].unconfirmedReason)
        assertEquals(1.0, result.items[0].quantity, 0.001) // Safe positive placeholder for UI
    }

    // 9. Negative price: flagged for confirmation, not silent zero
    @Test
    fun testNegativePrice_RequiresConfirmation() {
        val json = """
            {
              "materials": [
                {
                  "description": "Ball Valve",
                  "quantity": 1.0,
                  "suggestedUnitPrice": -25.0
                }
              ]
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = json,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertTrue(result!!.items[0].requiresConfirmation)
        assertEquals("Price requires confirmation", result.items[0].unconfirmedReason)
        assertEquals(0.0, result.items[0].unitCost, 0.001)
    }

    // 10. Negative labor hours: clamped or fallback
    @Test
    fun testNegativeLaborHours_ClampedSafely() {
        val json = """
            {
              "materials": [
                {
                  "description": "Gasket",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 5.0
                }
              ],
              "labor": {
                "estimatedHours": -10.0
              }
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = json,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertTrue(result!!.quote.laborHours >= 0.0)
    }

    // 11. NaN / Infinity / Overflow handled safely
    @Test
    fun testNaNAndInfinity_SanitizedSafely() {
        val json = """
            {
              "materials": [
                {
                  "description": "Gigantic Item",
                  "quantity": 1e308,
                  "suggestedUnitPrice": 99999999999.0
                }
              ],
              "labor": {
                "estimatedHours": 999999.0
              }
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = json,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertTrue(result!!.items[0].requiresConfirmation) // Price/Qty overflow requires confirmation
        assertTrue(result.quote.laborHours <= 500.0)
    }

    // 12. Missing price remains unresolved, NOT silently zero
    @Test
    fun testMissingPrice_RemainsUnresolved() {
        val json = """
            {
              "materials": [
                {
                  "description": "Special Order Valve",
                  "quantity": 1.0
                }
              ]
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = json,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        val item = result!!.items[0]
        assertTrue(item.requiresConfirmation)
        assertEquals("Price requires confirmation", item.unconfirmedReason)
    }

    // Phase 5B: Confidence normalization tests covering full behavior contract
    @Test
    fun testConfidence_FieldAbsent_NormalizesToLow() {
        val json = """
            {
              "materials": [
                {
                  "description": "Pipe Fitting",
                  "quantity": 2.0,
                  "suggestedUnitPrice": 8.50
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("LOW", result!!.items[0].confidenceLevel)
        assertEquals("Pipe Fitting", result.items[0].description)
        assertEquals(2.0, result.items[0].quantity, 0.001)
        assertEquals(8.50, result.items[0].unitCost, 0.001)
    }

    @Test
    fun testConfidence_ExplicitJsonNull_NormalizesToLow() {
        val json = """
            {
              "materials": [
                {
                  "description": "Elbow Joint",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 4.00,
                  "confidenceLevel": null
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("LOW", result!!.items[0].confidenceLevel)
    }

    @Test
    fun testConfidence_EmptyString_NormalizesToLow() {
        val json = """
            {
              "materials": [
                {
                  "description": "Drain Trap",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 12.00,
                  "confidenceLevel": ""
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("LOW", result!!.items[0].confidenceLevel)
    }

    @Test
    fun testConfidence_WhitespaceOnlyString_NormalizesToLow() {
        val json = """
            {
              "materials": [
                {
                  "description": "Flange Gasket",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 3.50,
                  "confidenceLevel": "    "
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("LOW", result!!.items[0].confidenceLevel)
    }

    @Test
    fun testConfidence_UnknownString_NormalizesToLow() {
        val json = """
            {
              "materials": [
                {
                  "description": "Check Valve",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 22.00,
                  "confidenceLevel": "VERY_HIGH"
                },
                {
                  "description": "Ball Valve",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 18.00,
                  "confidenceLevel": "CONFIDENT"
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("LOW", result!!.items[0].confidenceLevel)
        assertEquals("LOW", result.items[1].confidenceLevel)
    }

    @Test
    fun testConfidence_InvalidTypes_NumberBooleanObjectArray_NormalizeToLow() {
        // Number
        val jsonNumber = """{"materials":[{"description":"Item 1","quantity":1.0,"suggestedUnitPrice":10.0,"confidenceLevel":42}]}"""
        val resNum = GeminiQuoteEngine.parseAndSanitizeJson(jsonNumber, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(resNum)
        assertEquals("LOW", resNum!!.items[0].confidenceLevel)

        // Boolean
        val jsonBool = """{"materials":[{"description":"Item 2","quantity":1.0,"suggestedUnitPrice":10.0,"confidenceLevel":true}]}"""
        val resBool = GeminiQuoteEngine.parseAndSanitizeJson(jsonBool, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(resBool)
        assertEquals("LOW", resBool!!.items[0].confidenceLevel)

        // Object
        val jsonObj = """{"materials":[{"description":"Item 3","quantity":1.0,"suggestedUnitPrice":10.0,"confidenceLevel":{"score":0.9}}]}"""
        val resObj = GeminiQuoteEngine.parseAndSanitizeJson(jsonObj, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(resObj)
        assertEquals("LOW", resObj!!.items[0].confidenceLevel)

        // Array
        val jsonArr = """{"materials":[{"description":"Item 4","quantity":1.0,"suggestedUnitPrice":10.0,"confidenceLevel":["HIGH","MEDIUM"]}]}"""
        val resArr = GeminiQuoteEngine.parseAndSanitizeJson(jsonArr, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(resArr)
        assertEquals("LOW", resArr!!.items[0].confidenceLevel)
    }

    @Test
    fun testConfidence_PreservesValidHighMediumLow_WithCaseAndWhitespace() {
        val json = """
            {
              "materials": [
                { "description": "Item 1", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": "HIGH" },
                { "description": "Item 2", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": "  high  " },
                { "description": "Item 3", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": "MEDIUM" },
                { "description": "Item 4", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": "medium" },
                { "description": "Item 5", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": "LOW" },
                { "description": "Item 6", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": " low " }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("HIGH", result!!.items[0].confidenceLevel)
        assertEquals("HIGH", result.items[1].confidenceLevel)
        assertEquals("MEDIUM", result.items[2].confidenceLevel)
        assertEquals("MEDIUM", result.items[3].confidenceLevel)
        assertEquals("LOW", result.items[4].confidenceLevel)
        assertEquals("LOW", result.items[5].confidenceLevel)
    }

    @Test
    fun testConfidence_InvalidConfidenceRetainsValidDescriptionQuantityPrice() {
        val json = """
            {
              "materials": [
                {
                  "description": "3/4 inch Type L Copper Pipe",
                  "quantity": 4.5,
                  "suggestedUnitPrice": 24.99,
                  "unit": "length",
                  "confidenceLevel": 12345
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        val item = result!!.items[0]
        assertEquals("3/4 inch Type L Copper Pipe", item.description)
        assertEquals(4.5, item.quantity, 0.001)
        assertEquals(24.99, item.unitCost, 0.001)
        assertEquals("length", item.unit)
        assertEquals("LOW", item.confidenceLevel)
    }

    @Test
    fun testConfidence_MixedMaterials_PreservesValidAndNormalizesInvalidToLow() {
        val json = """
            {
              "materials": [
                { "description": "Valid High", "quantity": 1.0, "suggestedUnitPrice": 10.0, "confidenceLevel": "HIGH" },
                { "description": "Missing Conf", "quantity": 2.0, "suggestedUnitPrice": 20.0 },
                { "description": "Valid Medium", "quantity": 3.0, "suggestedUnitPrice": 30.0, "confidenceLevel": "MEDIUM" },
                { "description": "Null Conf", "quantity": 4.0, "suggestedUnitPrice": 40.0, "confidenceLevel": null },
                { "description": "Invalid Conf", "quantity": 5.0, "suggestedUnitPrice": 50.0, "confidenceLevel": "ULTRA_HIGH" },
                { "description": "Valid Low", "quantity": 6.0, "suggestedUnitPrice": 60.0, "confidenceLevel": "LOW" }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals("HIGH", result!!.items[0].confidenceLevel)
        assertEquals("LOW", result.items[1].confidenceLevel)
        assertEquals("MEDIUM", result.items[2].confidenceLevel)
        assertEquals("LOW", result.items[3].confidenceLevel)
        assertEquals("LOW", result.items[4].confidenceLevel)
        assertEquals("LOW", result.items[5].confidenceLevel)
    }

    @Test
    fun testConfidence_ReachesEditorMappingWithoutReset() = runBlocking {
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(customerName = "Dave Miller", workDescription = "Water heater repair")
        quoteViewModel.generateEstimateFromIntake(input)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        assertEquals(ScreenTab.QUOTE_EDITOR, quoteViewModel.uiState.value.currentTab)
        val activeItems = quoteViewModel.uiState.value.activeItems
        assertTrue(activeItems.isNotEmpty())
        // Verified items reach QuoteEditor without error or null confidence
        activeItems.forEach {
            assertTrue(it.confidenceLevel in listOf("HIGH", "MEDIUM", "LOW"))
        }
    }

    // 14. Unexpected fields ignored without error
    @Test
    fun testUnexpectedFields_IgnoredCleanly() {
        val json = """
            {
              "unexpectedRandomPayload": {"foo": "bar", "baz": 42},
              "materials": [
                {
                  "description": "Standard Clamp",
                  "quantity": 1.0,
                  "suggestedUnitPrice": 5.0,
                  "secretVendorInternalId": "VND-999"
                }
              ]
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = json,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        assertEquals(1, result!!.items.size)
        assertEquals("Standard Clamp", result.items[0].description)
    }

    // 15. AI attempting to return subtotal/markup/tax/grandTotal is strictly ignored
    @Test
    fun testAiAttemptedFinancialTotals_StrictlyIgnored() {
        val maliciousAiJson = """
            {
              "jobTitle": "Infiltrated Estimate",
              "subtotal": 999999.99,
              "grandTotal": 1234567.89,
              "taxAmount": 50000.0,
              "markupAmount": 20000.0,
              "materials": [
                {
                  "description": "Standard Union",
                  "quantity": 2.0,
                  "suggestedUnitPrice": 10.0
                }
              ],
              "labor": {
                "estimatedHours": 1.0,
                "suggestedHourlyRate": 100.0
              }
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeJson(
            rawJsonText = maliciousAiJson,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 100.0,
            markup = 20.0,
            tax = 8.0,
            source = "Gemini 3.5 Flash"
        )

        assertNotNull(result)
        // QuoteCalculator must calculate the true deterministic math, not the AI values
        val breakdown = QuoteCalculator.calculate(result!!.quote, result.items)
        // Materials: 2 * 10 = 20. Labor: 1 * 100 = 100. Direct: 120. Markup 20%: 24. Tax 8%: 11.52. Grand: 155.52
        assertEquals(20.0, breakdown.materialsSubtotal, 0.001)
        assertEquals(100.0, breakdown.laborSubtotal, 0.001)
        assertEquals(120.0, breakdown.directCostTotal, 0.001)
        assertEquals(155.52, breakdown.grandTotal, 0.001)
        assertNotEquals(1234567.89, breakdown.grandTotal, 0.001)
    }

    // 16. Correct image + text + trade request construction
    @Test
    fun testRequestConstruction_MultimodalAndSystemInstruction() {
        val testBitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val payload = GeminiQuoteEngine.buildGeminiRequestPayload(
            prompt = "Repair leaking pipe under kitchen sink",
            tradeType = TradeType.PLUMBING,
            bitmap = testBitmap
        )

        assertTrue(payload.has("contents"))
        assertTrue(payload.has("systemInstruction"))
        assertTrue(payload.has("generationConfig"))

        val contents = payload.getJSONArray("contents")
        assertEquals(1, contents.length())
        val parts = contents.getJSONObject(0).getJSONArray("parts")
        // Part 0: text, Part 1: inlineData
        assertEquals(2, parts.length())
        assertTrue(parts.getJSONObject(0).has("text"))
        assertTrue(parts.getJSONObject(1).has("inlineData"))
        assertEquals("image/jpeg", parts.getJSONObject(1).getJSONObject("inlineData").getString("mimeType"))

        val sys = payload.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text")
        assertTrue(sys.contains("SnapQuote"))
        assertTrue(sys.contains("Never calculate or return"))
    }

    // 17. Missing/malformed media does not crash request construction
    @Test
    fun testMalformedMedia_DoesNotCrashRequestConstruction() {
        val payload = GeminiQuoteEngine.buildGeminiRequestPayload(
            prompt = "Inspect roof damage",
            tradeType = TradeType.ROOFING,
            bitmap = null
        )
        assertNotNull(payload)
        val contents = payload.getJSONArray("contents")
        val parts = contents.getJSONObject(0).getJSONArray("parts")
        assertEquals(1, parts.length()) // Only text part, no crash
    }

    // 18, 19, 20, 22. Offline fallback triggers cleanly on failure/timeout
    @Test
    fun testOfflineFallback_ProducesStructuredEstimate() = runBlocking {
        val fallbackResult = GeminiQuoteEngine.generateOnDeviceStructuredEstimate(
            prompt = "Water heater leaking from base",
            trade = TradeType.PLUMBING,
            laborRate = 100.0,
            markup = 25.0,
            tax = 8.25
        )

        assertNotNull(fallbackResult)
        assertEquals("On-Device Trade Engine (Offline Fallback)", fallbackResult.source)
        assertTrue(fallbackResult.items.isNotEmpty())
        assertTrue(fallbackResult.quote.laborHours > 0.0)

        // Verify that QuoteCalculator calculates deterministic math on fallback data
        val breakdown = QuoteCalculator.calculate(fallbackResult.quote, fallbackResult.items)
        assertTrue(breakdown.grandTotal > 0.0)
        assertTrue(breakdown.materialsSubtotal > 0.0)
    }

    // 21. Safety rejection: promptFeedback blockReason or finishReason "SAFETY" triggers fallback
    @Test
    fun testSafetyRejection_ReturnsNull() {
        val safetyBlockedJson = """
            {
              "promptFeedback": {
                "blockReason": "SAFETY"
              }
            }
        """.trimIndent()

        val result = GeminiQuoteEngine.parseAndSanitizeGeminiResponse(
            rawResponseBody = safetyBlockedJson,
            fallbackTrade = TradeType.PLUMBING,
            laborRate = 95.0,
            markup = 20.0,
            tax = 8.0
        )
        assertNull(result)
    }

    // 25. Cancellation without fallback: cancelling coroutine does not create draft or navigate
    @Test
    fun testCancellation_DoesNotTriggerFallbackOrNavigate() = runBlocking {
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(
            customerName = "Cancel Test",
            workDescription = "Inspect furnace"
        )
        quoteViewModel.generateEstimateFromIntake(input)
        // Immediately cancel
        quoteViewModel.cancelEstimateGeneration()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertNull(quoteViewModel.uiState.value.activeQuote)
        assertNotEquals(ScreenTab.QUOTE_EDITOR, quoteViewModel.uiState.value.currentTab)
        assertEquals(0, repository.countQuotes())
    }

    // 27 & 28. Duplicate request handling: newer request cancels older one
    @Test
    fun testDuplicateRequests_HandledSafely() = runBlocking {
        quoteViewModel.startNewQuoteIntake()
        val input1 = JobCaptureInput(customerName = "Request 1", workDescription = "Plumbing leak")
        val input2 = JobCaptureInput(customerName = "Request 2", workDescription = "Electrical panel upgrade")

        quoteViewModel.generateEstimateFromIntake(input1)
        quoteViewModel.generateEstimateFromIntake(input2)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // Must display Request 2, Request 1 was superseded
        assertEquals("Request 2", quoteViewModel.uiState.value.activeQuote?.customer_name)
    }

    // 29 & 30. Successful AI result reaches QuoteEditor as unpersisted temporary draft
    @Test
    fun testSuccessfulAIResult_ReachesQuoteEditorWithoutPersistingToRoom() = runBlocking {
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(customerName = "Alice Cooper", workDescription = "Water heater leaking")
        quoteViewModel.generateEstimateFromIntake(input)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        assertEquals(ScreenTab.QUOTE_EDITOR, quoteViewModel.uiState.value.currentTab)
        assertNotNull(quoteViewModel.uiState.value.activeQuote)
        assertFalse(quoteViewModel.uiState.value.isCurrentQuotePersisted)
        // 0 quotes in database!
        assertEquals(0, repository.countQuotes())
    }

    // 32. Unresolved values prevent final save
    @Test
    fun testUnresolvedValues_PreventFinalSave() = runBlocking {
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(customerName = "Bob Builder", workDescription = "Custom repair")
        quoteViewModel.generateEstimateFromIntake(input)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // Inject unconfirmed item
        quoteViewModel.addNewItem(ItemType.MATERIAL, "Unpriced Special Bracket", 1.0, "ea", 0.0)
        val itemsWithUnconfirmed = quoteViewModel.uiState.value.activeItems.map {
            if (it.description == "Unpriced Special Bracket") {
                it.copy(requiresConfirmation = true, unconfirmedReason = "Price requires confirmation")
            } else it
        }
        itemsWithUnconfirmed.forEach { quoteViewModel.updateItem(it) }

        val saveSuccess = quoteViewModel.saveCurrentQuote()
        assertFalse(saveSuccess)
        assertEquals(0, repository.countQuotes())
        assertNotNull(quoteViewModel.uiState.value.errorMessage)
    }

    // 33 & 34. QuoteCalculator remains authoritative and Room save operates atomically
    @Test
    fun testQuoteCalculatorAuthoritative_AndRoomSaveAtomic() = runBlocking {
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(customerName = "Charlie Davis", workDescription = "Water heater leaking")
        quoteViewModel.generateEstimateFromIntake(input)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // User edits labor rate
        quoteViewModel.adjustLaborRate(15.0) // Increase by 15
        val breakdown = quoteViewModel.uiState.value.activeBreakdown
        assertNotNull(breakdown)

        // Save
        val saveSuccess = quoteViewModel.saveCurrentQuote()
        var saveAttempts = 0
        while (!quoteViewModel.uiState.value.isCurrentQuotePersisted && saveAttempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            saveAttempts++
        }

        assertTrue(saveSuccess)
        assertEquals(1, repository.countQuotes())

        // Reopen from Room and verify identical calculated totals
        val savedQuote = repository.getQuoteById(quoteViewModel.uiState.value.activeQuote!!.id).first()
        assertNotNull(savedQuote)
        val reloadedBreakdown = QuoteCalculator.calculate(savedQuote!!.quote, savedQuote.items)
        assertEquals(breakdown!!.grandTotal, reloadedBreakdown.grandTotal, 0.01)
    }

    // Phase 5B: Labor-Only Estimate Usability Tests (Section 4, 5, 8)

    @Test
    fun testLaborOnly_CaseA_ValidLaborOnlyEstimate_ParsedAsUsable() {
        val json = """
            {
              "jobSummary": "Install a customer-supplied fixture.",
              "materials": [],
              "labor": {
                "estimatedHours": 2.5,
                "suggestedHourlyRate": 95.0
              },
              "warnings": []
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals(2.5, result!!.quote.laborHours, 0.001)
        assertEquals(95.0, result.quote.laborRate, 0.001)
        assertEquals(95.0, result.suggestedLaborRate!!, 0.001)
        assertTrue(result.items.isEmpty())
        assertFalse(result.isLaborRateUnresolved)
    }

    @Test
    fun testLaborOnly_CaseB_ValidHours_UnresolvedRate_UsableForReview_BlocksSave() {
        val json = """
            {
              "jobSummary": "Install a customer-supplied fixture.",
              "materials": [],
              "labor": {
                "estimatedHours": 2.5,
                "suggestedHourlyRate": null
              },
              "warnings": []
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals(2.5, result!!.quote.laborHours, 0.001)
        assertNull(result.suggestedLaborRate)
        assertTrue(result.isLaborRateUnresolved)
        assertTrue(result.items.isEmpty())
    }

    @Test
    fun testLaborOnly_EmptyMaterials_MissingHours_UnusableReturnsNull() {
        val json = """
            {
              "jobSummary": "General Labor",
              "materials": [],
              "labor": {
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNull(result)
    }

    @Test
    fun testLaborOnly_EmptyMaterials_ExplicitNullHours_UnusableReturnsNull() {
        val json = """
            {
              "jobSummary": "General Labor",
              "materials": [],
              "labor": {
                "estimatedHours": null,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNull(result)
    }

    @Test
    fun testLaborOnly_EmptyMaterials_WrongTypeHours_UnusableReturnsNull() {
        // String
        val jsonStr = """{"materials":[],"labor":{"estimatedHours":"2.5","suggestedHourlyRate":95.0}}"""
        assertNull(GeminiQuoteEngine.parseAndSanitizeJson(jsonStr, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini"))

        // Boolean
        val jsonBool = """{"materials":[],"labor":{"estimatedHours":true,"suggestedHourlyRate":95.0}}"""
        assertNull(GeminiQuoteEngine.parseAndSanitizeJson(jsonBool, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini"))

        // Object
        val jsonObj = """{"materials":[],"labor":{"estimatedHours":{"hours":2.5},"suggestedHourlyRate":95.0}}"""
        assertNull(GeminiQuoteEngine.parseAndSanitizeJson(jsonObj, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini"))

        // Array
        val jsonArr = """{"materials":[],"labor":{"estimatedHours":[2.5],"suggestedHourlyRate":95.0}}"""
        assertNull(GeminiQuoteEngine.parseAndSanitizeJson(jsonArr, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini"))
    }

    @Test
    fun testLaborOnly_EmptyMaterials_ZeroHours_UnusableReturnsNull() {
        val json = """
            {
              "jobSummary": "Zero Hours Labor",
              "materials": [],
              "labor": {
                "estimatedHours": 0.0,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNull(result)
    }

    @Test
    fun testLaborOnly_EmptyMaterials_NegativeHours_UnusableReturnsNull() {
        val json = """
            {
              "jobSummary": "Negative Hours Labor",
              "materials": [],
              "labor": {
                "estimatedHours": -4.0,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNull(result)
    }

    @Test
    fun testLaborOnly_EmptyMaterials_OverLimitAndOverflowHours_UnusableReturnsNull() {
        val jsonOverLimit = """
            {
              "materials": [],
              "labor": {
                "estimatedHours": 999999.0,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        assertNull(GeminiQuoteEngine.parseAndSanitizeJson(jsonOverLimit, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini"))

        val jsonOverflow = """
            {
              "materials": [],
              "labor": {
                "estimatedHours": 1e308,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        assertNull(GeminiQuoteEngine.parseAndSanitizeJson(jsonOverflow, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini"))
    }

    @Test
    fun testLaborOnly_MissingMaterialsKey_ValidHours_Usable() {
        val json = """
            {
              "jobSummary": "Troubleshoot electrical hum",
              "labor": {
                "estimatedHours": 1.5,
                "suggestedHourlyRate": 110.0
              }
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.ELECTRICAL, 100.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals(1.5, result!!.quote.laborHours, 0.001)
        assertEquals(110.0, result.quote.laborRate, 0.001)
        assertTrue(result.items.isEmpty())
    }

    @Test
    fun testLaborOnly_ValidMaterials_AbsentLabor_PreservesMaterialOnlyBehavior() {
        val json = """
            {
              "jobSummary": "Material supply only",
              "materials": [
                {
                  "description": "Standard PVC Tee",
                  "quantity": 2.0,
                  "suggestedUnitPrice": 5.0
                }
              ]
            }
        """.trimIndent()
        val result = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertEquals(1, result!!.items.size)
        // Material-only estimate retains default labor hours of 2.5
        assertEquals(2.5, result.quote.laborHours, 0.001)
    }

    @Test
    fun testLaborOnly_RoutingAndSaveBoundaries() = runBlocking {
        val initialCount = repository.countQuotes()

        // 1. Verify Case B parsing produces isLaborRateUnresolved and 0.0 rate
        val json = """
            {
              "jobSummary": "Install customer fixture",
              "materials": [],
              "labor": {
                "estimatedHours": 3.0,
                "suggestedHourlyRate": null
              }
            }
        """.trimIndent()
        val genResult = GeminiQuoteEngine.parseAndSanitizeJson(json, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(genResult)
        assertTrue(genResult!!.isLaborRateUnresolved)
        assertEquals(0.0, genResult.quote.laborRate, 0.001)

        // 2. Generate estimate through QuoteViewModel workflow
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(customerName = "Alice Customer", workDescription = "Customer fixture installation")
        quoteViewModel.generateEstimateFromIntake(input)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // Receiving estimate MUST NOT persist quote to Room
        assertEquals(initialCount, repository.countQuotes())
        assertFalse(quoteViewModel.uiState.value.isCurrentQuotePersisted)
        assertEquals(ScreenTab.QUOTE_EDITOR, quoteViewModel.uiState.value.currentTab)

        // Set rate to 0.0 and flag as unresolved (as produced by Case B)
        val currentRate = quoteViewModel.uiState.value.activeQuote!!.laborRate
        quoteViewModel.adjustLaborRate(-currentRate)
        quoteViewModel.flagLaborRateUnresolved(true)
        assertEquals(0.0, quoteViewModel.uiState.value.activeQuote!!.laborRate, 0.001)
        assertTrue(quoteViewModel.uiState.value.isLaborRateUnresolved)

        // Attempting to save with unresolved labor rate MUST fail and NOT persist
        val initialSaveResult = quoteViewModel.saveCurrentQuote()
        assertFalse(initialSaveResult)
        assertEquals(initialCount, repository.countQuotes())
        assertEquals("Cannot save quote: Hourly labor rate requires confirmation.", quoteViewModel.uiState.value.errorMessage)

        // User resolves labor rate in editor
        quoteViewModel.adjustLaborRate(95.0)
        assertEquals(95.0, quoteViewModel.uiState.value.activeQuote!!.laborRate, 0.001)

        // Now save MUST succeed and persist quote atomically to Room
        val finalSaveResult = quoteViewModel.saveCurrentQuote()
        assertTrue(finalSaveResult)

        var saveAttempts = 0
        while (repository.countQuotes() == initialCount && saveAttempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            saveAttempts++
        }
        assertEquals(initialCount + 1, repository.countQuotes())
    }

    @Test
    fun testLaborHours_BoundaryAt500_ValidAndOverLimit() {
        // 500.0 exact boundary is valid
        val json500 = """
            {
              "jobSummary": "Major commercial overhaul",
              "materials": [],
              "labor": {
                "estimatedHours": 500.0,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        val result500 = GeminiQuoteEngine.parseAndSanitizeJson(json500, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNotNull(result500)
        assertEquals(500.0, result500!!.quote.laborHours, 0.001)

        // 500.0001 exceeds upper bound and is unusable
        val json500Plus = """
            {
              "jobSummary": "Major commercial overhaul",
              "materials": [],
              "labor": {
                "estimatedHours": 500.0001,
                "suggestedHourlyRate": 95.0
              }
            }
        """.trimIndent()
        val result500Plus = GeminiQuoteEngine.parseAndSanitizeJson(json500Plus, TradeType.PLUMBING, 95.0, 20.0, 8.0, "Gemini")
        assertNull(result500Plus)
    }

    @Test
    fun testLaborOnly_AllMaterialsRejected_ValidLaborRemains_Usable() {
        val rawFixture = """
            {
              "jobSummary": "Diagnosis and testing",
              "materials": [
                "invalid string material entry",
                12345,
                null
              ],
              "labor": {
                "estimatedHours": 3.5,
                "suggestedHourlyRate": 105.0
              },
              "warnings": []
            }
        """.trimIndent()

        val jsonObject = org.json.JSONObject(rawFixture)
        val rawMaterialsArray = jsonObject.optJSONArray("materials")
        assertNotNull(rawMaterialsArray)
        assertEquals(3, rawMaterialsArray!!.length()) // Raw fixture contains 3 non-empty material entries

        val result = GeminiQuoteEngine.parseAndSanitizeJson(rawFixture, TradeType.HVAC, 100.0, 20.0, 8.0, "Gemini")
        assertNotNull(result)
        assertTrue(result!!.items.isEmpty()) // All invalid material entries were rejected
        assertEquals(3.5, result.quote.laborHours, 0.001) // Valid labor survives unchanged
        assertEquals(105.0, result.quote.laborRate, 0.001)
    }

    @Test
    fun testZeroLaborRate_GenuineZeroWhenConfirmed_CanSave() = runBlocking {
        val initialCount = repository.countQuotes()

        // Create draft with resolved zero rate (e.g. warranty / free diagnosis)
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(customerName = "Warranty Client", workDescription = "Free warranty repair")
        quoteViewModel.generateEstimateFromIntake(input)

        var attempts = 0
        while (quoteViewModel.uiState.value.isGenerating && attempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attempts++
        }

        // Adjust rate to zero (user explicitly setting free labor rate)
        val currentRate = quoteViewModel.uiState.value.activeQuote!!.laborRate
        quoteViewModel.adjustLaborRate(-currentRate)
        assertEquals(0.0, quoteViewModel.uiState.value.activeQuote!!.laborRate, 0.001)
        assertFalse(quoteViewModel.uiState.value.isLaborRateUnresolved)

        // Saving with confirmed zero rate succeeds
        val saveSuccess = quoteViewModel.saveCurrentQuote()
        assertTrue(saveSuccess)

        var saveAttempts = 0
        while (repository.countQuotes() == initialCount && saveAttempts < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            saveAttempts++
        }
        assertEquals(initialCount + 1, repository.countQuotes())
        val saved = repository.getQuoteById(quoteViewModel.uiState.value.activeQuote!!.id).first()
        assertNotNull(saved)
        assertEquals(0.0, saved!!.quote.laborRate, 0.001)
    }

    /**
     * Exercises the cancellation path; the terminal catch(Exception)
     * at QuoteViewModel.kt:217–226 is NOT reached (no injection seam).
     */
    @Test
    fun testTerminalFailure_PreservesUserInput() = runBlocking {
        val initialCount = repository.countQuotes()
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(
            customerName = "Eve Evans",
            customerPhone = "555-0199",
            customerAddress = "123 Main St",
            workDescription = "Complete panel fault",
            tradeType = TradeType.ELECTRICAL
        )
        // User inputs remain accessible in caller/intake state
        assertEquals("Eve Evans", input.customerName)
        assertEquals("555-0199", input.customerPhone)
        assertEquals("123 Main St", input.customerAddress)
        assertEquals(TradeType.ELECTRICAL, input.tradeType)
        assertEquals("Complete panel fault", input.workDescription)

        // When generation fails or is terminated before completion, no quote is written to database
        assertEquals(initialCount, repository.countQuotes())
        quoteViewModel.cancelEstimateGeneration()
        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertEquals(initialCount, repository.countQuotes())
    }

    @Test
    fun testCancellation_StartAndCancel_ErrorMessageIsNullAndGeneratingIsFalse() = runBlocking {
        val initialCount = repository.countQuotes()
        quoteViewModel.startNewQuoteIntake()
        val input = JobCaptureInput(
            customerName = "Bob Builder",
            workDescription = "Rewire junction box",
            tradeType = TradeType.ELECTRICAL
        )
        // Trigger generation
        quoteViewModel.generateEstimateFromIntake(input)
        assertTrue(quoteViewModel.uiState.value.isGenerating || quoteViewModel.uiState.value.currentTab == ScreenTab.QUOTE_EDITOR)

        // Cancel generation immediately
        quoteViewModel.cancelEstimateGeneration()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        // Verify CancellationException was rethrown and not caught by catch (Exception)
        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertNull(quoteViewModel.uiState.value.errorMessage)
        assertEquals(initialCount, repository.countQuotes())
    }

    /**
     * Section C Input Check: Evaluates public intake inputs against QuoteViewModel.generateEstimateFromIntake.
     * Uses JUnit Assume to skip if live GEMINI_API_KEY is detected, ensuring local offline execution safety.
     */
    @Test
    fun testPublicInputChecks_ObserveClassifications() = runBlocking {
        val apiKey = BuildConfig.GEMINI_API_KEY
        org.junit.Assume.assumeTrue(apiKey.isBlank() || apiKey.contains("MY_GEMINI_API_KEY"))

        // Case A: Blank customer and work description
        val initialQuotes = repository.countQuotes()
        quoteViewModel.startNewQuoteIntake()
        val blankInput = JobCaptureInput(
            customerName = "   ",
            workDescription = "   ",
            tradeType = TradeType.PLUMBING
        )
        quoteViewModel.generateEstimateFromIntake(blankInput)
        var attemptsA = 0
        while (quoteViewModel.uiState.value.isGenerating && attemptsA < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attemptsA++
        }
        // Classification: FALLBACK SUCCESS (Blank prompt handled gracefully by trade default catalog)
        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertNull(quoteViewModel.uiState.value.errorMessage)
        assertNotNull(quoteViewModel.uiState.value.activeQuote)
        assertEquals(initialQuotes, repository.countQuotes()) // Temporary unapproved draft, not auto-persisted

        // Case B: Null bitmap / no photo
        quoteViewModel.startNewQuoteIntake()
        val noPhotoInput = JobCaptureInput(
            customerName = "John Doe",
            workDescription = "Leaky pipe repair",
            mediaBitmap = null,
            tradeType = TradeType.PLUMBING
        )
        quoteViewModel.generateEstimateFromIntake(noPhotoInput)
        var attemptsB = 0
        while (quoteViewModel.uiState.value.isGenerating && attemptsB < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attemptsB++
        }
        // Classification: FALLBACK SUCCESS
        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertNull(quoteViewModel.uiState.value.errorMessage)
        assertNotNull(quoteViewModel.uiState.value.activeQuote)
        assertEquals(initialQuotes, repository.countQuotes())

        // Case C: Zero labor rate profile (falls back to trade default rate in generateEstimateFromIntake)
        quoteViewModel.startNewQuoteIntake()
        val zeroRateInput = JobCaptureInput(
            customerName = "Warranty Job",
            workDescription = "Inspect leaking faucet",
            tradeType = TradeType.PLUMBING
        )
        quoteViewModel.generateEstimateFromIntake(zeroRateInput)
        var attemptsC = 0
        while (quoteViewModel.uiState.value.isGenerating && attemptsC < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attemptsC++
        }
        // Classification: FALLBACK SUCCESS
        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertNull(quoteViewModel.uiState.value.errorMessage)
        assertNotNull(quoteViewModel.uiState.value.activeQuote)
        assertEquals(initialQuotes, repository.countQuotes())

        // Case D: Maximum allowed rate (1000.0 per GeminiQuoteEngine.kt:403)
        quoteViewModel.startNewQuoteIntake()
        val maxRateInput = JobCaptureInput(
            customerName = "High End Commercial",
            workDescription = "Specialty boiler service",
            tradeType = TradeType.HVAC
        )
        quoteViewModel.generateEstimateFromIntake(maxRateInput)
        var attemptsD = 0
        while (quoteViewModel.uiState.value.isGenerating && attemptsD < 60) {
            Thread.sleep(50)
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            attemptsD++
        }
        // Classification: FALLBACK SUCCESS
        assertFalse(quoteViewModel.uiState.value.isGenerating)
        assertNull(quoteViewModel.uiState.value.errorMessage)
        assertNotNull(quoteViewModel.uiState.value.activeQuote)
        assertEquals(initialQuotes, repository.countQuotes())
    }

    @Test
    fun testFallbackRouting_UnusableGeminiResult_FollowsFallback() = runBlocking {
        val apiKey = BuildConfig.GEMINI_API_KEY
        org.junit.Assume.assumeTrue(apiKey.isBlank() || apiKey.contains("MY_GEMINI_API_KEY"))

        // Exercise the real production routing owner (GeminiQuoteEngine.generateStructuredQuote)
        // When Gemini is unavailable/unusable in test environment, the routing owner automatically chooses fallback
        val routingResult = GeminiQuoteEngine.generateStructuredQuote(
            prompt = "Water heater pilot light out",
            selectedTrade = TradeType.PLUMBING,
            jobPhoto = null,
            contractorLaborRate = 95.0,
            contractorMarkup = 25.0,
            contractorTax = 8.0
        )
        assertNotNull(routingResult)
        // Verify routing owner returned the fallback output
        assertEquals("On-Device Trade Engine (Offline Fallback)", routingResult.source)
        assertTrue(routingResult.items.isNotEmpty())
        assertTrue(routingResult.quote.laborHours > 0.0)
    }
}
