package com.daymark.reminders

import android.Manifest
import androidx.lifecycle.lifecycleScope
import androidx.room.withTransaction
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DarkDaymark = compositionLocalOf { false }
private val LocalPalette = compositionLocalOf { DaymarkPalette.Lilac }

private object DaymarkColors {
    val canvas: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFF12201F) else Color(0xFFF1F5F3)
    val ink: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFFE8F2EE) else Color(0xFF193331)
    val muted: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFFA8C0B9) else Color(0xFF6D827E)
    val violet: Color
        @Composable get() = if (DarkDaymark.current) LocalPalette.current.dark else LocalPalette.current.light
    val violetDark: Color
        @Composable get() = if (DarkDaymark.current) androidx.compose.ui.graphics.lerp(violet, Color.White, .25f)
            else androidx.compose.ui.graphics.lerp(violet, Color.Black, .23f)
    val lilac: Color
        @Composable get() = androidx.compose.ui.graphics.lerp(canvas, violet, if (DarkDaymark.current) .19f else .12f)
    val lilacDeep: Color
        @Composable get() = androidx.compose.ui.graphics.lerp(canvas, violet, if (DarkDaymark.current) .37f else .23f)
    val coral: Color
        @Composable get() = androidx.compose.ui.graphics.lerp(canvas, LocalPalette.current.warm, if (DarkDaymark.current) .26f else .48f)
    val butter: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFF705165) else Color(0xFFFFE8B4)
    val mint: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFF294C46) else Color(0xFFD9F0E3)
    val card: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFF1D302E) else Color(0xFFFCFDFC)
    val line: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFF38514C) else Color(0xFFD7E3DE)
    val white: Color
        @Composable get() = if (DarkDaymark.current) Color(0xFF29413D) else Color(0xFFFFFFFF)
}

private enum class MainTab(val label: String) {
    Today("Today"), Upcoming("Upcoming"), Lists("Lists")
}

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        ReminderScheduler.foreground = true
        lifecycleScope.launch { ReminderScheduler.restore(this@MainActivity) }
    }

    override fun onPause() {
        ReminderScheduler.foreground = false
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val preferences = getSharedPreferences("daymark", MODE_PRIVATE)
            var darkTheme by remember { mutableStateOf(preferences.getBoolean("dark_appearance", false)) }
            var palette by remember { mutableStateOf(alertPalette()) }
            DaymarkTheme(darkTheme, palette) {
                DaymarkApp(onPaletteChange = {
                    palette = it
                    preferences.edit().putString("palette", it.name).apply()
                }, onDarkThemeChange = { enabled ->
                    darkTheme = enabled
                    preferences.edit().putBoolean("dark_appearance", enabled).apply()
                })
            }
        }
    }
}

