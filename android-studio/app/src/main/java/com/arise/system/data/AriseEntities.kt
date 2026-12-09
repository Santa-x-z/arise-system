package com.arise.system.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val callsign: String = "Hunter",
    val ageGroup: String = "adult",
    val experienceTier: String = "E",
    val fitnessGoal: String = "Balanced Strength & Conditioning",
    val equipmentCsv: String = "Bodyweight Only",
    val preferredMinutes: Int = 25,
    val hydrationTargetMl: Int = 2500,
    val rank: String = "E",
    val level: Int = 1,
    val totalXp: Int = 0,
    val streakDays: Int = 1,
    val lastActiveDate: String = "",
    val discomfortNotes: String = "",
    val onboardingComplete: Boolean = false,
    val notificationsEnabled: Boolean = false
)

@Entity(tableName = "workout_logs")
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val difficultyTier: String,
    val durationMinutes: Int = 25,
    val exercisesCount: Int = 4,
    val completedSets: Int,
    val fatigueRating: Int,
    val discomfortReported: Boolean,
    val xpAwarded: Int,
    val dateKey: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "quest_tasks")
data class QuestTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val kind: String,
    val category: String,
    val priority: String,
    val dueDate: String,
    val recurring: String,
    val xpReward: Int,
    val completed: Boolean,
    val completedDate: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "hydration_logs")
data class HydrationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMl: Int,
    val label: String,
    val dateKey: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_meals")
data class SavedMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mealType: String,
    val dietType: String,
    val prepMinutes: Int,
    val nutritionSummary: String,
    val ingredientsCsv: String = "",
    val stepsDelimited: String = "",
    val favorite: Boolean,
    val calories: Int = 0,
    val proteinGrams: Int = 0,
    val dateKey: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "xp_ledger")
data class XpLedgerEntity(
    @PrimaryKey val claimKey: String,
    val source: String,
    val title: String,
    val xp: Int,
    val dateKey: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "achievements")
data class AchievementUnlockEntity(
    @PrimaryKey val badgeKey: String,
    val title: String,
    val description: String,
    val xpBonus: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)
