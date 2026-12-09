package com.arise.system.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arise.system.data.ArisePrefsState
import com.arise.system.data.HydrationLogEntity
import com.arise.system.data.PlayerProfileEntity
import com.arise.system.data.SavedMealEntity
import com.arise.system.domain.RpgEngine
import com.arise.system.network.GeneratedMealRecipe
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NutritionScreen(
    meals: List<SavedMealEntity>,
    vm: AriseViewModel
) {
    var filterFav by remember { mutableStateOf(false) }
    var showQuickLog by remember { mutableStateOf(false) }
    var mealTitle by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf("Lunch") }
    var dietType by remember { mutableStateOf("Balanced") }
    var notes by remember { mutableStateOf("") }

    val filtered = if (filterFav) meals.filter { it.favorite } else meals

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Nutrition", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("Balanced recovery fueling & saved recipes", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { vm.navigateTo(AriseDestination.MealGenerator) },
                shape = AriseShapes.SmallCut,
                colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI Meals", fontWeight = FontWeight.SemiBold)
            }
        }

        HolographicPanel {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Daily Fueling Standard", color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                AriseOutlinedButton(
                    text = if (showQuickLog) "Close" else "+ Log Meal",
                    onClick = { showQuickLog = !showQuickLog }
                )
            }
            Text(
                text = "Prioritize whole-food meals balancing lean protein, complex carbs, vegetables, and hydration. ARISE avoids crash diets or extreme deficits.",
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )

            if (showQuickLog) {
                HorizontalDivider(color = AriseColors.BorderSubtle)
                OutlinedTextField(
                    value = mealTitle,
                    onValueChange = { mealTitle = it },
                    label = { Text("Meal Name") },
                    placeholder = { Text("e.g., Grilled Tofu & Quinoa Bowl") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Breakfast", "Lunch", "Dinner", "Snack").forEach { type ->
                        val selected = mealType == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(AriseShapes.SmallCut)
                                .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                .clickable { mealType = type }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(type, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Balanced", "Vegetarian", "Non-Veg", "Vegan").forEach { d ->
                        val selected = dietType == d
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(AriseShapes.SmallCut)
                                .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                .clickable { dietType = d }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(d, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Nutrition Notes (Optional)") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                ArisePrimaryButton(
                    text = "Save Logged Meal (+50 XP)",
                    onClick = {
                        if (mealTitle.isNotBlank()) {
                            vm.saveMealRecipe(
                                title = mealTitle,
                                mealType = mealType,
                                dietType = dietType,
                                prepMinutes = 20,
                                nutritionSummary = notes.ifBlank { "Balanced protein, complex carbs, and vegetables" },
                                ingredientsUsed = emptyList(),
                                steps = emptyList(),
                                favorite = false
                            )
                            mealTitle = ""
                            notes = ""
                            showQuickLog = false
                        }
                    },
                    enabled = mealTitle.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        HolographicPanel {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Saved Recipes", color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !filterFav,
                        onClick = { filterFav = false },
                        label = { Text("All (${meals.size})") }
                    )
                    FilterChip(
                        selected = filterFav,
                        onClick = { filterFav = true },
                        label = { Text("Favorites") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Text("No saved meals yet. Log a meal above or use AI Meal Generator.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                filtered.forEach { meal ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background)
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(meal.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                                Text("${meal.mealType} · ${meal.dietType} · ${meal.prepMinutes}m · ${meal.dateKey}", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                            Row {
                                IconButton(onClick = { vm.toggleMealFavorite(meal) }) {
                                    Icon(
                                        imageVector = if (meal.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (meal.favorite) AriseColors.ElectricBlue else AriseColors.TextMuted
                                    )
                                }
                                IconButton(onClick = { vm.deleteMeal(meal.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AriseColors.TextMuted)
                                }
                            }
                        }
                        if (meal.nutritionSummary.isNotBlank()) {
                            Text(meal.nutritionSummary, color = AriseColors.IcyCyan, style = MaterialTheme.typography.bodySmall)
                        }
                        val stepLines = meal.stepsDelimited.split("\n").filter { it.isNotBlank() }
                        if (stepLines.isNotEmpty()) {
                            stepLines.take(4).forEachIndexed { idx, s ->
                                Text("${idx + 1}. $s", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealGeneratorScreen(
    vaultUnlocked: Boolean,
    aiBusy: Boolean,
    generatedMeals: List<GeneratedMealRecipe>,
    mealError: String?,
    vm: AriseViewModel
) {
    var ingredientInput by remember { mutableStateOf("") }
    var ingredients by remember { mutableStateOf(listOf("Eggs", "Spinach", "Oats")) }
    var diet by remember { mutableStateOf("Balanced") }
    var mealType by remember { mutableStateOf("Lunch") }
    var allergies by remember { mutableStateOf("") }
    var maxMinutes by remember { mutableFloatStateOf(25f) }
    var savedNotice by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("AI Meal Generator", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("Prioritizes ingredients you already have", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            AriseOutlinedButton(text = "Saved Meals", onClick = { vm.navigateTo(AriseDestination.Nutrition) })
        }

        if (!vaultUnlocked) {
            OwnerVaultPromptBanner(
                title = "Unlock AI Vault for Live Meal Generation",
                message = "Meal generation routes securely through your authenticated backend Gemini, Claude, or OpenAI provider.",
                onOpenControlCenter = { vm.navigateTo(AriseDestination.AiControl) }
            )
        }

        HolographicPanel {
            AriseSectionHeader("Available Ingredients")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = ingredientInput,
                    onValueChange = { ingredientInput = it },
                    placeholder = { Text("Add ingredient (e.g., Chicken, Chickpeas)") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val clean = ingredientInput.trim()
                        if (clean.isNotEmpty() && !ingredients.contains(clean)) {
                            ingredients = ingredients + clean
                            ingredientInput = ""
                        }
                    },
                    shape = AriseShapes.SmallCut,
                    colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlueDim, contentColor = AriseColors.IcyCyan),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Add")
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ingredients.forEach { item ->
                    Box(
                        modifier = Modifier
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background)
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { ingredients = ingredients - item }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("$item  ×", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Text("Dietary Preference", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Balanced", "Vegetarian", "Non-Vegetarian", "Vegan").forEach { d ->
                    val selected = diet == d
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { diet = d }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(d.take(10), color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Meal Type", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Breakfast", "Lunch", "Dinner", "Snack").forEach { m ->
                    val selected = mealType == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AriseShapes.SmallCut)
                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .clickable { mealType = m }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(m, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            OutlinedTextField(
                value = allergies,
                onValueChange = { allergies = it },
                label = { Text("Allergies or Exclusions (Optional)") },
                placeholder = { Text("e.g., peanuts, shellfish, lactose") },
                singleLine = true,
                colors = ariseTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Max Cooking Time", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                Text("${maxMinutes.toInt()} min", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = maxMinutes,
                onValueChange = { maxMinutes = it },
                valueRange = 10f..60f,
                steps = 9,
                colors = SliderDefaults.colors(thumbColor = AriseColors.ElectricBlue, activeTrackColor = AriseColors.ElectricBlue)
            )

            ArisePrimaryButton(
                text = when {
                    aiBusy -> "Generating Recipes..."
                    generatedMeals.isNotEmpty() -> "Generate Alternative Recipes"
                    else -> "Generate Meals"
                },
                onClick = {
                    savedNotice = null
                    vm.generateAiMeals(ingredients, diet, allergies, mealType, maxMinutes.toInt())
                },
                enabled = !aiBusy && ingredients.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            )

            if (!mealError.isNullOrBlank()) {
                AriseStatusBanner(mealError, isError = true)
            }
            if (!savedNotice.isNullOrBlank()) {
                AriseStatusBanner(savedNotice!!)
            }
        }

        generatedMeals.forEach { recipe ->
            HolographicPanel(elevated = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(recipe.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
                        Text("${recipe.mealType} · ${recipe.prepMinutes} min · ${recipe.dietType}", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    AriseOutlinedButton(
                        text = "Save",
                        onClick = {
                            vm.saveMealRecipe(
                                title = recipe.title,
                                mealType = recipe.mealType,
                                dietType = recipe.dietType,
                                prepMinutes = recipe.prepMinutes,
                                nutritionSummary = recipe.nutritionSummary,
                                ingredientsUsed = recipe.ingredientsUsed,
                                steps = recipe.steps,
                                favorite = true
                            )
                            savedNotice = "Saved \"${recipe.title}\" to Nutrition Library (+50 XP)."
                        }
                    )
                }
                if (recipe.nutritionSummary.isNotBlank()) {
                    Text(recipe.nutritionSummary, color = AriseColors.IcyCyan, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = "Ingredients: ${(recipe.ingredientsUsed + recipe.extraStaples).joinToString(", ")}",
                    color = AriseColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                recipe.steps.forEachIndexed { idx, step ->
                    Text("${idx + 1}. $step", color = AriseColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun HydrationScreen(
    profile: PlayerProfileEntity?,
    hydration: List<HydrationLogEntity>,
    notificationsEnabled: Boolean,
    hydrationIntervalMin: Int,
    workoutReminderHour: Int,
    vm: AriseViewModel
) {
    val p = profile ?: PlayerProfileEntity(lastActiveDate = vm.todayKey)
    val today = vm.todayKey
    val todayLogs = hydration.filter { it.dateKey == today }
    val todayTotal = todayLogs.sumOf { it.amountMl }
    val pct = ((todayTotal.toFloat() / p.hydrationTargetMl.coerceAtLeast(1000)) * 100f).toInt().coerceIn(0, 100)
    var customMlText by remember { mutableStateOf("300") }
    var targetSlider by remember(p.hydrationTargetMl) { mutableFloatStateOf(p.hydrationTargetMl.toFloat()) }

    val last7Dates = remember(today) { RpgEngine.lastNDates(7) }
    val weekDailyTotals = remember(hydration, last7Dates) {
        last7Dates.map { date -> date.takeLast(5) to hydration.filter { it.dateKey == date }.sumOf { it.amountMl } }
    }
    val maxWeekMl = remember(weekDailyTotals, p.hydrationTargetMl) {
        maxOf(p.hydrationTargetMl, weekDailyTotals.maxOfOrNull { it.second } ?: 0, 1000)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text("Hydration System", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
            Text("Personalized daily target: ${p.hydrationTargetMl} ml", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        }

        HolographicPanel(elevated = true) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularGauge(
                    value = todayTotal,
                    max = p.hydrationTargetMl,
                    centerLabel = "$pct%",
                    subLabel = "$todayTotal / ${p.hydrationTargetMl} ml",
                    size = 160.dp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(200, 350, 500, 750).forEach { ml ->
                    OutlinedButton(
                        onClick = { vm.logWater(ml, "$ml ml Serving") },
                        shape = AriseShapes.SmallCut,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AriseColors.ElectricBlueDim,
                            contentColor = AriseColors.IcyCyan
                        ),
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("+${ml}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customMlText,
                    onValueChange = { customMlText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("ml") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.width(104.dp)
                )
                Button(
                    onClick = {
                        val ml = customMlText.toIntOrNull() ?: 300
                        vm.logWater(ml, "Custom Serving")
                    },
                    shape = AriseShapes.SmallCut,
                    colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Custom", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Target & Reminder Controls")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Adjust Daily Target", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                Text("${targetSlider.toInt()} ml", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = targetSlider,
                onValueChange = { targetSlider = it },
                onValueChangeFinished = { vm.updateHydrationTarget(targetSlider.toInt()) },
                valueRange = 1500f..4500f,
                steps = 29,
                colors = SliderDefaults.colors(thumbColor = AriseColors.ElectricBlue, activeTrackColor = AriseColors.ElectricBlue)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Hydration Reminders", color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (notificationsEnabled) "Every $hydrationIntervalMin min" else "Disabled",
                        color = AriseColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                AriseOutlinedButton(
                    text = if (notificationsEnabled) "Enabled" else "Enable",
                    onClick = {
                        vm.updateNotificationPrefs(!notificationsEnabled, hydrationIntervalMin, workoutReminderHour)
                    }
                )
            }
        }

        HolographicPanel {
            AriseSectionHeader("7-Day Hydration History")
            Row(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                weekDailyTotals.forEach { (dayLabel, ml) ->
                    val frac = (ml.toFloat() / maxWeekMl.toFloat()).coerceIn(0.06f, 1f)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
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
                                    .background(AriseColors.ElectricBlue.copy(alpha = 0.85f))
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(dayLabel, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Today's Intake Log")
            if (todayLogs.isEmpty()) {
                Text("No water logged today yet.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                todayLogs.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(entry.label, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                            Text(timeFmt.format(Date(entry.createdAtMs)), color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${entry.amountMl} ml", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { vm.removeHydration(entry.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete entry", tint = AriseColors.TextMuted)
                            }
                        }
                    }
                    HorizontalDivider(color = AriseColors.BorderSubtle)
                }
            }
        }
    }
}


@Composable
fun MealTrackerScreen(
    meals: List<SavedMealEntity>,
    prefs: ArisePrefsState,
    vm: AriseViewModel
) {
    val context = LocalContext.current
    val today = java.time.LocalDate.now().toString()
    val todayMeals = meals.filter { it.dateKey == today }
    val caloriesTotal = todayMeals.sumOf { it.calories }
    val proteinTotal = todayMeals.sumOf { it.proteinGrams }
    var calorieGoal by remember(prefs.nutritionCaloriesGoal) { mutableStateOf(prefs.nutritionCaloriesGoal.toString().takeIf { it != "0" } ?: "") }
    var proteinGoal by remember(prefs.nutritionProteinGoal) { mutableStateOf(prefs.nutritionProteinGoal.toString().takeIf { it != "0" } ?: "") }
    var remindersEnabled by remember(prefs.mealRemindersEnabled) { mutableStateOf(prefs.mealRemindersEnabled) }
    var selectedSlot by remember { mutableStateOf<String?>(null) }
    var mealName by remember { mutableStateOf("") }
    var mealCalories by remember { mutableStateOf("") }
    var mealProtein by remember { mutableStateOf("") }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.updateNutritionPrefs(calorieGoal.toIntOrNull()?.coerceIn(0, 10000) ?: 0,
                proteinGoal.toIntOrNull()?.coerceIn(0, 300) ?: 0, true)
        } else {
            remindersEnabled = false
            vm.updateNutritionPrefs(calorieGoal.toIntOrNull()?.coerceIn(0, 10000) ?: 0,
                proteinGoal.toIntOrNull()?.coerceIn(0, 300) ?: 0, false)
        }
    }
    val slots = listOf(
        "Morning shake" to "8:00 AM",
        "Breakfast" to "11:00 AM",
        "Lunch" to "1:30 PM",
        "Evening snack" to "4:30 PM",
        "Dinner" to "7:30 PM",
        "Bedtime snack" to "9:30 PM"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("MEAL TRACKER", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelMedium)
            Text("Daily nutrition", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
            Text("Log what you eat, review your daily intake, and keep your routine organized.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        }

        HolographicPanel(elevated = true) {
            AriseSectionHeader("Today's intake")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("CALORIES", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    Text("$caloriesTotal kcal", color = AriseColors.IcyCyan, style = MaterialTheme.typography.headlineSmall)
                    if (prefs.nutritionCaloriesGoal > 0) Text("Goal: ${prefs.nutritionCaloriesGoal} kcal", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("PROTEIN", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    Text("$proteinTotal g", color = AriseColors.IcyCyan, style = MaterialTheme.typography.headlineSmall)
                    if (prefs.nutritionProteinGoal > 0) Text("Goal: ${prefs.nutritionProteinGoal} g", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("${todayMeals.size} meals logged today", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        }

        HolographicPanel {
            AriseSectionHeader("Your nutrition goals")
            Text("Enter targets recommended for you by a qualified health professional or trusted adult. These are tracking references, not limits.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = calorieGoal,
                    onValueChange = { calorieGoal = it.filter(Char::isDigit).take(5) },
                    label = { Text("Daily calories") },
                    suffix = { Text("kcal") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = proteinGoal,
                    onValueChange = { proteinGoal = it.filter(Char::isDigit).take(3) },
                    label = { Text("Daily protein") },
                    suffix = { Text("g") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            ArisePrimaryButton(
                text = "Save goals & reminders",
                onClick = {
                    if (remindersEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.updateNutritionPrefs(calorieGoal.toIntOrNull()?.coerceIn(0, 10000) ?: 0,
                            proteinGoal.toIntOrNull()?.coerceIn(0, 300) ?: 0, remindersEnabled)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Checkbox(checked = remindersEnabled, onCheckedChange = { remindersEnabled = it })
                Column(modifier = Modifier.weight(1f)) {
                    Text("Meal-time notifications", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text("Daily reminders at your planned meal times. Android may deliver them a little later than scheduled.", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        HolographicPanel {
            AriseSectionHeader("Today's meal schedule")
            slots.forEach { (slot, time) ->
                val slotMeals = todayMeals.filter { it.mealType == slot }
                Column(
                    modifier = Modifier.fillMaxWidth().clip(AriseShapes.SmallCut)
                        .background(AriseColors.Background)
                        .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slot, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(time, color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelSmall)
                        }
                        AriseOutlinedButton(text = "+ Log", onClick = {
                            selectedSlot = slot
                            mealName = ""
                            mealCalories = ""
                            mealProtein = ""
                        })
                    }
                    if (slotMeals.isEmpty()) {
                        Text("Nothing logged yet", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    } else {
                        slotMeals.forEach { entry ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                    Text("${entry.calories} kcal · ${entry.proteinGrams} g protein", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { vm.deleteMeal(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete meal", tint = AriseColors.TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedSlot != null) {
        AlertDialog(
            onDismissRequest = { selectedSlot = null },
            title = { Text("Log ${selectedSlot}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mealName, onValueChange = { mealName = it }, label = { Text("Meal or food name") }, singleLine = true)
                    OutlinedTextField(value = mealCalories, onValueChange = { mealCalories = it.filter(Char::isDigit).take(5) }, label = { Text("Calories (kcal)") }, singleLine = true)
                    OutlinedTextField(value = mealProtein, onValueChange = { mealProtein = it.filter(Char::isDigit).take(3) }, label = { Text("Protein (g)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = mealName.isNotBlank() && mealCalories.toIntOrNull() != null && mealProtein.toIntOrNull() != null,
                    onClick = {
                        vm.saveMealRecipe(
                            title = mealName.trim(),
                            mealType = selectedSlot!!,
                            dietType = "Personal log",
                            prepMinutes = 0,
                            nutritionSummary = "Daily intake entry",
                            ingredientsUsed = emptyList(),
                            steps = emptyList(),
                            favorite = false,
                            calories = mealCalories.toIntOrNull() ?: 0,
                            proteinGrams = mealProtein.toIntOrNull() ?: 0,
                            awardXp = false
                        )
                        selectedSlot = null
                    }
                ) { Text("Save meal") }
            },
            dismissButton = { TextButton(onClick = { selectedSlot = null }) { Text("Cancel") } }
        )
    }
}