@Composable
internal fun DaymarkTheme(darkTheme: Boolean, palette: DaymarkPalette, content: @Composable () -> Unit) {
    CompositionLocalProvider(DarkDaymark provides darkTheme, LocalPalette provides palette) {
        val scheme = if (darkTheme) darkColorScheme(
            primary = DaymarkColors.violet, onPrimary = Color(0xFF25172B),
            surface = DaymarkColors.card, onSurface = DaymarkColors.ink,
            onSurfaceVariant = DaymarkColors.muted, background = DaymarkColors.canvas
        ) else lightColorScheme(
            primary = DaymarkColors.violet,
            onPrimary = Color.White,
            background = DaymarkColors.canvas,
            surface = DaymarkColors.card,
            onSurface = DaymarkColors.ink,
            onSurfaceVariant = DaymarkColors.muted
        )
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
private fun DaymarkApp(onPaletteChange: (DaymarkPalette) -> Unit, onDarkThemeChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val dao = remember { ReminderDatabase.get(context).reminders() }
    val reminders by dao.observeAll().collectAsState(initial = emptyList())
    val parked by dao.observeParked().collectAsState(initial = emptyList())
    val customLists by dao.observeLists().collectAsState(initial = emptyList())
    val lists = (reminderLists + customLists + reminders.map { it.listName }).distinct()
    var listDialog by remember { mutableStateOf(false) }
    var listToRename by remember { mutableStateOf<String?>(null) }
    var listDraft by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(MainTab.Today) }
    var selectedList by remember { mutableStateOf("All lists") }
    var showCompleted by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var quickText by remember { mutableStateOf("") }
    var stripSchedule by remember { mutableStateOf(false) }
    var voiceOpen by remember { mutableStateOf(false) }
    val fast = remember(quickText, reminders) { parseQuickInput(quickText, reminders) }
    var systemGuess by remember(quickText) { mutableStateOf<QuickInput?>(null) }
    LaunchedEffect(quickText) {
        if (Build.VERSION.SDK_INT >= 29 && fast.dueAtMillis == null && quickText.length >= 6) {
            kotlinx.coroutines.delay(300)
            systemGuess = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val classifier = context.getSystemService(android.view.textclassifier.TextClassificationManager::class.java)?.textClassifier
                runCatching {
                    val request = android.view.textclassifier.TextLinks.Request.Builder(quickText).build()
                    val link = classifier?.generateLinks(request)?.links?.firstOrNull {
                        it.getEntity(0) in listOf("date", "datetime")
                    } ?: return@runCatching null
                    val classification = classifier.classifyText(android.view.textclassifier.TextClassification.Request.Builder(
                        quickText, link.start, link.end).build())
                    @Suppress("DEPRECATION")
                    val millis = classification.intent?.getLongExtra("beginTime", 0L)
                        ?.takeIf { it > System.currentTimeMillis() } ?: return@runCatching null
                    QuickInput(quickText.removeRange(link.start, link.end).trim().ifBlank { quickText }, millis, true)
                }.getOrNull()
            }
        }
    }
    val parsedQuick = systemGuess ?: fast
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val preferences = remember { context.getSharedPreferences("daymark", android.content.Context.MODE_PRIVATE) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val today = LocalDate.now()
    val incomplete = reminders.filterNot { it.isCompleted }
    val completed = reminders.filter { it.isCompleted }
    val visibleItems = when (tab) {
        MainTab.Today -> incomplete.filter { reminder ->
            reminder.dueAtMillis == null || reminder.dueAtMillis.toLocalDate() <= today
        }
        MainTab.Upcoming -> incomplete.filter { reminder ->
            reminder.dueAtMillis?.toLocalDate()?.isAfter(today) == true
        }
        MainTab.Lists -> incomplete.filter { selectedList == "All lists" || it.listName == selectedList }
    }
    val doneItems = when (tab) {
        MainTab.Today -> completed.filter { it.dueAtMillis == null || it.dueAtMillis.toLocalDate() <= today }
        MainTab.Upcoming -> completed.filter { it.dueAtMillis?.toLocalDate()?.isAfter(today) == true }
        MainTab.Lists -> completed.filter { selectedList == "All lists" || it.listName == selectedList }
    }

    fun saveReminder(existing: Reminder?, title: String, notes: String, list: String, dueAt: Long?, allDay: Boolean, repeat: String, fullscreen: Boolean) {
        scope.launch {
            val updated = (existing ?: Reminder(title = title)).copy(
                title = title.trim(),
                notes = notes.trim(),
                listName = list,
                dueAtMillis = dueAt,
                allDay = allDay,
                repeatRule = repeat,
                fullscreen = fullscreen
            )
            ReminderScheduler.save(context, updated)
            if (dueAt != null) {
                preferences.edit().putBoolean("prefer_fullscreen", fullscreen).apply()
                requestNotifications()
                if (fullscreen && !ReminderScheduler.canUseFullscreen(context)) {
                    settingsOpen = true
                }
            }
            editorOpen = false
            editingReminder = null
        }
    }

    fun quickAdd() {
        val parsed = if (stripSchedule) QuickInput(parsedQuick.title, null, false) else parsedQuick
        if (parsed.title.isBlank()) return
        scope.launch {
            val list = if (tab == MainTab.Lists && selectedList != "All lists") selectedList else "Inbox"
            val reminder = Reminder(title = parsed.title, listName = list, dueAtMillis = parsed.dueAtMillis, allDay = parsed.dueAtMillis != null && !parsed.hasTime)
            val fullscreen = parsed.dueAtMillis != null
            ReminderScheduler.save(context, reminder.copy(fullscreen = fullscreen))
            if (parsed.dueAtMillis != null) requestNotifications()
            if (fullscreen && !ReminderScheduler.canUseFullscreen(context)) settingsOpen = true
            quickText = ""
        }
    }

    val activeItems = if (showCompleted) doneItems else visibleItems
    val highlight = if (!showCompleted && tab == MainTab.Today) activeItems.firstOrNull { it.dueAtMillis != null } else null
    fun setCompleted(reminder: Reminder, checked: Boolean) {
        scope.launch {
            if (!checked) {
                ReminderScheduler.save(context, reminder.copy(isCompleted = false))
                return@launch
            }
            ReminderScheduler.completeFromList(context, reminder)
            if (reminder.repeatRule == "Never" &&
                snackbar.showSnackbar("Reminder completed", "Undo") == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                ReminderScheduler.save(context, reminder.copy(isCompleted = false))
            }
        }
    }
    val pageReveal = remember { Animatable(1f) }
    val pageDeparture = remember { Animatable(1f) }
    var dockTab by remember { mutableStateOf(MainTab.Today) }
    var tabDirection by remember { mutableIntStateOf(0) }
    LaunchedEffect(dockTab) {
        if (dockTab != tab) {
            pageDeparture.animateTo(0f, tween(95))
            tabDirection = if (dockTab.ordinal > tab.ordinal) 1 else -1
            pageReveal.snapTo(0f)
            tab = dockTab
            pageDeparture.snapTo(1f)
            pageReveal.animateTo(1f, spring(dampingRatio = .73f, stiffness = 340f))
        } else {
            pageDeparture.snapTo(1f)
            pageReveal.snapTo(1f)
        }
    }
    androidx.compose.material3.Scaffold(
        containerColor = DaymarkColors.canvas,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        bottomBar = { DaymarkActionBar(
            onAdd = { editingReminder = null; quickText = ""; editorOpen = true },
            onSearch = { searchOpen = true },
            onMore = { moreOpen = true }
        ) }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().blur(if (editorOpen) 18.dp else 0.dp).dockBackdrop(innerPadding.calculateBottomPadding())) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                translationX = tabDirection * (1f - pageReveal.value) * 38.dp.toPx()
                alpha = (pageDeparture.value * (.38f + pageReveal.value * .62f)).coerceIn(0f, 1f)
                scaleX = .985f + .015f * pageReveal.value
                scaleY = scaleX
            }.background(
                Brush.verticalGradient(listOf(DaymarkColors.lilac.copy(alpha = .82f), DaymarkColors.canvas, DaymarkColors.coral.copy(alpha = .72f)))
            ),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp,
                top = innerPadding.calculateTopPadding() + 18.dp, bottom = innerPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            item {
                HeaderBlock(
                    tab = tab,
                    activeCount = visibleItems.size,
                    onSettings = { settingsOpen = true }
                )
            }
            item {
                DaymarkNavigation(tab = dockTab, onSelect = { dockTab = it })
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreActionCard("Scribble", Icons.Outlined.Edit,
                        { context.startActivity(spaceIntent(context, SpaceKind.Scribble)) }, Modifier.weight(1f))
                    MoreActionCard("Notes", Icons.Outlined.Article,
                        { context.startActivity(spaceIntent(context, SpaceKind.Notes)) }, Modifier.weight(1f))
                }
            }
            item {
                QuickAddCard(
                    value = quickText,
                    onValueChange = { quickText = it; stripSchedule = false },
                    onAdd = ::quickAdd,
                    onDetails = { editingReminder = null; editorOpen = true }
                )
            }
            if (quickText.isBlank()) item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        onClick = { voiceOpen = true }, shape = RoundedCornerShape(50), color = DaymarkColors.lilac.copy(alpha = .84f),
                        border = BorderStroke(1.dp, DaymarkColors.white.copy(alpha = .76f))
                    ) {
                        Row(Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = DaymarkColors.violet, modifier = Modifier.size(15.dp))
                            Text("Speak", color = DaymarkColors.violetDark, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Try “tomorrow at 4 pm”", color = DaymarkColors.muted, fontSize = 11.sp)
                }
            }
            if (parsedQuick.dueAtMillis != null && !stripSchedule) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDueAt(parsedQuick.dueAtMillis, !parsedQuick.hasTime), color = DaymarkColors.violetDark)
                        TextButton(onClick = { editingReminder = null; editorOpen = true }) { Text("Edit") }
                        TextButton(onClick = { stripSchedule = true }) { Text("Remove") }
                    }
                }
            }
            if (parked.isNotEmpty() && tab == MainTab.Today && !showCompleted) {
                item {
                    SectionHeading("In notification center", "${parked.size} parked")
                }
                items(parked, key = { "parked-${it.reminderId}-${it.scheduledAt}" }) { occurrence ->
                    val reminder = reminders.firstOrNull { it.id == occurrence.reminderId }
                    if (reminder != null) ParkedReminderCard(reminder, occurrence)
                }
            }
            if (tab == MainTab.Lists) {
                item {
                    ListOverview(lists, selectedList, incomplete, onSelect = { selectedList = it })
                    Row {
                        TextButton(onClick = { listToRename = null; listDraft = ""; listDialog = true }) { Text("New list") }
                        if (selectedList in customLists) TextButton(onClick = {
                            listToRename = selectedList
                            listDraft = selectedList
                            listDialog = true
                        }) { Text("Rename list") }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showCompleted) "Completed" else when (tab) {
                            MainTab.Today -> "Your reminders"
                            MainTab.Upcoming -> "Coming up"
                            MainTab.Lists -> if (selectedList == "All lists") "All reminders" else selectedList
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DaymarkColors.ink
                    )
                    TextButton(onClick = { showCompleted = !showCompleted }) {
                        Text(if (showCompleted) "To do" else "Completed", color = DaymarkColors.violet, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (highlight != null) {
                item(key = highlight.id) {
                    NextReminderCard(highlight, onDone = { setCompleted(highlight, true) }) {
                        editingReminder = highlight
                        editorOpen = true
                    }
                }
            }
            val displayItems = activeItems.filter { it.id != highlight?.id }
            if (activeItems.isEmpty()) {
                item { EmptyState(tab = tab, selectedList = selectedList, completed = showCompleted) }
            } else {
                val groups = if (tab == MainTab.Upcoming) {
                    displayItems.groupBy { it.dueAtMillis?.let(::formatDateOnly) }
                } else mapOf(null to displayItems)
                groups.forEach { (day, remindersForDay) ->
                    if (day != null) item { Text(day, color = DaymarkColors.violetDark, fontWeight = FontWeight.Bold) }
                    items(remindersForDay, key = { it.id }) { reminder ->
                    ReminderCard(
                        modifier = Modifier.animateItem(),
                        reminder = reminder,
                        onToggle = { checked -> setCompleted(reminder, checked) },
                        onOpen = { editingReminder = reminder; editorOpen = true }
                    )
                    }
                }
            }
        }
    }

        }
    if (voiceOpen) {
        VoiceCapture(onDismiss = { voiceOpen = false }, onUse = {
            quickText = it
            stripSchedule = false
            voiceOpen = false
        })
    }
    if (moreOpen) {
        DaymarkMoreSheet(
            currentTab = tab,
            completedVisible = showCompleted,
            onDismiss = { moreOpen = false },
            onSection = { selected ->
                dockTab = selected
                moreOpen = false
            },
            onCompleted = {
                showCompleted = !showCompleted
                moreOpen = false
            },
            onSettings = {
                moreOpen = false
                settingsOpen = true
            },
            onSearch = {
                moreOpen = false
                searchOpen = true
            }
        )
    }
    if (searchOpen) {
        ReminderSearchDialog(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            reminders = reminders.filterNot { it.isCompleted },
            onDismiss = { searchOpen = false; searchQuery = "" },
            onComplete = { setCompleted(it, true) },
            onOpen = { reminder ->
                searchOpen = false
                searchQuery = ""
                editingReminder = reminder
                editorOpen = true
            }
        )
    }
    if (editorOpen) {
        ReminderEditor(
            existing = editingReminder,
            lists = lists,
            draft = if (editingReminder == null && quickText.isNotBlank())
                (if (stripSchedule) parsedQuick.copy(dueAtMillis = null) else parsedQuick) else null,
            suggestedList = if (tab == MainTab.Lists && selectedList != "All lists") selectedList else "Inbox",
            onDismiss = { editorOpen = false; editingReminder = null },
            onSave = { title, notes, list, dueAt, allDay, repeat, fullscreen ->
                if (editingReminder == null) quickText = ""
                saveReminder(editingReminder, title, notes, list, dueAt, allDay, repeat, fullscreen)
            },
            onDelete = { reminder ->
                scope.launch {
                    ReminderScheduler.delete(context, reminder.id)
                    editorOpen = false
                    editingReminder = null
                }
            }
        )
    }

    if (listDialog) {
        val name = listDraft.trim()
        val valid = name.isNotEmpty() && (lists + "All lists").none { it.equals(name, ignoreCase = true) }
        AlertDialog(onDismissRequest = { listDialog = false },
            title = { Text(if (listToRename == null) "New list" else "Rename list") },
            text = { OutlinedTextField(listDraft, { listDraft = it.take(45) }, label = { Text("List name") }, singleLine = true) },
            confirmButton = { TextButton(enabled = valid, onClick = {
                val old = listToRename
                listDialog = false
                scope.launch {
                    ReminderDatabase.get(context).withTransaction {
                        if (old == null) dao.addList(CustomList(name))
                        else {
                            dao.renameList(old, name)
                            dao.renameListAssignments(old, name)
                        }
                    }
                    selectedList = name
                }
            }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { listDialog = false }) { Text("Cancel") } }
        )
    }

    if (settingsOpen) {
        PermissionSettingsDialog(
            darkTheme = DarkDaymark.current,
            onPaletteChange = onPaletteChange,
            onDarkThemeChange = onDarkThemeChange,
            onDismiss = { settingsOpen = false }
        )
    }
}

