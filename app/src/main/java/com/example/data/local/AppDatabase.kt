package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.ContractorProfileEntity
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity

@Database(
    entities = [
        QuoteEntity::class,
        QuoteItemEntity::class,
        ContractorProfileEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun quoteDao(): QuoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "snapquote_database"
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        // Explicitly enforce SQLite foreign key constraints for cascading deletes
                        db.execSQL("PRAGMA foreign_keys=ON;")
                    }
                })
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
