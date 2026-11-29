package com.daymark.reminders

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val listName: String = "Inbox",
    val dueAtMillis: Long? = null,
    val allDay: Boolean = false,
    val repeatRule: String = "Never",
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val fullscreen: Boolean = false
)

@Entity(tableName = "occurrences", primaryKeys = ["reminderId", "scheduledAt"])
data class Occurrence(
    val reminderId: Long,
    val scheduledAt: Long,
    val alertAt: Long,
    val state: String = "scheduled"
)

@Entity(tableName = "custom_lists")
data class CustomList(@PrimaryKey val name: String)

val reminderLists = listOf("Inbox", "Personal", "Study", "Projects", "Home")
val repeatOptions = listOf("Never", "Daily", "Weekdays", "Weekly", "Monthly")
