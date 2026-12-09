package com.arise.system.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arise.system.data.*
import com.arise.system.domain.RpgEngine
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatisticsScreen(
    profile: PlayerProfileEntity?,
    workouts: List<WorkoutLogEntity>,
    quests: List<QuestTaskEntity>,
    xpLedger: List<XpLedgerEntity>,
    achievements: List<AchievementUnlockEntity>,
    vm: AriseViewModel
) {
    val p = profile ?: PlayerProfileEntity(lastActiveDate = vm.todayKey)
    val completedQuests = quests.count { it.completed }
    val questRate = if (quests.isNotEmpty()) ((completedQuests.toFloat() / quests.size) * 100f).toInt() else 0
    val last7 = remember(xpLedger) {
        RpgEngine.lastNDates(7).map { date ->
            date.takeLast(5) to xpLedger.filter { it.dateKey == date }.sumOf { it.xp }
        }
    }
    val maxXp = remember(last7) { maxOf(200, last7.maxOfOrNull { it.second } ?: 200) }

    val radarStats = remember(workouts, quests, xpLedger, achievements) {
        val days = RpgEngine.lastNDates(30).toSet()
        val recentWorkouts = workouts.filter { it.dateKey in days }
        val workoutDays = recentWorkouts.map { it.dateKey }.distinct().size
        val sessions = recentWorkouts.size
        val sets = recentWorkouts.sumOf { it.completedSets }
        val completed = quests.count { it.completed }
        val questPct = if (quests.isEmpty()) 0f else completed.toFloat() / quests.size
        val xp = xpLedger.filter { it.dateKey in days }.sumOf { it.xp }
        val scale: (Float) -> Float = { it.coerceIn(0f, 100f) }
        listOf(
            "Sessions" to scale(sessions / 12f * 100f),
            "Training volume" to scale(sets / 120f * 100f),
            "Quest completion" to scale(questPct * 100f),
            "XP activity" to scale(xp / 500f * 100f),
            "Consistency" to scale(workoutDays / 20f * 100f),
            "Milestones" to scale(achievements.size / 12f * 100f)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Statistics", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("Computed strictly from saved progression records", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            AriseOutlinedButton(text = "Achievements", onClick = { vm.navigateTo(AriseDestination.Achievements) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            KpiStatCard("TOTAL XP", p.totalXp.toString(), AriseColors.IcyCyan, Modifier.weight(1f))
            KpiStatCard("WORKOUTS", workouts.size.toString(), AriseColors.TextPrimary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            KpiStatCard("QUEST RATE", "$questRate%", AriseColors.ElectricBlue, Modifier.weight(1f))
            KpiStatCard("MILESTONES", "${achievements.size} / ${RpgEngine.ACHIEVEMENT_CATALOG.size}", AriseColors.Violet, Modifier.weight(1f))
        }

        HolographicPanel {
            AriseSectionHeader("Hunter Attribute Radar")
            Text("Activity index · 30-day training/XP, current quest rate & lifetime milestones", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            RadarStatsChart(values = radarStats)
        }

        HolographicPanel {
            AriseSectionHeader("7-Day XP Activity")
            Row(
                modifier = Modifier.fillMaxWidth().height(136.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                last7.forEach { (dayLbl, xp) ->
                    val frac = (xp.toFloat() / maxXp.toFloat()).coerceIn(0.05f, 1f)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(if (xp > 0) "$xp" else "", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(AriseShapes.SmallCut)
                                .background(AriseColors.Background)
                                .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .background(AriseColors.ElectricBlue)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(dayLbl, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("XP History Ledger")
            if (xpLedger.isEmpty()) {
                Text("Complete quests, workouts, or hydration targets to build history.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                xpLedger.take(18).forEach { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${ev.dateKey} · ${ev.source}", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text("+${ev.xp} XP", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                    }
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                }
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    HolographicPanel(modifier = modifier, padding = 14.dp) {
        Text(label, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = accent, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun AchievementsScreen(
    achievements: List<AchievementUnlockEntity>
) {
    val unlockedMap = remember(achievements) { achievements.associateBy { it.badgeKey } }
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text("Achievements", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${achievements.size} of ${RpgEngine.ACHIEVEMENT_CATALOG.size} milestones unlocked",
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }

        RpgEngine.ACHIEVEMENT_CATALOG.forEach { def ->
            val unlocked = unlockedMap[def.badgeKey]
            HolographicPanel(
                elevated = unlocked != null,
                accentColor = if (unlocked != null) AriseColors.Violet else AriseColors.ElectricBlue
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = if (unlocked != null) AriseColors.Violet else AriseColors.TextMuted
                        )
                        Text(def.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                    Text("+${def.xpBonus} XP", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                }
                Text(def.description, color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = if (unlocked != null) "UNLOCKED · ${dateFmt.format(Date(unlocked.createdAtMs))}" else "LOCKED",
                    color = if (unlocked != null) AriseColors.ElectricBlue else AriseColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: PlayerProfileEntity?,
    prefs: ArisePrefsState,
    vm: AriseViewModel
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val p = profile ?: PlayerProfileEntity(lastActiveDate = vm.todayKey)

    var callsign by remember(p.callsign) { mutableStateOf(p.callsign) }
    var ageGroup by remember(p.ageGroup) { mutableStateOf(p.ageGroup) }
    var preferredMinutes by remember(p.preferredMinutes) { mutableIntStateOf(p.preferredMinutes) }
    var equipment by remember(p.equipmentCsv) {
        mutableStateOf(p.equipmentCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Bodyweight Only") })
    }
    var discomfortNotes by remember(p.discomfortNotes) { mutableStateOf(p.discomfortNotes) }
    var backendUrl by remember(prefs.apiBaseUrl) { mutableStateOf(prefs.apiBaseUrl) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.updateNotificationPrefs(true, prefs.hydrationIntervalMin, prefs.workoutReminderHour)
            feedback = "System notifications enabled."
        } else {
            feedback = "Notification permission denied on device."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text("Settings", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
            Text("Calibration, WorkManager alerts, HTTPS server & data backup", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        }

        if (!feedback.isNullOrBlank()) {
            AriseStatusBanner(feedback!!)
        }

        HolographicPanel(elevated = true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = AriseColors.ElectricBlue)
                    Column {
                        Text("AI Control Center", color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                        Text("Manage Gemini, Claude & OpenAI vault keys", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                AriseOutlinedButton(text = "Open Vault", onClick = { vm.navigateTo(AriseDestination.AiControl) })
            }

            HorizontalDivider(color = AriseColors.BorderSubtle)

            Text("Backend Server URL (HTTPS Only)", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = backendUrl,
                    onValueChange = { backendUrl = it },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        vm.updateBackendUrl(backendUrl)
                        feedback = if (backendUrl.trim().startsWith("https://")) "HTTPS server URL saved." else "URL must start with https://"
                    },
                    shape = AriseShapes.SmallCut,
                    colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlueDim, contentColor = AriseColors.IcyCyan),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Save")
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Player Calibration")
            OutlinedTextField(
                value = callsign,
                onValueChange = { callsign = it },
                label = { Text("Callsign") },
                singleLine = true,
                colors = ariseTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Age Bracket", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("teen" to "Under 20", "adult" to "20 – 44", "masters" to "45+").forEach { (id, lbl) ->
                    val selected = ageGroup == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { ageGroup = id },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Session Length", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(15, 25, 40, 60).forEach { m ->
                    val selected = preferredMinutes == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { preferredMinutes = m },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${m}m", color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Available Equipment", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RpgEngine.EQUIPMENT_OPTIONS.forEach { item ->
                    val selected = equipment.contains(item)
                    Box(
                        modifier = Modifier
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable {
                                equipment = if (selected) {
                                    if (equipment.size > 1) equipment - item else equipment
                                } else {
                                    equipment + item
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(if (selected) "✓ $item" else item, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            OutlinedTextField(
                value = discomfortNotes,
                onValueChange = { discomfortNotes = it },
                label = { Text("Joint Sensitivity Notes") },
                singleLine = true,
                colors = ariseTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            ArisePrimaryButton(
                text = "Save Calibration",
                onClick = {
                    vm.updateProfileSettings(callsign, ageGroup, preferredMinutes, equipment, discomfortNotes)
                    feedback = "Profile calibration updated."
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        HolographicPanel {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = AriseColors.ElectricBlue)
                    Text("WorkManager Reminders", color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                }
                AriseOutlinedButton(
                    text = if (prefs.notificationsEnabled) "Active" else "Enable",
                    onClick = {
                        if (!prefs.notificationsEnabled) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                vm.updateNotificationPrefs(true, prefs.hydrationIntervalMin, prefs.workoutReminderHour)
                                feedback = "System reminders scheduled."
                            }
                        } else {
                            vm.updateNotificationPrefs(false, prefs.hydrationIntervalMin, prefs.workoutReminderHour)
                            feedback = "System reminders canceled."
                        }
                    }
                )
            }

            Text("Hydration Interval", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(60 to "60m", 90 to "90m", 120 to "2h", 0 to "Off").forEach { (mins, lbl) ->
                    val selected = prefs.hydrationIntervalMin == mins
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable {
                                vm.updateNotificationPrefs(prefs.notificationsEnabled, mins, prefs.workoutReminderHour)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Daily Workout Reminder", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(7 to "07:00", 12 to "12:00", 18 to "18:00", 20 to "20:00").forEach { (hr, lbl) ->
                    val selected = prefs.workoutReminderHour == hr
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable {
                                vm.updateNotificationPrefs(prefs.notificationsEnabled, prefs.hydrationIntervalMin, hr)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AriseOutlinedButton(
                text = "Export JSON",
                onClick = {
                    val json = vm.exportBackupJson()
                    clipboard.setText(AnnotatedString(json))
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    ctx.startActivity(Intent.createChooser(shareIntent, "Export ARISE Backup"))
                    feedback = "Backup JSON copied and opened in share sheet."
                },
                modifier = Modifier.weight(1f)
            )
            AriseOutlinedButton(
                text = "Reset Local Data",
                onClick = { confirmReset = true },
                accentColor = AriseColors.Danger,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = AriseColors.SurfaceSolid,
            shape = AriseShapes.PanelCut,
            title = { Text("Reset Local Room Database?", color = AriseColors.TextPrimary) },
            text = { Text("All local workouts, quests, meals, hydration logs, and XP history on this device will be cleared.", color = AriseColors.TextMuted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    vm.resetAllLocalData()
                }) {
                    Text("Reset", color = AriseColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel", color = AriseColors.TextMuted)
                }
            }
        )
    }
}