@Composable
private fun HeaderBlock(tab: MainTab, activeCount: Int, onSettings: () -> Unit) {
    val dateText = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE  |  MMMM d", Locale.getDefault()))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(dateText.uppercase(Locale.getDefault()), color = DaymarkColors.violetDark, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(DaymarkColors.white.copy(alpha = .58f))
                        .border(1.dp, DaymarkColors.white.copy(alpha = .75f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp))
                Text(
                    when (tab) {
                        MainTab.Today -> "Today"
                        MainTab.Upcoming -> "Upcoming"
                        MainTab.Lists -> "Lists"
                    },
                    color = DaymarkColors.ink,
                    fontSize = 35.sp,
                    lineHeight = 39.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.2).sp
                )
            }
            IconButton(onClick = onSettings, modifier = Modifier.size(50.dp).shadow(7.dp, CircleShape).clip(CircleShape)
                .background(Brush.linearGradient(listOf(DaymarkColors.lilacDeep, DaymarkColors.white.copy(alpha = .88f))))
                .border(1.dp, DaymarkColors.white.copy(alpha = .9f), CircleShape)) {
                Icon(Icons.Outlined.Settings, contentDescription = "Reminder settings", tint = DaymarkColors.violetDark, modifier = Modifier.size(21.dp))
            }
        }
        Text(
            when (tab) {
                MainTab.Today -> if (activeCount == 1) "1 reminder today" else "$activeCount reminders today"
                MainTab.Upcoming -> if (activeCount == 1) "1 scheduled reminder" else "$activeCount scheduled reminders"
                MainTab.Lists -> "Browse reminders by list"
            },
            color = DaymarkColors.muted,
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
    }
}

