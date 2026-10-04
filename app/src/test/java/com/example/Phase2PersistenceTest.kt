package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.QuoteDao
import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.QuoteStatus
import com.example.data.repository.QuoteRepository
import com.example.data.repository.QuoteValidator
import com.example.domain.QuoteCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2PersistenceTest {

    private lateinit var db: AppDatabase
    private lateinit var quoteDao: QuoteDao
    private lateinit var repository: QuoteRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    db.execSQL("PRAGMA foreign_keys=ON;")
                }
            })
            .build()
        // Ensure foreign keys are on in the in-memory SQLite connection
        db.openHelper.writableDatabase.execSQL("PRAGMA foreign_keys=ON;")

        quoteDao = db.quoteDao()
        repository = QuoteRepository(quoteDao)
    }

    @After
    fun teardown() {
        db.close()
    }

    /**
     * Requirement 8: Fresh Install Test
     * A clean installation must contain 0 quotes, $0.00 estimated revenue, and 0 seeded quotes.
     */
    @Test
    fun testFreshInstall_HasZeroQuotesAndZeroRevenue() = runBlocking {
        repository.seedInitialDataIfEmpty()

        val allQuotes = repository.allQuotes.first()
        assertEquals(0, allQuotes.size)
        assertEquals(0, repository.countQuotes())

        var totalEstimatedRevenue = 0.0
        allQuotes.forEach { item ->
            val breakdown = QuoteCalculator.calculate(item.quote, item.items)
            if (item.quote.status == QuoteStatus.ACCEPTED.name) {
                totalEstimatedRevenue += breakdown.grandTotal
            }
        }

        assertEquals(0.0, totalEstimatedRevenue, 0.001)
        assertEquals("$0.00", QuoteCalculator.formatCurrency(totalEstimatedRevenue))
    }

    /**
     * Requirement 3 & 4: CRUD operations and Reactive Flow emission
     */
    @Test
    fun testQuoteDao_CrudOperations() = runBlocking {
        val quoteId = UUID.randomUUID().toString()
        val quote = QuoteEntity(
            id = quoteId,
            customer_name = "Alice Walker",
            customer_phone = "(555) 123-4567",
            customer_address = "100 Main St",
            total_amount = 450.0,
            status = QuoteStatus.DRAFT.name
        )

        // Create (Insert)
        quoteDao.insertQuote(quote)
        val fetched = quoteDao.getQuoteById(quoteId).first()
        assertNotNull(fetched)
        assertEquals("Alice Walker", fetched?.customer_name)
        assertEquals(450.0, fetched?.total_amount ?: 0.0, 0.001)

        // Update
        val updated = fetched!!.copy(customer_name = "Alice Smith", total_amount = 520.0)
        quoteDao.updateQuote(updated)
        val afterUpdate = quoteDao.getQuoteById(quoteId).first()
        assertEquals("Alice Smith", afterUpdate?.customer_name)
        assertEquals(520.0, afterUpdate?.total_amount ?: 0.0, 0.001)

        // Delete
        quoteDao.deleteQuoteById(quoteId)
        val afterDelete = quoteDao.getQuoteById(quoteId).first()
        assertNull(afterDelete)
    }

    /**
     * Requirement 2: Relational Integrity & Cascading Deletes
     * Deleting a Quote must automatically drop all associated QuoteItems via SQLite CASCADE.
     */
    @Test
    fun testQuoteItems_CascadingDeleteOnQuoteDeletion() = runBlocking {
        val quoteId = UUID.randomUUID().toString()
        val quote = QuoteEntity(
            id = quoteId,
            customer_name = "Bob Miller",
            total_amount = 200.0
        )
        quoteDao.insertQuote(quote)

        val item1 = QuoteItemEntity(
            id = UUID.randomUUID().toString(),
            quote_id = quoteId,
            type = ItemType.MATERIAL.name,
            description = "1/2\" Copper Pipe",
            quantity = 2.0,
            unit_price = 25.0
        )
        val item2 = QuoteItemEntity(
            id = UUID.randomUUID().toString(),
            quote_id = quoteId,
            type = ItemType.MATERIAL.name,
            description = "Brass Valve",
            quantity = 1.0,
            unit_price = 35.0
        )

        quoteDao.insertQuoteItems(listOf(item1, item2))
        assertEquals(2, quoteDao.countItemsForQuote(quoteId))

        // Query relation
        val quoteWithItems = quoteDao.getQuoteWithItemsById(quoteId).first()
        assertNotNull(quoteWithItems)
        assertEquals(2, quoteWithItems?.items?.size)

        // Delete quote -> triggers CASCADE
        quoteDao.deleteQuoteById(quoteId)

        // Confirm quote is deleted
        assertNull(quoteDao.getQuoteById(quoteId).first())

        // CRITICAL: Confirm quote items were cascaded and deleted automatically
        assertEquals(0, quoteDao.countItemsForQuote(quoteId))
    }

    /**
     * Requirement 6: Data Integrity & Validation
     * Prevents negative quantities, negative labor hours/rate, and negative unit prices.
     */
    @Test
    fun testDataIntegrityAndValidation_SanitizesInvalidValues() {
        val invalidQuote = QuoteEntity(
            id = "test-id",
            labor_hours = -5.0,
            labor_rate = -100.0,
            markup = -20.0,
            tax_rate = -8.0,
            discountAmount = -50.0
        )
        val sanitizedQuote = QuoteValidator.sanitizeQuote(invalidQuote)

        assertEquals(0.0, sanitizedQuote.labor_hours, 0.001)
        assertEquals(0.0, sanitizedQuote.labor_rate, 0.001)
        assertEquals(0.0, sanitizedQuote.markup, 0.001)
        assertEquals(0.0, sanitizedQuote.tax_rate, 0.001)
        assertEquals(0.0, sanitizedQuote.discountAmount, 0.001)

        val invalidItem = QuoteItemEntity(
            id = "",
            quote_id = "wrong-quote",
            description = "",
            quantity = -3.0,
            unit_price = -45.0
        )
        val sanitizedItem = QuoteValidator.sanitizeItem(invalidItem, "correct-quote")

        assertEquals("correct-quote", sanitizedItem.quote_id)
        assertTrue(sanitizedItem.id.isNotBlank())
        assertEquals(1.0, sanitizedItem.quantity, 0.001) // positive quantity enforced
        assertEquals(0.0, sanitizedItem.unit_price, 0.001) // non-negative unit price
        assertEquals("Item", sanitizedItem.description)
    }

    /**
     * Requirement 7: Survival Test
     * Exact 14-step survival test sequence.
     */
    @Test
    fun testRequirement7_SurvivalTestSequence() = runBlocking {
        // Step 1: Create a quote
        val quoteId = UUID.randomUUID().toString()
        val quote = QuoteEntity(
            id = quoteId,
            customer_name = "Survival Test Client",
            customer_phone = "(555) 999-0000",
            customer_address = "742 Evergreen Terrace",
            labor_hours = 0.0,
            labor_rate = 100.0,
            tax_rate = 10.0,
            markup = 20.0
        )

        // Step 2: Add two material items
        val item1 = QuoteItemEntity(
            id = UUID.randomUUID().toString(),
            quote_id = quoteId,
            type = ItemType.MATERIAL.name,
            description = "PVC Conduit 10ft",
            quantity = 3.0,
            unit_price = 10.0 // $30
        )
        val item2 = QuoteItemEntity(
            id = UUID.randomUUID().toString(),
            quote_id = quoteId,
            type = ItemType.MATERIAL.name,
            description = "Conduit Fittings Box",
            quantity = 2.0,
            unit_price = 15.0 // $30
        )

        // Step 3: Add labor
        val quoteWithLabor = quote.copy(labor_hours = 2.0) // 2.0 * $100 = $200

        // Step 4: Save the quote
        val savedId = repository.saveQuote(quoteWithLabor, listOf(item1, item2))
        assertEquals(quoteId, savedId)

        // Step 5: Close / reopen the relevant screen (simulate re-query from DB)
        val reopenedQuoteWithItems = repository.getQuoteById(savedId).first()

        // Step 6: Confirm the quote still exists
        assertNotNull(reopenedQuoteWithItems)
        assertEquals("Survival Test Client", reopenedQuoteWithItems?.quote?.customer_name)
        assertEquals(2, reopenedQuoteWithItems?.items?.size)

        // Step 7: Edit a material quantity
        val currentItems = reopenedQuoteWithItems!!.items
        val updatedItems = currentItems.map {
            if (it.description == "PVC Conduit 10ft") it.copy(quantity = 5.0) else it
        }

        // Step 8: Save
        repository.saveQuote(reopenedQuoteWithItems.quote, updatedItems)

        // Step 9: Close / reopen
        val reOpenedAfterEdit = repository.getQuoteById(savedId).first()

        // Step 10: Confirm the updated quantity remains
        assertNotNull(reOpenedAfterEdit)
        val editedItem = reOpenedAfterEdit?.items?.find { it.description == "PVC Conduit 10ft" }
        assertNotNull(editedItem)
        assertEquals(5.0, editedItem?.quantity ?: 0.0, 0.001)

        // Step 11: Delete the quote
        repository.deleteQuote(savedId)

        // Step 12: Confirm the quote disappears
        val afterDelete = repository.getQuoteById(savedId).first()
        assertNull(afterDelete)

        // Step 13: Confirm associated QuoteItems are also deleted via CASCADE
        val remainingItemsCount = repository.countItemsForQuote(savedId)
        assertEquals(0, remainingItemsCount)

        // Step 14: Confirm Dashboard metrics return to zero where appropriate
        val allRemainingQuotes = repository.allQuotes.first()
        assertEquals(0, allRemainingQuotes.size)

        var dashboardRevenue = 0.0
        allRemainingQuotes.forEach {
            if (it.quote.status == QuoteStatus.ACCEPTED.name) {
                dashboardRevenue += it.quote.total_amount
            }
        }
        assertEquals(0.0, dashboardRevenue, 0.001)
    }
}
