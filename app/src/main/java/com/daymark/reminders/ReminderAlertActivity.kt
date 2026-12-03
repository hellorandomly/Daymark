package com.daymark.reminders

import android.app.KeyguardManager
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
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
                    AlertLayout(palette, motion, Unit, "Alert preview", "Water the plants", null) {
                        Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Close preview") }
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
        val queue = ringing.orEmpty()
        val time = selected?.let { timeLabel(it.alertAt) }
        val label = listOfNotNull(
            time,
            reminder?.listName?.takeUnless { hideDetails },
            if (queue.size > 1) "${queue.indexOfFirst { it == selected } + 1} of ${queue.size}" else null
        ).joinToString("  ·  ")
        AlertLayout(palette, motion, selected, label,
            if (hideDetails) "Daymark reminder" else reminder?.title ?: "Reminder",
            reminder?.notes?.takeUnless { hideDetails || it.isBlank() }
        ) {
            val canAct = selected != null && !busy
            error?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (hideDetails) TextButton(onClick = {
                getSystemService(KeyguardManager::class.java).requestDismissKeyguard(
                    this@ReminderAlertActivity, object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() { locked = false }
                    }
                )
            }) { Text("Unlock to view details") }
            Button(onClick = { act() }, enabled = canAct,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(18.dp)) {
                Text("Done", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { act(System.currentTimeMillis() + 600_000L) },
                    enabled = canAct, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Snooze 10 min") }
                OutlinedButton(onClick = { sheet = true }, enabled = canAct,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Remind later") }
            }
            TextButton(onClick = { act(park = true) }, enabled = canAct, modifier = Modifier.fillMaxWidth()) {
                Text("Move to notification center")
            }
        }
        if (sheet) {
            ReminderLaterSheet(onDismiss = { sheet = false }, onFocus = { act(System.currentTimeMillis() + 600_000L, focusTimer = true) },
                onSchedule = { act(it, center = true) })
        }
    }
}

@Composable
private fun AlertLayout(
    palette: DaymarkPalette, motion: AlertMotion, replay: Any?,
    label: String, title: String, notes: String?, actions: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(if (motion == AlertMotion.Wallpaper) Color(0xDF201B29) else Color(0xFF201B29))
            .safeDrawingPadding()
    ) {
        val availableHeight = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = availableHeight)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AlertMark(palette, motion, replay, Modifier.size(112.dp))
                if (label.isNotBlank()) Text(label, color = palette.warm, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge)
                Text(title, color = Color(0xFFFFF6F1), textAlign = TextAlign.Center, fontSize = 40.sp,
                    lineHeight = 44.sp, letterSpacing = (-1.2).sp, fontWeight = FontWeight.ExtraBold)
                if (notes != null) Text(notes, color = Color(0xFFE3D8E3), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge)
            }
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp), content = actions)
        }
    }
}

internal fun timeLabel(time: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(time))

