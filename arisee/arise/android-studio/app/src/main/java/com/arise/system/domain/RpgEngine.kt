package com.arise.system.domain

import com.arise.system.data.AchievementUnlockEntity
import com.arise.system.data.HydrationLogEntity
import com.arise.system.data.PlayerProfileEntity
import com.arise.system.data.QuestTaskEntity
import com.arise.system.data.WorkoutLogEntity
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class LevelProgress(
    val level: Int,
    val xpInLevel: Int,
    val xpNeeded: Int,
    val progressFraction: Float,
    val progressPct: Int
)

data class HunterAttributes(
    val strength: Int,
    val endurance: Int,
    val focus: Int,
    val agility: Int
)

data class TierDescription(
    val tier: String,
    val title: String,
    val summary: String
)

data class ExerciseTemplate(
    val name: String,
    val categories: List<String>,
    val minTier: String,
    val requiresEquipment: String? = null,
    val isTimed: Boolean,
    val baseReps: Int,
    val baseSeconds: Int? = null,
    val cues: String,
    val easierAlternative: String
)

data class ExerciseSpec(
    val id: String,
    val name: String,
    val sets: Int,
    val repsOrDuration: String,
    val isTimed: Boolean,
    val durationSeconds: Int? = null,
    val restSeconds: Int,
    val difficulty: String,
    val cues: String,
    val easierAlternative: String
)

data class GeneratedWorkout(
    val id: String,
    val title: String,
    val category: String,
    val difficultyTier: String,
    val durationMinutes: Int,
    val warmup: List<String>,
    val exercises: List<ExerciseSpec>,
    val cooldown: List<String>,
    val recoveryNote: String,
    val aiGenerated: Boolean = false
)

data class WeeklySlot(
    val day: String,
    val focus: String,
    val isRecovery: Boolean
)

data class AchievementDefinition(
    val badgeKey: String,
    val title: String,
    val description: String,
    val xpBonus: Int,
    val check: (
        profile: PlayerProfileEntity,
        workouts: List<WorkoutLogEntity>,
        quests: List<QuestTaskEntity>,
        todayWaterMl: Int
    ) -> Boolean
)

object RpgEngine {
    val WORKOUT_CATEGORIES = listOf(
        "Upper-body strength",
        "Lower-body strength",
        "Core stability",
        "Full-body conditioning",
        "Cardiovascular endurance",
        "Mobility and flexibility",
        "Bodyweight strength",
        "Athletic coordination",
        "Recovery sessions"
    )

    val TIERS = listOf("E", "D", "C", "B", "A")

    val TIER_DESCRIPTIONS = mapOf(
        "E" to TierDescription("E", "E-Rank — Foundation", "Learn clean movement mechanics, develop baseline joint stability, and build consistency."),
        "D" to TierDescription("D", "D-Rank — Developing", "Structured bodyweight strength progressions with controlled tempo and endurance volume."),
        "C" to TierDescription("C", "C-Rank — Intermediate", "Challenging unilateral and compound variations demanding solid core control."),
        "B" to TierDescription("B", "B-Rank — Advanced", "High-skill bodyweight leverage progressions and dense conditioning intervals."),
        "A" to TierDescription("A", "A-Rank — Elite Challenge", "Complex high-skill movements paired with strict volume governance and active recovery.")
    )

    val WEEKLY_TRAINING_TEMPLATE = listOf(
        WeeklySlot("Mon", "Upper-body strength", false),
        WeeklySlot("Tue", "Lower-body strength", false),
        WeeklySlot("Wed", "Mobility and flexibility", true),
        WeeklySlot("Thu", "Core stability", false),
        WeeklySlot("Fri", "Full-body conditioning", false),
        WeeklySlot("Sat", "Athletic coordination", false),
        WeeklySlot("Sun", "Recovery sessions", true)
    )

    val EQUIPMENT_OPTIONS = listOf(
        "Bodyweight Only",
        "Pull-up Bar",
        "Dumbbells",
        "Resistance Bands",
        "Jump Rope",
        "Yoga Mat"
    )

    private val TIER_ORDER = mapOf("E" to 0, "D" to 1, "C" to 2, "B" to 3, "A" to 4)

