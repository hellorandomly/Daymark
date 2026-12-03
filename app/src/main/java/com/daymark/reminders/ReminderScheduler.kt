package com.daymark.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.NotificationChannel
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

private const val CHANNEL = "daymark_alerts_v2"
private const val SHADE_CHANNEL = "daymark_shade_v3"
private const val ALARM = "alarm"
private const val DONE = "done"
private const val SNOOZE = "snooze"
private const val EXTEND_TIMER = "extend_timer"
private const val TOGGLE_TIMER = "toggle_timer"
private const val FOCUS_PREFERENCES = "daymark_focus_timers"

object ReminderScheduler {
    private val mutex = Mutex()
    internal var foreground = false

    fun canUseFullscreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    suspend fun save(context: Context, item: Reminder) = mutex.withLock {
        val db = ReminderDatabase.get(context)
        val dao = db.reminders()
        val old = if (item.id != 0L) dao.getById(item.id) else null
        if (item.id != 0L && old == null) return@withLock
        val reset = old != null && (item.isCompleted || old.dueAtMillis != item.dueAtMillis ||
            old.repeatRule != item.repeatRule || old.fullscreen != item.fullscreen)
        val removed = if (reset) dao.occurrences(item.id) else emptyList()
        val scheduled = db.withTransaction {
            removed.forEach { dao.removeOccurrence(it.reminderId, it.scheduledAt) }
            val id = if (old == null) dao.save(item) else item.id.also { dao.update(item) }
            ensureOccurrence(dao, item.copy(id = id))
        }
        removed.forEach { cancel(context, it) }
        scheduled?.let { arm(context, it) }
    }

    suspend fun delete(context: Context, id: Long) = mutex.withLock {
        val db = ReminderDatabase.get(context)
        val dao = db.reminders()
        val removed = dao.occurrences(id)
        db.withTransaction {
            removed.forEach { dao.removeOccurrence(id, it.scheduledAt) }
            dao.delete(id)
        }
        removed.forEach { cancel(context, it) }
    }

    suspend fun completeFromList(context: Context, item: Reminder) {
        val dao = ReminderDatabase.get(context).reminders()
        val pending = dao.occurrences(item.id).firstOrNull {
            it.state == "ringing" || it.state == "parked" || it.alertAt != it.scheduledAt
        }
        if (pending != null) respond(context, pending, null)
        else if (item.repeatRule != "Never" && item.dueAtMillis != null)
            save(context, item.copy(dueAtMillis = nextOccurrence(item.dueAtMillis, item.repeatRule)))
        else save(context, item.copy(isCompleted = true))
    }

    private suspend fun ensureOccurrence(dao: ReminderDao, reminder: Reminder): Occurrence? {
        val time = reminder.dueAtMillis ?: return null
        if (reminder.isCompleted) return null
        val occurrence = dao.occurrence(reminder.id, time)
            ?: Occurrence(reminder.id, time, time).also { dao.putOccurrence(it) }
        return occurrence.takeIf { it.state == "scheduled" }
    }

    suspend fun restore(context: Context) = mutex.withLock {
        val dao = ReminderDatabase.get(context).reminders()
        dao.observeAll().first().filterNot { it.isCompleted }.forEach { item ->
            ensureOccurrence(dao, item)
            dao.occurrences(item.id).filter { it.state == "scheduled" || it.state == "missed" }.forEach {
                val pending = it.copy(state = "scheduled")
                if (it.state != "scheduled") dao.putOccurrence(pending)
                arm(context, pending)
            }
        }
    }

