package com.arise.system.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arise.system.data.PlayerProfileEntity
import com.arise.system.data.WorkoutLogEntity
import com.arise.system.domain.GeneratedWorkout
import com.arise.system.domain.RpgEngine
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.*
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainingScreen(
    profile: PlayerProfileEntity?,
    workouts: List<WorkoutLogEntity>,
    vaultUnlocked: Boolean,
    aiBusy: Boolean,
    coachReply: String?,
    coachError: String?,
    vm: AriseViewModel
) {
    val p = profile ?: PlayerProfileEntity(lastActiveDate = vm.todayKey)
    val suggestedTier = remember(p.experienceTier, workouts) {
        RpgEngine.getSuggestedTierFromHistory(p.experienceTier, workouts)
    }

    var selectedTier by remember(suggestedTier) { mutableStateOf(suggestedTier) }
    var selectedCategory by remember { mutableStateOf("Upper-body strength") }
    var discomfortToday by remember { mutableStateOf(false) }
    var coachQuestion by remember { mutableStateOf("") }

    val equipment = remember(p.equipmentCsv) {
        p.equipmentCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Bodyweight Only") }
    }

    val previewWorkout = remember(selectedCategory, selectedTier, p.ageGroup, equipment, p.preferredMinutes, workouts, discomfortToday) {
        RpgEngine.generateAdaptiveWorkout(
            category = selectedCategory,
            tier = selectedTier,
            ageGroup = p.ageGroup,
            equipment = equipment,
            preferredMinutes = p.preferredMinutes,
            recentLogs = workouts,
            discomfortReported = discomfortToday
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HolographicPanel(elevated = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ADAPTIVE PROTOCOL", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelMedium)
                    Text("Hunter Training", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Calibrated ability: $suggestedTier-Tier · ${p.preferredMinutes} min budget",
                        color = AriseColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    text = "26 MOVEMENTS",
                    color = AriseColors.IcyCyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clip(AriseShapes.SmallCut)
                        .background(AriseColors.Background)
                        .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }

        HolographicPanel {
            AriseSectionHeader("Training Difficulty Tier")
            Text(
                text = RpgEngine.TIER_DESCRIPTIONS[selectedTier]?.summary ?: "",
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                RpgEngine.TIERS.forEach { t ->
                    val selected = selectedTier == t
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlue else AriseColors.Background)
                            .border(
                                1.dp,
                                if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                AriseShapes.SmallCut
                            )
                            .clickable { selectedTier = t },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$t-Tier",
                            color = if (selected) AriseColors.Background else AriseColors.TextMuted,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text("Workout Category", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RpgEngine.WORKOUT_CATEGORIES.forEach { cat ->
                    val selected = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(
                                1.dp,
                                if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                AriseShapes.SmallCut
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = cat,
                            color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { discomfortToday = !discomfortToday }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Checkbox(
                    checked = discomfortToday,
                    onCheckedChange = { discomfortToday = it },
                    colors = CheckboxDefaults.colors(checkedColor = AriseColors.ElectricBlue)
                )
                Text(
                    text = "I feel soreness or joint discomfort today (automatically adapts to restorative recovery)",
                    color = AriseColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        HolographicPanel(elevated = true) {
            Text("GENERATED MISSION", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelMedium)
            Text(previewWorkout.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${previewWorkout.exercises.size} exercises · ${previewWorkout.durationMinutes} min · Warm-up & Cool-down included",
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AriseShapes.SmallCut)
                    .background(AriseColors.Background)
                    .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                    .padding(12.dp)
            ) {
                Text(previewWorkout.recoveryNote, color = AriseColors.IcyCyan, style = MaterialTheme.typography.bodySmall)
            }

            previewWorkout.exercises.forEachIndexed { idx, ex ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${idx + 1}. ${ex.name}", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Easier alt: ${ex.easierAlternative}",
                            color = AriseColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("${ex.sets} × ${ex.repsOrDuration}", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                }
                if (idx < previewWorkout.exercises.lastIndex) {
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                }
            }

            Button(
                onClick = { vm.startWorkout(previewWorkout) },
                shape = AriseShapes.SmallCut,
                colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start Training Session", fontWeight = FontWeight.SemiBold)
            }

            AriseOutlinedButton(
                text = if (aiBusy) "Consulting AI Coach..." else "Customize with AI Coach",
                onClick = { vm.requestAiWorkout(selectedCategory, selectedTier, discomfortToday) },
                enabled = !aiBusy,
                modifier = Modifier.fillMaxWidth()
            )
        }

        HolographicPanel {
            AriseSectionHeader("AI Fitness Coach")
            if (!vaultUnlocked) {
                OwnerVaultPromptBanner(
                    title = "AI Coach Requires Owner Vault Unlock",
                    message = "Adaptive deterministic workouts above work offline anytime. Unlock the AI Control Center for live AI coaching.",
                    onOpenControlCenter = { vm.navigateTo(AriseDestination.AiControl) }
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = coachQuestion,
                        onValueChange = { coachQuestion = it },
                        placeholder = { Text("Ask about form, progressions, recovery...") },
                        singleLine = true,
                        colors = ariseTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { vm.askAiCoach(coachQuestion, selectedCategory, selectedTier) },
                        enabled = !aiBusy && coachQuestion.isNotBlank(),
                        shape = AriseShapes.SmallCut,
                        colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Ask", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (!coachReply.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background)
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .padding(12.dp)
                    ) {
                        Text(coachReply, color = AriseColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (!coachError.isNullOrBlank()) {
                AriseStatusBanner(coachError, isError = true)
            }
        }

        HolographicPanel {
            AriseSectionHeader("Weekly Rotation & Recovery")
            RpgEngine.WEEKLY_TRAINING_TEMPLATE.forEach { slot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AriseShapes.SmallCut)
                        .background(AriseColors.Background)
                        .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                        .clickable { selectedCategory = slot.focus }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(slot.day, color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(42.dp))
                    Text(slot.focus, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(if (slot.isRecovery) "Recovery" else "Active", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Workout History")
            if (workouts.isEmpty()) {
                Text("No sessions logged yet. Start your first trial above.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                workouts.take(8).forEach { w ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(w.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${w.dateKey} · ${w.completedSets} sets · Fatigue ${w.fatigueRating}/10", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text("+${w.xpAwarded} XP", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                    }
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                }
            }
        }
    }
}

@Composable
fun WorkoutModeScreen(
    workout: GeneratedWorkout?,
    vm: AriseViewModel
) {
    if (workout == null) {
        HolographicPanel {
            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = AriseColors.ElectricBlue)
            Text("No Active Training Session", color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
            Text("Select a difficulty tier and category in Hunter Training.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            ArisePrimaryButton(
                text = "Go to Training",
                onClick = { vm.navigateTo(AriseDestination.Training) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    var phase by remember(workout.id) { mutableStateOf("warmup") }
    var exIndex by remember(workout.id) { mutableIntStateOf(0) }
    var setIndex by remember(workout.id) { mutableIntStateOf(1) }
    var completedSetsTotal by remember(workout.id) { mutableIntStateOf(0) }
    var useAlternative by remember(workout.id) { mutableStateOf(false) }
    var restSecondsLeft by remember(workout.id) { mutableIntStateOf(0) }
    var exerciseSecondsLeft by remember(workout.id) { mutableIntStateOf(0) }
    var fatigueRating by remember(workout.id) { mutableFloatStateOf(5f) }
    var discomfortReported by remember(workout.id) { mutableStateOf(false) }
    var awardedXp by remember(workout.id) { mutableStateOf<Int?>(null) }
    var systemMsg by remember(workout.id) { mutableStateOf("TRAINING SESSION INITIALIZED") }

    LaunchedEffect(restSecondsLeft) {
        if (restSecondsLeft > 0) {
            delay(1000L)
            restSecondsLeft = (restSecondsLeft - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(exerciseSecondsLeft) {
        if (exerciseSecondsLeft > 0) {
            delay(1000L)
            exerciseSecondsLeft = (exerciseSecondsLeft - 1).coerceAtLeast(0)
        }
    }

    val currentEx = workout.exercises.getOrNull(exIndex)
    val progressFraction = when (phase) {
        "warmup" -> 0.06f
        "cooldown", "complete" -> 1f
        else -> {
            val sets = currentEx?.sets?.coerceAtLeast(1) ?: 1
            ((exIndex + setIndex.toFloat() / sets) / workout.exercises.size.coerceAtLeast(1)).coerceIn(0.08f, 0.96f)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HolographicPanel {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(systemMsg, color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { vm.exitWorkoutMode() }) {
                    Text("Exit", color = AriseColors.TextMuted)
                }
            }
            Text(workout.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
            LinearProgressIndicator(
                progress = { progressFraction },
                color = AriseColors.ElectricBlue,
                trackColor = AriseColors.Background,
                modifier = Modifier.fillMaxWidth().height(8.dp)
            )
        }

        when (phase) {
            "warmup" -> {
                HolographicPanel(elevated = true) {
                    AriseSectionHeader("Phase 1: Joint Warm-Up")
                    workout.warmup.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AriseShapes.SmallCut)
                                .background(AriseColors.Background)
                                .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(16.dp))
                            Text(item, color = AriseColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    ArisePrimaryButton(
                        text = "Begin Main Exercises",
                        onClick = { phase = "exercise" },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            "exercise" -> if (currentEx != null) {
                HolographicPanel(elevated = true) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Exercise ${exIndex + 1} / ${workout.exercises.size}", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                        Text("Set $setIndex of ${currentEx.sets}", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelMedium)
                    }

                    Text(
                        text = if (useAlternative) currentEx.easierAlternative else currentEx.name,
                        color = AriseColors.TextPrimary,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text("Target: ${currentEx.repsOrDuration}", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.titleMedium)
                    Text(currentEx.cues, color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)

                    if (currentEx.isTimed && currentEx.durationSeconds != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AriseShapes.SmallCut)
                                .background(AriseColors.Background)
                                .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = AriseColors.ElectricBlue)
                                Column {
                                    Text("Interval Timer", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = "${if (exerciseSecondsLeft > 0) exerciseSecondsLeft else currentEx.durationSeconds}s",
                                        color = AriseColors.TextPrimary,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            }
                            AriseOutlinedButton(
                                text = if (exerciseSecondsLeft > 0) "Restart" else "Start Timer",
                                onClick = { exerciseSecondsLeft = currentEx.durationSeconds }
                            )
                        }
                    }

                    if (restSecondsLeft > 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AriseShapes.SmallCut)
                                .background(AriseColors.Background)
                                .border(1.dp, AriseColors.ElectricBlue.copy(alpha = 0.45f), AriseShapes.SmallCut)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularGauge(
                                value = restSecondsLeft,
                                max = currentEx.restSeconds,
                                centerLabel = "${restSecondsLeft}s",
                                subLabel = "Rest",
                                size = 116.dp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AriseOutlinedButton(text = "+15s", onClick = { restSecondsLeft += 15 })
                                AriseOutlinedButton(text = "Skip Rest", onClick = { restSecondsLeft = 0 })
                            }
                        }
                    }

                    Button(
                        onClick = {
                            completedSetsTotal += 1
                            if (setIndex < currentEx.sets) {
                                setIndex += 1
                                restSecondsLeft = currentEx.restSeconds
                                systemMsg = "SET LOGGED — RECOVERY TIMER ACTIVE"
                            } else if (exIndex < workout.exercises.lastIndex) {
                                exIndex += 1
                                setIndex = 1
                                useAlternative = false
                                exerciseSecondsLeft = 0
                                restSecondsLeft = currentEx.restSeconds
                                systemMsg = "EXERCISE COMPLETED"
                            } else {
                                restSecondsLeft = 0
                                phase = "cooldown"
                                systemMsg = "TRAINING OBJECTIVE ACHIEVED"
                            }
                        },
                        shape = AriseShapes.SmallCut,
                        colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                setIndex < currentEx.sets -> "Complete Set $setIndex"
                                exIndex < workout.exercises.lastIndex -> "Complete Exercise & Advance"
                                else -> "Finish Main Exercises"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    AriseOutlinedButton(
                        text = if (useAlternative) "Switch Back to Primary Movement" else "Use Easier Joint-Friendly Alternative",
                        onClick = { useAlternative = !useAlternative },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            "cooldown" -> {
                HolographicPanel(elevated = true) {
                    AriseSectionHeader("Cool-Down & Recovery Check")
                    workout.cooldown.forEach { item ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AriseShapes.SmallCut)
                                .background(AriseColors.Background)
                                .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                .padding(12.dp)
                        ) {
                            Text(item, color = AriseColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Session Fatigue Level", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                        Text("${fatigueRating.toInt()} / 10", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = fatigueRating,
                        onValueChange = { fatigueRating = it },
                        valueRange = 1f..10f,
                        steps = 8,
                        colors = SliderDefaults.colors(thumbColor = AriseColors.ElectricBlue, activeTrackColor = AriseColors.ElectricBlue)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { discomfortReported = !discomfortReported },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = discomfortReported, onCheckedChange = { discomfortReported = it })
                        Text(
                            text = "Report joint discomfort (system adapts next session to restorative recovery)",
                            color = AriseColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    ArisePrimaryButton(
                        text = "Complete Session & Claim XP",
                        onClick = {
                            vm.completeWorkoutSession(
                                workout = workout,
                                completedSets = completedSetsTotal.coerceAtLeast(1),
                                fatigueRating = fatigueRating.toInt(),
                                discomfortReported = discomfortReported
                            ) { xp ->
                                awardedXp = xp
                                systemMsg = "PLAYER PROGRESSION UPDATED"
                                phase = "complete"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            else -> {
                HolographicPanel(elevated = true) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(48.dp))
                        Text("PLAYER PROGRESSION UPDATED", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelMedium)
                        Text("Training Objective Achieved", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "+${awardedXp ?: 180} XP Earned · $completedSetsTotal Sets Logged",
                            color = AriseColors.IcyCyan,
                            style = MaterialTheme.typography.titleMedium
                        )
                        ArisePrimaryButton(
                            text = "Return to Dashboard",
                            onClick = {
                                vm.exitWorkoutMode()
                                vm.navigateTo(AriseDestination.Dashboard)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