    val EXERCISE_BANK: List<ExerciseTemplate> = listOf(
        ExerciseTemplate(
            name = "Incline Push-Ups",
            categories = listOf("Upper-body strength", "Bodyweight strength"),
            minTier = "E",
            isTimed = false,
            baseReps = 10,
            cues = "Hands shoulder-width on an elevated surface, ribs tucked, lower chest with 2-second control.",
            easierAlternative = "Wall Push-Ups with full scapular protraction."
        ),
        ExerciseTemplate(
            name = "Tempo Standard Push-Ups",
            categories = listOf("Upper-body strength", "Bodyweight strength", "Full-body conditioning"),
            minTier = "D",
            isTimed = false,
            baseReps = 12,
            cues = "Elbows track 45 degrees back, glutes squeezed, pause 1 second at the bottom.",
            easierAlternative = "Hands-Elevated Push-Ups on a sturdy bench."
        ),
        ExerciseTemplate(
            name = "Pike Push-Ups",
            categories = listOf("Upper-body strength", "Bodyweight strength"),
            minTier = "C",
            isTimed = false,
            baseReps = 8,
            cues = "Hips high in an inverted V, lower crown of head forward toward fingertips, press smoothly.",
            easierAlternative = "High-Incline Pike Hold or Scapular Push-Ups."
        ),
        ExerciseTemplate(
            name = "Archer Push-Ups",
            categories = listOf("Upper-body strength", "Bodyweight strength"),
            minTier = "B",
            isTimed = false,
            baseReps = 8,
            cues = "Shift torso weight smoothly toward one arm while extending the opposite arm straight.",
            easierAlternative = "Close-Grip Push-Ups with controlled eccentric."
        ),
        ExerciseTemplate(
            name = "Pseudo-Planche Push-Ups",
            categories = listOf("Upper-body strength", "Bodyweight strength"),
            minTier = "A",
            isTimed = false,
            baseReps = 7,
            cues = "Hands turned 45 degrees outward near lower ribs, protract shoulders at lockout.",
            easierAlternative = "Planche Lean Holds for 20 seconds."
        ),
        ExerciseTemplate(
            name = "Pull-Ups / Inverted Rows",
            categories = listOf("Upper-body strength", "Bodyweight strength"),
            minTier = "D",
            requiresEquipment = "Pull-up Bar",
            isTimed = false,
            baseReps = 6,
            cues = "Initiate pull by depressing shoulder blades down and back before bending elbows.",
            easierAlternative = "Scapular Pull-Ups or Negative Eccentric Pull-Ups (4-second descent)."
        ),
        ExerciseTemplate(
            name = "Dumbbell Floor Press",
            categories = listOf("Upper-body strength"),
            minTier = "E",
            requiresEquipment = "Dumbbells",
            isTimed = false,
            baseReps = 10,
            cues = "Keep upper back pinned to the floor, pause briefly as triceps touch the mat.",
            easierAlternative = "Single-arm lighter tempo press or Wall Push-Ups."
        ),
        ExerciseTemplate(
            name = "Bodyweight Box Squats",
            categories = listOf("Lower-body strength", "Bodyweight strength"),
            minTier = "E",
            isTimed = false,
            baseReps = 12,
            cues = "Sit hips back cleanly, knees track over second toe, stand through mid-foot.",
            easierAlternative = "Assisted Doorframe Squat with slower tempo."
        ),
        ExerciseTemplate(
            name = "Reverse Lunges",
            categories = listOf("Lower-body strength", "Athletic coordination"),
            minTier = "D",
            isTimed = false,
            baseReps = 10,
            cues = "Step backward gently, vertical front shin, drive smoothly through front heel.",
            easierAlternative = "Split Squat Hold with fingertips on support."
        ),
        ExerciseTemplate(
            name = "Bulgarian Split Squats",
            categories = listOf("Lower-body strength", "Bodyweight strength"),
            minTier = "C",
            isTimed = false,
            baseReps = 10,
            cues = "Rear foot resting lightly behind, hinge slightly forward, lower under 3-second control.",
            easierAlternative = "Supported Split Squats on flat ground."
        ),
        ExerciseTemplate(
            name = "Shrimp Squat Progressions",
            categories = listOf("Lower-body strength", "Athletic coordination"),
            minTier = "B",
            isTimed = false,
            baseReps = 6,
            cues = "Hold rear ankle gently behind hip, lower back knee lightly to a folded towel.",
            easierAlternative = "Elevated Single-Leg Step-Downs."
        ),
        ExerciseTemplate(
            name = "Pistol Squat Balance Control",
            categories = listOf("Lower-body strength", "Bodyweight strength"),
            minTier = "A",
            isTimed = false,
            baseReps = 5,
            cues = "Keep heel planted and counterbalance arms forward; pause cleanly at depth.",
            easierAlternative = "Box-Assisted Pistol Squats."
        ),
        ExerciseTemplate(
            name = "Dead Bug Core Control",
            categories = listOf("Core stability", "Recovery sessions"),
            minTier = "E",
            isTimed = false,
            baseReps = 10,
            cues = "Press lower back gently into the floor as opposite arm and leg extend smoothly.",
            easierAlternative = "Heel Slides with braced ribs."
        ),
        ExerciseTemplate(
            name = "Forearm Plank Hold",
            categories = listOf("Core stability", "Bodyweight strength"),
            minTier = "E",
            isTimed = true,
            baseReps = 30,
            baseSeconds = 30,
            cues = "Elbows beneath shoulders, ribs down, breathe steadily without sagging hips.",
            easierAlternative = "Incline Forearm Plank on bench or knees."
        ),
        ExerciseTemplate(
            name = "Hollow Body Hold",
            categories = listOf("Core stability", "Bodyweight strength"),
            minTier = "C",
            isTimed = true,
            baseReps = 30,
            baseSeconds = 30,
            cues = "Posterior pelvic tilt, shoulder blades lifted slightly, keep lumbar glued to mat.",
            easierAlternative = "Tucked Hollow Hold with knees bent."
        ),
        ExerciseTemplate(
            name = "Hanging Knee Raises / V-Ups",
            categories = listOf("Core stability"),
            minTier = "B",
            isTimed = false,
            baseReps = 10,
            cues = "Curl pelvis upward without swinging; lower with full control.",
            easierAlternative = "Lying Leg Lowers with bent knees."
        ),
        ExerciseTemplate(
            name = "Dragon Flag Negatives",
            categories = listOf("Core stability"),
            minTier = "A",
            isTimed = false,
            baseReps = 5,
            cues = "Maintain a rigid torso line from shoulders to heels during a 4-second descent.",
            easierAlternative = "Tucked Candlestick Negatives."
        ),
        ExerciseTemplate(
            name = "Marching High Knees",
            categories = listOf("Cardiovascular endurance", "Full-body conditioning", "Athletic coordination"),
            minTier = "E",
            isTimed = true,
            baseReps = 35,
            baseSeconds = 35,
            cues = "Tall posture, crisp arm drive, quiet soft landings on forefoot.",
            easierAlternative = "Controlled March in Place."
        ),
        ExerciseTemplate(
            name = "Shadowboxing Footwork",
            categories = listOf("Cardiovascular endurance", "Athletic coordination", "Full-body conditioning"),
            minTier = "D",
            isTimed = true,
            baseReps = 45,
            baseSeconds = 45,
            cues = "Stay light on balls of feet, rotate hips cleanly, exhale sharply on extensions.",
            easierAlternative = "Stationary Step-and-Jab Drill."
        ),
        ExerciseTemplate(
            name = "Step-Back Burpees (No-Impact)",
            categories = listOf("Full-body conditioning", "Cardiovascular endurance"),
            minTier = "C",
            isTimed = false,
            baseReps = 10,
            cues = "Plant hands firmly, step or hop cleanly into high plank without lumbar sag.",
            easierAlternative = "Elevated Hands Squat-to-Plank Step-Back."
        ),
        ExerciseTemplate(
            name = "Explosive Skater Bounds",
            categories = listOf("Athletic coordination", "Cardiovascular endurance"),
            minTier = "B",
            isTimed = true,
            baseReps = 40,
            baseSeconds = 40,
            cues = "Stick each lateral landing for a half-second with soft knee absorption.",
            easierAlternative = "Lateral Step-Tap Lunges."
        ),
        ExerciseTemplate(
            name = "Plyometric Tempo Switch Lunges",
            categories = listOf("Athletic coordination", "Full-body conditioning"),
            minTier = "A",
            isTimed = false,
            baseReps = 12,
            cues = "Land quietly into balanced lunge depth; stop immediately if knee joint aches.",
            easierAlternative = "Fast Alternating Reverse Lunges."
        ),
        ExerciseTemplate(
            name = "Thoracic Open-Book Rotation",
            categories = listOf("Mobility and flexibility", "Recovery sessions"),
            minTier = "E",
            isTimed = false,
            baseReps = 8,
            cues = "Keep top knee pinned down while rotating ribcage and breathing into upper back.",
            easierAlternative = "Seated Thoracic Turns."
        ),
        ExerciseTemplate(
            name = "World's Greatest Stretch Flow",
            categories = listOf("Mobility and flexibility", "Recovery sessions", "Athletic coordination"),
            minTier = "D",
            isTimed = false,
            baseReps = 6,
            cues = "Long lunge stance, sink hips gently, rotate skyward with smooth nasal breathing.",
            easierAlternative = "Half-Kneeling Hip Flexor Stretch."
        ),
        ExerciseTemplate(
            name = "90/90 Hip Switches",
            categories = listOf("Mobility and flexibility", "Recovery sessions"),
            minTier = "C",
            isTimed = false,
            baseReps = 10,
            cues = "Sit tall and rotate both hips smoothly from side to side without forcing range.",
            easierAlternative = "Supported Seated Windshield Wipers."
        ),
        ExerciseTemplate(
            name = "Diaphragmatic Box Breathing Reset",
            categories = listOf("Recovery sessions", "Mobility and flexibility"),
            minTier = "E",
            isTimed = true,
            baseReps = 60,
            baseSeconds = 60,
            cues = "4s inhale through nose, 4s gentle hold, 4s slow exhale, 4s pause.",
            easierAlternative = "Natural slow belly breathing lying supine."
        )
    )

