package com.arise.system.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes

@Composable
fun AriseBackgroundCanvas(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(AriseColors.Background)
    ) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2842BFFF), Color(0x0D8B5CFF), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.14f),
                radius = size.width * 0.95f
            )
        )
        val step = 34.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                color = Color(0x0A42BFFF),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f
            )
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = Color(0x0A42BFFF),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
            y += step
        }
    }
}

@Composable
fun HolographicPanel(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentColor: Color = AriseColors.ElectricBlue,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val bg = if (elevated) Color(0xE60D1524) else AriseColors.Surface
    val borderColor = if (elevated) accentColor.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.28f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AriseShapes.PanelCut)
            .background(bg)
            .border(1.dp, borderColor, AriseShapes.PanelCut)
            .drawBehind {
                val cornerLen = 18.dp.toPx()
                val stroke = 2.dp.toPx()
                val glow = accentColor.copy(alpha = if (elevated) 0.9f else 0.55f)
                // Bottom-left angular bracket
                drawLine(glow, Offset(0f, size.height - cornerLen), Offset(0f, size.height), stroke)
                drawLine(glow, Offset(0f, size.height), Offset(cornerLen, size.height), stroke)
                // Top-right angular bracket
                drawLine(glow, Offset(size.width - cornerLen, 0f), Offset(size.width, 0f), stroke)
                drawLine(glow, Offset(size.width, 0f), Offset(size.width, cornerLen), stroke)
            }
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
fun AriseSectionHeader(
    title: String,
    trailing: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "//",
                color = AriseColors.ElectricBlue,
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = title.uppercase(),
                color = AriseColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "///",
                color = AriseColors.ElectricBlue.copy(alpha = 0.5f),
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (trailing != null) {
            if (onTrailingClick != null) {
                Text(
                    text = trailing,
                    color = AriseColors.ElectricBlue,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .clickable { onTrailingClick() }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                )
            } else {
                Text(
                    text = trailing,
                    color = AriseColors.IcyCyan,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun RankCrest(rank: String, size: Dp = 64.dp) {
    val isHighRank = rank in listOf("D", "C", "B", "A", "S", "National")
    val rimColor = if (rank in listOf("S", "National", "D")) AriseColors.Violet else AriseColors.ElectricBlue
    val letter = if (rank == "National") "N" else rank

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val inset = w * 0.08f
            val path = Path().apply {
                moveTo(w * 0.5f, inset)
                lineTo(w - inset, h * 0.28f)
                lineTo(w - inset, h * 0.72f)
                lineTo(w * 0.5f, h - inset)
                lineTo(inset, h * 0.72f)
                lineTo(inset, h * 0.28f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    listOf(
                        if (isHighRank) Color(0x388B5CFF) else Color(0x2842BFFF),
                        Color(0xD9080B12)
                    )
                )
            )
            drawPath(
                path = path,
                color = rimColor,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = letter,
                color = if (rank in listOf("S", "National")) AriseColors.Violet else AriseColors.IcyCyan,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif
            )
            Text(
                text = "RANK",
                color = AriseColors.TextMuted,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun XpProgressBar(
    xpInLevel: Int,
    xpNeeded: Int,
    progressFraction: Float,
    label: String = "XP PROGRESSION"
) {
    val animated by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "xpBar"
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            Text(
                text = "$xpInLevel / $xpNeeded XP",
                color = AriseColors.IcyCyan,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(AriseShapes.SmallCut)
                .background(AriseColors.Background)
                .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .background(
                        Brush.horizontalGradient(
                            listOf(AriseColors.ElectricBlue, AriseColors.IcyCyan)
                        )
                    )
            )
        }
    }
}

@Composable
fun CircularGauge(
    value: Int,
    max: Int,
    centerLabel: String,
    subLabel: String,
    size: Dp = 148.dp,
    strokeWidth: Dp = 10.dp
) {
    val fraction = if (max <= 0) 0f else (value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = fraction, animationSpec = tween(350), label = "gauge")

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(strokeWidth / 2)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = Color(0xFF10192A),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                size = Size(this.size.width, this.size.height)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(AriseColors.ElectricBlue, AriseColors.IcyCyan, AriseColors.Violet, AriseColors.ElectricBlue)
                ),
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                size = Size(this.size.width, this.size.height)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                color = AriseColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = subLabel,
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun OwnerVaultPromptBanner(
    title: String,
    message: String,
    onOpenControlCenter: () -> Unit
) {
    HolographicPanel(accentColor = AriseColors.AmberWarning) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = AriseColors.AmberWarning
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                Text(message, color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(
            onClick = onOpenControlCenter,
            shape = AriseShapes.SmallCut,
            colors = ButtonDefaults.buttonColors(
                containerColor = AriseColors.ElectricBlue,
                contentColor = AriseColors.Background
            ),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Open AI Control Center", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun AriseStatusBanner(text: String, isError: Boolean = false) {
    val border = if (isError) AriseColors.AmberWarning.copy(alpha = 0.55f) else AriseColors.ElectricBlue.copy(alpha = 0.5f)
    val bg = if (isError) AriseColors.AmberBg else Color(0x2242BFFF)
    val fg = if (isError) Color(0xFFFDE68A) else AriseColors.IcyCyan
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AriseShapes.SmallCut)
            .background(bg)
            .border(1.dp, border, AriseShapes.SmallCut)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isError) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = AriseColors.AmberWarning, modifier = Modifier.size(18.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ArisePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = AriseShapes.SmallCut,
        colors = ButtonDefaults.buttonColors(
            containerColor = AriseColors.ElectricBlue,
            contentColor = AriseColors.Background,
            disabledContainerColor = AriseColors.ElectricBlue.copy(alpha = 0.35f),
            disabledContentColor = AriseColors.Background.copy(alpha = 0.7f)
        ),
        modifier = modifier.height(48.dp)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AriseOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = AriseColors.ElectricBlue
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = AriseShapes.SmallCut,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (enabled) 0.55f else 0.25f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0x66080B12),
            contentColor = AriseColors.IcyCyan
        ),
        modifier = modifier.height(46.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ariseTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AriseColors.TextPrimary,
    unfocusedTextColor = AriseColors.TextPrimary,
    focusedContainerColor = AriseColors.Background,
    unfocusedContainerColor = AriseColors.Background,
    focusedBorderColor = AriseColors.ElectricBlue,
    unfocusedBorderColor = AriseColors.BorderSubtle,
    cursorColor = AriseColors.ElectricBlue,
    focusedPlaceholderColor = AriseColors.TextMuted.copy(alpha = 0.6f),
    unfocusedPlaceholderColor = AriseColors.TextMuted.copy(alpha = 0.6f),
    focusedLabelColor = AriseColors.IcyCyan,
    unfocusedLabelColor = AriseColors.TextMuted
)

@Composable
fun LevelUpDialog(
    level: Int,
    rank: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AriseColors.SurfaceSolid,
        shape = AriseShapes.PanelCut,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SYSTEM NOTIFICATION", color = AriseColors.ElectricBlue, style = MaterialTheme.typography.labelMedium)
                Text("LEVEL UP DETECTED", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RankCrest(rank = rank, size = 76.dp)
                Text(
                    text = "Level $level · $rank-Rank Hunter",
                    color = AriseColors.IcyCyan,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Your progression records have permanently elevated your System standing.",
                    color = AriseColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            ArisePrimaryButton(text = "Acknowledge", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    )
}
