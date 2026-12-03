package com.daymark.reminders

import android.app.KeyguardManager
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import java.text.DateFormat
import java.util.Date

class ReminderAlertActivity : ComponentActivity() {
    private var key by mutableStateOf<Occurrence?>(null)
    private var locked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val wallpaper = alertMotion() == AlertMotion.Wallpaper
        val preview = intent.getBooleanExtra("preview", false)
        if (wallpaper) setTheme(R.style.DaymarkWallpaper)
        super.onCreate(savedInstanceState)
        if (wallpaper && android.os.Build.VERSION.SDK_INT >= 31) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = (44 * resources.displayMetrics.density).toInt() }
        }
        if (preview) Unit else if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        enableEdgeToEdge()
        key = alertKey(intent)
        setContent {
            val palette = remember { alertPalette() }
            val motion = remember { alertMotion() }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = palette.warm, onPrimary = Color(0xFF321B26),
                surface = Color(0xFF302339), onSurface = Color(0xFFFFF4EE)
            )) {
                if (preview) {
                    Box(Modifier.fillMaxSize()) {
                        AlertArtwork(palette, motion, Unit, Modifier.matchParentSize(), loop = true)
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text("Alert preview", color = palette.warm)
                            Text("Water the plants", color = Color.White, style = MaterialTheme.typography.displayMedium)
                            Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Close preview") }
                        }
                    }
                } else AlertPage(palette, motion)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val wasPreview = this.intent.getBooleanExtra("preview", false)
        setIntent(intent)
        if (wasPreview && !intent.getBooleanExtra("preview", false)) {
            recreate()
            return
        }
        key = alertKey(intent)
    }

    override fun onResume() {
        super.onResume()
        locked = getSystemService(KeyguardManager::class.java).isDeviceLocked
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AlertPage(palette: DaymarkPalette, motion: AlertMotion) {
        val dao = remember { ReminderDatabase.get(this).reminders() }
        val ringing by dao.observeRinging().collectAsState(initial = null)
        val requested = key
        val selected = ringing?.let { all ->
            all.firstOrNull {
                requested != null && it.reminderId == requested.reminderId && it.scheduledAt == requested.scheduledAt &&
                    it.alertAt == requested.alertAt
            } ?: all.firstOrNull()
        }
        val details by produceState<Pair<Occurrence, Reminder>?>(null, selected) {
            value = selected?.let { occurrence -> dao.getById(occurrence.reminderId)?.let { occurrence to it } }
        }
        val reminder = details?.takeIf { it.first == selected }?.second
        val scope = rememberCoroutineScope()
        var sheet by remember(selected) { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var error by remember(selected) { mutableStateOf<String?>(null) }
        val entrance = remember { Animatable(0f) }
        LaunchedEffect(selected) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, spring(dampingRatio = .59f, stiffness = 330f))
        }
        LaunchedEffect(ringing, busy) {
            if (ringing?.isEmpty() == true && !busy) finish()
        }

        fun act(until: Long? = null, center: Boolean = false, park: Boolean = false, focusTimer: Boolean = false) {
            val item = selected ?: return
            if (busy) return
            busy = true
            sheet = false
            scope.launch {
                val success = if (park) ReminderScheduler.park(this@ReminderAlertActivity, item)
                    else ReminderScheduler.respond(this@ReminderAlertActivity, item, until, center, focusTimer)
                if (!success) error = if (park) "Android didn’t show the moved reminder. Check Daymark’s Moved reminders notification setting." else "That reminder time is no longer available."
                busy = false
            }
        }

        val lifecycleState by lifecycle.currentStateAsState()
        LaunchedEffect(selected, sheet, busy, error, lifecycleState) {
            if (selected != null && !sheet && !busy && error == null &&
                lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
                delay(30_000L)
                act(park = true)
            }
        }

        val hideDetails = locked && hideLockedDetails(this)
        val art = rememberGraphicsLayer()
        Box(Modifier.fillMaxSize().blur(if (sheet) 18.dp else 0.dp).background(if (motion == AlertMotion.Wallpaper) Color.Transparent else Color(0xFF21172C))) {
            AlertArtwork(palette, motion, selected, Modifier.matchParentSize().drawWithContent {
                art.record { this@drawWithContent.drawContent() }
                drawLayer(art)
            }, loop = true)
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(26.dp)) {
                Text("DAYMARK", modifier = Modifier.alertGlass(art, 50).padding(horizontal = 14.dp, vertical = 9.dp),
                    color = palette.warm, letterSpacing = 3.sp, fontSize = 12.sp)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp).graphicsLayer {
                        alpha = entrance.value.coerceIn(0f, 1f)
                        translationY = (1f - entrance.value) * 10.dp.toPx()
                    }, verticalArrangement = Arrangement.Center) {
                    selected?.let { occurrence ->
                        Column(Modifier.fillMaxWidth().alertGlass(art, 12).padding(18.dp)) {
                        Text(timeLabel(occurrence.alertAt), color = palette.warm, fontSize = 19.sp)
                        if (!hideDetails) reminder?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it.listName, color = Color(0xFFE5C8DF), fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(if (hideDetails) "Daymark reminder" else reminder?.title ?: "Reminder",
                            color = Color(0xFFFFF4EE), fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 49.sp)
                        if (!hideDetails) reminder?.notes?.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.height(20.dp))
                            Text(it, color = Color(0xFFF1DCE7), fontSize = 18.sp, lineHeight = 26.sp)
                        }
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp)) }
                Column {
                    val queue = ringing.orEmpty()
                    if (queue.size > 1) {
                        Text("${queue.indexOfFirst { it == selected } + 1} of ${queue.size} alerts", color = Color(0xFFE5C8DF))
                        Spacer(Modifier.height(12.dp))
                    }
                    if (hideDetails) TextButton(onClick = {
                        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(
                            this@ReminderAlertActivity, object : KeyguardManager.KeyguardDismissCallback() {
                                override fun onDismissSucceeded() { locked = false }
                            }
                        )
                    }) { Text("Unlock to view details") }
                    Button(onClick = { act(null) }, enabled = selected != null && !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(22.dp)) {
                        Text("Done", fontSize = 17.sp)
                    }
                    OutlinedButton(onClick = { act(System.currentTimeMillis() + 600_000) }, enabled = selected != null && !busy,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 58.dp),
                        shape = RoundedCornerShape(22.dp)) { Text("Snooze 10 min", fontSize = 16.sp) }
                    TextButton(onClick = { act(park = true) }, enabled = selected != null && !busy,
                        modifier = Modifier.fillMaxWidth()) { Text("Move to notification center") }
                    TextButton(onClick = { act(System.currentTimeMillis() + 600_000L, focusTimer = true) },
                        enabled = selected != null && !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Start 10-minute focus timer")
                    }
                    TextButton(onClick = { sheet = true }, enabled = selected != null && !busy,
                        modifier = Modifier.fillMaxWidth()) { Text("Remind later") }
                }
            }
        }
        if (sheet) {
            ReminderLaterSheet(onDismiss = { sheet = false }, onFocus = { act(System.currentTimeMillis() + 600_000L, focusTimer = true) },
                onSchedule = { act(it, center = true) })
        }
    }
}

@Composable
private fun Modifier.alertGlass(scene: GraphicsLayer, roundingPercent: Int): Modifier {
    val blurred = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { position = it.positionInRoot() }
        .clip(RoundedCornerShape(roundingPercent))
        .drawWithContent {
            if (android.os.Build.VERSION.SDK_INT >= 31 && scene.size.width > 0) {
                // Include pixels around the panel so the blur can sample across its edges.
                val bleed = 32.dp.roundToPx()
                blurred.renderEffect = BlurEffect(18.dp.toPx(), 18.dp.toPx(), TileMode.Clamp)
                blurred.record(size = androidx.compose.ui.unit.IntSize(
                    size.width.toInt() + 2 * bleed, size.height.toInt() + 2 * bleed
                )) {
                    translate(bleed - position.x, bleed - position.y) { drawLayer(scene) }
                }
                translate(-bleed.toFloat(), -bleed.toFloat()) { drawLayer(blurred) }
            }
            drawRect(Brush.verticalGradient(listOf(Color(0x36FFFFFF), Color(0x38110A22))))
            drawContent()
        }
}

internal fun timeLabel(time: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(time))