@Composable
private fun NextReminderCard(reminder: Reminder, onDone: () -> Unit, onOpen: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .shadow(10.dp, RoundedCornerShape(26.dp), ambientColor = DaymarkColors.violet.copy(alpha = .17f), spotColor = DaymarkColors.violet.copy(alpha = .15f))
            .background(Brush.linearGradient(listOf(DaymarkColors.lilacDeep, DaymarkColors.coral, DaymarkColors.butter)))
            .border(1.dp, DaymarkColors.white.copy(alpha = .72f), RoundedCornerShape(26.dp)).clickable(onClick = onOpen)
            .padding(horizontal = 19.dp, vertical = 18.dp)
    ) {
        Box(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(79.dp)
                .clip(CircleShape).background(DaymarkColors.white.copy(alpha = .38f)),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = onDone, modifier = Modifier.size(50.dp).clip(CircleShape).background(DaymarkColors.butter)) {
                Icon(Icons.Outlined.Check, contentDescription = "Complete reminder", tint = DaymarkColors.violetDark, modifier = Modifier.size(24.dp))
            }
        }
        Column(modifier = Modifier.fillMaxWidth(.72f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val due = reminder.dueAtMillis ?: return@Column
            Text(if (due < System.currentTimeMillis()) "Overdue" else "Next reminder", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = DaymarkColors.ink)
            Text(
                reminder.title,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                color = DaymarkColors.ink,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(formatDueAt(due, reminder.allDay), fontSize = 12.sp, color = DaymarkColors.violetDark)
        }
    }
}

@Composable
private fun QuickAddCard(value: String, onValueChange: (String) -> Unit, onAdd: () -> Unit, onDetails: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(25.dp), ambientColor = DaymarkColors.violet.copy(alpha = .16f), spotColor = DaymarkColors.violet.copy(alpha = .12f))
            .clip(RoundedCornerShape(25.dp)).background(Brush.linearGradient(listOf(DaymarkColors.card.copy(alpha = .91f), DaymarkColors.lilac.copy(alpha = .78f))))
            .border(1.dp, DaymarkColors.white.copy(alpha = .88f), RoundedCornerShape(25.dp)).padding(start = 14.dp, end = 9.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(DaymarkColors.lilacDeep.copy(alpha = .82f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = DaymarkColors.violetDark, modifier = Modifier.size(22.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Remind me to...", color = DaymarkColors.muted.copy(alpha = .88f), fontSize = 14.sp) },
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = DaymarkColors.ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = DaymarkColors.violet
            )
        )
        if (value.isNotBlank()) {
            IconButton(onClick = onAdd, modifier = Modifier.size(42.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Brush.linearGradient(listOf(DaymarkColors.violet, DaymarkColors.violetDark)))) {
                Icon(Icons.Outlined.Check, contentDescription = "Save reminder", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        } else {
            IconButton(onClick = onDetails, modifier = Modifier.size(42.dp).clip(CircleShape).background(DaymarkColors.white.copy(alpha = .78f))) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = "Add reminder details", tint = DaymarkColors.violetDark, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun ListOverview(lists: List<String>, selected: String, open: List<Reminder>, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        (listOf("All lists") + lists).forEachIndexed { index, name ->
            val chosen = selected == name
            val tint = when (index % 4) {
                0 -> DaymarkColors.lilac
                1 -> DaymarkColors.butter
                2 -> DaymarkColors.mint
                else -> DaymarkColors.coral
            }
            Surface(
                onClick = { onSelect(name) },
                shape = RoundedCornerShape(22.dp),
                color = if (chosen) DaymarkColors.lilacDeep.copy(alpha = .86f) else DaymarkColors.white.copy(alpha = .74f),
                border = BorderStroke(if (chosen) 1.5.dp else 1.dp, if (chosen) DaymarkColors.violet.copy(alpha = .48f) else DaymarkColors.white.copy(alpha = .9f)),
                shadowElevation = if (chosen) 5.dp else 1.dp
            ) {
                Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val foreground = DaymarkColors.ink
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(13.dp)).background(tint), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Inbox, contentDescription = null, modifier = Modifier.size(15.dp), tint = DaymarkColors.ink)
                    }
                    Text(name, modifier = Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = foreground)
                    Text((if (name == "All lists") open.size else open.count { it.listName == name }).toString(),
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DaymarkColors.violetDark,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(DaymarkColors.white.copy(alpha = .78f)).padding(horizontal = 10.dp, vertical = 5.dp))

                }
            }
        }
    }
}