    suspend fun fire(context: Context, key: Occurrence) = mutex.withLock {
        val db = ReminderDatabase.get(context)
        val dao = db.reminders()
        val current = dao.occurrence(key.reminderId, key.scheduledAt) ?: return@withLock
        if (current.state != "scheduled" || current.alertAt != key.alertAt) return@withLock
        val item = dao.getById(key.reminderId)?.takeUnless { it.isCompleted } ?: return@withLock
        val centerOnly = context.getSharedPreferences("alert_center", Context.MODE_PRIVATE).getBoolean(tag(current), false)
        val ringing = current.copy(state = if (centerOnly) "parked" else "ringing")
        val next = db.withTransaction {
            dao.putOccurrence(ringing)
            if (item.repeatRule == "Never" || item.dueAtMillis != current.scheduledAt) null
            else {
                val updated = item.copy(dueAtMillis = nextOccurrence(current.scheduledAt, item.repeatRule))
                dao.update(updated)
                ensureOccurrence(dao, updated)
            }
        }
        context.getSystemService(NotificationManager::class.java).cancel("timer:${tag(current)}", 1)
        context.getSharedPreferences(FOCUS_PREFERENCES, Context.MODE_PRIVATE).edit()
            .remove(tag(current)).remove(remainingKey(current)).apply()
        next?.let { arm(context, it) }
        val inApp = foreground && item.fullscreen && !centerOnly
        post(context, item, ringing, fullScreen = item.fullscreen && !centerOnly && !inApp && canUseFullscreen(context), parked = centerOnly)
        if (inApp && foreground) {
            context.startActivity(alertIntent(context, ringing).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    suspend fun respond(context: Context, key: Occurrence, snoozeUntil: Long?, centerOnly: Boolean = false, focusTimer: Boolean = false): Boolean = mutex.withLock {
        val db = ReminderDatabase.get(context)
        val dao = db.reminders()
        val current = dao.occurrence(key.reminderId, key.scheduledAt) ?: return@withLock false
        if (current.alertAt != key.alertAt || (current.state !in listOf("ringing", "parked", "paused") &&
                !(snoozeUntil == null && current.state == "scheduled" && current.alertAt != current.scheduledAt)))
            return@withLock false
        val item = dao.getById(key.reminderId)?.takeUnless { it.isCompleted } ?: return@withLock false
        if (snoozeUntil != null && snoozeUntil <= System.currentTimeMillis()) return@withLock false
        val updated = current.copy(alertAt = snoozeUntil ?: current.alertAt, state = if (snoozeUntil == null) "done" else "scheduled")
        db.withTransaction {
            if (snoozeUntil == null && item.repeatRule == "Never") dao.update(item.copy(isCompleted = true))
            dao.removeOccurrence(current.reminderId, current.scheduledAt)
            if (snoozeUntil != null) dao.putOccurrence(updated)
        }
        context.getSharedPreferences("alert_center", Context.MODE_PRIVATE).edit().apply {
            val shadeOnly = centerOnly || (!focusTimer && current.state == "parked")
            if (snoozeUntil != null && shadeOnly) putBoolean(tag(current), true)
            else remove(tag(current))
        }.apply()
        cancel(context, current)
        if (snoozeUntil != null) {
            arm(context, updated)
            if (focusTimer) {
                context.getSharedPreferences(FOCUS_PREFERENCES, Context.MODE_PRIVATE).edit()
                    .putBoolean(tag(updated), true).putLong(remainingKey(updated), 0L).apply()
                postFocusTimer(context, item, updated)
            }
        }
        true
    }

    suspend fun extendFocusTimer(context: Context, key: Occurrence): Boolean = mutex.withLock {
        val dao = ReminderDatabase.get(context).reminders()
        val current = dao.occurrence(key.reminderId, key.scheduledAt) ?: return@withLock false
        val preferences = context.getSharedPreferences(FOCUS_PREFERENCES, Context.MODE_PRIVATE)
        if (!preferences.getBoolean(tag(current), false) || current.state != "scheduled" ||
            current.alertAt != key.alertAt || current.alertAt <= current.scheduledAt) return@withLock false
        val reminder = dao.getById(current.reminderId) ?: return@withLock false
        val updated = current.copy(alertAt = current.alertAt + 5 * 60_000L)
        context.getSystemService(AlarmManager::class.java)
            .cancel(broadcast(context, current, ALARM, ReminderAlarmReceiver::class.java))
        dao.putOccurrence(updated)
        arm(context, updated)
        postFocusTimer(context, reminder, updated)
        true
    }

    suspend fun toggleFocusTimer(context: Context, key: Occurrence): Boolean = mutex.withLock {
        val dao = ReminderDatabase.get(context).reminders()
        val current = dao.occurrence(key.reminderId, key.scheduledAt) ?: return@withLock false
        val preferences = context.getSharedPreferences(FOCUS_PREFERENCES, Context.MODE_PRIVATE)
        if (!preferences.getBoolean(tag(current), false) || current.alertAt != key.alertAt) return@withLock false
        val reminder = dao.getById(current.reminderId) ?: return@withLock false
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (current.state == "paused") {
            val remaining = preferences.getLong(remainingKey(current), 0L)
            if (remaining <= 0L) return@withLock false
            val resumed = current.copy(alertAt = System.currentTimeMillis() + remaining, state = "scheduled")
            dao.putOccurrence(resumed)
            preferences.edit().remove(remainingKey(current)).apply()
            context.getSystemService(NotificationManager::class.java).cancel("timer:${tag(current)}", 1)
            arm(context, resumed)
            postFocusTimer(context, reminder, resumed)
        } else {
            if (current.state != "scheduled" || current.alertAt <= current.scheduledAt) return@withLock false
            val remaining = (current.alertAt - System.currentTimeMillis()).coerceAtLeast(1L)
            val paused = current.copy(state = "paused")
            alarmManager.cancel(broadcast(context, current, ALARM, ReminderAlarmReceiver::class.java))
            dao.putOccurrence(paused)
            preferences.edit().putLong(remainingKey(paused), remaining).apply()
            postFocusTimer(context, reminder, paused, pausedRemainingMillis = remaining)
        }
        true
    }

    private fun arm(context: Context, item: Occurrence) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val pending = broadcast(context, item, ALARM, ReminderAlarmReceiver::class.java)
        try {
            if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
                val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), pendingFlags)
                manager.setAlarmClock(AlarmManager.AlarmClockInfo(item.alertAt, show), pending)
                return
            }
        } catch (_: SecurityException) {
            // Access can change between the check and the scheduling call.
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.alertAt, pending)
    }

    private fun cancel(context: Context, item: Occurrence) {
        context.getSystemService(AlarmManager::class.java)
            .cancel(broadcast(context, item, ALARM, ReminderAlarmReceiver::class.java))
        context.getSystemService(NotificationManager::class.java).cancel(tag(item), 1)
        context.getSystemService(NotificationManager::class.java).cancel("timer:${tag(item)}", 1)
        context.getSystemService(NotificationManager::class.java).cancel(centerTag(item), 1)
        context.getSharedPreferences(FOCUS_PREFERENCES, Context.MODE_PRIVATE).edit().remove(tag(item))
            .remove(remainingKey(item)).apply()
    }

    suspend fun park(context: Context, key: Occurrence): Boolean = mutex.withLock {
        val dao = ReminderDatabase.get(context).reminders()
        val current = dao.occurrence(key.reminderId, key.scheduledAt) ?: return@withLock false
        if (current.state !in listOf("ringing", "parked") || current.alertAt != key.alertAt) return@withLock false
        val reminder = dao.getById(key.reminderId) ?: return@withLock false
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!post(context, reminder, current, fullScreen = false, parked = true, quiet = true)) return@withLock false
        withTimeoutOrNull(1_000L) {
            while (manager.activeNotifications.none { it.tag == centerTag(current) && it.id == 1 }) {
                delay(50L)
            }
            true
        } ?: return@withLock false
        dao.putOccurrence(current.copy(state = "parked"))
        manager.cancel(tag(key), 1)
        true
    }

    private fun postFocusTimer(context: Context, reminder: Reminder, item: Occurrence,
        pausedRemainingMillis: Long? = null) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = "daymark_focus"
        manager.createNotificationChannel(NotificationChannel(channel, "Focus timers", NotificationManager.IMPORTANCE_DEFAULT))
        val builder = android.app.Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (hideLockedDetails(context)) "Daymark focus timer" else reminder.title)
            .setContentText(pausedRemainingMillis?.let { "Paused · ${durationLabel(it)} left" }
                ?: "Focus timer · 5 min to extend")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(android.app.Notification.VISIBILITY_PRIVATE)
            .setWhen(if (pausedRemainingMillis == null) item.alertAt else System.currentTimeMillis())
            .setUsesChronometer(pausedRemainingMillis == null)
            .setChronometerCountDown(pausedRemainingMillis == null)
            .setContentIntent(PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), pendingFlags))
            .addAction(android.app.Notification.Action.Builder(null,
                if (pausedRemainingMillis == null) "Pause" else "Resume",
                broadcast(context, item, TOGGLE_TIMER, ReminderActionReceiver::class.java)).build())
        if (pausedRemainingMillis == null) {
            builder.setTimeoutAfter((item.alertAt - System.currentTimeMillis()).coerceAtLeast(1L))
            builder.addAction(android.app.Notification.Action.Builder(null, "+5 min",
                broadcast(context, item, EXTEND_TIMER, ReminderActionReceiver::class.java)).build())
        }
        builder.addAction(android.app.Notification.Action.Builder(null, "Done",
            broadcast(context, item, DONE, ReminderActionReceiver::class.java)).build())
        if (Build.VERSION.SDK_INT >= 36 && pausedRemainingMillis == null) {
            builder.extras.putBoolean(android.app.Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }
        try {
            manager.notify("timer:${tag(item)}", 1, builder.build())
        } catch (_: SecurityException) {
            // The alarm still ends the timer if notification permission was revoked.
        }
    }

    private fun post(context: Context, reminder: Reminder, item: Occurrence, fullScreen: Boolean, parked: Boolean = false, quiet: Boolean = false): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Reminder alerts", NotificationManager.IMPORTANCE_HIGH))
        val channel = if (quiet) SHADE_CHANNEL else CHANNEL
        if (quiet) manager.createNotificationChannel(
            NotificationChannel(SHADE_CHANNEL, "Moved reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Reminders moved from the full screen to the notification shade"
                setSound(null, null)
                enableVibration(false)
            }
        )
        val open = PendingIntent.getActivity(context, 0, alertIntent(context, item), pendingFlags)
        val hide = hideLockedDetails(context)
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val options = PendingIntent.getActivity(context, 0, alertIntent(context, item, options = true), pendingFlags)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(reminder.title)
            .setContentText(reminder.notes.ifBlank { reminder.listName })
            .setVisibility(if (hide) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .setPublicVersion(NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification).setContentTitle("Daymark reminder").build())
            .setCategory(if (reminder.fullscreen && !parked) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(if (reminder.fullscreen && !parked) open else options)
            .setOngoing(false)
            .addAction(0, "Done", broadcast(context, item, DONE, ReminderActionReceiver::class.java))
            .addAction(0, "10 min", broadcast(context, item, SNOOZE, ReminderActionReceiver::class.java))
            .addAction(0, "Remind later", options)
        if (fullScreen) notification.setFullScreenIntent(open, true)
        return try {
            manager.notify(if (parked) centerTag(item) else tag(item), 1, notification.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

internal fun hideLockedDetails(context: Context) =
    context.getSharedPreferences("daymark", Context.MODE_PRIVATE).getBoolean("hide_locked_details", false)

private val pendingFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
private fun tag(item: Occurrence) = "${item.reminderId}:${item.scheduledAt}"
private fun centerTag(item: Occurrence) = "center:${tag(item)}"
private fun keyUri(item: Occurrence, kind: String): Uri =
    Uri.parse("daymark://${kind.substringBefore('/')}/${item.reminderId}/${item.scheduledAt}/${item.alertAt}")

private fun Intent.occurrenceKey(): Occurrence? {
    val parts = data?.pathSegments ?: return null
    if (parts.size != 3) return null
    return Occurrence(parts[0].toLongOrNull() ?: return null, parts[1].toLongOrNull() ?: return null,
        parts[2].toLongOrNull() ?: return null)
}

internal fun alertKey(intent: Intent) = intent.occurrenceKey()
private fun alertIntent(context: Context, item: Occurrence, options: Boolean = false) =
    Intent(context, if (options) ReminderLaterActivity::class.java else ReminderAlertActivity::class.java)
        .setData(keyUri(item, if (options) "options" else "alert"))
        .apply { if (!options) addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP) }

private fun broadcast(context: Context, item: Occurrence, action: String, receiver: Class<*>): PendingIntent =
    PendingIntent.getBroadcast(context, 0, Intent(context, receiver).setAction(action)
        .setData(keyUri(item, action)), pendingFlags)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try { block() } finally { result.finish() }
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.occurrenceKey() ?: return
        runAsync { ReminderScheduler.fire(context, key) }
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.occurrenceKey() ?: return
        if (intent.action == EXTEND_TIMER) {
            runAsync { ReminderScheduler.extendFocusTimer(context, key) }
            return
        }
        if (intent.action == TOGGLE_TIMER) {
            runAsync { ReminderScheduler.toggleFocusTimer(context, key) }
            return
        }
        val until = when (intent.action) {
            DONE -> null
            SNOOZE -> System.currentTimeMillis() + 600_000L
            else -> intent.action?.substringAfter("later/", "")?.toLongOrNull()?.takeIf { it > System.currentTimeMillis() } ?: return
        }
        runAsync { ReminderScheduler.respond(context, key, until, centerOnly = until != null) }
    }
}

