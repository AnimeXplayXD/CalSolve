package com.cal.solve.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

/**
 * Local Room entity mirroring [com.cal.solve.contracts.NotebookEntry].
 *
 * Privacy guarantee: no audio path column exists anywhere in this schema.
 * [privateImageRelativePath] points strictly inside app-private `context.filesDir`.
 */
@Entity(tableName = "notebook_entries")
data class NotebookEntryEntity(
    @PrimaryKey val id: String,
    val notebookId: String,
    val mode: String,
    val inputSource: String,
    val rawInputText: String,
    val canonicalLatex: String,
    val finalAnswerPlain: String,
    val finalAnswerLatex: String,
    val decimalApprox: String?,
    val serializedStepsJson: String,
    val requiresScientificToggle: Boolean,
    val requiresConverterToggle: Boolean,
    val inkStrokeMeshRelativePath: String?,
    val privateImageRelativePath: String?,
    val rateAsOfDate: String?,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "cached_currency_rates")
data class CachedCurrencyRatesEntity(
    @PrimaryKey val id: Int = 1,
    val base: String,
    val asOfDate: String,
    val source: String,
    val ratesJson: String,
    val updatedAtEpochMs: Long,
)

@Dao
interface CalSolveDao {
    @Query("SELECT * FROM notebooks ORDER BY updatedAtEpochMs DESC")
    suspend fun listNotebooks(): List<NotebookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotebook(entity: NotebookEntity)

    @Query("SELECT * FROM notebook_entries WHERE notebookId = :notebookId ORDER BY createdAtEpochMs DESC")
    suspend fun listEntries(notebookId: String): List<NotebookEntryEntity>

    @Query("SELECT * FROM notebook_entries ORDER BY createdAtEpochMs DESC")
    fun observeAllEntries(): Flow<List<NotebookEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entity: NotebookEntryEntity)

    @Query("SELECT * FROM notebook_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: String): NotebookEntryEntity?

    @Query("DELETE FROM notebook_entries WHERE id = :entryId")
    suspend fun deleteEntry(entryId: String)

    @Query("DELETE FROM notebook_entries")
    suspend fun clearAllEntries()

    @Query("SELECT * FROM cached_currency_rates WHERE id = 1 LIMIT 1")
    suspend fun loadRates(): CachedCurrencyRatesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRates(entity: CachedCurrencyRatesEntity)
}

@Database(
    entities = [
        NotebookEntity::class,
        NotebookEntryEntity::class,
        CachedCurrencyRatesEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CalSolveDatabase : RoomDatabase() {
    abstract fun dao(): CalSolveDao

    companion object {
        @Volatile
        private var INSTANCE: CalSolveDatabase? = null

        fun getInstance(context: Context): CalSolveDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CalSolveDatabase::class.java,
                    "calsolve.db",
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