@Composable
private fun ReminderCard(reminder: Reminder, onToggle: (Boolean) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val dueLabel = reminder.dueAtMillis?.let { formatDueAt(it, reminder.allDay) }
    val pastDue = !reminder.isCompleted && reminder.dueAtMillis?.let { it < System.currentTimeMillis() } == true
    Row(
        modifier = modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(23.dp), ambientColor = DaymarkColors.violet.copy(alpha = .1f), spotColor = DaymarkColors.violet.copy(alpha = .08f))
            .clip(RoundedCornerShape(23.dp)).background(DaymarkColors.card.copy(alpha = .84f))
            .border(1.dp, DaymarkColors.white.copy(alpha = .9f), RoundedCornerShape(23.dp))
            .clickable(onClick = onOpen).padding(start = 10.dp, end = 15.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = reminder.isCompleted,
            onCheckedChange = onToggle,
            modifier = Modifier.size(42.dp),
            colors = CheckboxDefaults.colors(
                checkedColor = DaymarkColors.violet,
                uncheckedColor = Color(0xFFB9B6C2),
                checkmarkColor = Color.White
            )
        )
        Column(modifier = Modifier.weight(1f).padding(start = 5.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                reminder.title,
                color = if (reminder.isCompleted) DaymarkColors.muted else DaymarkColors.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (reminder.notes.isNotBlank()) {
                Text(reminder.notes, color = DaymarkColors.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                if (dueLabel != null) {
                    Text(dueLabel, color = if (pastDue) Color(0xFFC85348) else DaymarkColors.violetDark, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                if (reminder.repeatRule != "Never") {
                    Icon(Icons.Outlined.Repeat, contentDescription = "Repeats ${reminder.repeatRule.lowercase()}", tint = DaymarkColors.muted, modifier = Modifier.size(13.dp))
                }
                Text(reminder.listName, color = DaymarkColors.muted, fontSize = 11.sp)
            }
        }
        if (reminder.dueAtMillis != null) {
            Icon(Icons.Outlined.Alarm, contentDescription = "Reminder scheduled", tint = if (pastDue) Color(0xFFC85348) else DaymarkColors.muted.copy(alpha = .75f), modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun EmptyState(tab: MainTab, selectedList: String, completed: Boolean) {
    val title = when {
        completed -> "Nothing checked off yet"
        tab == MainTab.Upcoming -> "Your future is looking clear"
        tab == MainTab.Lists && selectedList != "All lists" -> "This list is taking a breather"
        else -> "A little room in your day"
    }
    val subtitle = when {
        completed -> "Finished reminders will gather here."
        tab == MainTab.Upcoming -> "Reminders with a later date will show up here."
        else -> "Add a reminder above when something comes to mind."
    }
    Column(
        modifier = Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(28.dp), ambientColor = DaymarkColors.violet.copy(alpha = .1f), spotColor = DaymarkColors.violet.copy(alpha = .08f))
            .clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(DaymarkColors.white.copy(alpha = .88f), DaymarkColors.lilac.copy(alpha = .82f), DaymarkColors.coral.copy(alpha = .48f))))
            .border(1.dp, DaymarkColors.white.copy(alpha = .94f), RoundedCornerShape(28.dp)).padding(horizontal = 22.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(60.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Brush.linearGradient(listOf(DaymarkColors.lilacDeep, DaymarkColors.coral))), contentAlignment = Alignment.Center) {
            Icon(if (completed) Icons.Outlined.Checklist else Icons.Outlined.AutoAwesome, contentDescription = null, tint = DaymarkColors.violet, modifier = Modifier.size(25.dp))
        }
        Text(title, fontWeight = FontWeight.Bold, color = DaymarkColors.ink, fontSize = 16.sp)
        Text(subtitle, color = DaymarkColors.muted, fontSize = 13.sp)
    }
}

@Composable
private fun DaymarkNavigation(tab: MainTab, onSelect: (MainTab) -> Unit) {
    val tabs = MainTab.entries
    val currentTab by androidx.compose.runtime.rememberUpdatedState(tab)
    val select by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val settledPosition by animateFloatAsState(
        dragPosition ?: tab.ordinal.toFloat(),
        if (dragPosition == null) spring(dampingRatio = .62f, stiffness = 460f) else snap(),
        label = "Dock selection"
    )
    val pill = RoundedCornerShape(50)
    val selectedText = if (DarkDaymark.current) Color(0xFF291638) else Color.White
    val glassAlpha = if (Build.VERSION.SDK_INT >= 31) .64f else .94f
    Box(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .shadow(12.dp, pill, clip = false)
            .clip(pill)
            .background(Brush.verticalGradient(listOf(DaymarkColors.white.copy(alpha = glassAlpha), DaymarkColors.card.copy(alpha = glassAlpha))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .34f), DaymarkColors.line.copy(alpha = .6f))), pill)
            .padding(5.dp)
    ) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().selectableGroup().pointerInput(direction) {
                val segment = size.width.toFloat() / tabs.size
                if (segment <= 0f) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragPosition = currentTab.ordinal.toFloat() },
                    onDragEnd = {
                        dragPosition?.let { select(tabs[it.roundToInt().coerceIn(tabs.indices)]) }
                        dragPosition = null
                    },
                    onDragCancel = { dragPosition = null },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        dragPosition = ((dragPosition ?: currentTab.ordinal.toFloat()) + direction * delta / segment)
                            .coerceIn(0f, tabs.lastIndex.toFloat())
                    }
                )
            }
        ) {
            val segment = maxWidth / tabs.size
            val position = dragPosition ?: settledPosition
            Box(Modifier.offset(x = segment * position).width(segment).height(52.dp).clip(pill)
                .background(Brush.verticalGradient(listOf(DaymarkColors.violet, DaymarkColors.violetDark))))
            Row(Modifier.fillMaxWidth()) {
            MainTab.entries.forEach { item ->
                val selected = item == tab
                val tint = if (position.roundToInt() == item.ordinal) selectedText else DaymarkColors.ink
                val icon = when (item) {
                    MainTab.Today -> Icons.Outlined.Today
                    MainTab.Upcoming -> Icons.Outlined.CalendarMonth
                    MainTab.Lists -> Icons.Outlined.Inbox
                }
                Column(
                    Modifier.weight(1f).height(52.dp).clip(pill)
                        .selectable(selected, role = Role.Tab, onClick = { onSelect(item) }),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    Text(item.label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            }
        }
    }
}

@Composable
private fun DaymarkActionBar(onAdd: () -> Unit, onSearch: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 10.dp)
            .shadow(16.dp, RoundedCornerShape(30.dp), spotColor = DaymarkColors.violet.copy(alpha = .12f))
            .clip(RoundedCornerShape(30.dp))
            .background(DaymarkColors.card.copy(alpha = .96f))
            .border(1.dp, DaymarkColors.white, RoundedCornerShape(30.dp))
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionBarItem("Add", Icons.Outlined.Add, onAdd, Modifier.weight(1f))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            IconButton(
                onClick = onSearch,
                modifier = Modifier.size(56.dp).shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(DaymarkColors.violet, DaymarkColors.violetDark)))
                    .border(2.dp, DaymarkColors.card, CircleShape)
            ) {
                Icon(Icons.Outlined.Search, contentDescription = "Search reminders", tint = Color.White, modifier = Modifier.size(25.dp))
            }
        }
        ActionBarItem("More", Icons.Outlined.MoreHoriz, onMore, Modifier.weight(1f))
    }
}

