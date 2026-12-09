package com.arise.system.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface AriseDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM workout_logs ORDER BY createdAtMs DESC LIMIT 100")
    fun observeWorkouts(): Flow<List<WorkoutLogEntity>>

    @Insert
    suspend fun insertWorkout(log: WorkoutLogEntity)

    @Query("SELECT * FROM quest_tasks ORDER BY createdAtMs DESC")
    fun observeQuests(): Flow<List<QuestTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuest(quest: QuestTaskEntity)

    @Delete
    suspend fun deleteQuest(quest: QuestTaskEntity)

    @Query("DELETE FROM quest_tasks WHERE id = :id")
    suspend fun deleteQuestById(id: String)

    @Query("SELECT * FROM hydration_logs ORDER BY createdAtMs DESC LIMIT 250")
    fun observeAllHydration(): Flow<List<HydrationLogEntity>>

    @Insert
    suspend fun insertHydration(entry: HydrationLogEntity)

    @Query("DELETE FROM hydration_logs WHERE id = :id")
    suspend fun deleteHydrationById(id: Long)

    @Query("SELECT * FROM saved_meals ORDER BY createdAtMs DESC, id DESC LIMIT 100")
    fun observeMeals(): Flow<List<SavedMealEntity>>

    @Insert
    suspend fun insertMeal(meal: SavedMealEntity)

    @Query("UPDATE saved_meals SET favorite = :favorite WHERE id = :id")
    suspend fun updateMealFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM saved_meals WHERE id = :id")
    suspend fun deleteMealById(id: Long)

    @Query("SELECT * FROM xp_ledger ORDER BY createdAtMs DESC LIMIT 100")
    fun observeXpLedger(): Flow<List<XpLedgerEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertXpClaimIgnoreDuplicate(event: XpLedgerEntity): Long

    @Query("SELECT * FROM achievements ORDER BY createdAtMs DESC")
    fun observeAchievements(): Flow<List<AchievementUnlockEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievementIgnoreDuplicate(achievement: AchievementUnlockEntity): Long

    @Query("DELETE FROM workout_logs")
    suspend fun clearWorkouts()

    @Query("DELETE FROM quest_tasks")
    suspend fun clearQuests()

    @Query("DELETE FROM hydration_logs")
    suspend fun clearHydration()

    @Query("DELETE FROM saved_meals")
    suspend fun clearMeals()

    @Query("DELETE FROM xp_ledger")
    suspend fun clearXpLedger()

    @Query("DELETE FROM achievements")
    suspend fun clearAchievements()

    @Query("DELETE FROM player_profile")
    suspend fun clearProfile()
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        WorkoutLogEntity::class,
        QuestTaskEntity::class,
        HydrationLogEntity::class,
        SavedMealEntity::class,
        XpLedgerEntity::class,
        AchievementUnlockEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AriseDatabase : RoomDatabase() {
    abstract fun ariseDao(): AriseDao

    companion object {
        @Volatile
        private var INSTANCE: AriseDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE saved_meals ADD COLUMN calories INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE saved_meals ADD COLUMN proteinGrams INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AriseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AriseDatabase::class.java,
                    "arise_system.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