private fun remainingKey(item: Occurrence) = "remaining:${tag(item)}"

private fun durationLabel(millis: Long): String {
    val minutes = (millis + 59_999L) / 60_000L
    return if (minutes == 1L) "1 min" else "$minutes min"
}

internal data class ReminderPreset(val label: String, val at: Long)

internal fun reminderPresets(now: ZonedDateTime = ZonedDateTime.now()): List<ReminderPreset> {
    val today = now.toLocalDate()
    return listOf(
        "This evening" to today.atTime(18, 0).atZone(now.zone),
        "Tonight" to today.atTime(21, 0).atZone(now.zone),
        "Tomorrow" to today.plusDays(1).atTime(9, 0).atZone(now.zone)
    ).filter { it.second.isAfter(now) }.map { (label, time) -> ReminderPreset(label, time.toInstant().toEpochMilli()) }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runAsync { ReminderScheduler.restore(context) }
    }
}

fun nextOccurrence(dueAtMillis: Long, repeatRule: String): Long {
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(dueAtMillis).atZone(zone).toLocalDateTime()
    var next = start
    do {
        next = when (repeatRule) {
            "Weekly" -> next.plusWeeks(1)
            "Monthly" -> next.plusMonths(1).let {
                it.withDayOfMonth(minOf(start.dayOfMonth, it.toLocalDate().lengthOfMonth()))
            }
            else -> next.plusDays(1)
        }
        if (repeatRule == "Weekdays") {
            while (next.dayOfWeek.value >= 6) next = next.plusDays(1)
        }
    } while (next.atZone(zone).toInstant().toEpochMilli() <= System.currentTimeMillis())
    return next.atZone(zone).toInstant().toEpochMilli()
}