@Composable
private fun ActionBarItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier.height(54.dp), color = Color.Transparent,
        shape = RoundedCornerShape(18.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, contentDescription = null, tint = DaymarkColors.ink, modifier = Modifier.size(20.dp))
            Text(label, color = DaymarkColors.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaymarkMoreSheet(currentTab: MainTab, completedVisible: Boolean,
    onDismiss: () -> Unit,
    onSection: (MainTab) -> Unit, onCompleted: () -> Unit, onSettings: () -> Unit,
    onSearch: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = DaymarkColors.canvas,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
            .padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your day, your way", color = DaymarkColors.muted, fontSize = 11.sp,
                letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Text("Go to", color = DaymarkColors.ink, fontSize = 30.sp,
                fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
            MainTab.entries.forEachIndexed { index, section ->
                val description = when (section) {
                    MainTab.Today -> "Everything ready for today"
                    MainTab.Upcoming -> "A calmer view of what’s ahead"
                    MainTab.Lists -> "Your projects, grouped your way"
                }
                Surface(onClick = { onSection(section) }, shape = RoundedCornerShape(21.dp),
                    color = if (section == currentTab) DaymarkColors.lilacDeep else DaymarkColors.card,
                    border = BorderStroke(1.dp, DaymarkColors.line)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                            .background(listOf(DaymarkColors.mint, DaymarkColors.butter, DaymarkColors.coral)[index])) {
                            Icon(when (section) {
                                MainTab.Today -> Icons.Outlined.Today
                                MainTab.Upcoming -> Icons.Outlined.CalendarMonth
                                MainTab.Lists -> Icons.Outlined.Inbox
                            }, contentDescription = null, tint = DaymarkColors.ink, modifier = Modifier.align(Alignment.Center))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(section.label, color = DaymarkColors.ink, fontWeight = FontWeight.Bold)
                            Text(description, color = DaymarkColors.muted, fontSize = 12.sp)
                        }
                        if (section == currentTab) Text("HERE", color = DaymarkColors.violetDark,
                            fontSize = 9.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MoreActionCard(if (completedVisible) "Open reminders" else "Completed", Icons.Outlined.Checklist,
                    onCompleted, Modifier.weight(1f))
                MoreActionCard("Search", Icons.Outlined.Search, onSearch, Modifier.weight(1f))
            }
            Surface(onClick = onSettings, shape = RoundedCornerShape(19.dp), color = DaymarkColors.card,
                border = BorderStroke(1.dp, DaymarkColors.line)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = DaymarkColors.violet)
                    Text("Settings & appearance", color = DaymarkColors.ink, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MoreActionCard(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp),
        color = DaymarkColors.lilac, border = BorderStroke(1.dp, DaymarkColors.line)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = DaymarkColors.violet)
            Text(label, color = DaymarkColors.ink, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReminderSearchDialog(query: String, onQueryChange: (String) -> Unit,
    reminders: List<Reminder>, onDismiss: () -> Unit, onComplete: (Reminder) -> Unit,
    onOpen: (Reminder) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).clip(RoundedCornerShape(28.dp))
            .background(DaymarkColors.canvas).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Find your next step", color = DaymarkColors.ink, fontSize = 26.sp,
                        fontWeight = FontWeight.Bold)
                    Text("Search tasks, notes, and lists", color = DaymarkColors.muted, fontSize = 13.sp)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close search") }
            }
            OutlinedTextField(value = query, onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Try a project or a phrase") }, leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                })
            val matching = remember(query, reminders) {
                if (query.isBlank()) reminders else reminders.filter {
                    it.title.contains(query, true) || it.notes.contains(query, true) || it.listName.contains(query, true)
                }
            }
            if (matching.isEmpty()) {
                EmptyState(MainTab.Today, "All lists", false)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(matching, key = { it.id }) { reminder ->
                        ReminderCard(reminder, onToggle = { checked -> if (checked) onComplete(reminder) },
                            onOpen = { onOpen(reminder) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = DaymarkColors.ink, fontSize = 17.sp,
            fontWeight = FontWeight.Bold)
        trailing?.let { Text(it, color = DaymarkColors.violetDark, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun ParkedReminderCard(reminder: Reminder, occurrence: Occurrence) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(DaymarkColors.card)
        .border(1.dp, DaymarkColors.line, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = DaymarkColors.violet,
            modifier = Modifier.size(21.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(reminder.title, color = DaymarkColors.ink, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("In notification center · ${formatDueAt(occurrence.alertAt, false)}",
                color = DaymarkColors.muted, fontSize = 11.sp)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ReminderEditor(
    existing: Reminder?,
    lists: List<String>,
    draft: QuickInput?,
    suggestedList: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long?, Boolean, String, Boolean) -> Unit,
    onDelete: (Reminder) -> Unit
) {
    val context = LocalContext.current
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: draft?.title.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var listName by remember(existing?.id) { mutableStateOf(existing?.listName ?: suggestedList) }
    var dueAtMillis by remember(existing?.id) { mutableStateOf(existing?.dueAtMillis ?: draft?.dueAtMillis) }
    var allDay by remember(existing?.id) { mutableStateOf(existing?.allDay ?: (draft?.hasTime != true)) }
    var repeatRule by remember(existing?.id) { mutableStateOf(existing?.repeatRule ?: "Never") }
    var fullscreen by remember(existing?.id) { mutableStateOf(existing?.fullscreen ?:
        context.getSharedPreferences("daymark", android.content.Context.MODE_PRIVATE).getBoolean("prefer_fullscreen", true)) }
    var listMenu by remember { mutableStateOf(false) }
    var repeatMenu by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, spring(dampingRatio = .58f, stiffness = 420f)) }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
        containerColor = DaymarkColors.card,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp).graphicsLayer {
                    translationY = (1f - reveal.value) * 16.dp.toPx()
                    alpha = (.75f + reveal.value * .25f).coerceIn(0f, 1f)
                },
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (existing == null) "A new reminder" else "Edit reminder", color = DaymarkColors.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Add a date, time, or note.", color = DaymarkColors.muted, fontSize = 12.sp)
                }
                IconButton(onClick = { scope.launch {
                    reveal.animateTo(.91f, spring(dampingRatio = .63f, stiffness = 1000f))
                    sheetState.hide()
                    onDismiss()
                } }, modifier = Modifier.size(38.dp).clip(CircleShape).background(DaymarkColors.white.copy(alpha = .72f))) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = DaymarkColors.muted, modifier = Modifier.size(18.dp))
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("What do you need to remember?") },
                singleLine = true,
                shape = RoundedCornerShape(17.dp),
                textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = DaymarkColors.ink),
                colors = editorFieldColors()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Add a note") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(17.dp),
                textStyle = TextStyle(fontSize = 13.sp, color = DaymarkColors.ink),
                colors = editorFieldColors()
            )

            Text("WHEN", color = DaymarkColors.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                EditorChip(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Event,
                    label = dueAtMillis?.let { formatDateOnly(it) } ?: "Add date",
                    selected = dueAtMillis != null,
                    onClick = {
                        val initial = dueAtMillis?.toLocalDate() ?: LocalDate.now()
                        DatePickerDialog(context, { _, year, month, day ->
                            val newDate = LocalDate.of(year, month + 1, day)
                            val time = if (allDay) LocalTime.of(9, 0) else dueAtMillis?.toLocalDateTime()?.toLocalTime() ?: LocalTime.of(9, 0)
                            dueAtMillis = newDate.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }, initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
                    }
                )
                if (dueAtMillis != null) {
                    EditorChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Alarm,
                        label = if (allDay) "Add time" else formatTime(dueAtMillis!!),
                        selected = !allDay,
                        onClick = {
                            val current = dueAtMillis!!.toLocalDateTime()
                            TimePickerDialog(context, { _, hour, minute ->
                                dueAtMillis = current.toLocalDate().atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                allDay = false
                            }, current.hour, current.minute, false).show()
                        }
                    )
                }
                if (dueAtMillis != null) {
                    IconButton(onClick = { dueAtMillis = null; allDay = true; repeatRule = "Never" }, modifier = Modifier.size(38.dp).clip(CircleShape).background(DaymarkColors.white.copy(alpha = .75f))) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove date", tint = DaymarkColors.muted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    EditorChip(icon = Icons.Outlined.Inbox, label = listName, selected = true, onClick = { listMenu = true }, modifier = Modifier.fillMaxWidth())
                    DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                        lists.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { listName = name; listMenu = false }) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    EditorChip(icon = Icons.Outlined.Repeat, label = if (repeatRule == "Never") "Repeat" else repeatRule, selected = repeatRule != "Never", onClick = { repeatMenu = true }, modifier = Modifier.fillMaxWidth())
                    DropdownMenu(expanded = repeatMenu, onDismissRequest = { repeatMenu = false }) {
                        repeatOptions.forEach { rule -> DropdownMenuItem(text = { Text(rule) }, onClick = {
                            repeatRule = rule
                            if (rule != "Never" && dueAtMillis == null) {
                                dueAtMillis = LocalDate.now().atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                allDay = true
                            }
                            repeatMenu = false
                        }) }
                    }
                }
            }

            if (dueAtMillis != null) {
                TextButton(onClick = { fullscreen = !fullscreen }) {
                    Text(if (fullscreen) "Alert · Full screen" else "Alert · Notification only")
                }
            }
        }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) {
                    TextButton(onClick = { onDelete(existing) }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFBA514A))) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                Button(
                    onClick = { onSave(title, notes, listName, dueAtMillis, dueAtMillis != null && allDay, repeatRule, dueAtMillis != null && fullscreen) },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DaymarkColors.violet, disabledContainerColor = DaymarkColors.violet.copy(alpha = .35f))
                ) {
                    Text(if (existing == null) "Save reminder" else "Save changes", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun EditorChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) DaymarkColors.white.copy(alpha = .88f) else DaymarkColors.white.copy(alpha = .58f),
        border = BorderStroke(1.dp, if (selected) DaymarkColors.lilacDeep else DaymarkColors.line)
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
            Icon(icon, contentDescription = null, tint = if (selected) DaymarkColors.violet else DaymarkColors.muted, modifier = Modifier.size(16.dp))
            Text(label, color = DaymarkColors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PermissionSettingsDialog(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit,
    onPaletteChange: (DaymarkPalette) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var hideDetails by remember { mutableStateOf(hideLockedDetails(context)) }
    var motion by remember { mutableStateOf(context.alertMotion()) }
    var appearance by remember { mutableStateOf(true) }
    val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val alarmsOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    FrostedDialog(onDismiss = onDismiss, alignment = Alignment.Center) { close ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp).clip(RoundedCornerShape(28.dp))
                .background(DaymarkColors.card.copy(alpha = .96f)).verticalScroll(rememberScrollState()).padding(23.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", Modifier.weight(1f), color = DaymarkColors.ink, fontSize = 28.sp,
                    letterSpacing = (-.8).sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = close, modifier = Modifier.size(42.dp).background(DaymarkColors.lilac, CircleShape)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close settings", tint = DaymarkColors.ink)
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(DaymarkColors.lilac).padding(4.dp)) {
                listOf(true to "Appearance", false to "Alerts").forEach { (value, label) ->
                    Surface(onClick = { appearance = value }, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50), color = if (appearance == value) DaymarkColors.card else Color.Transparent) {
                        Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = DaymarkColors.ink, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            AnimatedVisibility(appearance) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppearanceControls(LocalPalette.current, motion, onPaletteChange) {
                        motion = it
                        context.appearancePrefs().edit().putString("alert_motion", it.name).apply()
                    }
                }
            }
            if (appearance) {
            Surface(shape = RoundedCornerShape(17.dp), color = DaymarkColors.lilac.copy(alpha = .72f), border = BorderStroke(1.dp, DaymarkColors.white)) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Dark appearance", color = DaymarkColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
                }
            }
            } else {
            PermissionRow("Notifications", notificationsOn, "Show reminder alerts") {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
            PermissionRow("Exact alarms", alarmsOn, "Allow precise reminder times") {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                }
            }
            if (Build.VERSION.SDK_INT >= 34) {
                PermissionRow("Full-screen alerts", ReminderScheduler.canUseFullscreen(context), "Allow Daymark to open the alert screen") {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
                    close()
                }
            }
            Text("Full-screen alerts use Android’s separate access setting. Regular notifications still work without it.",
                color = DaymarkColors.muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(hideDetails, onCheckedChange = {
                    hideDetails = it
                    context.getSharedPreferences("daymark", android.content.Context.MODE_PRIVATE)
                        .edit().putBoolean("hide_locked_details", it).apply()
                })
                Text("Hide alert details on lock screen", color = DaymarkColors.ink, fontSize = 13.sp)
            }
            }
        }
    }
}

