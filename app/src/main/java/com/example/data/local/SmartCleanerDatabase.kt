package com.example.data.local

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

@Entity(tableName = "cleaning_history")
data class CleaningHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val mode: String,
    val appsCleanedCount: Int,
    val bytesFreed: Long,
    val turboModeUsed: Boolean,
    val summary: String
)

@Entity(tableName = "ignored_apps")
data class IgnoredAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface CleaningHistoryDao {
    @Query("SELECT * FROM cleaning_history ORDER BY timestampMs DESC LIMIT 50")
    fun observeHistory(): Flow<List<CleaningHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: CleaningHistoryEntity)

    @Query("DELETE FROM cleaning_history")
    suspend fun clearHistory()
}

@Dao
interface IgnoredAppDao {
    @Query("SELECT * FROM ignored_apps ORDER BY appName ASC")
    fun observeIgnoredApps(): Flow<List<IgnoredAppEntity>>

    @Query("SELECT packageName FROM ignored_apps")
    suspend fun getIgnoredPackageNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addIgnoredApp(app: IgnoredAppEntity)

    @Query("DELETE FROM ignored_apps WHERE packageName = :packageName")
    suspend fun removeIgnoredApp(packageName: String)
}

@Database(
    entities = [CleaningHistoryEntity::class, IgnoredAppEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SmartCleanerDatabase : RoomDatabase() {
    abstract fun cleaningHistoryDao(): CleaningHistoryDao
    abstract fun ignoredAppDao(): IgnoredAppDao

    companion object {
        @Volatile
        private var INSTANCE: SmartCleanerDatabase? = null

        fun getInstance(context: Context): SmartCleanerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartCleanerDatabase::class.java,
                    "smart_cleaner.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
