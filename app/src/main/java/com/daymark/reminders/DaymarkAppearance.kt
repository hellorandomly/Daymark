package com.daymark.reminders

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

internal enum class DaymarkPalette(val title: String, val light: Color, val dark: Color, val warm: Color) {
    Lilac("Lilac", Color(0xFF7851D6), Color(0xFFC49AFF), Color(0xFFFFCBAF)),
    Lagoon("Lagoon", Color(0xFF167C72), Color(0xFF86D8CA), Color(0xFFFFA985)),
    Ember("Ember", Color(0xFFA84051), Color(0xFFFF9FAB), Color(0xFFFFCC8D)),
    Dusk("Dusk", Color(0xFF435CC2), Color(0xFFA5B8FF), Color(0xFFEAB3FF));
}

internal enum class AlertMotion(val title: String) {
    Orbit("Orbit"), Ripple("Ripple"), Aurora("Aurora"), Wallpaper("Wallpaper")
}

internal fun Context.appearancePrefs() = getSharedPreferences("daymark", Context.MODE_PRIVATE)
internal fun Context.alertPalette() = DaymarkPalette.entries.firstOrNull {
    it.name == appearancePrefs().getString("palette", null)
} ?: DaymarkPalette.Lagoon
internal fun Context.alertMotion() = AlertMotion.entries.firstOrNull {
    it.name == appearancePrefs().getString("alert_motion", null)
} ?: AlertMotion.Orbit

@Composable
internal fun AlertArtwork(
    palette: DaymarkPalette, motion: AlertMotion, replay: Any?,
    modifier: Modifier = Modifier, loop: Boolean = false
) {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(motion, replay, loop) {
        phase.snapTo(0f)
        val cycle = tween<Float>(2400, easing = if (motion == AlertMotion.Ripple) LinearEasing else FastOutSlowInEasing)
        phase.animateTo(1f, if (loop) infiniteRepeatable(cycle) else cycle)
    }
    Box(modifier.background(Brush.verticalGradient(listOf(
        if (motion == AlertMotion.Wallpaper) Color(0x55171321) else Color(0xFF171321), if (motion == AlertMotion.Wallpaper) Color(0x66251D34) else Color(0xFF251D34), if (motion == AlertMotion.Wallpaper) Color(0xAA191220) else androidx.compose.ui.graphics.lerp(Color(0xFF32243A), palette.warm, .28f)
    )))) {
        Canvas(Modifier.fillMaxSize().blur(if (motion == AlertMotion.Aurora) 12.dp else 2.dp)) {
            val p = phase.value
            val wave = sin(p * PI).toFloat()
            val origin = Offset(size.width * (.78f - .29f * wave), size.height * (.41f - .09f * wave))
            val span = size.minDimension
            fun glow(color: Color, center: Offset, radius: Float, alpha: Float) {
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
                    radius, center)
            }
            if (span <= 0f) return@Canvas
            glow(palette.dark, origin, span * .85f, .37f + .20f * wave)
            when (motion) {
                AlertMotion.Wallpaper -> glow(palette.warm, origin, span * .9f, .11f)
                AlertMotion.Orbit -> repeat(3) { ring ->
                    val angle = 2.0 * PI * p + ring * 2.1
                    val radius = span * (.24f + ring * .16f + wave * .16f)
                    val satellite = origin + Offset(kotlin.math.cos(angle).toFloat(), sin(angle).toFloat()) * radius
                    glow(palette.warm, satellite, span * .10f, .58f)
                    drawCircle(Color.White.copy(alpha = .85f), span * .005f, satellite)
                    drawCircle(palette.warm.copy(alpha = .20f - ring * .024f),
                        span * (.24f + ring * .16f + wave * .16f), origin, style = Stroke(2.dp.toPx()))
                }
                AlertMotion.Ripple -> repeat(4) { ring ->
                    val spread = (p * 2f + ring * .22f) % 1f
                    drawCircle(palette.dark.copy(alpha = .13f + .35f * (1f - spread)),
                        span * (.12f + .85f * spread), Offset(size.width * .53f, size.height * .48f),
                        style = Stroke((2f + 5f * (1f - spread)).dp.toPx()))
                }
                AlertMotion.Aurora -> {
                    repeat(9) { band ->
                        val path = androidx.compose.ui.graphics.Path()
                        val y = size.height * (.30f + band * .028f)
                        path.moveTo(-span * .22f, y)
                        path.cubicTo(size.width * .32f, y - span * (.4f + wave * .22f),
                            size.width * .58f, y + span * (.21f + wave * .26f), size.width + span * .2f, y - span * .1f)
                        drawPath(path, androidx.compose.ui.graphics.lerp(palette.dark, palette.warm, band / 8f).copy(alpha = .37f),
                            style = Stroke(span * .036f))
                    }
                    glow(palette.warm, Offset(size.width * (.15f + .55f * wave), size.height * .58f), span * .75f, .61f)
                    glow(palette.dark, Offset(size.width * (.85f - .65f * wave), size.height * .33f), span * .62f, .68f)
                }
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
    Box(Modifier.fillMaxWidth().height(184.dp).clip(RoundedCornerShape(22.dp))) {
        AlertArtwork(palette, motion, replay, Modifier.matchParentSize())
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("9:00  ·  Inbox", color = palette.warm)
            Text("Water the plants", color = Color.White, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { context.startActivity(android.content.Intent(context, ReminderAlertActivity::class.java).putExtra("preview", true)) }, colors = ButtonDefaults.textButtonColors(contentColor = palette.warm)) {
                Text("Open fullscreen preview")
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