@Composable
private fun OutlinedButtonForAppearance(expanded: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(if (expanded) "Hide appearance preview" else "Appearance & preview")
    }
}

@Composable
private fun PermissionRow(title: String, enabled: Boolean, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = DaymarkColors.white.copy(alpha = .76f), border = BorderStroke(1.dp, DaymarkColors.white), shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(37.dp).clip(RoundedCornerShape(13.dp)).background(DaymarkColors.lilac), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = DaymarkColors.violetDark, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                Text(title, color = DaymarkColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = DaymarkColors.muted, fontSize = 11.sp)
            }
            Text(if (enabled) "On" else "Set up", color = if (enabled) Color(0xFF4B8A68) else DaymarkColors.violet, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FrostedDialog(onDismiss: () -> Unit, alignment: Alignment, content: @Composable (() -> Unit) -> Unit) {
    val entrance = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close = {
        if (!closing) {
            closing = true
            scope.launch {
                entrance.animateTo(.94f, spring(dampingRatio = .60f, stiffness = 750f))
                entrance.animateTo(0f, tween(155))
                onDismiss()
            }
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        LaunchedEffect(Unit) { entrance.animateTo(1f, spring(dampingRatio = .59f, stiffness = 480f)) }
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(.24f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                if (window != null) {
                    val params = window.attributes
                    params.blurBehindRadius = 48
                    window.attributes = params
                    window.setBackgroundBlurRadius(48)
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0x332A2738)).safeDrawingPadding().padding(vertical = 12.dp),
            contentAlignment = alignment
        ) {
            Box(Modifier.graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                translationY = (1f - entrance.value) * 32.dp.toPx()
                scaleX = .94f + .06f * entrance.value
                scaleY = scaleX
            }) { content(close) }
        }
    }
}