    val ACHIEVEMENT_CATALOG: List<AchievementDefinition> = listOf(
        AchievementDefinition(
            badgeKey = "first_awakening",
            title = "System Awakened",
            description = "Complete player calibration and initialize ARISE.",
            xpBonus = 100
        ) { profile, _, _, _ -> profile.onboardingComplete },
        AchievementDefinition(
            badgeKey = "first_training",
            title = "First Trial Cleared",
            description = "Complete your first Hunter Training session.",
            xpBonus = 120
        ) { _, workouts, _, _ -> workouts.isNotEmpty() },
        AchievementDefinition(
            badgeKey = "hydration_protocol",
            title = "Hydration Protocol",
            description = "Reach 100% of your daily water intake target.",
            xpBonus = 80
        ) { profile, _, _, todayWaterMl -> todayWaterMl >= profile.hydrationTargetMl },
        AchievementDefinition(
            badgeKey = "consistency_3",
            title = "Unbroken Rhythm",
            description = "Maintain a 3-day active streak.",
            xpBonus = 150
        ) { profile, _, _, _ -> profile.streakDays >= 3 },
        AchievementDefinition(
            badgeKey = "consistency_7",
            title = "Weekly Discipline",
            description = "Maintain a 7-day active streak.",
            xpBonus = 300
        ) { profile, _, _, _ -> profile.streakDays >= 7 },
        AchievementDefinition(
            badgeKey = "quest_strategist",
            title = "Quest Strategist",
            description = "Complete 10 quests or personal tasks.",
            xpBonus = 180
        ) { _, _, quests, _ -> quests.count { it.completed } >= 10 },
        AchievementDefinition(
            badgeKey = "rank_d",
            title = "D-Rank Ascension",
            description = "Earn D-Rank through verified training and consistency.",
            xpBonus = 200
        ) { profile, _, _, _ -> profile.rank in listOf("D", "C", "B", "A", "S", "National") },
        AchievementDefinition(
            badgeKey = "rank_c",
            title = "C-Rank Vanguard",
            description = "Reach C-Rank with sustained workout mastery.",
            xpBonus = 350
        ) { profile, _, _, _ -> profile.rank in listOf("C", "B", "A", "S", "National") },
        AchievementDefinition(
            badgeKey = "s_rank_designation",
            title = "S-Rank Designation",
            description = "Achieve S-Rank through long-term dedication and balanced recovery.",
            xpBonus = 600
        ) { profile, _, _, _ -> profile.rank in listOf("S", "National") }
    )

