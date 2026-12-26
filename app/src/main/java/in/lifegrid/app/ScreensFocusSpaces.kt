package `in`.lifegrid.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

// ---------- shared helpers ----------
private val fsHabitStates = listOf("Completed", "Partial", "Skipped", "Missed")
private val fsHabitCategories = listOf("Health", "Fitness", "Mind", "Study", "Work", "Personal", "Finance", "Other")
private val fsHabitFrequencies = listOf("Daily", "Selected weekdays", "Multiple times per week")
private val fsNoteTypes = listOf(
    "Plain text", "Checklist", "Journal entry", "Quick idea",
    "Meeting notes", "Study notes", "Project notes"
)

private fun fsSetHabitState(store: Store, habitId: String, key: String, state: String) {
    val existing = store.data.habitLogs.firstOrNull { it.habitId == habitId && it.dateKey == key }
    if (existing != null && existing.state == state) {
        store.data.habitLogs.remove(existing)
    } else if (existing != null) {
        existing.state = state
        existing.value = if (state == "Completed") 1 else 0
    } else {
        store.data.habitLogs.add(
            HabitLog(habitId = habitId, dateKey = key, state = state, value = if (state == "Completed") 1 else 0)
        )
    }
    store.save()
}

private fun fsFmtClock(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

private fun fsValidHhMm(v: String): Boolean =
    Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(v.trim())

private fun fsDayLabel(ms: Long): String =
    SimpleDateFormat("EEE", Locale.getDefault()).format(ms)

@Composable
private fun FsSmallChip(label: String, selected: Boolean, color: Color? = null, onClick: () -> Unit) {
    val pal = LocalPal.current
    val c = color ?: pal.accent
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) c else pal.card)
            .border(1.dp, if (selected) c else pal.border, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            color = if (selected) (if (pal.dark) Color(0xFF17131F) else Color.White) else pal.text,
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
        )
    }
}

@Composable
private fun FsTextAction(label: String, color: Color? = null, onClick: () -> Unit) {
    val pal = LocalPal.current
    Text(
        label, color = color ?: pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

@Composable
private fun FsStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    GlassCard(modifier) {
        Text(value, color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = pal.muted, fontSize = 12.sp, maxLines = 2)
    }
}

@Composable
private fun fsRememberImageBitmap(uriString: String): ImageBitmap? {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = null, uriString) {
        value = if (uriString.isBlank()) null else try {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                BitmapFactory.decodeStream(input)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }
    return bmp
}

// ---------- Habits ----------
@Composable
fun HabitsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val version = store.version
    var view by remember { mutableStateOf("Active") }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var routineEditorOpen by remember { mutableStateOf(false) }
    var editingRoutineId by remember { mutableStateOf<String?>(null) }
    val todayKey = dateKey(nowMs())
    val today = startOfDay(nowMs())

    val visible = store.data.habits.filter { if (view == "Archived") it.archived else !it.archived }
    val scheduledToday = visible.filter { habitScheduledOn(it, today) }
    val other = visible.filter { it !in scheduledToday }
    val doneToday = scheduledToday.count { h ->
        store.data.habitLogs.any { it.habitId == h.id && it.dateKey == todayKey && it.state == "Completed" }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenTitle(
                    "Habits",
                    if (view == "Archived") "${visible.size} archived"
                    else "$doneToday of ${scheduledToday.size} completed today · ${fmtDateShort(nowMs())}"
                )
            }
            item { ChipRow(listOf("Active", "Archived"), view) { view = it } }

            if (view == "Active") {
                item { SectionHeader("Routines", "New routine") { editingRoutineId = null; routineEditorOpen = true } }
                if (store.data.routines.isEmpty()) {
                    item {
                        EmptyState(
                            Icons.Filled.Add, "No routines yet",
                            "Group habits into a morning or evening routine and complete them together.",
                            "Create routine"
                        ) { editingRoutineId = null; routineEditorOpen = true }
                    }
                } else {
                    items(store.data.routines, key = { "routine-" + it.id }) { routine ->
                        val members = routine.habitIds.mapNotNull { hid ->
                            store.data.habits.firstOrNull { it.id == hid && !it.archived }
                        }
                        val doneCount = members.count { h ->
                            store.data.habitLogs.any {
                                it.habitId == h.id && it.dateKey == todayKey && it.state == "Completed"
                            }
                        }
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(routine.name, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(
                                        if (members.isEmpty()) "No habits assigned"
                                        else members.joinToString(" · ") { it.name },
                                        color = pal.muted, fontSize = 13.sp, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TagPill("$doneCount/${members.size}")
                            }
                            Spacer(Modifier.height(8.dp))
                            ProgressBar(if (members.isEmpty()) 0f else doneCount.toFloat() / members.size)
                            Spacer(Modifier.height(8.dp))
                            Row {
                                FsTextAction("Complete routine") {
                                    if (members.isEmpty()) {
                                        nav.toast("Add habits to this routine first")
                                    } else {
                                        members.forEach { h ->
                                            val log = store.data.habitLogs.firstOrNull {
                                                it.habitId == h.id && it.dateKey == todayKey
                                            }
                                            if (log == null) store.data.habitLogs.add(
                                                HabitLog(habitId = h.id, dateKey = todayKey, state = "Completed")
                                            ) else { log.state = "Completed"; log.value = 1 }
                                        }
                                        store.save()
                                        nav.toast("${routine.name} completed for today")
                                    }
                                }
                                FsTextAction("Edit") { editingRoutineId = routine.id; routineEditorOpen = true }
                            }
                        }
                    }
                }
            }

            item { SectionHeader(if (view == "Archived") "Archived habits" else "Today") }
            if (visible.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Check,
                        if (view == "Archived") "Nothing archived" else "No habits yet",
                        if (view == "Archived") "Archived habits will appear here."
                        else "Start small — one daily habit beats ten forgotten ones.",
                        if (view == "Archived") "" else "Add habit"
                    ) { editingId = null; editorOpen = true }
                }
            }
            items(scheduledToday, key = { "habit-" + it.id }) { habit ->
                FsHabitCard(store, nav, habit, todayKey) {
                    editingId = habit.id; editorOpen = true
                }
            }
            if (other.isNotEmpty()) {
                item { SectionHeader(if (view == "Archived") "All archived" else "Not scheduled today") }
                items(other, key = { "habit-other-" + it.id }) { habit ->
                    FsHabitCard(store, nav, habit, todayKey) {
                        editingId = habit.id; editorOpen = true
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            AddFab("Habit") { editingId = null; editorOpen = true }
        }
    }

    if (editorOpen) {
        key(editingId ?: "new", version) {
            HabitEditorSheet(
                store, nav,
                existing = editingId?.let { id -> store.data.habits.firstOrNull { it.id == id } }
            ) { editorOpen = false; editingId = null }
        }
    }
    if (routineEditorOpen) {
        FsRoutineEditorSheet(
            store, nav,
            existing = editingRoutineId?.let { id -> store.data.routines.firstOrNull { it.id == id } }
        ) { routineEditorOpen = false; editingRoutineId = null }
    }
}

