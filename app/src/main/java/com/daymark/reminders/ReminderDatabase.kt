package com.daymark.reminders

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT name FROM custom_lists ORDER BY name COLLATE NOCASE")
    fun observeLists(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun addList(list: CustomList)

    @Query("UPDATE custom_lists SET name = :newName WHERE name = :oldName")
    suspend fun renameList(oldName: String, newName: String)

    @Query("UPDATE reminders SET listName = :newName WHERE listName = :oldName")
    suspend fun renameListAssignments(oldName: String, newName: String)

    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, dueAtMillis IS NULL ASC, dueAtMillis ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Reminder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(reminder: Reminder): Long

    @Update
    suspend fun update(reminder: Reminder)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM occurrences WHERE reminderId = :id AND scheduledAt = :scheduledAt")
    suspend fun occurrence(id: Long, scheduledAt: Long): Occurrence?

    @Query("SELECT * FROM occurrences WHERE reminderId = :id")
    suspend fun occurrences(id: Long): List<Occurrence>

    @Query("SELECT * FROM occurrences WHERE state = 'ringing' ORDER BY alertAt, reminderId")
    fun observeRinging(): Flow<List<Occurrence>>

    @Query("SELECT * FROM occurrences WHERE state = 'parked' ORDER BY alertAt DESC")
    fun observeParked(): Flow<List<Occurrence>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putOccurrence(value: Occurrence)

    @Query("DELETE FROM occurrences WHERE reminderId = :id AND scheduledAt = :scheduledAt")
    suspend fun removeOccurrence(id: Long, scheduledAt: Long)
}

@Database(entities = [Reminder::class, Occurrence::class, CustomList::class, SpaceEntry::class], version = 3, exportSchema = false)
abstract class ReminderDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao
    abstract fun space(): SpaceDao

    companion object {
        @Volatile private var instance: ReminderDatabase? = null

        fun get(context: Context): ReminderDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ReminderDatabase::class.java,
                "daymark.db"
            ).addMigrations(object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE reminders ADD COLUMN fullscreen INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("CREATE TABLE occurrences (reminderId INTEGER NOT NULL, scheduledAt INTEGER NOT NULL, alertAt INTEGER NOT NULL, state TEXT NOT NULL, PRIMARY KEY(reminderId, scheduledAt))")
                    db.execSQL("CREATE TABLE custom_lists (name TEXT NOT NULL PRIMARY KEY)")
                }
            }, object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE space_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kind TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                }
            }).build().also { instance = it }
        }
    }
}