    fun lastNDates(days: Int, fromDate: LocalDate = LocalDate.now()): List<String> {
        return (days - 1 downTo 0).map { offset -> fromDate.minusDays(offset.toLong()).toString() }
    }

    fun xpForLevel(level: Int): Int = 450 + (level - 1) * 160

    fun computeLevel(totalXp: Int): LevelProgress {
        var remaining = totalXp.coerceAtLeast(0)
        var level = 1
        while (level < 200) {
            val needed = xpForLevel(level)
            if (remaining < needed) {
                val frac = (remaining.toFloat() / needed.toFloat()).coerceIn(0f, 1f)
                return LevelProgress(
                    level = level,
                    xpInLevel = remaining,
                    xpNeeded = needed,
                    progressFraction = frac,
                    progressPct = (frac * 100f).roundToInt().coerceIn(0, 100)
                )
            }
            remaining -= needed
            level++
        }
        val cap = xpForLevel(200)
        return LevelProgress(200, 0, cap, 1f, 100)
    }

    fun computeRank(level: Int, streakDays: Int, workoutsCompleted: Int, questsCompleted: Int): String {
        return when {
            level >= 45 && streakDays >= 28 && workoutsCompleted >= 40 && questsCompleted >= 80 -> "National"
            level >= 32 && streakDays >= 14 && workoutsCompleted >= 24 -> "S"
            level >= 22 && workoutsCompleted >= 14 -> "A"
            level >= 14 && workoutsCompleted >= 8 -> "B"
            level >= 8 && workoutsCompleted >= 4 -> "C"
            level >= 4 && (workoutsCompleted >= 2 || questsCompleted >= 5) -> "D"
            else -> "E"
        }
    }

