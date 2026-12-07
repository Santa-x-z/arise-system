package com.arise.system.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.system.data.PlayerProfileEntity
import com.arise.system.domain.RpgEngine
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.AriseBackgroundCanvas
import com.arise.system.ui.components.AriseOutlinedButton
import com.arise.system.ui.components.ArisePrimaryButton
import com.arise.system.ui.components.AriseSectionHeader
import com.arise.system.ui.components.HolographicPanel
import com.arise.system.ui.components.ariseTextFieldColors

@Composable
fun SplashScreen(
    profile: PlayerProfileEntity?,
    onEnter: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AriseBackgroundCanvas()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(AriseShapes.PanelCut)
                        .background(AriseColors.SurfaceSolid)
                        .border(1.5.dp, AriseColors.ElectricBlue.copy(alpha = 0.65f), AriseShapes.PanelCut),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(66.dp)) {
                        val w = size.width
                        val h = size.height
                        val outer = Path().apply {
                            moveTo(w * 0.5f, h * 0.08f)
                            lineTo(w * 0.90f, h * 0.80f)
                            lineTo(w * 0.70f, h * 0.80f)
                            lineTo(w * 0.5f, h * 0.40f)
                            lineTo(w * 0.30f, h * 0.80f)
                            lineTo(w * 0.10f, h * 0.80f)
                            close()
                        }
                        drawPath(outer, color = Color(0x2842BFFF))
                        drawPath(outer, color = AriseColors.ElectricBlue, style = Stroke(width = 2.5.dp.toPx()))
                        val inner = Path().apply {
                            moveTo(w * 0.5f, h * 0.54f)
                            lineTo(w * 0.64f, h * 0.80f)
                            lineTo(w * 0.36f, h * 0.80f)
                            close()
                        }
                        drawPath(inner, color = AriseColors.IcyCyan)
                        drawLine(
                            color = AriseColors.Violet,
                            start = Offset(w * 0.18f, h * 0.92f),
                            end = Offset(w * 0.82f, h * 0.92f),
                            strokeWidth = 2.2.dp.toPx()
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SYSTEM INITIALIZED",
                        color = AriseColors.ElectricBlue,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 3.sp
                    )
                    Text(
                        text = "ARISE",
                        color = AriseColors.TextPrimary,
                        style = MaterialTheme.typography.displayLarge,
                        letterSpacing = 6.sp
                    )
                    Text(
                        text = "AWAKEN · EVOLVE · TRANSCEND",
                        color = AriseColors.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 2.4.sp
                    )
                }

                HolographicPanel(elevated = true) {
                    Text(
                        text = "Welcome, Player.",
                        color = AriseColors.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Your journey begins now.",
                        color = AriseColors.TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            ArisePrimaryButton(
                text = if (profile?.onboardingComplete == true) "Enter Player System" else "Begin Player Calibration",
                onClick = onEnter,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    profile: PlayerProfileEntity?,
    vm: AriseViewModel
) {
    var step by remember { mutableIntStateOf(0) }
    var callsign by remember { mutableStateOf(if (profile?.callsign == "Hunter") "" else profile?.callsign ?: "") }
    var ageGroup by remember { mutableStateOf(profile?.ageGroup ?: "adult") }
    var experienceTier by remember { mutableStateOf(profile?.experienceTier ?: "E") }
    var fitnessGoal by remember { mutableStateOf(profile?.fitnessGoal ?: "Balanced Strength & Conditioning") }
    var equipment by remember {
        mutableStateOf(
            profile?.equipmentCsv?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?: listOf("Bodyweight Only")
        )
    }
    var preferredMinutes by remember { mutableIntStateOf(profile?.preferredMinutes ?: 25) }
    var discomfortNotes by remember { mutableStateOf(profile?.discomfortNotes ?: "") }

    val recommendedHydration = RpgEngine.calculateRecommendedHydrationMl(ageGroup, preferredMinutes)

    Box(modifier = Modifier.fillMaxSize()) {
        AriseBackgroundCanvas()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CALIBRATION ${step + 1} / 3",
                            color = AriseColors.ElectricBlue,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Player Awakening",
                            color = AriseColors.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                    if (profile?.onboardingComplete == true) {
                        TextButton(onClick = { vm.navigateTo(AriseDestination.Dashboard) }) {
                            Text("Skip", color = AriseColors.TextMuted)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .background(if (idx <= step) AriseColors.ElectricBlue else AriseColors.SurfaceSolid)
                        )
                    }
                }

                when (step) {
                    0 -> {
                        HolographicPanel {
                            AriseSectionHeader("Identity & Recovery")
                            OutlinedTextField(
                                value = callsign,
                                onValueChange = { if (it.length <= 40) callsign = it },
                                label = { Text("Player Callsign") },
                                placeholder = { Text("Enter your name or callsign") },
                                singleLine = true,
                                colors = ariseTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("Age Bracket (Recovery Calibration)", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    "teen" to "Under 20",
                                    "adult" to "20 – 44",
                                    "masters" to "45+"
                                ).forEach { (id, label) ->
                                    val selected = ageGroup == id
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(AriseShapes.SmallCut)
                                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                            .border(
                                                1.dp,
                                                if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                                AriseShapes.SmallCut
                                            )
                                            .clickable { ageGroup = id },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Text("Primary Training Focus", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                            listOf(
                                "Balanced Strength & Conditioning",
                                "Bodyweight Muscle & Skill",
                                "Cardio Endurance & Stamina",
                                "Mobility, Posture & Recovery"
                            ).forEach { goal ->
                                val selected = fitnessGoal == goal
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AriseShapes.SmallCut)
                                        .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                        .border(
                                            1.dp,
                                            if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                            AriseShapes.SmallCut
                                        )
                                        .clickable { fitnessGoal = goal }
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(goal, color = if (selected) AriseColors.TextPrimary else AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                                    if (selected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        HolographicPanel {
                            AriseSectionHeader("Training Ability Tier")
                            Text(
                                text = "Workout intensity calibrates strictly to your physical ability rather than Hunter Rank.",
                                color = AriseColors.TextMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                            RpgEngine.TIERS.forEach { tier ->
                                val desc = RpgEngine.TIER_DESCRIPTIONS[tier]!!
                                val selected = experienceTier == tier
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AriseShapes.SmallCut)
                                        .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                        .border(
                                            1.dp,
                                            if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                            AriseShapes.SmallCut
                                        )
                                        .clickable { experienceTier = tier }
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(desc.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(desc.summary, color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    else -> {
                        HolographicPanel {
                            AriseSectionHeader("Equipment & Session Budget")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RpgEngine.EQUIPMENT_OPTIONS.forEach { item ->
                                    val selected = equipment.contains(item)
                                    Box(
                                        modifier = Modifier
                                            .clip(AriseShapes.SmallCut)
                                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                            .border(
                                                1.dp,
                                                if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                                AriseShapes.SmallCut
                                            )
                                            .clickable {
                                                equipment = if (selected) {
                                                    if (equipment.size > 1) equipment - item else equipment
                                                } else {
                                                    equipment + item
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = if (selected) "✓ $item" else item,
                                            color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            Text("Preferred Session Duration", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(15, 25, 40, 60).forEach { min ->
                                    val selected = preferredMinutes == min
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(AriseShapes.SmallCut)
                                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                            .border(
                                                1.dp,
                                                if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle,
                                                AriseShapes.SmallCut
                                            )
                                            .clickable { preferredMinutes = min },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${min}m",
                                            color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = discomfortNotes,
                                onValueChange = { if (it.length <= 250) discomfortNotes = it },
                                label = { Text("Joint Sensitivity Notes (Optional)") },
                                placeholder = { Text("e.g., sensitive left knee, avoid deep plyometrics") },
                                singleLine = true,
                                colors = ariseTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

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
                                Text("Calibrated Hydration Target", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "$recommendedHydration ml / day",
                                    color = AriseColors.IcyCyan,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (step > 0) {
                    AriseOutlinedButton(
                        text = "Back",
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(0.35f)
                    )
                }
                if (step < 2) {
                    ArisePrimaryButton(
                        text = "Continue",
                        onClick = { step += 1 },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    ArisePrimaryButton(
                        text = "Initialize System (+100 XP)",
                        onClick = {
                            vm.completeOnboarding(
                                callsign = callsign,
                                ageGroup = ageGroup,
                                experienceTier = experienceTier,
                                fitnessGoal = fitnessGoal,
                                equipment = equipment,
                                preferredMinutes = preferredMinutes,
                                discomfortNotes = discomfortNotes
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
