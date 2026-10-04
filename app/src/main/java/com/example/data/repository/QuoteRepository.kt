package com.example.data.repository

import com.example.data.local.QuoteDao
import com.example.data.model.ContractorProfileEntity
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.QuoteStatus
import com.example.data.model.QuoteWithItems
import com.example.domain.QuoteCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.util.UUID

object QuoteValidator {
    /**
     * Enforces data integrity: prevents negative numbers, invalid hours, and invalid percentages.
     */
    fun sanitizeQuote(quote: QuoteEntity): QuoteEntity {
        return quote.copy(
            labor_hours = quote.labor_hours.coerceAtLeast(0.0),
            labor_rate = quote.labor_rate.coerceAtLeast(0.0),
            markup = quote.markup.coerceAtLeast(0.0),
            tax_rate = quote.tax_rate.coerceAtLeast(0.0),
            discountAmount = quote.discountAmount.coerceAtLeast(0.0)
        )
    }

    /**
     * Enforces data integrity: positive quantity, non-negative unit price, and foreign key link.
     */
    fun sanitizeItem(item: QuoteItemEntity, targetQuoteId: String): QuoteItemEntity {
        val validQty = if (item.quantity.isNaN() || item.quantity.isInfinite() || item.quantity <= 0.0) 1.0 else item.quantity
        val validPrice = if (item.unit_price.isNaN() || item.unit_price.isInfinite() || item.unit_price < 0.0) 0.0 else item.unit_price
        val validDescription = item.description.ifBlank { item.notes.ifBlank { "Item" } }
        return item.copy(
            id = if (item.id.isBlank()) UUID.randomUUID().toString() else item.id,
            quote_id = targetQuoteId,
            description = validDescription,
            quantity = validQty,
            unit_price = validPrice,
            isUserEdited = item.isUserEdited,
            requiresConfirmation = item.requiresConfirmation,
            unconfirmedReason = item.unconfirmedReason
        )
    }
}

class QuoteRepository(private val quoteDao: QuoteDao) {

    val allQuotes: Flow<List<QuoteWithItems>> = quoteDao.getAllQuotesWithItems()
    val allQuoteEntities: Flow<List<QuoteEntity>> = quoteDao.getAllQuotes()
    val contractorProfile: Flow<ContractorProfileEntity?> = quoteDao.getContractorProfile()

    fun getQuoteById(id: String): Flow<QuoteWithItems?> = quoteDao.getQuoteWithItemsById(id)

    fun getItemsForQuote(quoteId: String): Flow<List<QuoteItemEntity>> = quoteDao.getItemsForQuote(quoteId)

    suspend fun countItemsForQuote(quoteId: String): Int = withContext(Dispatchers.IO) {
        quoteDao.countItemsForQuote(quoteId)
    }

    suspend fun countQuotes(): Int = withContext(Dispatchers.IO) {
        quoteDao.countQuotes()
    }

    /**
     * Persists a Quote and its QuoteItems with full validation and authoritative total calculation.
     * All database I/O runs on Dispatchers.IO to guarantee the main thread is never blocked.
     * Persistence is performed atomically via single Room transaction.
     */
    suspend fun saveQuote(quote: QuoteEntity, items: List<QuoteItemEntity>): String = withContext(Dispatchers.IO) {
        val targetId = if (quote.id.isBlank()) UUID.randomUUID().toString() else quote.id

        val sanitizedQuote = QuoteValidator.sanitizeQuote(quote.copy(id = targetId, updatedAt = System.currentTimeMillis()))
        val sanitizedItems = items.map { QuoteValidator.sanitizeItem(it, targetId) }

        // Compute authoritative financial total via QuoteCalculator
        val calculation = QuoteCalculator.calculate(sanitizedQuote, sanitizedItems)
        val quoteWithTotal = sanitizedQuote.copy(total_amount = calculation.grandTotal)

        // Atomic persistence through single Room transaction
        quoteDao.insertQuoteWithItems(quoteWithTotal, sanitizedItems)

        targetId
    }

    suspend fun updateQuote(quote: QuoteEntity) = withContext(Dispatchers.IO) {
        val sanitized = QuoteValidator.sanitizeQuote(quote.copy(updatedAt = System.currentTimeMillis()))
        quoteDao.updateQuote(sanitized)
    }

    suspend fun updateQuoteStatus(quoteId: String, status: QuoteStatus) = withContext(Dispatchers.IO) {
        val existing = quoteDao.getQuoteById(quoteId).firstOrNull()
        if (existing != null) {
            quoteDao.updateQuote(existing.copy(status = status.name, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun addQuoteItem(item: QuoteItemEntity) = withContext(Dispatchers.IO) {
        val sanitized = QuoteValidator.sanitizeItem(item, item.quote_id)
        quoteDao.insertQuoteItem(sanitized)
    }

    suspend fun updateQuoteItem(item: QuoteItemEntity) = withContext(Dispatchers.IO) {
        val sanitized = QuoteValidator.sanitizeItem(item, item.quote_id)
        quoteDao.updateQuoteItem(sanitized)
    }

    suspend fun deleteQuoteItem(itemId: String) = withContext(Dispatchers.IO) {
        quoteDao.deleteQuoteItemById(itemId)
    }

    /**
     * Deletes a Quote. SQLite foreign key CASCADE automatically deletes all associated QuoteItems.
     */
    suspend fun deleteQuote(quoteId: String) = withContext(Dispatchers.IO) {
        quoteDao.deleteQuoteById(quoteId)
    }

    suspend fun saveContractorProfile(profile: ContractorProfileEntity) = withContext(Dispatchers.IO) {
        quoteDao.saveContractorProfile(profile)
    }

    /**
     * Ensures contractor profile exists on startup.
     * Guaranteed: 0 sample/fake quotes seeded on clean install.
     */
    suspend fun seedInitialDataIfEmpty() = withContext(Dispatchers.IO) {
        val profile = quoteDao.getContractorProfile().firstOrNull()
        if (profile == null) {
            quoteDao.saveContractorProfile(ContractorProfileEntity())
        }
    }
}