    fun getNextRankHint(rank: String): String = when (rank) {
        "E" -> "Reach Level 4 and complete 2 training sessions or 5 quests for D-Rank."
        "D" -> "Reach Level 8 and complete 4 workouts for C-Rank."
        "C" -> "Reach Level 14 and complete 8 workouts for B-Rank."
        "B" -> "Reach Level 22 and complete 14 workouts for A-Rank."
        "A" -> "Reach Level 32, 14-day streak, and 24 workouts for S-Rank designation."
        "S" -> "Reach Level 45, 28-day streak, and 40 workouts for National Level."
        else -> "National Level achieved. Maintain recovery and mastery."
    }

    fun calculateRecommendedHydrationMl(ageGroup: String, preferredMinutes: Int): Int {
        val base = when (ageGroup) {
            "teen" -> 2100
            "masters" -> 2350
            else -> 2500
        }
        val activityBonus = ((preferredMinutes / 15.0) * 180.0).roundToInt()
        val rounded = (((base + activityBonus) / 50.0).roundToInt() * 50)
        return rounded.coerceIn(1800, 4200)
    }

    fun deriveHunterAttributes(
        workouts: List<WorkoutLogEntity>,
        quests: List<QuestTaskEntity>,
        hydration: List<HydrationLogEntity>,
        profile: PlayerProfileEntity,
        todayKey: String = LocalDate.now().toString()
    ): HunterAttributes {
        val strengthSessions = workouts.count {
            it.category.contains("Upper-body", ignoreCase = true) ||
                it.category.contains("Lower-body", ignoreCase = true) ||
                it.category.contains("Bodyweight", ignoreCase = true) ||
                it.category.contains("Core", ignoreCase = true)
        }
        val enduranceSessions = workouts.count {
            it.category.contains("Cardio", ignoreCase = true) ||
                it.category.contains("Full-body", ignoreCase = true) ||
                it.category.contains("Recovery", ignoreCase = true)
        }
        val mobilitySessions = workouts.count {
            it.category.contains("Mobility", ignoreCase = true) ||
                it.category.contains("Athletic", ignoreCase = true) ||
                it.category.contains("Recovery", ignoreCase = true)
        }
        val completedQuests = quests.count { it.completed }
        val todayWater = hydration.filter { it.dateKey == todayKey }.sumOf { it.amountMl }
        val hydrationBonus = min(
            15,
            ((todayWater.toFloat() / max(1500, profile.hydrationTargetMl).toFloat()) * 15f).roundToInt()
        )
        return HunterAttributes(
            strength = min(100, 18 + strengthSessions * 8 + profile.level * 2),
            endurance = min(100, 16 + enduranceSessions * 9 + profile.streakDays * 3),
            focus = min(100, 20 + completedQuests * 5 + hydrationBonus),
            agility = min(100, 18 + mobilitySessions * 10 + workouts.size * 2)
        )
    }

