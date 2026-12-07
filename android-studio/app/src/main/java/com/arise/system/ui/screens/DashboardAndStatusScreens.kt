package com.arise.system.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arise.system.data.*
import com.arise.system.domain.RpgEngine
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.*

@Composable
fun DashboardScreen(
    profile: PlayerProfileEntity?,
    workouts: List<WorkoutLogEntity>,
    quests: List<QuestTaskEntity>,
    hydration: List<HydrationLogEntity>,
    meals: List<SavedMealEntity>,
    achievements: List<AchievementUnlockEntity>,
    vm: AriseViewModel
) {
    val p = profile ?: PlayerProfileEntity(lastActiveDate = vm.todayKey)
    val today = vm.todayKey
    val levelInfo = RpgEngine.computeLevel(p.totalXp)

    val dailyQuests = quests.filter { it.kind == "daily_quest" && it.dueDate == today }
    val completedDaily = dailyQuests.count { it.completed }
    val todayWater = hydration.filter { it.dateKey == today }.sumOf { it.amountMl }
    val hydrationPct = ((todayWater.toFloat() / p.hydrationTargetMl.coerceAtLeast(1000).toFloat()) * 100f).toInt().coerceIn(0, 100)
    val todayWorkouts = workouts.count { it.dateKey == today }
    val todayMeals = meals.count { it.dateKey == today }

    val tasks = quests.filter { it.kind == "task" }
    val completedTasks = tasks.count { it.completed }
    val productivityPct = when {
        tasks.isNotEmpty() -> ((completedTasks.toFloat() / tasks.size) * 100f).toInt()
        dailyQuests.isNotEmpty() -> ((completedDaily.toFloat() / dailyQuests.size) * 100f).toInt()
        else -> 0
    }

    val weekWindowStart = System.currentTimeMillis() - 7L * 24L * 3600L * 1000L
    val weekDaysDone = workouts.filter { it.createdAtMs >= weekWindowStart }.map { it.dateKey }.distinct().size.coerceIn(0, 7)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HolographicPanel(elevated = true) {
            AriseSectionHeader(
                title = "Player Status",
                trailing = "FULL STATUS →",
                onTrailingClick = { vm.navigateTo(AriseDestination.PlayerStatus) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    RankCrest(rank = p.rank, size = 68.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${p.callsign} · ${p.rank}-RANK",
                            color = AriseColors.IcyCyan,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Level ${levelInfo.level}",
                            color = AriseColors.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(18.dp))
                        Text("${p.streakDays} DAYS", color = AriseColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("ACTIVE STREAK", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }

            XpProgressBar(
                xpInLevel = levelInfo.xpInLevel,
                xpNeeded = levelInfo.xpNeeded,
                progressFraction = levelInfo.progressFraction
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMiniTile("FITNESS", if (todayWorkouts > 0) "DONE" else "READY", AriseColors.IcyCyan, Modifier.weight(1f)) {
                    vm.navigateTo(AriseDestination.Training)
                }
                KpiMiniTile("NUTRITION", if (todayMeals > 0) "$todayMeals LOG" else "PLAN", AriseColors.TextPrimary, Modifier.weight(1f)) {
                    vm.navigateTo(AriseDestination.Nutrition)
                }
                KpiMiniTile("HYDRATION", "$hydrationPct%", AriseColors.ElectricBlue, Modifier.weight(1f)) {
                    vm.navigateTo(AriseDestination.Hydration)
                }
                KpiMiniTile("TASKS", "$productivityPct%", AriseColors.TextPrimary, Modifier.weight(1f)) {
                    vm.navigateTo(AriseDestination.Tasks)
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader(
                title = "Daily Quests",
                trailing = "$completedDaily / ${dailyQuests.size} · ALL",
                onTrailingClick = { vm.navigateTo(AriseDestination.Quests) }
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dailyQuests.take(5).forEach { q ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background.copy(alpha = 0.7f))
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { vm.toggleQuestCompletion(q) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (q.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = "Toggle Quest",
                                tint = if (q.completed) AriseColors.ElectricBlue else AriseColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = q.title,
                                color = if (q.completed) AriseColors.TextMuted else AriseColors.TextPrimary,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = if (q.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "+${q.xpReward} XP",
                            color = AriseColors.IcyCyan,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Training Progress", trailing = "$weekDaysDone / 7 DAYS")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(7) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (idx < weekDaysDone) AriseColors.ElectricBlue else AriseColors.Background)
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                    )
                }
            }
            ArisePrimaryButton(
                text = "Start Hunter Training",
                onClick = { vm.navigateTo(AriseDestination.Training) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModuleShortcutTile("Train", Icons.Default.FitnessCenter, Modifier.weight(1f)) { vm.navigateTo(AriseDestination.Training) }
            ModuleShortcutTile("Meals", Icons.Default.Restaurant, Modifier.weight(1f)) { vm.navigateTo(AriseDestination.MealGenerator) }
            ModuleShortcutTile("Water", Icons.Default.WaterDrop, Modifier.weight(1f)) { vm.navigateTo(AriseDestination.Hydration) }
            ModuleShortcutTile("AI Chat", Icons.Default.AutoAwesome, Modifier.weight(1f)) { vm.navigateTo(AriseDestination.Assistant) }
            ModuleShortcutTile("Vault", Icons.Default.Security, Modifier.weight(1f)) { vm.navigateTo(AriseDestination.AiControl) }
        }

        HolographicPanel(accentColor = AriseColors.Violet) {
            AriseSectionHeader(
                title = "Achievements",
                trailing = "${achievements.size} / ${RpgEngine.ACHIEVEMENT_CATALOG.size} →",
                onTrailingClick = { vm.navigateTo(AriseDestination.Achievements) }
            )
            if (achievements.isEmpty()) {
                Text(
                    text = "Complete a training session, reach hydration targets, or clear quests to unlock milestones.",
                    color = AriseColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                achievements.take(2).forEach { ach ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background)
                            .border(1.dp, AriseColors.Violet.copy(alpha = 0.45f), AriseShapes.SmallCut)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = AriseColors.Violet)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ach.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(ach.description, color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(AriseShapes.SmallCut)
            .background(AriseColors.Background.copy(alpha = 0.85f))
            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text(value, color = valueColor, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun ModuleShortcutTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(70.dp)
            .clip(AriseShapes.SmallCut)
            .background(AriseColors.Surface)
            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
            .clickable { onClick() }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = AriseColors.ElectricBlue, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = AriseColors.TextPrimary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
fun PlayerStatusScreen(
    profile: PlayerProfileEntity?,
    workouts: List<WorkoutLogEntity>,
    quests: List<QuestTaskEntity>,
    hydration: List<HydrationLogEntity>,
    xpLedger: List<XpLedgerEntity>,
    vm: AriseViewModel
) {
    val p = profile ?: PlayerProfileEntity(lastActiveDate = vm.todayKey)
    val levelInfo = RpgEngine.computeLevel(p.totalXp)
    val attrs = RpgEngine.deriveHunterAttributes(workouts, quests, hydration, p, vm.todayKey)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HolographicPanel(elevated = true) {
            AriseSectionHeader("Hunter Designation", trailing = "${p.experienceTier}-TIER TRAINING")
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RankCrest(rank = p.rank, size = 82.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text("${p.rank}-Rank Hunter", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                    Text(RpgEngine.getNextRankHint(p.rank), color = AriseColors.IcyCyan, style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatCell("TOTAL XP", p.totalXp.toString(), Modifier.weight(1f))
                StatCell("LEVEL", levelInfo.level.toString(), Modifier.weight(1f))
                StatCell("WORKOUTS", workouts.size.toString(), Modifier.weight(1f))
            }

            XpProgressBar(
                xpInLevel = levelInfo.xpInLevel,
                xpNeeded = levelInfo.xpNeeded,
                progressFraction = levelInfo.progressFraction,
                label = "NEXT LEVEL PROGRESS"
            )
        }

        HolographicPanel {
            AriseSectionHeader("Attribute Overview")
            Text(
                text = "Derived dynamically from your logged workouts, mobility, hydration, and quest records.",
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            listOf(
                "Strength" to attrs.strength,
                "Endurance" to attrs.endurance,
                "Focus" to attrs.focus,
                "Agility" to attrs.agility
            ).forEach { (label, value) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("$value%", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background)
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                                .background(AriseColors.ElectricBlue)
                        )
                    }
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader(
                title = "Recent XP Ledger",
                trailing = "ANALYTICS →",
                onTrailingClick = { vm.navigateTo(AriseDestination.Statistics) }
            )
            if (xpLedger.isEmpty()) {
                Text("No XP events logged yet.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                xpLedger.take(8).forEach { ev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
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
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(AriseShapes.SmallCut)
            .background(AriseColors.Background)
            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = AriseColors.IcyCyan, style = MaterialTheme.typography.titleLarge)
    }
}
