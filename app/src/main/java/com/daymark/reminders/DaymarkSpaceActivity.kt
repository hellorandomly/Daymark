package com.daymark.reminders

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Entity(tableName = "space_entries")
data class SpaceEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val title: String = "",
    val body: String = "",
    val updatedAt: Long = 0
)

@Dao
interface SpaceDao {
    @Query("SELECT * FROM space_entries WHERE kind = :kind ORDER BY updatedAt DESC, id DESC")
    fun observe(kind: String): Flow<List<SpaceEntry>>

    @Upsert
    suspend fun save(entry: SpaceEntry)

    @Query("DELETE FROM space_entries WHERE id = :id")
    suspend fun delete(id: Long)
}

internal enum class SpaceKind(val label: String) {
    Scribble("Scribble"),
    Notes("Notes")
}

internal fun spaceIntent(context: Context, kind: SpaceKind) =
    Intent(context, DaymarkSpaceActivity::class.java).putExtra("kind", kind.name)

class DaymarkSpaceActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("daymark", MODE_PRIVATE) }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private var locked by mutableStateOf(false)
    private var unlocked by mutableStateOf(false)
    private var accessError by mutableStateOf<String?>(null)

    private val credential = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        unlocked = it.resultCode == RESULT_OK
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val kind = if (intent.getStringExtra("kind") == SpaceKind.Notes.name) SpaceKind.Notes else SpaceKind.Scribble
        val notes = kind == SpaceKind.Notes
        locked = notes && preferences.getBoolean("lock_notes", false)
        if (notes) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            DaymarkTheme(preferences.getBoolean("dark_appearance", false), alertPalette()) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (locked && !unlocked) {
                        Column(
                            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Notes locked", style = MaterialTheme.typography.headlineSmall)
                            Button(onClick = ::requestUnlock) { Text("Unlock with screen lock") }
                            accessError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            TextButton(onClick = { finish() }) { Text("Back to Daymark") }
                        }
                    } else {
                        SpacePage(kind, intent.getBooleanExtra("capture", false), locked)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ReminderScheduler.foreground = true
    }

    override fun onPause() {
        ReminderScheduler.foreground = false
        super.onPause()
    }

    override fun onStop() {
        unlocked = false
        super.onStop()
    }

    @Suppress("DEPRECATION")
    private fun requestUnlock() {
        val prompt = keyguard.createConfirmDeviceCredentialIntent("Unlock Daymark Notes", null)
        if (prompt == null) {
            accessError = "Set a screen lock in Android Settings to unlock Notes."
        } else {
            credential.launch(prompt)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SpacePage(kind: SpaceKind, quickCapture: Boolean, isLocked: Boolean) {
        val scribble = kind == SpaceKind.Scribble
        val dao = remember { ReminderDatabase.get(this).space() }
        val entries by remember(kind) { dao.observe(kind.name) }.collectAsStateWithLifecycle(emptyList())
        val scope = rememberCoroutineScope()
        var editing by remember { mutableStateOf<SpaceEntry?>(null) }
        var capture by rememberSaveable { mutableStateOf(quickCapture) }
        var confirmDelete by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        val entry = editing ?: if (capture) SpaceEntry(kind = kind.name) else null

        fun closeEditor() {
            editing = null
            capture = false
            confirmDelete = false
            error = null
        }

        fun changeEntry(operation: suspend () -> Unit) {
            if (saving) return
            saving = true
            error = null
            scope.launch {
                try {
                    operation()
                    closeEditor()
                    if (quickCapture) finish()
                } catch (failure: CancellationException) {
                    throw failure
                } catch (_: Exception) {
                    error = "Your changes could not be saved. Try again."
                } finally {
                    saving = false
                }
            }
        }

        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { finish() }) { Text("Back") }
                Spacer(Modifier.weight(1f))
                if (!scribble) TextButton(onClick = {
                    accessError = null
                    if (isLocked) {
                        preferences.edit().putBoolean("lock_notes", false).apply()
                        locked = false
                    } else if (keyguard.isDeviceSecure) {
                        preferences.edit().putBoolean("lock_notes", true).apply()
                        unlocked = false
                        locked = true
                    } else {
                        accessError = "Set a screen lock in Android Settings first."
                    }
                }) { Text(if (isLocked) "Turn off lock" else "Lock Notes") }
            }
            Text(kind.label, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
            accessError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { editing = SpaceEntry(kind = kind.name) },
                modifier = Modifier.padding(vertical = 12.dp)
            ) { Text(if (scribble) "Capture thought" else "New note") }
            if (entries.isEmpty()) {
                Text(if (scribble) "Capture a thought and a small next step." else "Save ideas, plans, and longer notes.")
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
            ) {
                items(entries, key = { it.id }) { item ->
                    Card(
                        onClick = { editing = item },
                        modifier = Modifier.fillMaxWidth().animateItem(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.title.ifBlank { "Untitled note" }, style = MaterialTheme.typography.titleMedium,
                                maxLines = 3, overflow = TextOverflow.Ellipsis)
                            if (item.body.isNotBlank()) Text(
                                if (scribble) "Next step: ${item.body}" else item.body,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (entry != null) {
            ModalBottomSheet(onDismissRequest = { if (!saving) closeEditor() },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                var title by remember(entry.id) { mutableStateOf(entry.title) }
                var body by remember(entry.id) { mutableStateOf(entry.body) }
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(if (scribble) "Capture a thought" else "Note", style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), enabled = !saving,
                        label = { Text(if (scribble) "Thought" else "Title") }, singleLine = !scribble)
                    OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), enabled = !saving,
                        label = { Text(if (scribble) "One small next step (optional)" else "Note") },
                        minLines = if (scribble) 2 else 5)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !saving && (title.isNotBlank() || (!scribble && body.isNotBlank())), onClick = {
                            val updated = entry.copy(title = title.trim(), body = body.trim(), updatedAt = System.currentTimeMillis())
                            changeEntry { dao.save(updated) }
                        }) { Text("Save") }
                        if (entry.id != 0L) TextButton(enabled = !saving, onClick = { confirmDelete = true }) { Text("Delete") }
                    }
                }
            }
            if (confirmDelete) AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(if (scribble) "Delete this thought?" else "Delete this note?") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDelete = false
                        changeEntry { dao.delete(entry.id) }
                    }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
            )
        }
    }
}
