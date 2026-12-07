package com.arise.system

import com.arise.system.data.HydrationLogEntity
import com.arise.system.data.PlayerProfileEntity
import com.arise.system.data.QuestTaskEntity
import com.arise.system.data.WorkoutLogEntity
import com.arise.system.domain.RpgEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RpgEngineTest {
    @Test
    fun levelProgressionScalesConsistently() {
        val lvl1 = RpgEngine.computeLevel(0)
        assertEquals(1, lvl1.level)
        val lvl2 = RpgEngine.computeLevel(450)
        assertEquals(2, lvl2.level)
    }

    @Test
    fun rankAdvancementRequiresGenuineMilestones() {
        assertEquals("E", RpgEngine.computeRank(level = 2, streakDays = 1, workoutsCompleted = 0, questsCompleted = 1))
        assertEquals("D", RpgEngine.computeRank(level = 4, streakDays = 2, workoutsCompleted = 2, questsCompleted = 3))
        assertEquals("S", RpgEngine.computeRank(level = 32, streakDays = 14, workoutsCompleted = 24, questsCompleted = 30))
    }

    @Test
    fun fullExerciseBankCoversAllCategoriesAndTiers() {
        assertEquals(26, RpgEngine.EXERCISE_BANK.size)
        assertEquals(9, RpgEngine.WORKOUT_CATEGORIES.size)
        assertEquals(5, RpgEngine.TIERS.size)
    }

    @Test
    fun discomfortSwitchesWorkoutToRecovery() {
        val workout = RpgEngine.generateAdaptiveWorkout(
            category = "Upper-body strength",
            tier = "B",
            ageGroup = "adult",
            equipment = listOf("Bodyweight Only"),
            preferredMinutes = 25,
            recentLogs = emptyList(),
            discomfortReported = true
        )
        assertEquals("Recovery sessions", workout.category)
        assertTrue(workout.exercises.any { it.name.contains("Breathing") || it.name.contains("Rotation") || it.name.contains("Dead Bug") })
    }

    @Test
    fun progressiveOverloadAppliesWhenRecoveryIsStrong() {
        val recent = listOf(
            WorkoutLogEntity(
                title = "Upper-body strength — D-Tier Protocol",
                category = "Upper-body strength",
                difficultyTier = "D",
                completedSets = 9,
                fatigueRating = 4,
                discomfortReported = false,
                xpAwarded = 180,
                dateKey = "2026-12-01"
            )
        )
        val workout = RpgEngine.generateAdaptiveWorkout(
            category = "Upper-body strength",
            tier = "D",
            ageGroup = "adult",
            equipment = listOf("Bodyweight Only"),
            preferredMinutes = 25,
            recentLogs = recent,
            discomfortReported = false
        )
        assertEquals(4, workout.exercises.first().sets)
        assertTrue(workout.recoveryNote.contains("Progressive overload"))
    }

    @Test
    fun achievementsEvaluateAndUnlockProperly() {
        val profile = PlayerProfileEntity(onboardingComplete = true, hydrationTargetMl = 2500, streakDays = 3, rank = "D")
        val hydration = listOf(HydrationLogEntity(amountMl = 2500, label = "Water", dateKey = "2026-12-01"))
        val quests = listOf<QuestTaskEntity>()
        val workouts = listOf(
            WorkoutLogEntity(
                title = "Test",
                category = "Upper-body strength",
                difficultyTier = "E",
                completedSets = 9,
                fatigueRating = 5,
                discomfortReported = false,
                xpAwarded = 160,
                dateKey = "2026-12-01"
            )
        )
        val unlocked = RpgEngine.evaluateNewAchievements(profile, workouts, quests, 2500, emptyList())
        val keys = unlocked.map { it.badgeKey }
        assertTrue(keys.contains("first_awakening"))
        assertTrue(keys.contains("first_training"))
        assertTrue(keys.contains("hydration_protocol"))
        assertTrue(keys.contains("consistency_3"))
        assertTrue(keys.contains("rank_d"))
    }
}