    fun getSuggestedTierFromHistory(baseTier: String, workouts: List<WorkoutLogEntity>): String {
        val idx = TIERS.indexOf(baseTier).coerceAtLeast(0)
        val recent = workouts.take(5)
        if (recent.size < 3) return baseTier
        if (recent.any { it.discomfortReported } && idx > 0) return TIERS[idx - 1]
        val avgFatigue = recent.map { it.fatigueRating }.average()
        if (recent.size >= 4 && avgFatigue <= 5.5 && idx < TIERS.lastIndex) {
            return TIERS[idx + 1]
        }
        return baseTier
    }

    fun generateAdaptiveWorkout(
        category: String,
        tier: String,
        ageGroup: String,
        equipment: List<String>,
        preferredMinutes: Int,
        recentLogs: List<WorkoutLogEntity>,
        discomfortReported: Boolean = false
    ): GeneratedWorkout {
        val recentSameCat = recentLogs.filter { it.category == category }
        val lastLog = recentSameCat.firstOrNull()
        val highFatigue = discomfortReported || (lastLog != null && lastLog.fatigueRating >= 8)

        val effectiveCategory = if (highFatigue) "Recovery sessions" else category
        val tierOrd = TIER_ORDER[tier] ?: 0
        val effectiveTierNum = if (highFatigue) max(0, tierOrd - 1) else tierOrd

        val shouldProgress = !highFatigue && lastLog != null && !lastLog.discomfortReported && lastLog.fatigueRating <= 6

        val equipSet = equipment.toSet()
        val candidates = EXERCISE_BANK.filter { ex ->
            (ex.requiresEquipment == null || equipSet.contains(ex.requiresEquipment)) &&
                (TIER_ORDER[ex.minTier] ?: 0) <= effectiveTierNum &&
                ex.categories.contains(effectiveCategory)
        }
        val fallbackPool = EXERCISE_BANK.filter { ex ->
            ex.requiresEquipment == null && (TIER_ORDER[ex.minTier] ?: 0) <= effectiveTierNum
        }

        val countLimit = when {
            preferredMinutes >= 40 -> 6
            preferredMinutes >= 25 -> 5
            else -> 4
        }

        val combined = (if (candidates.size >= 3) candidates else candidates + fallbackPool)
            .distinctBy { it.name }
            .take(countLimit)

        val ageVolumeFactor = if (ageGroup == "teen" || ageGroup == "masters") 0.9 else 1.0
        val tierVolumeBoost = effectiveTierNum * 0.12
        val setsBase = when {
            effectiveCategory == "Recovery sessions" -> 2
            preferredMinutes >= 40 -> 4
            else -> 3
        }

        val exercises = combined.mapIndexed { idx, tpl ->
            val sets = (setsBase + if (shouldProgress && idx == 0) 1 else 0).coerceIn(2, 5)
            val restSeconds = when {
                effectiveCategory == "Recovery sessions" -> 30
                tpl.minTier == "A" || tpl.minTier == "B" -> 75
                else -> 55
            }
            val safeId = "ex_${idx}_${tpl.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
            if (tpl.isTimed) {
                val baseSec = tpl.baseSeconds ?: 30
                val raw = baseSec * (1.0 + tierVolumeBoost) * ageVolumeFactor + if (shouldProgress && idx > 0) 5 else 0
                val scaledSec = ((raw / 5.0).roundToInt() * 5).coerceAtLeast(15)
                ExerciseSpec(
                    id = safeId,
                    name = tpl.name,
                    sets = sets,
                    repsOrDuration = "${scaledSec}s hold",
                    isTimed = true,
                    durationSeconds = scaledSec,
                    restSeconds = restSeconds,
                    difficulty = tpl.minTier,
                    cues = tpl.cues,
                    easierAlternative = tpl.easierAlternative
                )
            } else {
                val rawReps = (tpl.baseReps * (1.0 + tierVolumeBoost * 0.6) * ageVolumeFactor).roundToInt() +
                    if (shouldProgress && idx > 0) 1 else 0
                val scaledReps = max(4, rawReps)
                ExerciseSpec(
                    id = safeId,
                    name = tpl.name,
                    sets = sets,
                    repsOrDuration = "$scaledReps reps",
                    isTimed = false,
                    durationSeconds = null,
                    restSeconds = restSeconds,
                    difficulty = tpl.minTier,
                    cues = tpl.cues,
                    easierAlternative = tpl.easierAlternative
                )
            }
        }

        val recoveryNote = when {
            highFatigue -> "Elevated fatigue or discomfort detected. Switched to restorative mobility and low-impact control. Stop immediately if sharp pain appears."
            shouldProgress -> "Progressive overload applied modestly (+1 set on lead movement or +1 rep/+5s) based on your strong prior recovery."
            else -> "Focus on crisp movement tempo and full breathing between sets. Use easier alternatives whenever form degrades."
        }

        return GeneratedWorkout(
            id = "wk_${System.currentTimeMillis()}",
            title = "$effectiveCategory — $tier-Tier Protocol",
            category = effectiveCategory,
            difficultyTier = tier,
            durationMinutes = preferredMinutes,
            warmup = listOf(
                "2 min gentle joint circles (neck, shoulders, wrists, hips, ankles)",
                "60 sec nasal pace march or dynamic arm swings",
                "6 slow scapular push-ups or bodyweight squats to test range of motion"
            ),
            exercises = exercises,
            cooldown = listOf(
                "60 sec chest & shoulder doorway or floor opener",
                "60 sec seated hamstring & hip flexor release",
                "60 sec slow nasal exhale decompression (4s in / 6s out)"
            ),
            recoveryNote = recoveryNote,
            aiGenerated = false
        )
    }

