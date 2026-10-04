package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.ContractorProfileEntity
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.QuoteWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface QuoteDao {

    @Query("SELECT * FROM quotes ORDER BY updated_at DESC")
    fun getAllQuotes(): Flow<List<QuoteEntity>>

    @Transaction
    @Query("SELECT * FROM quotes ORDER BY updated_at DESC")
    fun getAllQuotesWithItems(): Flow<List<QuoteWithItems>>

    @Query("SELECT * FROM quotes WHERE id = :id LIMIT 1")
    fun getQuoteById(id: String): Flow<QuoteEntity?>

    @Transaction
    @Query("SELECT * FROM quotes WHERE id = :id LIMIT 1")
    fun getQuoteWithItemsById(id: String): Flow<QuoteWithItems?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuote(quote: QuoteEntity)

    @Update
    suspend fun updateQuote(quote: QuoteEntity)

    @Query("DELETE FROM quotes WHERE id = :id")
    suspend fun deleteQuoteById(id: String)

    @Transaction
    suspend fun insertQuoteWithItems(quote: QuoteEntity, items: List<QuoteItemEntity>) {
        insertQuote(quote)
        deleteItemsForQuote(quote.id)
        if (items.isNotEmpty()) {
            insertQuoteItems(items)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuoteItem(item: QuoteItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuoteItems(items: List<QuoteItemEntity>)

    @Update
    suspend fun updateQuoteItem(item: QuoteItemEntity)

    @Query("DELETE FROM quote_items WHERE id = :itemId")
    suspend fun deleteQuoteItemById(itemId: String)

    @Query("DELETE FROM quote_items WHERE quote_id = :quoteId")
    suspend fun deleteItemsForQuote(quoteId: String)

    @Query("SELECT * FROM quote_items WHERE quote_id = :quoteId")
    fun getItemsForQuote(quoteId: String): Flow<List<QuoteItemEntity>>

    @Query("SELECT COUNT(*) FROM quote_items WHERE quote_id = :quoteId")
    suspend fun countItemsForQuote(quoteId: String): Int

    @Query("SELECT COUNT(*) FROM quotes")
    suspend fun countQuotes(): Int

    @Query("SELECT * FROM contractor_profile WHERE id = 1 LIMIT 1")
    fun getContractorProfile(): Flow<ContractorProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveContractorProfile(profile: ContractorProfileEntity)
}
