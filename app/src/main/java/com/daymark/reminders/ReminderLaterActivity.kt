package com.daymark.reminders

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

class ReminderLaterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = alertKey(intent) ?: run { finish(); return }
        setContent {
            val scope = rememberCoroutineScope()
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFE4C3FF),
                surface = Color(0xFF292238),
                onSurface = Color(0xFFF8F1FF)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF1B1526)) {
                    fun schedule(time: Long, focus: Boolean) {
                        if (busy) return
                        busy = true
                        scope.launch {
                            if (ReminderScheduler.respond(this@ReminderLaterActivity, key, time,
                                    centerOnly = !focus, focusTimer = focus)) {
                                finish()
                            } else {
                                error = "This alert or time is no longer available."
                                busy = false
                            }
                        }
                    }
                    ReminderLaterSheet(onDismiss = { if (!busy) finish() }, enabled = !busy, error = error,
                        onFocus = { schedule(System.currentTimeMillis() + 600_000L, true) },
                        onSchedule = { schedule(it, false) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderLaterSheet(
    onDismiss: () -> Unit,
    onFocus: (() -> Unit)? = null,
    enabled: Boolean = true,
    error: String? = null,
    onSchedule: (Long) -> Unit
) {
    val context = LocalContext.current
    val presets = remember { reminderPresets() }
    var timeError by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Remind later", style = MaterialTheme.typography.headlineSmall)
            LiveUpdateAccess()
            if (onFocus != null) {
                Button(onClick = onFocus, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text("Start 10-minute focus timer")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 30, 60).forEach { minutes ->
                    OutlinedButton(
                        onClick = { onSchedule(System.currentTimeMillis() + minutes * 60_000L) },
                        enabled = enabled, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)
                    ) { Text(if (minutes == 60) "1 hour" else "$minutes min") }
                }
            }
            presets.forEach { preset ->
                TextButton(onClick = { onSchedule(preset.at) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(preset.label, Modifier.weight(1f))
                        Text(timeLabel(preset.at))
                    }
                }
            }
            TextButton(enabled = enabled, onClick = {
                val now = ZonedDateTime.now()
                DatePickerDialog(context, { _, year, month, day ->
                    TimePickerDialog(context, { _, hour, minute ->
                        val chosen = java.time.LocalDate.of(year, month + 1, day).atTime(hour, minute)
                            .atZone(now.zone).toInstant().toEpochMilli()
                        timeError = chosen <= System.currentTimeMillis()
                        if (!timeError) onSchedule(chosen)
                    }, now.hour, now.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                }, now.year, now.monthValue - 1, now.dayOfMonth).apply {
                    datePicker.minDate = System.currentTimeMillis()
                }.show()
            }) { Text("Choose date and time") }
            (if (timeError) "Choose a time in the future." else error)?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
internal fun LiveUpdateAccess() {
    if (android.os.Build.VERSION.SDK_INT < 36) return
    val context = LocalContext.current
    val manager = context.getSystemService(android.app.NotificationManager::class.java)
    var allowed by remember { mutableStateOf(manager.canPostPromotedNotifications()) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        allowed = manager.canPostPromotedNotifications()
        onPauseOrDispose { }
    }
    if (!allowed) {
        TextButton(onClick = {
            val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }.onFailure {
                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }) { Text("Allow live timer in status bar") }
    }
}