@Composable
private fun FsHabitCard(store: Store, nav: Nav, habit: Habit, todayKey: String, onEdit: () -> Unit) {
    val pal = LocalPal.current
    val state = store.data.habitLogs.firstOrNull { it.habitId == habit.id && it.dateKey == todayKey }?.state
    val streak = habitStreak(habit, store.data.habitLogs)
    val consistency = (habitConsistency(habit, store.data.habitLogs, 30) * 100).toInt()
    GlassCard(Modifier.fillMaxWidth(), onClick = { nav.go(Route("habitDetail", habit.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(pal.accentSoft),
                contentAlignment = Alignment.Center
            ) { Text(habit.icon.ifBlank { "✓" }, fontSize = 18.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(habit.name, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(
                    "${habit.category} · ${habit.frequency}" +
                        if (habit.reminderTime.isNotBlank()) " · ${habit.reminderTime}" else "",
                    color = pal.muted, fontSize = 13.sp, maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("🔥 $streak", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("$consistency% · 30d", color = pal.muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            fsHabitStates.forEach { s ->
                val color = when (s) {
                    "Completed" -> pal.success
                    "Partial" -> pal.warning
                    "Missed" -> pal.error
                    else -> pal.muted
                }
                FsSmallChip(s, state == s, color) {
                    fsSetHabitState(store, habit.id, todayKey, s)
                    nav.toast(
                        if (state == s) "${habit.name} cleared for today" else "${habit.name}: $s"
                    )
                }
            }
        }
        Row {
            FsTextAction("Details") { nav.go(Route("habitDetail", habit.id)) }
            FsTextAction("Edit") { onEdit() }
            if (habit.archived) FsTextAction("Unarchive") {
                habit.archived = false; store.save(); nav.toast("${habit.name} restored")
            }
        }
    }
}

@Composable
private fun FsRoutineEditorSheet(store: Store, nav: Nav, existing: Routine?, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var selected by remember(existing?.id) {
        mutableStateOf<Set<String>>((existing?.habitIds ?: emptyList()).toSet())
    }
    var confirmDelete by remember { mutableStateOf(false) }
    EditorSheet(if (existing == null) "New routine" else "Edit routine", onDismiss) {
        Field("Routine name", name, { name = it })
        Text("Assign habits", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        val habits = store.data.habits.filter { !it.archived }
        if (habits.isEmpty()) {
            Text("Create a habit first, then assign it here.", color = pal.muted, fontSize = 14.sp)
        }
        habits.forEach { habit ->
            Row(
                Modifier.fillMaxWidth().clickable {
                    selected = if (habit.id in selected) selected - habit.id else selected + habit.id
                }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = habit.id in selected,
                    onCheckedChange = { checked ->
                        selected = if (checked) selected + habit.id else selected - habit.id
                    }
                )
                Text("${habit.icon}  ${habit.name}", color = pal.text, fontSize = 15.sp)
            }
        }
        PrimaryButton(if (existing == null) "Create routine" else "Save routine", Modifier.fillMaxWidth()) {
            if (name.isBlank()) {
                nav.toast("Routine name is required")
            } else {
                val routine = existing ?: Routine().also { store.data.routines.add(it) }
                routine.name = name.trim()
                routine.habitIds = selected.toMutableList()
                // Keep each habit's routineId in sync.
                store.data.habits.forEach { h ->
                    if (h.id in selected) h.routineId = routine.id
                    else if (h.routineId == routine.id) h.routineId = ""
                }
                store.save()
                nav.toast("Routine saved")
                onDismiss()
            }
        }
        if (existing != null) {
            GhostButton("Delete routine", Modifier.fillMaxWidth()) { confirmDelete = true }
        }
        Text("Completing a routine logs every assigned habit as Completed for today.",
            color = pal.muted, fontSize = 12.sp)
    }
    if (confirmDelete && existing != null) {
        ConfirmDialog(
            "Delete routine?", "Habits themselves will not be deleted.",
            onDismiss = { confirmDelete = false }
        ) {
            store.data.habits.forEach { if (it.routineId == existing.id) it.routineId = "" }
            store.data.routines.removeAll { it.id == existing.id }
            store.save()
            confirmDelete = false
            nav.toast("Routine deleted")
            onDismiss()
        }
    }
}

@Composable
fun HabitEditorSheet(store: Store, nav: Nav, existing: Habit?, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "✓") }
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: "Health") }
    var frequency by remember(existing?.id) { mutableStateOf(existing?.frequency ?: "Daily") }
    var weekdays by remember(existing?.id) {
        mutableStateOf(
            (existing?.weekdays ?: "1,2,3,4,5").split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        )
    }
    var timesPerWeek by remember(existing?.id) { mutableStateOf((existing?.timesPerWeek ?: 3).toString()) }
    var target by remember(existing?.id) { mutableStateOf((existing?.target ?: 1).toString()) }
    var reminder by remember(existing?.id) { mutableStateOf(existing?.reminderTime ?: "") }
    var desc by remember(existing?.id) { mutableStateOf(existing?.desc ?: "") }
    var startDate by remember(existing?.id) { mutableStateOf(existing?.startDate ?: nowMs()) }
    var routineId by remember(existing?.id) { mutableStateOf(existing?.routineId ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    EditorSheet(if (existing == null) "New habit" else "Edit habit", onDismiss) {
        Field("Habit name *", name, { name = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(96.dp)) { Field("Icon", icon, { icon = it.take(4) }) }
            Box(Modifier.weight(1f)) { Field("Reminder HH:mm", reminder, { reminder = it }) }
        }
        Text("Category", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        ChipRow(fsHabitCategories, category) { category = it }
        Text("Frequency", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        ChipRow(fsHabitFrequencies, frequency) { frequency = it }
        if (frequency == "Selected weekdays") {
            Text("Weekdays", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(dayNames.size) { idx ->
                    val day = idx + 1
                    FsSmallChip(dayNames[idx], day in weekdays) {
                        weekdays = if (day in weekdays) weekdays - day else weekdays + day
                    }
                }
            }
        }
        if (frequency == "Multiple times per week") {
            Field("Times per week", timesPerWeek, { timesPerWeek = it.filter { c -> c.isDigit() } }, numeric = true)
        }
        Field("Daily target", target, { target = it.filter { c -> c.isDigit() } }, numeric = true)
        Field("Description", desc, { desc = it }, singleLine = false, minLines = 2)
        DateField("Start date", startDate, { startDate = it }, allowClear = false)
        if (store.data.routines.isNotEmpty()) {
            Text("Routine", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FsSmallChip("None", routineId.isEmpty()) { routineId = "" } }
                items(store.data.routines, key = { it.id }) { routine ->
                    FsSmallChip(routine.name, routineId == routine.id) { routineId = routine.id }
                }
            }
        }
        PrimaryButton(if (existing == null) "Create habit" else "Save habit", Modifier.fillMaxWidth()) {
            val tpw = timesPerWeek.toIntOrNull()
            val tgt = target.toIntOrNull()
            when {
                name.isBlank() -> nav.toast("Habit name is required")
                reminder.isNotBlank() && !fsValidHhMm(reminder) ->
                    nav.toast("Reminder must be HH:mm, e.g. 07:30")
                frequency == "Selected weekdays" && weekdays.isEmpty() ->
                    nav.toast("Pick at least one weekday")
                frequency == "Multiple times per week" && (tpw == null || tpw !in 1..7) ->
                    nav.toast("Times per week must be 1 to 7")
                tgt == null || tgt < 1 -> nav.toast("Target must be at least 1")
                else -> {
                    val habit = existing ?: Habit().also { store.data.habits.add(it) }
                    habit.name = name.trim()
                    habit.icon = icon.trim().ifBlank { "✓" }
                    habit.category = category
                    habit.frequency = frequency
                    habit.weekdays = weekdays.sorted().joinToString(",")
                        .ifBlank { "1,2,3,4,5,6,7" }
                    habit.timesPerWeek = tpw ?: 3
                    habit.target = tgt
                    habit.reminderTime = reminder.trim()
                    habit.desc = desc.trim()
                    habit.startDate = if (startDate == 0L) nowMs() else startDate
                    habit.routineId = routineId
                    store.data.routines.forEach { routine ->
                        routine.habitIds.remove(habit.id)
                        if (routine.id == routineId) routine.habitIds.add(habit.id)
                    }
                    store.save()
                    if (habit.reminderTime.isBlank() || habit.archived) {
                        Notify.cancel(context, "habit-${habit.id}")
                    } else {
                        Notify.nextTimeTodayOrTomorrow(habit.reminderTime)?.let { at ->
                            Notify.schedule(context, "habit-${habit.id}", habit.name, "Habit reminder", at, "habit", habit.id)
                        }
                    }
                    nav.toast("Habit saved")
                    onDismiss()
                }
            }
        }
        if (existing != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(
                    if (existing.archived) "Unarchive" else "Archive", Modifier.weight(1f)
                ) {
                    existing.archived = !existing.archived
                    store.save()
                    if (existing.archived) Notify.cancel(context, "habit-${existing.id}")
                    else if (existing.reminderTime.isNotBlank()) {
                        Notify.nextTimeTodayOrTomorrow(existing.reminderTime)?.let { at ->
                            Notify.schedule(context, "habit-${existing.id}", existing.name, "Habit reminder", at, "habit", existing.id)
                        }
                    }
                    nav.toast(if (existing.archived) "Habit archived" else "Habit restored")
                    onDismiss()
                }
                GhostButton("Delete", Modifier.weight(1f)) { confirmDelete = true }
            }
        }
    }
    if (confirmDelete && existing != null) {
        ConfirmDialog(
            "Delete habit?", "“${existing.name}” and its history will be permanently deleted.",
            onDismiss = { confirmDelete = false }
        ) {
            Notify.cancel(context, "habit-${existing.id}")
            store.data.routines.forEach { it.habitIds.remove(existing.id) }
            store.data.habitLogs.removeAll { it.habitId == existing.id }
            store.data.habits.removeAll { it.id == existing.id }
            store.save()
            confirmDelete = false
            nav.toast("Habit deleted")
            onDismiss()
        }
    }
}

// ---------- Habit detail ----------
@Composable
fun HabitDetailScreen(store: Store, nav: Nav, id: String) {
    val pal = LocalPal.current
    val context = LocalContext.current
    val version = store.version
    var editorOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val habit = store.data.habits.firstOrNull { it.id == id }

    if (habit == null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BackHeader("Habit", onBack = { nav.back() })
            EmptyState(Icons.Filled.Check, "Habit not found", "It may have been deleted.", "Go back") { nav.back() }
        }
        return
    }

    val logs = store.data.habitLogs.filter { it.habitId == habit.id }
    val byKey = logs.associateBy { it.dateKey }
    val streak = habitStreak(habit, store.data.habitLogs)
    val longest = habitLongestStreak(habit, store.data.habitLogs)
    val consistency = (habitConsistency(habit, store.data.habitLogs, 30) * 100).toInt()
    val today = startOfDay(nowMs())
    val last28 = (27 downTo 0).map { addDays(today, -it) }
    val weekValues = (6 downTo 0).map { offset ->
        when (byKey[dateKey(addDays(today, -offset))]?.state) {
            "Completed" -> 1f; "Partial" -> 0.5f; else -> 0f
        }
    }
    val weekLabels = (6 downTo 0).map { fsDayLabel(addDays(today, -it)) }
    // Four rolling 7-day blocks, oldest first.
    val monthValues = (3 downTo 0).map { block ->
        var scheduled = 0; var done = 0
        for (d in 0..6) {
            val day = addDays(today, -(block * 7 + d))
            if (habitScheduledOn(habit, day)) {
                scheduled++
                val st = byKey[dateKey(day)]?.state
                if (st == "Completed" || st == "Partial") done++
            }
        }
        if (scheduled == 0) 0f else done.toFloat() / scheduled
    }
    val routineName = store.data.routines.firstOrNull { it.id == habit.routineId }?.name

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackHeader(habit.name, onBack = { nav.back() }) {
                FsTextAction("Edit") { editorOpen = true }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(pal.accentSoft),
                        contentAlignment = Alignment.Center
                    ) { Text(habit.icon.ifBlank { "✓" }, fontSize = 24.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(habit.name, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text(
                            listOfNotNull(
                                habit.category, habit.frequency,
                                routineName?.let { "Routine: $it" },
                                if (habit.archived) "Archived" else null
                            ).joinToString(" · "),
                            color = pal.muted, fontSize = 13.sp
                        )
                        if (habit.desc.isNotBlank())
                            Text(habit.desc, color = pal.muted, fontSize = 14.sp)
                        Text(
                            "Target ${habit.target}/day · since ${fmtDateShort(habit.startDate)}" +
                                if (habit.reminderTime.isNotBlank()) " · reminder ${habit.reminderTime}" else "",
                            color = pal.muted, fontSize = 13.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Today", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                val todayState = byKey[dateKey(nowMs())]?.state
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fsHabitStates.forEach { s ->
                        val color = when (s) {
                            "Completed" -> pal.success; "Partial" -> pal.warning
                            "Missed" -> pal.error; else -> pal.muted
                        }
                        FsSmallChip(s, todayState == s, color) {
                            fsSetHabitState(store, habit.id, dateKey(nowMs()), s)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FsStatBox("Current streak", "🔥 $streak", Modifier.weight(1f))
                FsStatBox("Longest streak", "$longest days", Modifier.weight(1f))
                FsStatBox("Consistency 30d", "$consistency%", Modifier.weight(1f))
            }
        }
        item { SectionHeader("Last 28 days") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                last28.chunked(7).forEach { week ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { day ->
                            val st = byKey[dateKey(day)]?.state
                            val cellColor = when (st) {
                                "Completed" -> pal.success
                                "Partial" -> pal.warning
                                "Missed" -> pal.error
                                "Skipped" -> pal.muted
                                else -> pal.border
                            }
                            Box(
                                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                                    .background(cellColor.copy(alpha = if (st == null) 0.35f else 0.85f))
                                    .clickable {
                                        // Cycle: none -> Completed -> Partial -> Skipped -> Missed -> none
                                        val next = when (st) {
                                            null -> "Completed"; "Completed" -> "Partial"
                                            "Partial" -> "Skipped"; "Skipped" -> "Missed"; else -> null
                                        }
                                        if (next == null) {
                                            store.data.habitLogs.removeAll {
                                                it.habitId == habit.id && it.dateKey == dateKey(day)
                                            }
                                            store.save()
                                        } else fsSetHabitState(store, habit.id, dateKey(day), next)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    SimpleDateFormat("d", Locale.getDefault()).format(day),
                                    color = if (st == null) pal.muted else Color.White,
                                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Tap a day to cycle its state. Green completed · amber partial · grey skipped · red missed.",
                    color = pal.muted, fontSize = 12.sp
                )
            }
        }
        item { SectionHeader("This week") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                BarChart(weekValues, weekLabels)
            }
        }
        item { SectionHeader("Last 4 weeks") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                BarChart(
                    monthValues.map { it * 100f },
                    listOf("3 wks ago", "2 wks ago", "Last wk", "This wk")
                )
                Text(
                    monthValues.joinToString("   ") { "${(it * 100).toInt()}%" },
                    color = pal.muted, fontSize = 12.sp
                )
            }
        }
        item { SectionHeader("History") }
        if (logs.isEmpty()) {
            item {
                EmptyState(
                    Icons.Filled.Check, "No history yet",
                    "Mark today above and your history will build here."
                )
            }
        } else {
            items(logs.sortedByDescending { it.dateKey }, key = { it.id }) { log ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(log.dateKey, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(log.state, color = pal.muted, fontSize = 13.sp)
                        }
                        TagPill(log.state)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fsHabitStates.forEach { s ->
                            FsSmallChip(s, log.state == s) {
                                fsSetHabitState(store, habit.id, log.dateKey, s)
                            }
                        }
                        FsSmallChip("Clear", false) {
                            store.data.habitLogs.removeAll { it.id == log.id }
                            store.save()
                            nav.toast("Entry cleared")
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(if (habit.archived) "Unarchive" else "Archive", Modifier.weight(1f)) {
                    habit.archived = !habit.archived
                    store.save()
                    if (habit.archived) Notify.cancel(context, "habit-${habit.id}")
                    nav.toast(if (habit.archived) "Habit archived" else "Habit restored")
                }
                GhostButton("Delete", Modifier.weight(1f)) { confirmDelete = true }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    if (editorOpen) {
        key(habit.id, version) {
            HabitEditorSheet(store, nav, existing = habit) { editorOpen = false }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Delete habit?", "“${habit.name}” and its history will be permanently deleted.",
            onDismiss = { confirmDelete = false }
        ) {
            Notify.cancel(context, "habit-${habit.id}")
            store.data.routines.forEach { it.habitIds.remove(habit.id) }
            store.data.habitLogs.removeAll { it.habitId == habit.id }
            store.data.habits.removeAll { it.id == habit.id }
            store.save()
            confirmDelete = false
            nav.toast("Habit deleted")
            nav.back()
        }
    }
}

// ---------- Focus ----------
private fun fsFocusRemaining(focus: FocusState): Int = when {
    focus.mode == "Open-ended" ->
        focus.elapsedSec + if (focus.running && focus.startedAt > 0)
            ((nowMs() - focus.startedAt) / 1000).toInt().coerceAtLeast(0) else 0
    focus.running && focus.endsAt > 0 ->
        ((focus.endsAt - nowMs() + 999) / 1000).toInt().coerceAtLeast(0)
    else -> focus.remainingSec.coerceAtLeast(0)
}

@Composable
fun FocusScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val context = LocalContext.current
    val version = store.version
    val focus = store.data.focus
    val settings = store.data.settings

    var mode by remember {
        mutableStateOf(if (focus.active) focus.mode else "Pomodoro")
    }
    var label by remember { mutableStateOf(focus.label) }
    var taskId by remember { mutableStateOf(focus.taskId) }
    var durationMin by remember {
        mutableIntStateOf(
            if (focus.active && focus.plannedMin > 0) focus.plannedMin else settings.focusWorkMin
        )
    }
    var customMin by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var confirmDeleteSession by remember { mutableStateOf<String?>(null) }

    fun scheduleEnd() {
        val f = store.data.focus
        if (f.mode != "Open-ended" && f.endsAt > nowMs()) {
            Notify.schedule(
                context, "focus-end",
                if (f.mode == "Pomodoro" && f.phase != "Focus") "Break over" else "Focus complete",
                f.label.ifBlank { "Your session is done" }, f.endsAt, "focus", ""
            )
        }
    }

    fun saveSession(completed: Boolean, actualSec: Int) {
        val f = store.data.focus
        if (actualSec <= 0) return
        if (f.mode == "Pomodoro" && f.phase != "Focus") return // breaks are not focus minutes
        store.data.focusSessions.add(
            FocusSession(
                label = f.label, taskId = f.taskId, mode = f.mode,
                plannedMin = f.plannedMin,
                startedAt = if (f.startedAt > 0 && f.mode == "Open-ended") f.startedAt - f.elapsedSec * 1000L
                    else if (f.startedAt > 0) f.startedAt else nowMs() - actualSec * 1000L,
                endedAt = nowMs(), actualSec = actualSec, completed = completed
            )
        )
    }

    fun clearFocus() {
        val f = store.data.focus
        f.active = false; f.running = false; f.endsAt = 0
        f.remainingSec = 0; f.elapsedSec = 0; f.phase = "Focus"; f.cyclesDone = 0
    }

    fun handleFinished() {
        val f = store.data.focus
        if (!f.active || !f.running || f.mode == "Open-ended") return
        if (f.endsAt <= 0 || nowMs() < f.endsAt) return
        if (f.mode == "Pomodoro") {
            val wasFocus = f.phase == "Focus"
            if (wasFocus) {
                saveSession(completed = true, actualSec = f.plannedMin * 60)
                f.cyclesDone += 1
            }
            val nextPhase = when {
                wasFocus && f.cyclesDone % 4 == 0 -> "Long break"
                wasFocus -> "Break"
                else -> "Focus"
            }
            val nextMin = when (nextPhase) {
                "Break" -> settings.focusBreakMin
                "Long break" -> settings.focusLongBreakMin
                else -> settings.focusWorkMin
            }.coerceAtLeast(1)
            f.phase = nextPhase
            f.plannedMin = nextMin
            f.remainingSec = nextMin * 60
            f.startedAt = nowMs()
            f.endsAt = nowMs() + nextMin * 60_000L
            f.running = true
            f.active = true
            store.save()
            scheduleEnd()
            nav.toast(
                when (nextPhase) {
                    "Focus" -> "Break over — focus time"
                    "Long break" -> "Focus complete — long break"
                    else -> "Focus complete — take a break"
                }
            )
        } else {
            saveSession(completed = true, actualSec = f.plannedMin * 60)
            clearFocus()
            store.save()
            Notify.cancel(context, "focus-end")
            nav.toast("Focus complete 🎉")
        }
    }

    // Ticker: drives the display and auto phase-switching while the screen is open.
    // Restart recovery comes from persisted endsAt (running) / remainingSec (paused).
    LaunchedEffect(focus.active, focus.running, focus.endsAt, version) {
        if (store.data.focus.active && store.data.focus.running) {
            handleFinished()
            while (store.data.focus.active && store.data.focus.running) {
                delay(1000)
                tick++
                handleFinished()
            }
        }
    }

    val remaining = if (focus.active) fsFocusRemaining(focus) else durationMin * 60
    val totalSec = (if (focus.active) focus.plannedMin else durationMin) * 60
    val progress = when {
        !focus.active -> 0f
        focus.mode == "Open-ended" -> ((remaining % 3600) / 3600f).coerceIn(0f, 1f)
        totalSec <= 0 -> 0f
        else -> (1f - remaining.toFloat() / totalSec).coerceIn(0f, 1f)
    }
    // tick is read so the clock re-renders every second.
    val displaySec = if (tick >= 0) remaining else remaining

    val openTasks = store.data.tasks.filter { !it.done && !it.archived }
    val todayMin = store.data.focusSessions
        .filter { dateKey(it.startedAt) == dateKey(nowMs()) }.sumOf { it.actualSec } / 60
    val weekValues = (6 downTo 0).map { offset ->
        val key = dateKey(addDays(startOfDay(nowMs()), -offset))
        store.data.focusSessions.filter { dateKey(it.startedAt) == key }
            .sumOf { it.actualSec } / 60f
    }
    val weekLabels = (6 downTo 0).map { fsDayLabel(addDays(startOfDay(nowMs()), -it)) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTitle(
                "Focus",
                when {
                    focus.active && focus.mode == "Pomodoro" ->
                        "${focus.phase} · cycle ${focus.cyclesDone + 1}" +
                            if (focus.running) "" else " · paused"
                    focus.active -> focus.mode + if (focus.running) "" else " · paused"
                    else -> "One thing at a time"
                }
            ) {
                FsTextAction("Stats") { nav.go(Route("focusStats")) }
            }
        }

        if (!focus.active) {
            item {
                ChipRow(listOf("Countdown", "Pomodoro", "Custom", "Open-ended"), mode) { selected ->
                    mode = selected
                    durationMin = when (selected) {
                        "Pomodoro" -> settings.focusWorkMin
                        "Countdown" -> 25
                        "Custom" -> customMin.toIntOrNull()?.coerceIn(1, 600) ?: 45
                        else -> 0
                    }
                }
            }
            if (mode != "Open-ended") {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(5, 10, 15, 25, 45, 60, 90)) { preset ->
                            FsSmallChip("${preset}m", durationMin == preset && mode != "Custom") {
                                durationMin = preset
                                if (mode == "Custom") mode = "Countdown"
                            }
                        }
                    }
                }
                item {
                    Field(
                        "Custom minutes", customMin,
                        { v ->
                            customMin = v.filter { it.isDigit() }.take(3)
                            customMin.toIntOrNull()?.let {
                                durationMin = it.coerceIn(1, 600); mode = "Custom"
                            }
                        },
                        numeric = true
                    )
                }
            }
            item { Field("Session label", label, { label = it }) }
            if (openTasks.isNotEmpty()) {
                item {
                    Text("Link a task", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FsSmallChip("None", taskId.isEmpty()) { taskId = "" } }
                        items(openTasks, key = { it.id }) { task ->
                            FsSmallChip(task.title.ifBlank { "Untitled" }, taskId == task.id) {
                                taskId = task.id
                                if (label.isBlank()) label = task.title
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (focus.active && focus.label.isNotBlank()) {
                        Text(focus.label, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                    }
                    if (focus.active && focus.mode == "Pomodoro") {
                        TagPill("${focus.phase} · ${focus.cyclesDone} cycles done")
                        Spacer(Modifier.height(8.dp))
                    }
                    Box(contentAlignment = Alignment.Center) {
                        ProgressRing(progress, size = 220, label = "")
                        Box(
                            Modifier.size(176.dp).clip(CircleShape).background(pal.cardStrong)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                fsFmtClock(displaySec), color = pal.text,
                                fontSize = 44.sp, fontWeight = FontWeight.Bold
                            )
                            Text(
                                when {
                                    !focus.active && mode == "Open-ended" -> "counts up"
                                    !focus.active -> "$durationMin min · $mode"
                                    focus.mode == "Open-ended" -> "elapsed"
                                    else -> "of ${focus.plannedMin} min"
                                },
                                color = pal.muted, fontSize = 13.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!focus.active) {
                            PrimaryButton("Start focus", Modifier.weight(1f)) {
                                val planned = when (mode) {
                                    "Open-ended" -> 0
                                    "Custom" -> customMin.toIntOrNull()?.coerceIn(1, 600) ?: durationMin
                                    else -> durationMin
                                }
                                if (mode != "Open-ended" && planned < 1) {
                                    nav.toast("Enter a duration of at least 1 minute")
                                } else {
                                    val f = store.data.focus
                                    f.active = true; f.running = true; f.mode = mode
                                    f.label = label.trim(); f.taskId = taskId
                                    f.plannedMin = planned
                                    f.phase = "Focus"; f.cyclesDone = 0; f.elapsedSec = 0
                                    f.startedAt = nowMs()
                                    f.remainingSec = planned * 60
                                    f.endsAt = if (mode == "Open-ended") 0 else nowMs() + planned * 60_000L
                                    store.save()
                                    scheduleEnd()
                                    nav.toast("Focus started")
                                }
                            }
                        } else if (focus.running) {
                            PrimaryButton("Pause", Modifier.weight(1f)) {
                                val f = store.data.focus
                                if (f.mode == "Open-ended") f.elapsedSec = fsFocusRemaining(f)
                                else f.remainingSec = fsFocusRemaining(f)
                                f.running = false
                                store.save()
                                Notify.cancel(context, "focus-end")
                                nav.toast("Paused")
                            }
                            GhostButton("End", Modifier.weight(1f)) {
                                val f = store.data.focus
                                val actual = if (f.mode == "Open-ended") fsFocusRemaining(f)
                                    else (f.plannedMin * 60 - fsFocusRemaining(f)).coerceAtLeast(0)
                                saveSession(completed = false, actualSec = actual)
                                clearFocus()
                                store.save()
                                Notify.cancel(context, "focus-end")
                                nav.toast("Session ended · ${actual / 60} min")
                            }
                        } else {
                            PrimaryButton("Resume", Modifier.weight(1f)) {
                                val f = store.data.focus
                                f.running = true
                                if (f.mode == "Open-ended") f.startedAt = nowMs()
                                if (f.mode != "Open-ended") {
                                    f.endsAt = nowMs() + f.remainingSec.coerceAtLeast(1) * 1000L
                                }
                                store.save()
                                scheduleEnd()
                                nav.toast("Resumed")
                            }
                            GhostButton("End", Modifier.weight(1f)) {
                                val f = store.data.focus
                                val actual = if (f.mode == "Open-ended") f.elapsedSec
                                    else (f.plannedMin * 60 - f.remainingSec).coerceAtLeast(0)
                                saveSession(completed = false, actualSec = actual)
                                clearFocus()
                                store.save()
                                Notify.cancel(context, "focus-end")
                                nav.toast("Session ended · ${actual / 60} min")
                            }
                        }
                    }
                    if (focus.active && focus.mode == "Pomodoro") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Focus ${settings.focusWorkMin}m · Break ${settings.focusBreakMin}m · " +
                                "Long break ${settings.focusLongBreakMin}m after 4 cycles",
                            color = pal.muted, fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item { SectionHeader("Today", "All stats") { nav.go(Route("focusStats")) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FsStatBox("Minutes today", "$todayMin", Modifier.weight(1f))
                FsStatBox(
                    "Sessions today",
                    store.data.focusSessions.count { dateKey(it.startedAt) == dateKey(nowMs()) }.toString(),
                    Modifier.weight(1f)
                )
                FsStatBox("Total sessions", store.data.focusSessions.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Last 7 days · minutes", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                BarChart(weekValues, weekLabels)
            }
        }
        item { SectionHeader("Session history") }
        if (store.data.focusSessions.isEmpty()) {
            item {
                EmptyState(
                    Icons.Filled.Check, "No sessions yet",
                    "Finish your first focus session and it will appear here."
                )
            }
        } else {
            items(
                store.data.focusSessions.sortedByDescending { it.startedAt }.take(30),
                key = { it.id }
            ) { session ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                session.label.ifBlank { session.mode },
                                color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${fmtDateTime(session.startedAt)} · ${session.mode} · " +
                                    "${session.actualSec / 60}m ${session.actualSec % 60}s" +
                                    if (session.plannedMin > 0) " of ${session.plannedMin}m" else "",
                                color = pal.muted, fontSize = 13.sp
                            )
                        }
                        TagPill(if (session.completed) "Completed" else "Ended early")
                        DeleteIconButton { confirmDeleteSession = session.id }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    confirmDeleteSession?.let { sessionId ->
        ConfirmDialog(
            "Delete session?", "This focus session will be removed from your history.",
            onDismiss = { confirmDeleteSession = null }
        ) {
            store.data.focusSessions.removeAll { it.id == sessionId }
            store.save()
            confirmDeleteSession = null
            nav.toast("Session deleted")
        }
    }
}

@Composable
fun FocusStatsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val version = store.version
    var confirmDeleteSession by remember { mutableStateOf<String?>(null) }
    val sessions = store.data.focusSessions.sortedByDescending { it.startedAt }
    val todayKey = dateKey(nowMs())
    val weekStart = addDays(startOfDay(nowMs()), -6)
    val todayMin = sessions.filter { dateKey(it.startedAt) == todayKey }.sumOf { it.actualSec } / 60
    val weekMin = sessions.filter { it.startedAt >= weekStart }.sumOf { it.actualSec } / 60
    val totalMin = sessions.sumOf { it.actualSec } / 60
    val completionRate = if (sessions.isEmpty()) 0
        else sessions.count { it.completed } * 100 / sessions.size
    val weekValues = (6 downTo 0).map { offset ->
        val key = dateKey(addDays(startOfDay(nowMs()), -offset))
        sessions.filter { dateKey(it.startedAt) == key }.sumOf { it.actualSec } / 60f
    }
    val weekLabels = (6 downTo 0).map { fsDayLabel(addDays(startOfDay(nowMs()), -it)) }
    // version read above keeps this screen fresh after deletes.
    if (version < 0) return

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BackHeader("Focus stats", onBack = { nav.back() }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FsStatBox("Minutes today", "$todayMin", Modifier.weight(1f))
                FsStatBox("Minutes this week", "$weekMin", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FsStatBox("Total sessions", sessions.size.toString(), Modifier.weight(1f))
                FsStatBox("Completion rate", "$completionRate%", Modifier.weight(1f))
                FsStatBox("Total minutes", "$totalMin", Modifier.weight(1f))
            }
        }
        item { SectionHeader("Last 7 days") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Focused minutes per day", color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                BarChart(weekValues, weekLabels)
                Spacer(Modifier.height(6.dp))
                Text(
                    weekValues.joinToString("   ") { "${it.toInt()}m" },
                    color = pal.muted, fontSize = 12.sp
                )
            }
        }
        item { SectionHeader("History") }
        if (sessions.isEmpty()) {
            item {
                EmptyState(
                    Icons.Filled.Check, "No focus sessions yet",
                    "Start a session and your stats will build up here.",
                    "Start focusing"
                ) { nav.go(Route("focus")) }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                session.label.ifBlank { session.mode },
                                color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${fmtDateTime(session.startedAt)} · ${session.mode} · " +
                                    "${session.actualSec / 60}m ${session.actualSec % 60}s" +
                                    if (session.plannedMin > 0) " of ${session.plannedMin}m planned" else "",
                                color = pal.muted, fontSize = 13.sp
                            )
                            val taskTitle = store.data.tasks.firstOrNull { it.id == session.taskId }?.title
                            if (!taskTitle.isNullOrBlank())
                                Text("Task: $taskTitle", color = pal.muted, fontSize = 13.sp, maxLines = 1)
                        }
                        TagPill(if (session.completed) "Completed" else "Ended early")
                        DeleteIconButton { confirmDeleteSession = session.id }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    confirmDeleteSession?.let { sessionId ->
        ConfirmDialog(
            "Delete session?", "This focus session will be removed from your history.",
            onDismiss = { confirmDeleteSession = null }
        ) {
            store.data.focusSessions.removeAll { it.id == sessionId }
            store.save()
            confirmDeleteSession = null
            nav.toast("Session deleted")
        }
    }
}

// ---------- Notes ----------
@Composable
fun NotesScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val version = store.version
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    if (version < 0) return

    val folders = store.data.notes.map { it.folder.ifBlank { "Notes" } }.distinct().sorted()
    val filters = listOf("All") + folders + listOf("Favourites", "Archived")
    val q = query.trim().lowercase()
    val notes = store.data.notes.filter { note ->
        val inFilter = when (filter) {
            "All" -> !note.archived
            "Favourites" -> !note.archived && note.favourite
            "Archived" -> note.archived
            else -> !note.archived && note.folder.ifBlank { "Notes" } == filter
        }
        val inSearch = q.isEmpty() || listOf(note.title, note.body, note.tags, note.folder, note.type)
            .any { it.lowercase().contains(q) }
        inFilter && inSearch
    }.sortedWith(
        compareByDescending<Note> { it.pinned }.thenByDescending { it.updated }
    )

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenTitle("Notes", "${notes.size} shown · ${store.data.notes.count { !it.archived }} total") }
            item { SearchField(query, { query = it }, "Search title, body, tags…") }
            item { ChipRow(filters, filter) { filter = it } }

            if (folders.isNotEmpty()) {
                item { SectionHeader("Collections", "View all") { nav.go(Route("collections")) } }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(folders, key = { it }) { folder ->
                            val count = store.data.notes.count {
                                !it.archived && it.folder.ifBlank { "Notes" } == folder
                            }
                            GlassCard(
                                Modifier.width(150.dp),
                                onClick = { filter = folder }
                            ) {
                                Text("🗂", fontSize = 20.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(folder, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$count notes", color = pal.muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item { SectionHeader(if (filter == "All") "All notes" else filter) }
            if (notes.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Search,
                        when {
                            q.isNotEmpty() -> "No matches"
                            filter == "Archived" -> "Nothing archived"
                            filter == "Favourites" -> "No favourites yet"
                            else -> "No notes yet"
                        },
                        when {
                            q.isNotEmpty() -> "Try a different search."
                            filter == "Archived" -> "Archived notes will appear here."
                            filter == "Favourites" -> "Tap Favourite on a note to keep it here."
                            else -> "Capture an idea, a checklist, anything."
                        },
                        if (q.isNotEmpty() || filter == "Archived") "" else "New note"
                    ) {
                        val note = Note(
                            folder = if (filter in folders) filter else "Notes",
                            favourite = filter == "Favourites"
                        )
                        store.data.notes.add(note)
                        store.save()
                        nav.go(Route("noteEditor", note.id))
                    }
                }
            }
            items(notes, key = { it.id }) { note ->
                GlassCard(Modifier.fillMaxWidth(), onClick = { nav.go(Route("noteEditor", note.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            note.title.ifBlank { "Untitled" },
                            color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (note.pinned) TagPill("📌 Pinned")
                        if (note.favourite) {
                            Spacer(Modifier.width(6.dp)); TagPill("★")
                        }
                    }
                    val preview = when {
                        note.body.isNotBlank() -> note.body
                        note.checks.isNotEmpty() -> note.checks.joinToString(" · ") {
                            (if (it.done) "✓ " else "○ ") + it.title
                        }
                        else -> "Empty note"
                    }
                    Text(preview, color = pal.muted, fontSize = 14.sp, maxLines = 3,
                        overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TagPill(note.type)
                        TagPill(note.folder.ifBlank { "Notes" })
                        if (note.tags.isNotBlank()) TagPill(note.tags)
                    }
                    Text(
                        "Updated ${fmtDateTime(note.updated)}",
                        color = pal.muted, fontSize = 12.sp
                    )
                    Row {
                        FsTextAction(if (note.pinned) "Unpin" else "Pin") {
                            note.pinned = !note.pinned; note.updated = nowMs(); store.save()
                            nav.toast(if (note.pinned) "Note pinned" else "Note unpinned")
                        }
                        FsTextAction(if (note.favourite) "Unfavourite" else "Favourite") {
                            note.favourite = !note.favourite; note.updated = nowMs(); store.save()
                            nav.toast(if (note.favourite) "Added to favourites" else "Removed from favourites")
                        }
                        FsTextAction(if (note.archived) "Unarchive" else "Archive") {
                            note.archived = !note.archived; note.updated = nowMs(); store.save()
                            nav.toast(if (note.archived) "Note archived" else "Note restored")
                        }
                        FsTextAction("Delete", pal.error) { confirmDeleteId = note.id }
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            AddFab("Note") {
                val note = Note(
                    folder = if (filter in folders) filter else "Notes",
                    favourite = filter == "Favourites"
                )
                store.data.notes.add(note)
                store.save()
                nav.go(Route("noteEditor", note.id))
            }
        }
    }

    confirmDeleteId?.let { noteId ->
        val note = store.data.notes.firstOrNull { it.id == noteId }
        ConfirmDialog(
            "Delete note?", "“${note?.title?.ifBlank { "Untitled" } ?: "Untitled"}” will be permanently deleted.",
            onDismiss = { confirmDeleteId = null }
        ) {
            store.data.notes.removeAll { it.id == noteId }
            store.save()
            confirmDeleteId = null
            nav.toast("Note deleted")
        }
    }
}

@Composable
fun NoteEditorScreen(store: Store, nav: Nav, id: String) {
    val pal = LocalPal.current
    val version = store.version
    var confirmDelete by remember { mutableStateOf(false) }
    val note = store.data.notes.firstOrNull { it.id == id }

    if (note == null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BackHeader("Note", onBack = { nav.back() })
            EmptyState(Icons.Filled.Search, "Note not found", "It may have been deleted.", "Go back") { nav.back() }
        }
        return
    }

    var title by remember(id) { mutableStateOf(note.title) }
    var body by remember(id) { mutableStateOf(note.body) }
    var type by remember(id) { mutableStateOf(note.type) }
    var tags by remember(id) { mutableStateOf(note.tags) }
    var folder by remember(id) { mutableStateOf(note.folder) }
    var newCheck by remember(id) { mutableStateOf("") }
    if (version < 0) return

    fun persist(block: (Note) -> Unit) {
        block(note)
        note.updated = nowMs()
        store.save()
    }

    val wordCount = (title + " " + body).trim()
        .split(Regex("\\s+")).count { it.isNotBlank() }
    val projects = store.data.projects.filter { !it.archived }
    val otherNotes = store.data.notes.filter { it.id != note.id && !it.archived }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackHeader("Edit note", onBack = { nav.back() }) {
                TagPill("$wordCount words")
            }
        }
        item {
            Row {
                FsTextAction(if (note.pinned) "📌 Unpin" else "Pin") {
                    persist { it.pinned = !it.pinned }
                    nav.toast(if (note.pinned) "Note pinned" else "Note unpinned")
                }
                FsTextAction(if (note.favourite) "★ Unfavourite" else "Favourite") {
                    persist { it.favourite = !it.favourite }
                    nav.toast(if (note.favourite) "Added to favourites" else "Removed from favourites")
                }
                FsTextAction(if (note.archived) "Unarchive" else "Archive") {
                    persist { it.archived = !it.archived }
                    nav.toast(if (note.archived) "Note archived" else "Note restored")
                    if (note.archived) nav.back()
                }
                FsTextAction("Delete", pal.error) { confirmDelete = true }
            }
        }
        item {
            Field("Title", title, { v -> title = v; persist { it.title = v } })
        }
        item { ChipRow(fsNoteTypes, type) { selected -> type = selected; persist { it.type = selected } } }
        item {
            Field(
                "Body", body, { v -> body = v; persist { it.body = v } },
                singleLine = false, minLines = 8
            )
            Text(
                "$wordCount words · auto-saved · updated ${fmtDateTime(note.updated)}",
                color = pal.muted, fontSize = 12.sp
            )
        }
        if (type == "Checklist") {
            item { SectionHeader("Checklist") }
            if (note.checks.isEmpty()) {
                item {
                    Text("No items yet — add your first one below.", color = pal.muted, fontSize = 14.sp)
                }
            }
            items(note.checks.toList(), key = { it.id }) { check ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CheckCircle(check.done) {
                            persist { n ->
                                n.checks.firstOrNull { it.id == check.id }?.let { it.done = !it.done }
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            check.title, color = if (check.done) pal.muted else pal.text,
                            fontSize = 15.sp, modifier = Modifier.weight(1f),
                            textDecoration = if (check.done) TextDecoration.LineThrough else null
                        )
                        DeleteIconButton {
                            persist { n -> n.checks.removeAll { it.id == check.id } }
                            nav.toast("Item deleted")
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        Field("New checklist item", newCheck, { newCheck = it })
                    }
                    PrimaryButton("Add") {
                        if (newCheck.isBlank()) {
                            nav.toast("Type an item first")
                        } else {
                            val itemTitle = newCheck.trim()
                            persist { it.checks.add(SubTask(title = itemTitle)) }
                            newCheck = ""
                        }
                    }
                }
            }
        }
        item { Field("Tags (comma separated)", tags, { v -> tags = v; persist { it.tags = v } }) }
        item {
            Field("Folder / collection", folder, { v ->
                folder = v; persist { it.folder = v.ifBlank { "Notes" } }
            })
        }
        if (projects.isNotEmpty()) {
            item {
                Text("Project", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FsSmallChip("None", note.projectId.isEmpty()) { persist { it.projectId = "" } }
                    }
                    items(projects, key = { it.id }) { project ->
                        FsSmallChip(project.title.ifBlank { "Untitled" }, note.projectId == project.id) {
                            persist { it.projectId = project.id }
                            nav.toast("Linked to ${project.title}")
                        }
                    }
                }
            }
        }
        if (otherNotes.isNotEmpty()) {
            item {
                Text("Linked note", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FsSmallChip("None", note.linkedNoteId.isEmpty()) { persist { it.linkedNoteId = "" } }
                    }
                    items(otherNotes, key = { it.id }) { other ->
                        FsSmallChip(other.title.ifBlank { "Untitled" }, note.linkedNoteId == other.id) {
                            persist { it.linkedNoteId = other.id }
                            nav.toast("Linked note set")
                        }
                    }
                }
                val linked = otherNotes.firstOrNull { it.id == note.linkedNoteId }
                if (linked != null) {
                    Spacer(Modifier.height(6.dp))
                    FsTextAction("Open linked note: ${linked.title.ifBlank { "Untitled" }}") {
                        nav.go(Route("noteEditor", linked.id))
                    }
                }
            }
        }
        item {
            PrimaryButton("Done", Modifier.fillMaxWidth()) {
                persist {
                    it.title = title; it.body = body; it.type = type
                    it.tags = tags; it.folder = folder.ifBlank { "Notes" }
                }
                nav.toast("Note saved")
                nav.back()
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    if (confirmDelete) {
        ConfirmDialog(
            "Delete note?", "“${title.ifBlank { "Untitled" }}” will be permanently deleted.",
            onDismiss = { confirmDelete = false }
        ) {
            store.data.notes.removeAll { it.id == note.id }
            store.save()
            confirmDelete = false
            nav.toast("Note deleted")
            nav.back()
        }
    }
}

// ---------- Journal & memories ----------
@Composable
fun JournalScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val version = store.version
    var tab by remember { mutableStateOf("Journal") }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var creatingMemory by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    if (version < 0) return

    val entries = when (tab) {
        "Memories" -> store.data.journal.filter { it.isMemory }.sortedByDescending { it.date }
        "Timeline" -> store.data.journal.sortedByDescending { it.date }
        else -> store.data.journal.filter { !it.isMemory }.sortedByDescending { it.date }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenTitle(
                    "Journal",
                    "${store.data.journal.count { !it.isMemory }} entries · " +
                        "${store.data.journal.count { it.isMemory }} memories"
                )
            }
            item { ChipRow(listOf("Journal", "Memories", "Timeline"), tab) { tab = it } }
            if (tab == "Timeline" && entries.isNotEmpty()) {
                item {
                    Text(
                        "Journal entries and memories together, newest first.",
                        color = pal.muted, fontSize = 13.sp
                    )
                }
            }
            if (entries.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Add,
                        when (tab) {
                            "Memories" -> "No memories yet"
                            "Timeline" -> "Your timeline is empty"
                            else -> "No journal entries yet"
                        },
                        when (tab) {
                            "Memories" -> "Save a moment with a photo and place."
                            "Timeline" -> "Entries and memories will appear here together."
                            else -> "Write today's highlights, lessons and gratitude."
                        },
                        if (tab == "Memories") "Add memory" else "Add entry"
                    ) {
                        editingId = null
                        creatingMemory = tab == "Memories"
                        editorOpen = true
                    }
                }
            }
            items(entries, key = { it.id }) { entry ->
                FsJournalCard(
                    entry,
                    onClick = { editingId = entry.id; creatingMemory = entry.isMemory; editorOpen = true },
                    onDelete = { confirmDeleteId = entry.id }
                )
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            AddFab(if (tab == "Memories") "Memory" else "Entry") {
                editingId = null
                creatingMemory = tab == "Memories"
                editorOpen = true
            }
        }
    }

    if (editorOpen) {
        key(editingId ?: "new", creatingMemory) {
            FsJournalEditorSheet(
                store, nav,
                existing = editingId?.let { id -> store.data.journal.firstOrNull { it.id == id } },
                startAsMemory = creatingMemory
            ) { editorOpen = false; editingId = null }
        }
    }
    confirmDeleteId?.let { entryId ->
        val entry = store.data.journal.firstOrNull { it.id == entryId }
        ConfirmDialog(
            if (entry?.isMemory == true) "Delete memory?" else "Delete entry?",
            "“${entry?.title?.ifBlank { "Untitled" } ?: "Untitled"}” will be permanently deleted.",
            onDismiss = { confirmDeleteId = null }
        ) {
            store.data.journal.removeAll { it.id == entryId }
            store.save()
            confirmDeleteId = null
            nav.toast("Deleted")
        }
    }
}

@Composable
private fun FsJournalCard(entry: JournalEntry, onClick: () -> Unit, onDelete: () -> Unit) {
    val pal = LocalPal.current
    val bitmap = fsRememberImageBitmap(entry.photoUri)
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap, contentDescription = entry.title.ifBlank { "Memory photo" },
                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(10.dp))
        } else if (entry.photoUri.isNotBlank()) {
            Text("📷 Photo attached", color = pal.muted, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title.ifBlank { if (entry.isMemory) "Memory" else "Journal entry" },
                    color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    fmtDate(entry.date) + if (entry.place.isNotBlank()) " · 📍 ${entry.place}" else "",
                    color = pal.muted, fontSize = 13.sp
                )
            }
            TagPill(if (entry.isMemory) "Memory" else "Journal")
        }
        if (entry.body.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(entry.body, color = pal.muted, fontSize = 14.sp, maxLines = 4,
                overflow = TextOverflow.Ellipsis)
        }
        if (entry.highlights.isNotBlank())
            Text("✦ ${entry.highlights}", color = pal.text, fontSize = 14.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        if (entry.gratitude.isNotBlank())
            Text("Gratitude: ${entry.gratitude}", color = pal.muted, fontSize = 13.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        if (entry.lessons.isNotBlank())
            Text("Lesson: ${entry.lessons}", color = pal.muted, fontSize = 13.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        Row {
            FsTextAction("Edit") { onClick() }
            FsTextAction("Delete", pal.error) { onDelete() }
        }
    }
}

@Composable
private fun FsJournalEditorSheet(
    store: Store, nav: Nav, existing: JournalEntry?,
    startAsMemory: Boolean, onDismiss: () -> Unit
) {
    val pal = LocalPal.current
    var date by remember(existing?.id) { mutableStateOf(existing?.date ?: nowMs()) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing?.id) { mutableStateOf(existing?.body ?: "") }
    var highlights by remember(existing?.id) { mutableStateOf(existing?.highlights ?: "") }
    var lessons by remember(existing?.id) { mutableStateOf(existing?.lessons ?: "") }
    var gratitude by remember(existing?.id) { mutableStateOf(existing?.gratitude ?: "") }
    var place by remember(existing?.id) { mutableStateOf(existing?.place ?: "") }
    var photoUri by remember(existing?.id) { mutableStateOf(existing?.photoUri ?: "") }
    var isMemory by remember(existing?.id) { mutableStateOf(existing?.isMemory ?: startAsMemory) }
    var confirmDelete by remember { mutableStateOf(false) }

    val pickerContext = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                pickerContext.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // GetContent grants may be temporary; the uri string is still stored.
            }
            photoUri = uri.toString()
            nav.toast("Photo attached")
        }
    }
    val bitmap = fsRememberImageBitmap(photoUri)

    EditorSheet(
        when {
            existing != null && isMemory -> "Edit memory"
            existing != null -> "Edit entry"
            isMemory -> "New memory"
            else -> "New journal entry"
        },
        onDismiss
    ) {
        ToggleRow("Save as memory", "Memories can carry a photo and place", isMemory) { isMemory = it }
        DateField("Date", date, { date = it }, allowClear = false)
        Field("Title", title, { title = it })
        Field("Write…", body, { body = it }, singleLine = false, minLines = 5)
        Field("Highlights", highlights, { highlights = it }, singleLine = false, minLines = 2)
        Field("Lessons", lessons, { lessons = it }, singleLine = false, minLines = 2)
        Field("Gratitude", gratitude, { gratitude = it }, singleLine = false, minLines = 2)
        Field("Place", place, { place = it })
        if (bitmap != null) {
            Image(
                bitmap = bitmap, contentDescription = "Selected photo",
                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
        } else if (photoUri.isNotBlank()) {
            Text("📷 Photo attached", color = pal.muted, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                if (photoUri.isBlank()) "Add photo" else "Change photo",
                Modifier.weight(1f)
            ) { picker.launch("image/*") }
            if (photoUri.isNotBlank()) {
                GhostButton("Remove photo", Modifier.weight(1f)) { photoUri = "" }
            }
        }
        PrimaryButton(if (existing == null) "Save" else "Save changes", Modifier.fillMaxWidth()) {
            if (title.isBlank() && body.isBlank() && highlights.isBlank()) {
                nav.toast("Write a title or a few words first")
            } else {
                val entry = existing ?: JournalEntry().also { store.data.journal.add(it) }
                entry.date = if (date == 0L) nowMs() else date
                entry.title = title.trim()
                entry.body = body.trim()
                entry.highlights = highlights.trim()
                entry.lessons = lessons.trim()
                entry.gratitude = gratitude.trim()
                entry.place = place.trim()
                entry.photoUri = photoUri
                entry.isMemory = isMemory
                store.save()
                nav.toast(if (isMemory) "Memory saved" else "Entry saved")
                onDismiss()
            }
        }
        if (existing != null) {
            GhostButton("Delete", Modifier.fillMaxWidth()) { confirmDelete = true }
        }
    }
    if (confirmDelete && existing != null) {
        ConfirmDialog(
            "Delete?", "This will be permanently deleted.",
            onDismiss = { confirmDelete = false }
        ) {
            store.data.journal.removeAll { it.id == existing.id }
            store.save()
            confirmDelete = false
            nav.toast("Deleted")
            onDismiss()
        }
    }
}

// ---------- Collections ----------
@Composable
fun CollectionsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val version = store.version
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    if (version < 0) return

    val folders = store.data.notes
        .groupBy { it.folder.ifBlank { "Notes" } }
        .map { (folder, notes) -> folder to notes }
        .sortedBy { it.first.lowercase() }
    val tags = store.data.notes
        .flatMap { note -> note.tags.split(",").map { it.trim() }.filter { it.isNotBlank() } }
        .groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenTitle(
                    "Collections",
                    "${folders.size} folders · ${tags.size} tags · ${store.data.notes.size} notes"
                )
            }
            item { SectionHeader("Folders", "New collection") { newName = ""; showCreate = true } }
            if (folders.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Add, "No collections yet",
                        "Create a collection to group related notes together.",
                        "Create collection"
                    ) { newName = ""; showCreate = true }
                }
            }
            items(folders, key = { it.first }) { (folder, notes) ->
                val active = notes.count { !it.archived }
                val pinned = notes.count { it.pinned && !it.archived }
                GlassCard(
                    Modifier.fillMaxWidth(),
                    onClick = {
                        nav.go(Route("notes"))
                        nav.toast("In Notes, tap the “$folder” chip to see this collection")
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(pal.accentSoft),
                            contentAlignment = Alignment.Center
                        ) { Text("🗂", fontSize = 20.sp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(folder, color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "$active notes" +
                                    if (pinned > 0) " · $pinned pinned" else "" +
                                    if (notes.size > active) " · ${notes.size - active} archived" else "",
                                color = pal.muted, fontSize = 13.sp
                            )
                            val recent = notes.filter { !it.archived }
                                .sortedByDescending { it.updated }.take(3)
                            if (recent.isNotEmpty()) {
                                Text(
                                    recent.joinToString(" · ") { it.title.ifBlank { "Untitled" } },
                                    color = pal.muted, fontSize = 13.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TagPill(active.toString())
                    }
                }
            }
            item { SectionHeader("Tags") }
            if (tags.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            "No tags yet. Add comma-separated tags in a note and they will be counted here.",
                            color = pal.muted, fontSize = 14.sp
                        )
                    }
                }
            } else {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        tags.chunked(3).forEach { rowTags ->
                            Row(
                                Modifier.padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowTags.forEach { (tag, count) ->
                                    FsSmallChip("#$tag · $count", false) {
                                        nav.go(Route("notes"))
                                        nav.toast("Search “$tag” in Notes to see these")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            AddFab("Collection") { newName = ""; showCreate = true }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = pal.cardStrong,
            title = { Text("New collection", color = pal.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Collection name", newName, { newName = it })
                    Text(
                        "A pinned note with this name is created inside the collection, " +
                            "so the folder exists right away. Rename or edit it anytime in Notes.",
                        color = pal.muted, fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newName.trim()
                    when {
                        name.isBlank() -> nav.toast("Collection name is required")
                        folders.any { it.first.equals(name, ignoreCase = true) } ->
                            nav.toast("“$name” already exists")
                        else -> {
                            store.data.notes.add(
                                Note(
                                    title = name,
                                    body = "Collection: $name\n\nNotes in this collection use the folder “$name”.",
                                    folder = name,
                                    pinned = true
                                )
                            )
                            store.save()
                            showCreate = false
                            nav.toast("Collection “$name” created")
                        }
                    }
                }) { Text("Create", color = pal.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel", color = pal.text) }
            }
        )
    }
}
