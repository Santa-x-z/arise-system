package com.arise.system.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.arise.system.data.QuestTaskEntity
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.*

@Composable
fun QuestsScreen(
    quests: List<QuestTaskEntity>,
    vm: AriseViewModel
) {
    var title by remember { mutableStateOf("") }
    var xpReward by remember { mutableIntStateOf(100) }

    val dailyQuests = quests.filter { it.kind == "daily_quest" }
    val completedCount = dailyQuests.count { it.completed }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Daily Quests", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("$completedCount / ${dailyQuests.size} Cleared", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
            }
            AriseOutlinedButton(text = "Task Manager", onClick = { vm.navigateTo(AriseDestination.Tasks) })
        }

        HolographicPanel(elevated = true) {
            dailyQuests.forEach { q ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AriseShapes.SmallCut)
                        .background(AriseColors.Background)
                        .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                        .clickable { vm.toggleQuestCompletion(q) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (q.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "Toggle quest",
                            tint = if (q.completed) AriseColors.ElectricBlue else AriseColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = q.title,
                                color = if (q.completed) AriseColors.TextMuted else AriseColors.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (q.completed) TextDecoration.LineThrough else TextDecoration.None
                                )
                            )
                            if (q.description.isNotBlank()) {
                                Text(q.description, color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("+${q.xpReward} XP", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
                        if (!q.id.startsWith("dq_")) {
                            IconButton(onClick = { vm.deleteQuestOrTask(q.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete custom quest", tint = AriseColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Create Custom Quest")
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Quest title (e.g., Read 20 pages without distractions)") },
                singleLine = true,
                colors = ariseTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(50 to "+50 XP", 100 to "+100 XP", 150 to "+150 XP").forEach { (xp, lbl) ->
                    val selected = xpReward == xp
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { xpReward = xp },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        vm.createQuestOrTask(
                            title = title,
                            description = "Custom player quest objective",
                            kind = "daily_quest",
                            category = "Personal",
                            priority = "medium",
                            dueDate = vm.todayKey,
                            recurring = "none",
                            xpReward = xpReward
                        )
                        title = ""
                    }
                },
                enabled = title.isNotBlank(),
                shape = AriseShapes.SmallCut,
                colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Quest", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun TasksScreen(
    quests: List<QuestTaskEntity>,
    vm: AriseViewModel
) {
    var viewMode by remember { mutableStateOf("active") }
    var editing by remember { mutableStateOf<QuestTaskEntity?>(null) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Study") }
    var priority by remember { mutableStateOf("medium") }
    var dueDate by remember { mutableStateOf(vm.todayKey) }
    var recurring by remember { mutableStateOf("none") }

    val tasks = quests.filter { it.kind == "task" }
    val visible = tasks.filter { t ->
        when (viewMode) {
            "completed" -> t.completed
            "weekly" -> !t.completed && (t.recurring == "weekly" || t.dueDate >= vm.todayKey)
            else -> !t.completed
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Task Manager", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("Prioritized tasks, recurring habits & XP", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            AriseOutlinedButton(text = "Daily Quests", onClick = { vm.navigateTo(AriseDestination.Quests) })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AriseShapes.SmallCut)
                .background(AriseColors.SurfaceSolid)
                .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("active" to "Daily Active", "weekly" to "Weekly View", "completed" to "Completed").forEach { (id, lbl) ->
                val selected = viewMode == id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(AriseShapes.SmallCut)
                        .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.SurfaceSolid)
                        .clickable { viewMode = id },
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader(if (editing != null) "Edit Task" else "New Task")
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Task title...") },
                singleLine = true,
                colors = ariseTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Category", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Study", "Workspace", "Health", "Training", "Personal").forEach { cat ->
                    val selected = category == cat
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { category = cat }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(cat.take(6), color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Priority", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("low", "medium", "high", "critical").forEach { p ->
                    val selected = priority == p
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { priority = p }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(p.uppercase(), color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due (YYYY-MM-DD)") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("none" to "One-time", "daily" to "Daily", "weekly" to "Weekly").forEach { (rId, rLbl) ->
                    val selected = recurring == rId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { recurring = rId }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(rLbl, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ArisePrimaryButton(
                    text = if (editing != null) "Update Task" else "Create Task",
                    onClick = {
                        if (title.isNotBlank()) {
                            val current = editing
                            if (current != null) {
                                vm.updateQuestOrTask(
                                    current.copy(
                                        title = title.trim(),
                                        category = category,
                                        priority = priority,
                                        dueDate = dueDate,
                                        recurring = recurring
                                    )
                                )
                                editing = null
                            } else {
                                val xp = when (priority) {
                                    "critical" -> 140
                                    "high" -> 110
                                    "medium" -> 80
                                    else -> 50
                                }
                                vm.createQuestOrTask(
                                    title = title,
                                    description = "",
                                    kind = "task",
                                    category = category,
                                    priority = priority,
                                    dueDate = dueDate,
                                    recurring = recurring,
                                    xpReward = xp
                                )
                            }
                            title = ""
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f)
                )
                if (editing != null) {
                    AriseOutlinedButton(
                        text = "Cancel",
                        onClick = {
                            editing = null
                            title = ""
                        }
                    )
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Tasks (${visible.size})")
            if (visible.isEmpty()) {
                Text("No tasks in this view.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                visible.forEach { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).clickable { vm.toggleQuestCompletion(t) },
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (t.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = "Toggle task",
                                tint = if (t.completed) AriseColors.ElectricBlue else AriseColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = t.title,
                                    color = if (t.completed) AriseColors.TextMuted else AriseColors.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (t.completed) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                                Text(
                                    text = "${t.category} · ${t.priority} · ${t.dueDate}${if (t.recurring != "none") " · ${t.recurring}" else ""}",
                                    color = AriseColors.TextMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("+${t.xpReward}", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
                            if (!t.completed) {
                                IconButton(onClick = {
                                    editing = t
                                    title = t.title
                                    category = t.category
                                    priority = t.priority
                                    dueDate = t.dueDate
                                    recurring = t.recurring
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit task", tint = AriseColors.TextMuted)
                                }
                            }
                            IconButton(onClick = { vm.deleteQuestOrTask(t.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = AriseColors.TextMuted)
                            }
                        }
                    }
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                }
            }
        }
    }
}
