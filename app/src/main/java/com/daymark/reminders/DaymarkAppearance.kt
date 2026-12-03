package com.daymark.reminders

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class DaymarkPalette(val title: String, val light: Color, val dark: Color, val warm: Color) {
    Lilac("Lilac", Color(0xFF7851D6), Color(0xFFC49AFF), Color(0xFFFFCBAF)),
    Lagoon("Lagoon", Color(0xFF167C72), Color(0xFF86D8CA), Color(0xFFFFA985)),
    Ember("Ember", Color(0xFFA84051), Color(0xFFFF9FAB), Color(0xFFFFCC8D)),
    Dusk("Dusk", Color(0xFF435CC2), Color(0xFFA5B8FF), Color(0xFFEAB3FF));
}

internal enum class AlertMotion(val title: String) {
    Orbit("Orbit"), Ripple("Ripple"), Aurora("Aurora"), Wallpaper("Wallpaper"), Still("Still")
}

internal fun Context.appearancePrefs() = getSharedPreferences("daymark", Context.MODE_PRIVATE)
internal fun Context.alertPalette() = DaymarkPalette.entries.firstOrNull {
    it.name == appearancePrefs().getString("palette", null)
} ?: DaymarkPalette.Lagoon
internal fun Context.alertMotion() = AlertMotion.entries.firstOrNull {
    it.name == appearancePrefs().getString("alert_motion", null)
} ?: AlertMotion.Orbit

@Composable
internal fun AlertMark(palette: DaymarkPalette, motion: AlertMotion, replay: Any?, modifier: Modifier = Modifier) {
    key(motion, replay) {
        val progress = remember { Animatable(if (motion == AlertMotion.Still) 1f else 0f) }
        LaunchedEffect(Unit) {
            if (motion != AlertMotion.Still) progress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        Box(modifier, contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val remaining = 1f - progress.value
                val radius = size.minDimension / 2f
                drawCircle(palette.dark.copy(alpha = .15f), radius * .90f, style = Stroke(1.dp.toPx()))
                drawCircle(palette.warm.copy(alpha = .36f), radius * .047f, center + Offset(radius * .73f, -radius * .59f))
                if (motion == AlertMotion.Ripple && remaining > 0f) {
                    drawCircle(palette.warm.copy(alpha = remaining * .32f),
                        radius * (.70f + .29f * progress.value), style = Stroke(1.dp.toPx()))
                }
            }
            Box(
                Modifier.fillMaxSize(.72f).graphicsLayer {
                    val remaining = 1f - progress.value
                    scaleX = 1f - .07f * remaining
                    scaleY = scaleX
                    translationY = 5.dp.toPx() * remaining
                    rotationZ = if (motion == AlertMotion.Orbit) -8f * remaining else 0f
                    alpha = 1f - .28f * remaining
                }.clip(RoundedCornerShape(33)).background(
                    if (motion == AlertMotion.Aurora) Brush.linearGradient(listOf(palette.dark, palette.warm))
                    else Brush.linearGradient(listOf(palette.warm, lerp(palette.warm, palette.dark, .34f)))
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = Color(0xFF241C2B),
                    modifier = Modifier.fillMaxSize(.52f))
            }
        }
    }
}

@Composable
internal fun AppearanceControls(
    palette: DaymarkPalette, motion: AlertMotion,
    onPalette: (DaymarkPalette) -> Unit, onMotion: (AlertMotion) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var replay by remember { mutableIntStateOf(0) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF201B29)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AlertMark(palette, motion, replay, Modifier.size(64.dp))
        Column(Modifier.weight(1f)) {
            Text("Water the plants", color = Color.White, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { context.startActivity(android.content.Intent(context, ReminderAlertActivity::class.java).putExtra("preview", true)) },
                colors = ButtonDefaults.textButtonColors(contentColor = palette.warm)) {
                Text("Fullscreen preview")
            }
        }
    }
    Text("Color palette", style = MaterialTheme.typography.titleMedium)
    DaymarkPalette.entries.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { option ->
                FilterChip(selected = option == palette, onClick = { onPalette(option) }, modifier = Modifier.weight(1f),
                    label = { Text(option.title) }, leadingIcon = {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(option.dark))
                    })
            }
        }
    }
    Text("Fullscreen animation", style = MaterialTheme.typography.titleMedium)
    AlertMotion.entries.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pair.forEach { option ->
            FilterChip(modifier = Modifier.weight(1f), selected = option == motion, onClick = { onMotion(option); replay++ }, label = { Text(option.title) })
        }
    }
    }
}
