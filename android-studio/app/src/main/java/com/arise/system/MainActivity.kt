package com.arise.system

import android.os.Bundle
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.ActivityManager
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arise.system.KanjiWakeWordService
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.theme.AriseTheme
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.AriseBackgroundCanvas
import com.arise.system.ui.components.LevelUpDialog
import com.arise.system.ui.screens.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AriseTheme {
                AriseAppRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AriseAppRoot(vm: AriseViewModel = viewModel()) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var kanjiWakeActive by remember {
        mutableStateOf(
            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
                .getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == KanjiWakeWordService::class.java.name }
        )
    }
    var globalTts by remember { mutableStateOf<TextToSpeech?>(null) }
    var globalTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context, kanjiWakeActive) {
        if (kanjiWakeActive) {
            globalTts = TextToSpeech(context) { result ->
                globalTtsReady = result == TextToSpeech.SUCCESS
                if (result == TextToSpeech.SUCCESS) {
                    val availableVoices = globalTts?.voices.orEmpty()
                    val preferredVoice = availableVoices
                        .filter { it.locale.language == "en" && !it.isNetworkConnectionRequired }
                        .sortedWith(
                            compareBy<android.speech.tts.Voice> {
                                when (it.locale.country) {
                                    "IN" -> 0
                                    "GB" -> 1
                                    "US" -> 2
                                    else -> 3
                                }
                            }.thenByDescending { it.quality }
                        )
                        .firstOrNull()
                    if (preferredVoice != null) {
                        globalTts?.voice = preferredVoice
                    } else {
                        globalTts?.language = Locale("en", "IN")
                    }
                    // Use a natural pitch and near-normal speaking pace.
                    globalTts?.setPitch(1.0f)
                    globalTts?.setSpeechRate(0.98f)
            }
        }
        onDispose {
            globalTts?.stop()
            globalTts?.shutdown()
            globalTts = null
            globalTtsReady = false
        }
    }

    DisposableEffect(context, vm) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    KanjiWakeWordService.ACTION_COMMAND -> {
                        val command = intent.getStringExtra(KanjiWakeWordService.EXTRA_COMMAND).orEmpty()
                        vm.sendAssistantMessage(command.ifBlank { "Hey Kanji" }, true)
                    }
                    KanjiWakeWordService.ACTION_STATUS -> {
                        kanjiWakeActive = intent.getBooleanExtra(KanjiWakeWordService.EXTRA_ACTIVE, false)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(KanjiWakeWordService.ACTION_COMMAND)
            addAction(KanjiWakeWordService.ACTION_STATUS)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    val screen by vm.currentScreen.collectAsState()
    val profile by vm.profile.collectAsState()
    val workouts by vm.workouts.collectAsState()
    val quests by vm.quests.collectAsState()
    val hydration by vm.allHydration.collectAsState()
    val meals by vm.meals.collectAsState()
    val xpLedger by vm.xpLedger.collectAsState()
    val achievements by vm.achievements.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val activeWorkout by vm.activeWorkout.collectAsState()
    val levelUpBanner by vm.levelUpBanner.collectAsState()

    val vaultUnlocked by vm.vaultUnlocked.collectAsState()
    val ownerStatus by vm.ownerStatus.collectAsState()
    val vaultOverview by vm.vaultOverview.collectAsState()
    val aiBusy by vm.aiBusy.collectAsState()
    val vaultMessage by vm.vaultMessage.collectAsState()
    val vaultError by vm.vaultError.collectAsState()
    val coachReply by vm.coachReply.collectAsState()
    val coachError by vm.coachError.collectAsState()
    val generatedMeals by vm.generatedMeals.collectAsState()
    val mealError by vm.mealError.collectAsState()
    val assistantMessages by vm.assistantMessages.collectAsState()
    val latestAssistantReply = assistantMessages.lastOrNull { it.role == "assistant" }?.content
    var lastSpokenReply by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(latestAssistantReply, kanjiWakeActive, globalTtsReady) {
        if (latestAssistantReply != null && latestAssistantReply != lastSpokenReply) {
            lastSpokenReply = latestAssistantReply
            if (kanjiWakeActive && globalTtsReady) {
                globalTts?.speak(latestAssistantReply, TextToSpeech.QUEUE_FLUSH, null, "kanji_global_reply")
            }
        }
    }
    val assistantError by vm.assistantError.collectAsState()

    var showMoreSheet by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(screen) {
        scrollState.scrollTo(0)
    }

    BackHandler(enabled = screen != AriseDestination.Splash && screen != AriseDestination.Dashboard) {
        when (screen) {
            AriseDestination.WorkoutMode -> vm.navigateTo(AriseDestination.Training)
            AriseDestination.MealGenerator -> vm.navigateTo(AriseDestination.Nutrition)
            AriseDestination.Tasks -> vm.navigateTo(AriseDestination.Quests)
            AriseDestination.Achievements -> vm.navigateTo(AriseDestination.Statistics)
            AriseDestination.Onboarding -> vm.navigateTo(AriseDestination.Splash)
            else -> vm.navigateTo(AriseDestination.Dashboard)
        }
    }

    if (screen == AriseDestination.Splash) {
        SplashScreen(profile = profile, onEnter = { vm.enterFromSplash() })
        return
    }

    if (screen == AriseDestination.Onboarding) {
        OnboardingScreen(profile = profile, vm = vm)
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AriseBackgroundCanvas()

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AriseColors.BackgroundElevated.copy(alpha = 0.92f))
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (screen !in listOf(
                                    AriseDestination.Dashboard,
                                    AriseDestination.Training,
                                    AriseDestination.Quests,
                                    AriseDestination.Statistics
                                )
                            ) {
                                IconButton(
                                    onClick = { vm.navigateTo(AriseDestination.Dashboard) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = AriseColors.ElectricBlue)
                                }
                            }
                            Column {
                                Text("ARISE", color = AriseColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                                Text(screen.label.uppercase(), color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .clip(AriseShapes.SmallCut)
                                    .background(AriseColors.SurfaceSolid)
                                    .border(
                                        1.dp,
                                        if (vaultUnlocked) AriseColors.ElectricBlue.copy(alpha = 0.5f) else AriseColors.BorderSubtle,
                                        AriseShapes.SmallCut
                                    )
                                    .clickable { vm.navigateTo(AriseDestination.AiControl) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (vaultUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (vaultUnlocked) AriseColors.IcyCyan else AriseColors.TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (vaultUnlocked) "AI READY" else "VAULT",
                                    color = if (vaultUnlocked) AriseColors.IcyCyan else AriseColors.TextMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(
                                onClick = { vm.navigateTo(AriseDestination.Settings) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = AriseColors.IcyCyan)
                            }
                        }
                    }
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AriseColors.BackgroundElevated.copy(alpha = 0.96f))
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        BottomTabButton("Home", Icons.Default.Home, screen == AriseDestination.Dashboard || screen == AriseDestination.PlayerStatus) {
                            vm.navigateTo(AriseDestination.Dashboard)
                        }
                        BottomTabButton("Training", Icons.Default.FitnessCenter, screen == AriseDestination.Training || screen == AriseDestination.WorkoutMode) {
                            vm.navigateTo(AriseDestination.Training)
                        }
                        BottomTabButton("Quests", Icons.Default.CheckCircle, screen == AriseDestination.Quests || screen == AriseDestination.Tasks) {
                            vm.navigateTo(AriseDestination.Quests)
                        }
                        BottomTabButton("Stats", Icons.Default.BarChart, screen == AriseDestination.Statistics || screen == AriseDestination.Achievements) {
                            vm.navigateTo(AriseDestination.Statistics)
                        }
                        BottomTabButton(
                            "More",
                            Icons.Default.GridView,
                            screen in listOf(
                                AriseDestination.Nutrition,
                                AriseDestination.MealGenerator,
                                AriseDestination.Hydration,
                                AriseDestination.Assistant,
                                AriseDestination.AiControl,
                                AriseDestination.Settings
                            )
                        ) {
                            showMoreSheet = true
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                when (screen) {
                    AriseDestination.Dashboard -> DashboardScreen(profile, workouts, quests, hydration, meals, achievements, vm)
                    AriseDestination.PlayerStatus -> PlayerStatusScreen(profile, workouts, quests, hydration, xpLedger, vm)
                    AriseDestination.Training -> TrainingScreen(profile, workouts, vaultUnlocked, aiBusy, coachReply, coachError, vm)
                    AriseDestination.WorkoutMode -> WorkoutModeScreen(activeWorkout, vm)
                    AriseDestination.Nutrition -> NutritionScreen(meals, vm)
                    AriseDestination.MealGenerator -> MealGeneratorScreen(vaultUnlocked, aiBusy, generatedMeals, mealError, vm)
                    AriseDestination.Hydration -> HydrationScreen(profile, hydration, prefs.notificationsEnabled, prefs.hydrationIntervalMin, prefs.workoutReminderHour, vm)
                    AriseDestination.Quests -> QuestsScreen(quests, vm)
                    AriseDestination.Tasks -> TasksScreen(quests, vm)
                    AriseDestination.Assistant -> AssistantScreen(assistantMessages, vaultUnlocked, aiBusy, assistantError, vm)
                    AriseDestination.AiControl -> AiControlCenterScreen(prefs.apiBaseUrl, ownerStatus, vaultUnlocked, vaultOverview, aiBusy, vaultMessage, vaultError, vm)
                    AriseDestination.Statistics -> StatisticsScreen(profile, workouts, quests, xpLedger, achievements, vm)
                    AriseDestination.Achievements -> AchievementsScreen(achievements)
                    AriseDestination.Settings -> SettingsScreen(profile, prefs, vm)
                    else -> DashboardScreen(profile, workouts, quests, hydration, meals, achievements, vm)
                }
            }
        }

        if (showMoreSheet) {
            ModalBottomSheet(
                onDismissRequest = { showMoreSheet = false },
                containerColor = AriseColors.SurfaceSolid,
                shape = AriseShapes.PanelCut
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("SYSTEM MODULES", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelMedium)
                    val entries = listOf(
                        Triple("Player Status", Icons.Default.Person, AriseDestination.PlayerStatus),
                        Triple("Nutrition & Saved Meals", Icons.Default.Restaurant, AriseDestination.Nutrition),
                        Triple("AI Meal Generator", Icons.Default.AutoAwesome, AriseDestination.MealGenerator),
                        Triple("Hydration Tracker", Icons.Default.WaterDrop, AriseDestination.Hydration),
                        Triple("Task Manager", Icons.Default.Checklist, AriseDestination.Tasks),
                        Triple("AI System Assistant", Icons.Default.SmartToy, AriseDestination.Assistant),
                        Triple("AI Control Center (Vault)", Icons.Default.Security, AriseDestination.AiControl),
                        Triple("Achievements", Icons.Default.EmojiEvents, AriseDestination.Achievements),
                        Triple("Settings & Backup", Icons.Default.Settings, AriseDestination.Settings)
                    )
                    entries.forEach { (title, icon, dest) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AriseShapes.SmallCut)
                                .background(if (screen == dest) AriseColors.ElectricBlueDim else AriseColors.Background)
                                .border(1.dp, if (screen == dest) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                .clickable {
                                    showMoreSheet = false
                                    vm.navigateTo(dest)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(20.dp))
                            Text(title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        val banner = levelUpBanner
        if (banner != null) {
            LevelUpDialog(
                level = banner.level,
                rank = banner.rank,
                onDismiss = { vm.dismissLevelUpBanner() }
            )
        }
    }
}

@Composable
private fun BottomTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(AriseShapes.SmallCut)
            .background(if (selected) AriseColors.ElectricBlueDim else androidx.compose.ui.graphics.Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) AriseColors.ElectricBlue else AriseColors.TextMuted,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