    fun evaluateNewAchievements(
        profile: PlayerProfileEntity,
        workouts: List<WorkoutLogEntity>,
        quests: List<QuestTaskEntity>,
        todayWaterMl: Int,
        existing: List<AchievementUnlockEntity>
    ): List<AchievementDefinition> {
        val unlockedKeys = existing.map { it.badgeKey }.toSet()
        return ACHIEVEMENT_CATALOG.filter { def ->
            !unlockedKeys.contains(def.badgeKey) && def.check(profile, workouts, quests, todayWaterMl)
        }
    }

    fun buildDefaultDailyQuests(dateKey: String): List<QuestTaskEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            QuestTaskEntity(
                id = "dq_workout_$dateKey",
                title = "Complete Today's Training Session",
                description = "Execute a calibrated Hunter Training session or scheduled recovery session.",
                kind = "daily_quest",
                category = "Training",
                priority = "high",
                dueDate = dateKey,
                recurring = "daily",
                xpReward = 200,
                completed = false,
                createdAtMs = now
            ),
            QuestTaskEntity(
                id = "dq_meal_$dateKey",
                title = "Prepare a Balanced Meal",
                description = "Log or prepare a wholesome meal matching your nutrition goals.",
                kind = "daily_quest",
                category = "Nutrition",
                priority = "medium",
                dueDate = dateKey,
                recurring = "daily",
                xpReward = 100,
                completed = false,
                createdAtMs = now + 1
            ),
            QuestTaskEntity(
                id = "dq_water_$dateKey",
                title = "Reach Daily Hydration Target",
                description = "Stay hydrated across the day based on your personalized target.",
                kind = "daily_quest",
                category = "Hydration",
                priority = "medium",
                dueDate = dateKey,
                recurring = "daily",
                xpReward = 75,
                completed = false,
                createdAtMs = now + 2
            ),
            QuestTaskEntity(
                id = "dq_focus_$dateKey",
                title = "Finish a Deep Focus Block",
                description = "Complete 45-60 minutes of uninterrupted study or deliberate work.",
                kind = "daily_quest",
                category = "Study",
                priority = "medium",
                dueDate = dateKey,
                recurring = "daily",
                xpReward = 120,
                completed = false,
                createdAtMs = now + 3
            ),
            QuestTaskEntity(
                id = "dq_workspace_$dateKey",
                title = "Reset & Organize Workspace",
                description = "Clear distractions and prepare tomorrow's top priority.",
                kind = "daily_quest",
                category = "Workspace",
                priority = "low",
                dueDate = dateKey,
                recurring = "daily",
                xpReward = 80,
                completed = false,
                createdAtMs = now + 4
            )
        )
    }
}