@Composable
private fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DaymarkColors.violet.copy(alpha = .56f),
    unfocusedBorderColor = DaymarkColors.line,
    focusedContainerColor = DaymarkColors.white.copy(alpha = .78f),
    unfocusedContainerColor = DaymarkColors.white.copy(alpha = .65f),
    cursorColor = DaymarkColors.violet,
    focusedLabelColor = DaymarkColors.violet,
    unfocusedLabelColor = DaymarkColors.muted
)

private data class QuickInput(val title: String, val dueAtMillis: Long?, val hasTime: Boolean)

private fun parseQuickInput(raw: String, history: List<Reminder>): QuickInput {
    val relative = Regex("""\bin\s+(\d{1,4})\s+(minutes?|mins?|hours?|hrs?|days?)\b""", RegexOption.IGNORE_CASE).find(raw)
    if (relative != null && relative.groupValues[1].toInt() > 0) {
        val unit = relative.groupValues[2].lowercase().first()
        val minutes = relative.groupValues[1].toLong() * when (unit) { 'd' -> 1440; 'h' -> 60; else -> 1 }
        val title = raw.removeRange(relative.range).trim().replace(
            Regex("""^(?:please\s+)?(?:remind me|set (?:me )?a reminder)\s*(?:to\s+)?""", RegexOption.IGNORE_CASE), "").trim()
        return QuickInput(title, System.currentTimeMillis() + minutes * 60000, true)
    }
    val input = raw.trim().replace(Regex("""^(?:please\s+)?(?:set (?:me )?a reminder|remind me)\s*""", RegexOption.IGNORE_CASE), "")
    val explicit = Regex("""\b(?:on\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+(jan\w*|feb\w*|mar\w*|apr\w*|may|jun\w*|jul\w*|aug\w*|sep\w*|oct\w*|nov\w*|dec\w*)\b""", RegexOption.IGNORE_CASE).find(input)
    val explicitDate = explicit?.let {
        val month = java.time.Month.values().firstOrNull { m -> m.name.take(3).equals(it.groupValues[2].take(3), true) } ?: return QuickInput(raw, null, false)
        runCatching { LocalDate.of(LocalDate.now().year, month, it.groupValues[1].toInt()) }.getOrNull() ?: return QuickInput(raw, null, false)
    }
    val period = Regex("""\b(morning|afternoon|evening|tonight|night)\b""", RegexOption.IGNORE_CASE).find(input)
    val datePattern = Regex("\\b(today|tomorrow|next\\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday))\\b", RegexOption.IGNORE_CASE)
    val timePattern = Regex("\\bat\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b", RegexOption.IGNORE_CASE)
    val dateMatch = datePattern.find(input)
    val timeMatch = timePattern.find(input) ?: Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""", RegexOption.IGNORE_CASE).find(input)
        ?: Regex("""\b(\d{1,2}):(\d{2})()\b""").find(input)
    val now = LocalDate.now()
    val date = when {
        explicitDate != null -> explicitDate
        dateMatch == null -> if (timeMatch != null || period != null) now else null
        dateMatch.value.equals("today", true) -> now
        dateMatch.value.equals("tomorrow", true) -> now.plusDays(1)
        else -> {
            val day = dateMatch.value.substringAfterLast(' ').uppercase(Locale.ROOT)
            val target = java.time.DayOfWeek.valueOf(day)
            var days = (target.value - now.dayOfWeek.value + 7) % 7
            if (days == 0) days = 7
            now.plusDays(days.toLong())
        }
    }
    var parsedTime: LocalTime? = null
    if (timeMatch != null) {
        val rawHour = timeMatch.groupValues[1].toIntOrNull() ?: 9
        val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
        val meridiem = timeMatch.groupValues[3].lowercase(Locale.ROOT)
        if (minute !in 0..59 || rawHour !in (if (meridiem.isEmpty()) 0..23 else 1..12)) return QuickInput(input.trim(), null, false)
        val hour = when (meridiem) {
            "pm" -> if (rawHour == 12) 12 else rawHour + 12
            "am" -> if (rawHour == 12) 0 else rawHour
            else -> rawHour.coerceIn(0, 23)
        }
        parsedTime = LocalTime.of(hour.coerceIn(0, 23), minute)
    }
    var cleaned = input
    listOfNotNull(dateMatch, timeMatch, explicit, period).sortedByDescending { it.range.first }.forEach {
        cleaned = cleaned.replaceRange(it.range, " ")
    }
    cleaned = cleaned.replace(Regex("\\s+"), " ").trim().trim(',', '-', '·')
    cleaned = cleaned.removePrefix("to ").trim()
    val suggested = when (period?.value?.lowercase()) {
        "evening" -> LocalTime.of(18, 0)
        "night", "tonight" -> LocalTime.of(21, 0)
        "afternoon" -> LocalTime.of(14, 0)
        else -> if (date == now) LocalTime.now().plusHours(1).withSecond(0).withNano(0) else LocalTime.of(9, 0)
    }
    // Estimate an hour from similar reminders, weighting shared task words most heavily.
    val words = Regex("""[\p{L}\d]{3,}""").findAll(cleaned.lowercase()).map { it.value }.toSet()
    val scored = history.filter { !it.allDay && it.dueAtMillis != null }.map { item ->
        val local = item.dueAtMillis!!.toLocalDateTime()
        val overlap = Regex("""[\p{L}\d]{3,}""").findAll(item.title.lowercase()).map { it.value }.toSet().intersect(words).size
        local.hour to (overlap * 4 + if (local.dayOfWeek == date?.dayOfWeek) 2 else 1)
    }
    val learnedHour = if (scored.size >= 3 && period == null && parsedTime == null)
        scored.groupBy { it.first }.maxByOrNull { bucket -> bucket.value.sumOf { it.second } }?.key else null
    var target = date?.atTime(parsedTime ?: learnedHour?.let { LocalTime.of(it, 0) } ?: suggested)
    if (explicitDate != null && target?.isBefore(LocalDateTime.now()) == true) target = target.plusYears(1)
    if (date == now && parsedTime == null && target?.isBefore(LocalDateTime.now()) == true) target = LocalDateTime.now().plusHours(1)
    val due = target?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
    return QuickInput(cleaned, due, due != null)
}

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
private fun Long.toLocalDateTime(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

private fun formatDateOnly(epochMillis: Long): String {
    val date = epochMillis.toLocalDate()
    return when (date) {
        LocalDate.now() -> "Today"
        LocalDate.now().plusDays(1) -> "Tomorrow"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()))
    }
}

private fun formatTime(epochMillis: Long): String = epochMillis.toLocalDateTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

private fun formatDueAt(epochMillis: Long, allDay: Boolean): String =
    if (allDay) "${formatDateOnly(epochMillis)} · all day" else "${formatDateOnly(epochMillis)} · ${formatTime(epochMillis)}"
