package com.arise.system.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arise.system.data.AchievementUnlockEntity
import com.arise.system.data.AriseDatabase
import com.arise.system.data.ArisePreferences
import com.arise.system.data.ArisePrefsState
import com.arise.system.data.HydrationLogEntity
import com.arise.system.data.PlayerProfileEntity
import com.arise.system.data.QuestTaskEntity
import com.arise.system.data.SavedMealEntity
import com.arise.system.data.WorkoutLogEntity
import com.arise.system.data.XpLedgerEntity
import com.arise.system.domain.GeneratedWorkout
import com.arise.system.domain.RpgEngine
import com.arise.system.network.AriseApiClient
import com.arise.system.network.ChatTurnPayload
import com.arise.system.network.GeneratedMealRecipe
import com.arise.system.network.OwnerStatusResponse
import com.arise.system.network.VaultOverview
import com.arise.system.notifications.AriseReminderWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class AriseDestination(val label: String) {
    Splash("Splash"),
    Onboarding("Awakening"),
    Dashboard("Home"),
    PlayerStatus("Player Status"),
    Training("Training"),
    WorkoutMode("Workout Mode"),
    Nutrition("Nutrition"),
    MealGenerator("AI Meals"),
    Hydration("Hydration"),
    Quests("Quests"),
    Tasks("Tasks"),
    Assistant("AI Assistant"),
    AiControl("AI Control Center"),
    Statistics("Stats"),
    Achievements("Achievements"),
    Settings("Settings")
}

data class AssistantMessage(
    val role: String,
    val content: String,
    val meta: String? = null,
    val status: String? = null,
    val id: String = java.util.UUID.randomUUID().toString()
)

data class LevelUpBanner(
    val level: Int,
    val rank: String
)

class AriseViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AriseDatabase.getInstance(application).ariseDao()
    private val preferences = ArisePreferences(application)
    private val apiClient = AriseApiClient()

    val todayKey: String get() = LocalDate.now().toString()

    val profile: StateFlow<PlayerProfileEntity?> =
        dao.observeProfile().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val workouts: StateFlow<List<WorkoutLogEntity>> =
        dao.observeWorkouts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val quests: StateFlow<List<QuestTaskEntity>> =
        dao.observeQuests().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allHydration: StateFlow<List<HydrationLogEntity>> =
        dao.observeAllHydration().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val meals: StateFlow<List<SavedMealEntity>> =
        dao.observeMeals().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val xpLedger: StateFlow<List<XpLedgerEntity>> =
        dao.observeXpLedger().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val achievements: StateFlow<List<AchievementUnlockEntity>> =
        dao.observeAchievements().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val prefs: StateFlow<ArisePrefsState> =
        preferences.prefsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, ArisePrefsState())

    private val _currentScreen = MutableStateFlow(AriseDestination.Splash)
    val currentScreen: StateFlow<AriseDestination> = _currentScreen.asStateFlow()

    private val _activeWorkout = MutableStateFlow<GeneratedWorkout?>(null)
    val activeWorkout: StateFlow<GeneratedWorkout?> = _activeWorkout.asStateFlow()

    private val _levelUpBanner = MutableStateFlow<LevelUpBanner?>(null)
    val levelUpBanner: StateFlow<LevelUpBanner?> = _levelUpBanner.asStateFlow()

    // AI & Vault state
    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _ownerStatus = MutableStateFlow<OwnerStatusResponse?>(null)
    val ownerStatus: StateFlow<OwnerStatusResponse?> = _ownerStatus.asStateFlow()

    private val _vaultOverview = MutableStateFlow<VaultOverview?>(null)
    val vaultOverview: StateFlow<VaultOverview?> = _vaultOverview.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _vaultMessage = MutableStateFlow<String?>(null)
    val vaultMessage: StateFlow<String?> = _vaultMessage.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    private val _coachReply = MutableStateFlow<String?>(null)
    val coachReply: StateFlow<String?> = _coachReply.asStateFlow()

    private val _coachError = MutableStateFlow<String?>(null)
    val coachError: StateFlow<String?> = _coachError.asStateFlow()

    private val _generatedMeals = MutableStateFlow<List<GeneratedMealRecipe>>(emptyList())
    val generatedMeals: StateFlow<List<GeneratedMealRecipe>> = _generatedMeals.asStateFlow()

    private val _mealError = MutableStateFlow<String?>(null)
    val mealError: StateFlow<String?> = _mealError.asStateFlow()

    private val _assistantMessages = MutableStateFlow(
        listOf(
            AssistantMessage(
                role = "assistant",
                content = "System analysis online. Your daily quests and training logs are ready whenever you wish to review them."
            )
        )
    )
    val assistantMessages: StateFlow<List<AssistantMessage>> = _assistantMessages.asStateFlow()

    private val _assistantError = MutableStateFlow<String?>(null)
    val assistantError: StateFlow<String?> = _assistantError.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.prefsFlow.collect { pref ->
                apiClient.setBaseUrl(pref.apiBaseUrl)
            }
        }
        viewModelScope.launch {
            ensureInitialized()
            refreshOwnerStatus()
        }
    }

    private suspend fun ensureInitialized() {
        val current = dao.observeProfile().first()
        val today = todayKey
        if (current == null) {
            dao.upsertProfile(PlayerProfileEntity(lastActiveDate = today))
        } else if (current.lastActiveDate != today) {
            val yesterday = LocalDate.now().minusDays(1).toString()
            val nextStreak = if (current.lastActiveDate == yesterday) current.streakDays + 1 else 1
            dao.upsertProfile(current.copy(streakDays = nextStreak, lastActiveDate = today))
        }
        val existingQuests = dao.observeQuests().first()
        val hasTodayDaily = existingQuests.any { it.kind == "daily_quest" && it.dueDate == today }
        if (!hasTodayDaily) {
            RpgEngine.buildDefaultDailyQuests(today).forEach { q ->
                dao.upsertQuest(q)
            }
        }
    }

    fun navigateTo(dest: AriseDestination) {
        _currentScreen.value = dest
    }

    fun dismissLevelUpBanner() {
        _levelUpBanner.value = null
    }

    fun enterFromSplash() {
        val done = profile.value?.onboardingComplete == true
        _currentScreen.value = if (done) AriseDestination.Dashboard else AriseDestination.Onboarding
    }

    fun completeOnboarding(
        callsign: String,
        ageGroup: String,
        experienceTier: String,
        fitnessGoal: String,
        equipment: List<String>,
        preferredMinutes: Int,
        discomfortNotes: String
    ) {
        viewModelScope.launch {
            val current = dao.observeProfile().first() ?: PlayerProfileEntity(lastActiveDate = todayKey)
            val hydrationTarget = RpgEngine.calculateRecommendedHydrationMl(ageGroup, preferredMinutes)
            val updated = current.copy(
                callsign = callsign.trim().ifBlank { "Hunter" },
                ageGroup = ageGroup,
                experienceTier = experienceTier,
                fitnessGoal = fitnessGoal.trim().ifBlank { "Balanced Strength & Conditioning" },
                equipmentCsv = equipment.ifEmpty { listOf("Bodyweight Only") }.joinToString(","),
                preferredMinutes = preferredMinutes,
                hydrationTargetMl = hydrationTarget,
                discomfortNotes = discomfortNotes.trim(),
                onboardingComplete = true,
                lastActiveDate = todayKey
            )
            dao.upsertProfile(updated)
            awardXpIdempotent("onboarding_awakening", "milestone", "System Awakened", 100)
            evaluateAchievements()
            _currentScreen.value = AriseDestination.Dashboard
        }
    }

    fun updateProfileSettings(
        callsign: String,
        ageGroup: String,
        preferredMinutes: Int,
        equipment: List<String>? = null,
        discomfortNotes: String? = null
    ) {
        viewModelScope.launch {
            val current = dao.observeProfile().first() ?: PlayerProfileEntity()
            val targetMl = RpgEngine.calculateRecommendedHydrationMl(ageGroup, preferredMinutes)
            dao.upsertProfile(
                current.copy(
                    callsign = callsign.trim().ifBlank { "Hunter" },
                    ageGroup = ageGroup,
                    preferredMinutes = preferredMinutes,
                    hydrationTargetMl = targetMl,
                    equipmentCsv = equipment?.joinToString(",") ?: current.equipmentCsv,
                    discomfortNotes = discomfortNotes ?: current.discomfortNotes
                )
            )
        }
    }

    fun updateHydrationTarget(targetMl: Int) {
        viewModelScope.launch {
            val current = dao.observeProfile().first() ?: PlayerProfileEntity()
            dao.upsertProfile(current.copy(hydrationTargetMl = targetMl.coerceIn(1200, 5000)))
        }
    }

    fun updateNotificationPrefs(enabled: Boolean, hydrationIntervalMin: Int, workoutReminderHour: Int) {
        viewModelScope.launch {
            preferences.setNotificationPrefs(enabled, hydrationIntervalMin, workoutReminderHour)
            val ctx = getApplication<Application>()
            if (enabled) {
                AriseReminderWorker.scheduleHydrationReminder(ctx, hydrationIntervalMin.toLong())
                AriseReminderWorker.scheduleDailyWorkoutReminder(ctx, workoutReminderHour)
            } else {
                AriseReminderWorker.cancelAllReminders(ctx)
            }
            val current = dao.observeProfile().first()
            if (current != null) {
                dao.upsertProfile(current.copy(notificationsEnabled = enabled))
            }
        }
    }

    fun updateBackendUrl(url: String) {
        viewModelScope.launch {
            val clean = url.trim().trimEnd('/')
            if (!clean.startsWith("https://")) {
                _vaultError.value = "Production Android networking requires an https:// URL."
                return@launch
            }
            preferences.setApiBaseUrl(clean)
            apiClient.setBaseUrl(clean)
            _vaultError.value = null
            _vaultMessage.value = "HTTPS server endpoint updated."
            refreshOwnerStatus()
        }
    }

    fun logWater(amountMl: Int, label: String = "${amountMl} ml Serving") {
        viewModelScope.launch {
            val cleanMl = amountMl.coerceIn(50, 2000)
            dao.insertHydration(
                HydrationLogEntity(
                    amountMl = cleanMl,
                    label = label,
                    dateKey = todayKey
                )
            )
            val todayTotal = dao.observeAllHydration().first()
                .filter { it.dateKey == todayKey }
                .sumOf { it.amountMl }
            val currentProfile = dao.observeProfile().first() ?: PlayerProfileEntity()
            if (todayTotal >= currentProfile.hydrationTargetMl) {
                awardXpIdempotent("hydration_target_$todayKey", "hydration", "Daily Hydration Target Reached", 50)
                val waterQuest = dao.observeQuests().first().find { it.id == "dq_water_$todayKey" && !it.completed }
                if (waterQuest != null) {
                    dao.upsertQuest(waterQuest.copy(completed = true, completedDate = todayKey))
                    awardXpIdempotent("quest_${waterQuest.id}_$todayKey", "quest", waterQuest.title, waterQuest.xpReward)
                }
            }
            evaluateAchievements()
        }
    }

    fun removeHydration(id: Long) {
        viewModelScope.launch {
            dao.deleteHydrationById(id)
        }
    }

    fun startWorkout(workout: GeneratedWorkout) {
        _activeWorkout.value = workout
        _currentScreen.value = AriseDestination.WorkoutMode
    }

    fun exitWorkoutMode() {
        _activeWorkout.value = null
        _currentScreen.value = AriseDestination.Training
    }

    fun completeWorkoutSession(
        workout: GeneratedWorkout,
        completedSets: Int,
        fatigueRating: Int,
        discomfortReported: Boolean,
        onComplete: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            val baseXp = when (workout.difficultyTier) {
                "A" -> 260
                "B" -> 230
                "C" -> 200
                "D" -> 180
                else -> 160
            }
            val xp = (baseXp + completedSets * 6).coerceIn(100, 340)
            dao.insertWorkout(
                WorkoutLogEntity(
                    title = workout.title,
                    category = workout.category,
                    difficultyTier = workout.difficultyTier,
                    durationMinutes = workout.durationMinutes,
                    exercisesCount = workout.exercises.size,
                    completedSets = completedSets,
                    fatigueRating = fatigueRating,
                    discomfortReported = discomfortReported,
                    xpAwarded = xp,
                    dateKey = todayKey
                )
            )
            awardXpIdempotent("workout_${System.currentTimeMillis()}", "workout", "Completed: ${workout.title}", xp)
            val dailyWorkoutQuest = dao.observeQuests().first()
                .find { it.id == "dq_workout_$todayKey" && !it.completed }
            if (dailyWorkoutQuest != null) {
                dao.upsertQuest(dailyWorkoutQuest.copy(completed = true, completedDate = todayKey))
                awardXpIdempotent("quest_${dailyWorkoutQuest.id}_$todayKey", "quest", dailyWorkoutQuest.title, dailyWorkoutQuest.xpReward)
            }
            evaluateAchievements()
            onComplete(xp)
        }
    }

    fun toggleQuestCompletion(quest: QuestTaskEntity) {
        viewModelScope.launch {
            val nextCompleted = !quest.completed
            dao.upsertQuest(
                quest.copy(
                    completed = nextCompleted,
                    completedDate = if (nextCompleted) todayKey else ""
                )
            )
            if (nextCompleted) {
                awardXpIdempotent("quest_${quest.id}_$todayKey", "quest", quest.title, quest.xpReward)
                evaluateAchievements()
            }
        }
    }

    fun createQuestOrTask(
        title: String,
        description: String,
        kind: String,
        category: String,
        priority: String,
        dueDate: String,
        recurring: String,
        xpReward: Int
    ) {
        viewModelScope.launch {
            val clean = title.trim()
            if (clean.isEmpty()) return@launch
            dao.upsertQuest(
                QuestTaskEntity(
                    id = "${kind}_${System.currentTimeMillis()}",
                    title = clean,
                    description = description.trim(),
                    kind = kind,
                    category = category,
                    priority = priority,
                    dueDate = dueDate.ifBlank { todayKey },
                    recurring = recurring,
                    xpReward = xpReward.coerceIn(20, 300),
                    completed = false
                )
            )
        }
    }

    fun updateQuestOrTask(quest: QuestTaskEntity) {
        viewModelScope.launch {
            dao.upsertQuest(quest)
        }
    }

    fun deleteQuestOrTask(id: String) {
        viewModelScope.launch {
            dao.deleteQuestById(id)
        }
    }

    fun saveMealRecipe(
        title: String,
        mealType: String,
        dietType: String,
        prepMinutes: Int,
        nutritionSummary: String,
        ingredientsUsed: List<String>,
        steps: List<String>,
        favorite: Boolean
    ) {
        viewModelScope.launch {
            dao.insertMeal(
                SavedMealEntity(
                    title = title.trim(),
                    mealType = mealType,
                    dietType = dietType,
                    prepMinutes = prepMinutes.coerceIn(5, 180),
                    nutritionSummary = nutritionSummary.trim(),
                    ingredientsCsv = ingredientsUsed.joinToString(", "),
                    stepsDelimited = steps.joinToString("\n"),
                    favorite = favorite,
                    dateKey = todayKey
                )
            )
            awardXpIdempotent("meal_logged_${System.currentTimeMillis()}", "meal", "Logged Meal: $title", 50)
            val dailyMealQuest = dao.observeQuests().first()
                .find { it.id == "dq_meal_$todayKey" && !it.completed }
            if (dailyMealQuest != null) {
                dao.upsertQuest(dailyMealQuest.copy(completed = true, completedDate = todayKey))
                awardXpIdempotent("quest_${dailyMealQuest.id}_$todayKey", "quest", dailyMealQuest.title, dailyMealQuest.xpReward)
            }
            evaluateAchievements()
        }
    }

    fun toggleMealFavorite(meal: SavedMealEntity) {
        viewModelScope.launch {
            dao.updateMealFavorite(meal.id, !meal.favorite)
        }
    }

    fun deleteMeal(id: Long) {
        viewModelScope.launch {
            dao.deleteMealById(id)
        }
    }

    // --- Backend AI Vault & Authenticated Endpoints ---

    fun refreshOwnerStatus() {
        viewModelScope.launch {
            _vaultUnlocked.value = apiClient.isUnlocked()
            apiClient.getOwnerStatus()
                .onSuccess { status ->
                    _ownerStatus.value = status
                    _vaultUnlocked.value = apiClient.isUnlocked() && status.authenticated
                }
                .onFailure {
                    _vaultUnlocked.value = apiClient.isUnlocked()
                }
        }
    }

    fun submitOwnerPasscode(passcode: String) {
        viewModelScope.launch {
            _aiBusy.value = true
            _vaultError.value = null
            _vaultMessage.value = null
            val isSetup = _ownerStatus.value?.setupRequired == true
            val res = if (isSetup) apiClient.setupOwner(passcode) else apiClient.loginOwner(passcode)
            res.onSuccess {
                _vaultUnlocked.value = true
                _vaultMessage.value = "Owner Vault unlocked for this session."
                refreshVaultProviders()
                refreshOwnerStatus()
            }.onFailure { err ->
                _vaultError.value = err.message ?: "Owner authentication failed."
            }
            _aiBusy.value = false
        }
    }

    fun logoutOwner() {
        viewModelScope.launch {
            apiClient.logoutOwner()
            _vaultUnlocked.value = false
            _vaultOverview.value = null
            _vaultMessage.value = "Owner Vault locked."
            refreshOwnerStatus()
        }
    }

    fun refreshVaultProviders() {
        viewModelScope.launch {
            if (!apiClient.isUnlocked()) return@launch
            apiClient.getVaultProviders()
                .onSuccess { overview -> _vaultOverview.value = overview }
                .onFailure { err ->
                    _vaultUnlocked.value = apiClient.isUnlocked()
                    _vaultError.value = err.message
                }
        }
    }

    fun saveProviderKey(provider: String, apiKey: String) {
        viewModelScope.launch {
            _aiBusy.value = true
            _vaultError.value = null
            _vaultMessage.value = null
            apiClient.saveProviderKey(provider, apiKey)
                .onSuccess { overview ->
                    _vaultOverview.value = overview
                    _vaultMessage.value = "${provider.uppercase()} API key encrypted (AES-256-GCM) and saved on server."
                    refreshOwnerStatus()
                }
                .onFailure { err -> _vaultError.value = err.message ?: "Failed to save key." }
            _aiBusy.value = false
        }
    }

    fun removeProviderKey(provider: String) {
        viewModelScope.launch {
            _aiBusy.value = true
            _vaultError.value = null
            apiClient.removeProviderKey(provider)
                .onSuccess { overview ->
                    _vaultOverview.value = overview
                    _vaultMessage.value = "${provider.uppercase()} credential removed."
                    refreshOwnerStatus()
                }
                .onFailure { err -> _vaultError.value = err.message }
            _aiBusy.value = false
        }
    }

    fun discoverProviderModels(provider: String) {
        viewModelScope.launch {
            _aiBusy.value = true
            _vaultError.value = null
            _vaultMessage.value = null
            apiClient.discoverModels(provider)
                .onSuccess { res ->
                    _vaultOverview.value = res.overview
                    _vaultMessage.value = "Verified ${res.models.size} live models from ${provider.uppercase()}."
                }
                .onFailure { err -> _vaultError.value = err.message ?: "Model discovery failed." }
            _aiBusy.value = false
        }
    }

    fun testProviderConnection(provider: String, model: String? = null) {
        viewModelScope.launch {
            _aiBusy.value = true
            _vaultError.value = null
            _vaultMessage.value = null
            apiClient.testProvider(provider, model)
                .onSuccess { res ->
                    _vaultOverview.value = res.overview
                    _vaultMessage.value = "${provider.uppercase()} (${res.model}) verified in ${res.latencyMs}ms."
                }
                .onFailure { err -> _vaultError.value = err.message ?: "Connection test failed." }
            _aiBusy.value = false
        }
    }

    fun updateDefaultProvider(provider: String) {
        viewModelScope.launch {
            _vaultError.value = null
            apiClient.updateRouting(defaultProvider = provider)
                .onSuccess { overview -> _vaultOverview.value = overview }
                .onFailure { err -> _vaultError.value = err.message }
        }
    }

    fun updateFeatureRouting(slot: String, provider: String, model: String) {
        viewModelScope.launch {
            _vaultError.value = null
            apiClient.updateRouting(
                featureRouting = mapOf(slot to com.arise.system.network.FeatureRoutingTarget(provider, model))
            )
                .onSuccess { overview -> _vaultOverview.value = overview }
                .onFailure { err -> _vaultError.value = err.message }
        }
    }

    fun requestAiWorkout(category: String, tier: String, discomfortToday: Boolean) {
        viewModelScope.launch {
            _aiBusy.value = true
            _coachError.value = null
            val p = profile.value ?: PlayerProfileEntity()
            val recentArr = JSONArray()
            workouts.value.take(4).forEach { w ->
                recentArr.put(
                    JSONObject()
                        .put("category", w.category)
                        .put("tier", w.difficultyTier)
                        .put("fatigue", w.fatigueRating)
                        .put("discomfort", w.discomfortReported)
                )
            }
            val ctxJson = JSONObject()
                .put("tier", tier)
                .put("category", category)
                .put("ageGroup", p.ageGroup)
                .put("equipment", JSONArray(p.equipmentCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }))
                .put("preferredMinutes", p.preferredMinutes)
                .put("discomfortNotes", p.discomfortNotes)
                .put("discomfortToday", discomfortToday)
                .put("recentWorkouts", recentArr)

            apiClient.callAiWorkout(ctxJson, category, tier, p.preferredMinutes)
                .onSuccess { workout ->
                    _activeWorkout.value = workout
                    _currentScreen.value = AriseDestination.WorkoutMode
                }
                .onFailure { err ->
                    _coachError.value = err.message ?: "Unable to generate AI workout."
                }
            _aiBusy.value = false
        }
    }

    fun askAiCoach(question: String, category: String, tier: String) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _aiBusy.value = true
            _coachError.value = null
            val recentArr = JSONArray()
            workouts.value.take(5).forEach { w ->
                recentArr.put(
                    JSONObject()
                        .put("title", w.title)
                        .put("category", w.category)
                        .put("fatigue", w.fatigueRating)
                        .put("dateKey", w.dateKey)
                )
            }
            val ctxJson = JSONObject()
                .put("tier", tier)
                .put("category", category)
                .put("recentWorkouts", recentArr)

            apiClient.callAiCoach("guidance", ctxJson, clean)
                .onSuccess { res -> _coachReply.value = res.text }
                .onFailure { err -> _coachError.value = err.message ?: "Unable to reach AI Coach." }
            _aiBusy.value = false
        }
    }

    fun generateAiMeals(
        ingredients: List<String>,
        diet: String,
        allergies: String,
        mealType: String,
        maxMinutes: Int
    ) {
        viewModelScope.launch {
            _aiBusy.value = true
            _mealError.value = null
            apiClient.callAiMeals(ingredients, diet, allergies, mealType, maxMinutes)
                .onSuccess { (_, recipes) -> _generatedMeals.value = recipes }
                .onFailure { err -> _mealError.value = err.message ?: "Unable to generate recipes." }
            _aiBusy.value = false
        }
    }


    suspend fun synthesizeKanjiSpeech(text: String): ByteArray? =
        apiClient.callGeminiSpeech(text).getOrNull()

    fun sendAssistantMessage(text: String, shareContext: Boolean) {
        val prompt = text.trim()
        if (prompt.isEmpty() || _aiBusy.value) return
        viewModelScope.launch {
            _assistantError.value = null
            val userMessage = AssistantMessage(role = "user", content = prompt, status = "sending")
            val nextHistory = _assistantMessages.value + userMessage
            _assistantMessages.value = nextHistory
            _aiBusy.value = true

            try {
                val snapshot = if (shareContext) {
                    val p = profile.value ?: PlayerProfileEntity()
                    val todayWater = allHydration.value.filter { it.dateKey == todayKey }.sumOf { it.amountMl }
                    val wkArr = JSONArray()
                    workouts.value.take(5).forEach { w ->
                        wkArr.put(JSONObject().put("title", w.title).put("dateKey", w.dateKey).put("fatigue", w.fatigueRating))
                    }
                    val qArr = JSONArray()
                    quests.value.filter { !it.completed }.take(6).forEach { q -> qArr.put(q.title) }

                    JSONObject()
                        .put("callsign", p.callsign)
                        .put("rank", p.rank)
                        .put("level", p.level)
                        .put("streakDays", p.streakDays)
                        .put("experienceTier", p.experienceTier)
                        .put("todayWaterMl", todayWater)
                        .put("hydrationTargetMl", p.hydrationTargetMl)
                        .put("recentWorkouts", wkArr)
                        .put("activeQuests", qArr)
                } else {
                    null
                }

                apiClient.callAiAssistant(
                    message = prompt,
                    history = nextHistory.map { ChatTurnPayload(it.role, it.content) },
                    snapshotJson = snapshot
                ).onSuccess { res ->
                    _assistantMessages.update { prev ->
                        prev.map { if (it.id == userMessage.id) it.copy(status = "sent") else it } +
                            AssistantMessage(
                                role = "assistant",
                                content = res.text,
                                meta = "${res.provider} · ${res.model}".trim(' ', '·')
                            )
                    }
                }.onFailure { err ->
                    _assistantMessages.update { prev ->
                        prev.map { if (it.id == userMessage.id) it.copy(status = "failed") else it }
                    }
                    _assistantError.value = err.message ?: "Unable to reach AI Assistant."
                }
            } catch (err: Exception) {
                _assistantMessages.update { prev ->
                    prev.map { if (it.id == userMessage.id) it.copy(status = "failed") else it }
                }
                _assistantError.value = err.message ?: "Unable to reach AI Assistant."
            } finally {
                _aiBusy.value = false
            }
        }
    }

    fun retryAssistantMessage(messageId: String, shareContext: Boolean) {
        val failed = _assistantMessages.value.firstOrNull { it.id == messageId && it.status == "failed" } ?: return
        _assistantMessages.update { messages -> messages.filterNot { it.id == messageId } }
        sendAssistantMessage(failed.content, shareContext)
    }

    fun exportBackupJson(): String {
        val p = profile.value ?: PlayerProfileEntity()
        return JSONObject()
            .put("exportedAt", todayKey)
            .put(
                "profile",
                JSONObject()
                    .put("callsign", p.callsign)
                    .put("rank", p.rank)
                    .put("level", p.level)
                    .put("totalXp", p.totalXp)
                    .put("streakDays", p.streakDays)
                    .put("hydrationTargetMl", p.hydrationTargetMl)
            )
            .put("workoutsCount", workouts.value.size)
            .put("questsCompleted", quests.value.count { it.completed })
            .put("savedMealsCount", meals.value.size)
            .put("achievementsUnlocked", achievements.value.size)
            .toString(2)
    }

    fun resetAllLocalData() {
        viewModelScope.launch {
            dao.clearWorkouts()
            dao.clearQuests()
            dao.clearHydration()
            dao.clearMeals()
            dao.clearXpLedger()
            dao.clearAchievements()
            dao.clearProfile()
            ensureInitialized()
            _currentScreen.value = AriseDestination.Splash
        }
    }

    private suspend fun awardXpIdempotent(claimKey: String, source: String, title: String, xp: Int) {
        val inserted = dao.insertXpClaimIgnoreDuplicate(
            XpLedgerEntity(claimKey = claimKey, source = source, title = title, xp = xp, dateKey = todayKey)
        )
        if (inserted == -1L) return
        val current = dao.observeProfile().first() ?: PlayerProfileEntity(lastActiveDate = todayKey)
        val prevLevel = current.level
        val nextXp = current.totalXp + xp
        val levelInfo = RpgEngine.computeLevel(nextXp)
        val workoutsCount = dao.observeWorkouts().first().size
        val questsCount = dao.observeQuests().first().count { it.completed }
        val nextRank = RpgEngine.computeRank(levelInfo.level, current.streakDays, workoutsCount, questsCount)
        dao.upsertProfile(
            current.copy(
                totalXp = nextXp,
                level = levelInfo.level,
                rank = nextRank,
                lastActiveDate = todayKey
            )
        )
        if (levelInfo.level > prevLevel) {
            _levelUpBanner.value = LevelUpBanner(level = levelInfo.level, rank = nextRank)
        }
    }

    private suspend fun evaluateAchievements() {
        val currentProfile = dao.observeProfile().first() ?: return
        val wList = dao.observeWorkouts().first()
        val qList = dao.observeQuests().first()
        val hList = dao.observeAllHydration().first()
        val existingAch = dao.observeAchievements().first()
        val todayWater = hList.filter { it.dateKey == todayKey }.sumOf { it.amountMl }

        val newlyUnlocked = RpgEngine.evaluateNewAchievements(
            profile = currentProfile,
            workouts = wList,
            quests = qList,
            todayWaterMl = todayWater,
            existing = existingAch
        )
        for (def in newlyUnlocked) {
            val rowId = dao.insertAchievementIgnoreDuplicate(
                AchievementUnlockEntity(
                    badgeKey = def.badgeKey,
                    title = def.title,
                    description = def.description,
                    xpBonus = def.xpBonus
                )
            )
            if (rowId != -1L && def.xpBonus > 0) {
                awardXpIdempotent("ach_${def.badgeKey}", "achievement", "Achievement: ${def.title}", def.xpBonus)
            }
        }
    }
}
