package `in`.lifegrid.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ============================== shared helpers ==============================

private val planCategories = listOf("Personal", "Work", "Study", "Health", "Finance", "Home", "Other")
private val planPriorities = listOf("Urgent", "High", "Normal", "Low")
private val planRecurrences = listOf("None", "Daily", "Weekly", "Monthly", "Yearly", "Every 2 days", "Every 3 days")

private fun planPriorityRank(p: String): Int = when (p) { "Urgent" -> 0; "High" -> 1; "Normal" -> 2; else -> 3 }

private fun planDueLabel(t: TaskItem): Pair<String, Boolean> {
    if (t.due == 0L) return "No due date" to false
    val today = startOfDay(nowMs())
    val day = startOfDay(t.due)
    return when {
        t.done -> "Due ${fmtDateShort(t.due)}" to false
        day < today -> "Overdue · ${fmtDateShort(t.due)}" to true
        day == today -> "Today · ${fmtTime(t.due)}" to false
        day == addDays(today, 1) -> "Tomorrow · ${fmtTime(t.due)}" to false
        else -> "${fmtDateShort(t.due)} · ${fmtTime(t.due)}" to false
    }
}

private fun planRemainingLabel(target: Long): String {
    if (target == 0L) return "No target date"
    val days = ((startOfDay(target) - startOfDay(nowMs())) / 86400000L).toInt()
    return when {
        days < 0 -> "${-days} day${if (days == -1) "" else "s"} overdue"
        days == 0 -> "Due today"
        days == 1 -> "1 day left"
        else -> "$days days left"
    }
}

private fun planFmtNum(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

private fun planScheduleTask(ctx: Context, t: TaskItem) {
    if (!t.done && !t.archived && t.reminder > nowMs())
        Notify.schedule(ctx, "task-${t.id}", t.title, "Task reminder" +
            if (t.due != 0L) " · due ${fmtDateTime(t.due)}" else "", t.reminder, "task", t.id)
    else Notify.cancel(ctx, "task-${t.id}")
}

private fun planScheduleEvent(ctx: Context, e: EventItem) {
    val at = e.start - e.reminderMin * 60000L
    if (at > nowMs())
        Notify.schedule(ctx, "event-${e.id}", e.title,
            "Starts ${fmtTime(e.start)}" + if (e.location.isNotBlank()) " · ${e.location}" else "",
            at, "event", e.id)
    else Notify.cancel(ctx, "event-${e.id}")
}

/** Marks [t] complete; creates the next occurrence for recurring tasks. Returns next due (0 = none). Caller saves. */
private fun planCompleteTask(store: Store, ctx: Context, t: TaskItem): Long {
    t.done = true
    t.completedAt = nowMs()
    Notify.cancel(ctx, "task-${t.id}")
    if (t.recurrence != "None" && t.due != 0L) {
        val next = nextRecurrence(t.due, t.recurrence, maxOf(nowMs(), t.due))
        if (next > 0) {
            val delta = next - t.due
            val copy = t.copy(
                id = newId(), due = next,
                start = if (t.start != 0L) t.start + delta else 0,
                reminder = if (t.reminder != 0L) t.reminder + delta else 0,
                subtasks = t.subtasks.map { SubTask(title = it.title, done = false) }.toMutableList(),
                done = false, archived = false, created = nowMs(), completedAt = 0
            )
            store.data.tasks.add(copy)
            planScheduleTask(ctx, copy)
            return next
        }
    }
    return 0
}

private fun planToggleTask(store: Store, nav: Nav, ctx: Context, t: TaskItem) {
    if (t.done) {
        t.done = false; t.completedAt = 0
        planScheduleTask(ctx, t)
        store.save(); nav.toast("Task reopened")
    } else {
        val next = planCompleteTask(store, ctx, t)
        store.save()
        nav.toast(if (next > 0) "Completed · next due ${fmtDateShort(next)}" else "Task completed")
    }
}

private fun planDuplicateTask(store: Store, nav: Nav, ctx: Context, t: TaskItem) {
    val copy = t.copy(
        id = newId(), title = t.title + " copy",
        subtasks = t.subtasks.map { SubTask(title = it.title, done = it.done) }.toMutableList(),
        done = false, archived = false, created = nowMs(), completedAt = 0
    )
    store.data.tasks.add(copy)
    planScheduleTask(ctx, copy)
    store.save(); nav.toast("Task duplicated")
}

private fun planDeleteTask(store: Store, nav: Nav, ctx: Context, t: TaskItem) {
    Notify.cancel(ctx, "task-${t.id}")
    store.data.tasks.removeAll { it.id == t.id }
    store.save(); nav.toast("Task deleted")
}

@Composable
private fun PlanLabel(text: String) {
    val pal = LocalPal.current
    Text(text, color = pal.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

/** Chips where value != label (ids, minute values). options = value to label. */
@Composable
private fun PlanChoiceChips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val pal = LocalPal.current
    if (options.isEmpty()) {
        Text("None available", color = pal.muted, fontSize = 13.sp)
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (value, label) ->
            val sel = value == selected
            Box(Modifier.clip(RoundedCornerShape(50))
                .background(if (sel) pal.accent else pal.card)
                .border(1.dp, if (sel) pal.accent else pal.border, RoundedCornerShape(50))
                .clickable { onSelect(value) }
                .padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(label, color = if (sel) (if (pal.dark) Color(0xFF17131F) else Color.White) else pal.text,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PlanSubtaskEditor(subtasks: List<SubTask>, onChange: (List<SubTask>) -> Unit) {
    val pal = LocalPal.current
    var draft by remember { mutableStateOf("") }
    PlanLabel("Subtasks")
    subtasks.forEachIndexed { idx, s ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckCircle(s.done) {
                onChange(subtasks.mapIndexed { i, it -> if (i == idx) it.copy(done = !it.done) else it })
            }
            Box(Modifier.weight(1f)) {
                Field("Subtask ${idx + 1}", s.title, { v ->
                    onChange(subtasks.mapIndexed { i, it -> if (i == idx) it.copy(title = v) else it })
                })
            }
            IconButton(onClick = { onChange(subtasks.filterIndexed { i, _ -> i != idx }) }) {
                Icon(Icons.Filled.Close, "Remove subtask", tint = pal.error, modifier = Modifier.size(18.dp))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field("New subtask", draft, { draft = it }) }
        IconButton(onClick = {
            if (draft.isNotBlank()) { onChange(subtasks + SubTask(title = draft.trim())); draft = "" }
        }) { Icon(Icons.Filled.Add, "Add subtask", tint = pal.accent) }
    }
}

@Composable
private fun PlanMilestoneEditor(milestones: List<Milestone>, onChange: (List<Milestone>) -> Unit) {
    val pal = LocalPal.current
    var draft by remember { mutableStateOf("") }
    PlanLabel("Milestones")
    milestones.forEachIndexed { idx, m ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckCircle(m.done) {
                onChange(milestones.mapIndexed { i, it -> if (i == idx) it.copy(done = !it.done) else it })
            }
            Box(Modifier.weight(1f)) {
                Field("Milestone ${idx + 1}", m.title, { v ->
                    onChange(milestones.mapIndexed { i, it -> if (i == idx) it.copy(title = v) else it })
                })
            }
            IconButton(onClick = { onChange(milestones.filterIndexed { i, _ -> i != idx }) }) {
                Icon(Icons.Filled.Close, "Remove milestone", tint = pal.error, modifier = Modifier.size(18.dp))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field("New milestone", draft, { draft = it }) }
        IconButton(onClick = {
            if (draft.isNotBlank()) { onChange(milestones + Milestone(title = draft.trim())); draft = "" }
        }) { Icon(Icons.Filled.Add, "Add milestone", tint = pal.accent) }
    }
}

/** Live milestone list (detail screens): toggles/adds/deletes mutate + save immediately. */
@Composable
private fun PlanMilestoneList(store: Store, nav: Nav, milestones: MutableList<Milestone>) {
    val pal = LocalPal.current
    var draft by remember { mutableStateOf("") }
    if (milestones.isEmpty())
        Text("No milestones yet. Add the first step below.", color = pal.muted, fontSize = 14.sp)
    milestones.toList().forEach { m ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CheckCircle(m.done) {
                m.done = !m.done; store.save()
                nav.toast(if (m.done) "Milestone done" else "Milestone reopened")
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.title, color = if (m.done) pal.muted else pal.text, fontSize = 15.sp,
                    textDecoration = if (m.done) TextDecoration.LineThrough else null)
                if (m.due != 0L) Text(fmtDate(m.due), color = pal.muted, fontSize = 12.sp)
            }
            IconButton(onClick = { milestones.removeAll { it.id == m.id }; store.save(); nav.toast("Milestone removed") }) {
                Icon(Icons.Filled.Delete, "Delete milestone", tint = pal.error, modifier = Modifier.size(18.dp))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field("Add milestone", draft, { draft = it }) }
        IconButton(onClick = {
            if (draft.isBlank()) nav.toast("Type a milestone first")
            else { milestones.add(Milestone(title = draft.trim())); draft = ""; store.save() }
        }) { Icon(Icons.Filled.Add, "Add milestone", tint = pal.accent) }
    }
}

// ============================== task row ==============================

@Composable
private fun PlanTaskRow(
    store: Store, nav: Nav, task: TaskItem,
    selectMode: Boolean = false, selected: Boolean = false, onToggleSelect: () -> Unit = {}
) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    var menu by remember(task.id) { mutableStateOf(false) }
    var editing by remember(task.id) { mutableStateOf(false) }
    var confirmDelete by remember(task.id) { mutableStateOf(false) }
    val (dueText, overdue) = planDueLabel(task)
    val projectName = store.data.projects.firstOrNull { it.id == task.projectId }?.title
    val goalName = store.data.goals.firstOrNull { it.id == task.goalId }?.title

    GlassCard(Modifier.fillMaxWidth(), onClick = {
        if (selectMode) onToggleSelect() else nav.go(Route("taskDetail", task.id))
    }) {
        Row(verticalAlignment = Alignment.Top) {
            if (selectMode) {
                Checkbox(checked = selected, onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(checkedColor = pal.accent))
            } else {
                Box(Modifier.padding(top = 2.dp)) {
                    CheckCircle(task.done) { planToggleTask(store, nav, ctx, task) }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(task.title.ifBlank { "Untitled task" },
                    color = if (task.done) pal.muted else pal.text, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null)
                if (task.desc.isNotBlank())
                    Text(task.desc, color = pal.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TagPill(task.priority, priorityColor(task.priority, pal))
                    TagPill(task.category)
                    Text(dueText, color = if (overdue) pal.error else pal.muted,
                        fontSize = 12.sp, fontWeight = if (overdue) FontWeight.Bold else FontWeight.Normal)
                }
                if (projectName != null || goalName != null || task.tags.isNotBlank() || task.recurrence != "None") {
                    Spacer(Modifier.height(4.dp))
                    Text(listOfNotNull(
                        projectName?.let { "Project: $it" }, goalName?.let { "Goal: $it" },
                        task.tags.takeIf { it.isNotBlank() }?.let { "#$it" },
                        task.recurrence.takeIf { it != "None" }?.let { "Repeats $it" }
                    ).joinToString(" · "), color = pal.muted, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (task.subtasks.isNotEmpty()) {
                    val doneCount = task.subtasks.count { it.done }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            ProgressBar(doneCount.toFloat() / task.subtasks.size)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("$doneCount/${task.subtasks.size}", color = pal.muted, fontSize = 12.sp)
                    }
                }
            }
            if (!selectMode) {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, "Task actions", tint = pal.muted)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Open") },
                            leadingIcon = { Icon(Icons.Filled.ArrowForward, null) },
                            onClick = { menu = false; nav.go(Route("taskDetail", task.id)) })
                        DropdownMenuItem(text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null) },
                            onClick = { menu = false; editing = true })
                        DropdownMenuItem(text = { Text("Duplicate") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                            onClick = { menu = false; planDuplicateTask(store, nav, ctx, task) })
                        if (task.archived) {
                            DropdownMenuItem(text = { Text("Restore") },
                                leadingIcon = { Icon(Icons.Filled.Unarchive, null) },
                                onClick = {
                                    menu = false; task.archived = false
                                    planScheduleTask(ctx, task); store.save(); nav.toast("Task restored")
                                })
                        } else {
                            DropdownMenuItem(text = { Text("Archive") },
                                leadingIcon = { Icon(Icons.Filled.Archive, null) },
                                onClick = {
                                    menu = false; task.archived = true
                                    Notify.cancel(ctx, "task-${task.id}"); store.save(); nav.toast("Task archived")
                                })
                        }
                        DropdownMenuItem(text = { Text("Delete", color = pal.error) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = pal.error) },
                            onClick = { menu = false; confirmDelete = true })
                    }
                }
            }
        }
    }
    if (editing) TaskEditorSheet(store, nav, task) { editing = false }
    if (confirmDelete) ConfirmDialog("Delete task?", "\"${task.title}\" will be permanently deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = { confirmDelete = false; planDeleteTask(store, nav, ctx, task) })
}

// ============================== Tasks screen ==============================

@Composable
fun TasksScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    store.version // recompose on save
    val data = store.data
    var view by remember { mutableStateOf("Today") }
    var query by remember { mutableStateOf("") }
    var priorityFilter by remember { mutableStateOf("All priorities") }
    var categoryFilter by remember { mutableStateOf("All categories") }
    var sort by remember { mutableStateOf("Due") }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showEditor by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val baseViews = listOf("Inbox", "Today", "Upcoming", "Overdue", "Completed", "All", "Archived")
    val customLists = data.tasks.map { it.listName.trim() }
        .filter { it.isNotBlank() && it !in baseViews }.distinct().sorted()
    val todayStart = startOfDay(nowMs())

    fun inView(t: TaskItem): Boolean = when (view) {
        "Inbox" -> !t.archived && !t.done && t.listName == "Inbox"
        "Today" -> !t.archived && !t.done && t.due != 0L && startOfDay(t.due) == todayStart
        "Upcoming" -> !t.archived && !t.done && t.due > addDays(todayStart, 1) - 1
        "Overdue" -> !t.archived && !t.done && t.due != 0L && startOfDay(t.due) < todayStart
        "Completed" -> !t.archived && t.done
        "All" -> !t.archived
        "Archived" -> t.archived
        else -> !t.archived && t.listName == view
    }
    val q = query.trim().lowercase()
    val filtered = data.tasks.filter { t ->
        inView(t) &&
            (priorityFilter == "All priorities" || t.priority == priorityFilter) &&
            (categoryFilter == "All categories" || t.category == categoryFilter) &&
            (q.isEmpty() || listOf(t.title, t.desc, t.tags, t.category, t.listName)
                .any { it.lowercase().contains(q) })
    }
    val shown = when (sort) {
        "Priority" -> filtered.sortedWith(compareBy({ it.done }, { planPriorityRank(it.priority) },
            { if (it.due == 0L) Long.MAX_VALUE else it.due }))
        "Newest" -> filtered.sortedByDescending { it.created }
        "Title" -> filtered.sortedBy { it.title.lowercase() }
        else -> filtered.sortedWith(compareBy({ it.done },
            { if (it.due == 0L) Long.MAX_VALUE else it.due }, { planPriorityRank(it.priority) }))
    }
    val categories = (planCategories + data.tasks.map { it.category }).distinct()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenTitle("Tasks", "${shown.size} in $view" +
                    if (data.tasks.count { !it.done && !it.archived && it.due != 0L && startOfDay(it.due) < todayStart } > 0)
                        " · ${data.tasks.count { !it.done && !it.archived && it.due != 0L && startOfDay(it.due) < todayStart }} overdue" else "") {
                    TextButton(onClick = { selectMode = !selectMode; selected = emptySet() },
                        colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                        Text(if (selectMode) "Done" else "Select", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item { SearchField(query, { query = it }, "Search tasks, tags, lists") }
            item { ChipRow(baseViews + customLists, view) { view = it; selected = emptySet() } }
            item { ChipRow(listOf("All priorities") + planPriorities, priorityFilter) { priorityFilter = it } }
            item { ChipRow(listOf("All categories") + categories, categoryFilter) { categoryFilter = it } }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlanLabel("Sort by")
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        ChipRow(listOf("Due", "Priority", "Newest", "Title"), sort) { sort = it }
                    }
                }
            }
            if (selectMode) item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("${selected.size} selected", color = pal.text, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("Select all", Modifier.weight(1f)) { selected = shown.map { it.id }.toSet() }
                        GhostButton("Clear", Modifier.weight(1f)) { selected = emptySet() }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Complete", Modifier.weight(1f), enabled = selected.isNotEmpty()) {
                            var nextCount = 0
                            data.tasks.filter { it.id in selected && !it.done }.toList().forEach {
                                if (planCompleteTask(store, ctx, it) > 0) nextCount++
                            }
                            store.save()
                            nav.toast("Completed ${selected.size} task(s)" +
                                if (nextCount > 0) " · $nextCount next occurrence(s) created" else "")
                            selected = emptySet(); selectMode = false
                        }
                        GhostButton("Archive", Modifier.weight(1f)) {
                            if (selected.isEmpty()) nav.toast("Select tasks first") else {
                                data.tasks.filter { it.id in selected }.forEach {
                                    it.archived = true; Notify.cancel(ctx, "task-${it.id}")
                                }
                                store.save(); nav.toast("Archived ${selected.size} task(s)")
                                selected = emptySet(); selectMode = false
                            }
                        }
                        GhostButton("Delete", Modifier.weight(1f)) {
                            if (selected.isEmpty()) nav.toast("Select tasks first") else confirmBulkDelete = true
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                item {
                    val (title, body) = when {
                        q.isNotEmpty() -> "No matches" to "Nothing matches \"$query\" in $view. Try another search."
                        view == "Today" -> "Nothing due today" to "Enjoy the clear day, or add a task for today."
                        view == "Overdue" -> "All caught up" to "No overdue tasks. Nice work."
                        view == "Completed" -> "Nothing completed yet" to "Finished tasks will appear here."
                        view == "Upcoming" -> "Nothing upcoming" to "Tasks with a future due date will appear here."
                        view == "Archived" -> "Archive is empty" to "Archived tasks will appear here."
                        view == "Inbox" -> "Inbox zero" to "New tasks land in the Inbox until you organise them."
                        else -> "No tasks here" to "Add your first task to this list."
                    }
                    EmptyState(Icons.Filled.CheckCircle, title, body,
                        if (view == "Completed" || view == "Archived") "View all tasks" else "Add task") {
                        if (view == "Completed" || view == "Archived") view = "All" else showEditor = true
                    }
                }
            } else {
                items(shown, key = { it.id }) { task ->
                    PlanTaskRow(store, nav, task, selectMode, task.id in selected) {
                        selected = if (task.id in selected) selected - task.id else selected + task.id
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp)) {
            AddFab("Add task") { showEditor = true }
        }
    }
    if (showEditor) TaskEditorSheet(store, nav, null) { showEditor = false }
    if (confirmBulkDelete) ConfirmDialog("Delete ${selected.size} task(s)?",
        "Selected tasks will be permanently deleted.",
        onDismiss = { confirmBulkDelete = false },
        onConfirm = {
            confirmBulkDelete = false
            selected.forEach { Notify.cancel(ctx, "task-$it") }
            data.tasks.removeAll { it.id in selected }
            store.save(); nav.toast("Deleted ${selected.size} task(s)")
            selected = emptySet(); selectMode = false
        })
}

// ============================== task editor / detail ==============================

@Composable
fun TaskEditorSheet(
    store: Store, nav: Nav, existing: TaskItem?,
    presetProjectId: String = "", presetGoalId: String = "",
    onDismiss: () -> Unit
) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.desc ?: "") }
    var due by remember { mutableLongStateOf(existing?.due ?: 0L) }
    var start by remember { mutableLongStateOf(existing?.start ?: 0L) }
    var priority by remember { mutableStateOf(existing?.priority ?: "Normal") }
    var category by remember { mutableStateOf(existing?.category ?: "Personal") }
    var listName by remember { mutableStateOf(existing?.listName ?: "Inbox") }
    var projectId by remember { mutableStateOf(existing?.projectId ?: presetProjectId) }
    var goalId by remember { mutableStateOf(existing?.goalId ?: presetGoalId) }
    var tags by remember { mutableStateOf(existing?.tags ?: "") }
    var reminder by remember { mutableLongStateOf(existing?.reminder ?: 0L) }
    var estimate by remember { mutableStateOf(existing?.estimateMin?.takeIf { it > 0 }?.toString() ?: "") }
    var recurrence by remember { mutableStateOf(existing?.recurrence ?: "None") }
    var subtasks by remember {
        mutableStateOf<List<SubTask>>(existing?.subtasks?.map { it.copy() } ?: emptyList())
    }
    var confirmDelete by remember { mutableStateOf(false) }

    EditorSheet(if (existing == null) "New task" else "Edit task", onDismiss) {
        Field("Title *", title, { title = it })
        Field("Description", desc, { desc = it }, singleLine = false, minLines = 2)
        DateTimeField("Due date & time", due, { due = it })
        DateTimeField("Start date & time", start, { start = it })
        PlanLabel("Priority")
        ChipRow(planPriorities, priority) { priority = it }
        PlanLabel("Category")
        ChipRow((planCategories + category).distinct(), category) { category = it }
        Field("Custom category", if (category in planCategories) "" else category,
            { if (it.isNotBlank()) category = it })
        Field("List name", listName, { listName = it })
        PlanLabel("Project")
        PlanChoiceChips(listOf("" to "None") +
            store.data.projects.filter { !it.archived }.map { it.id to it.title.ifBlank { "Untitled" } },
            projectId) { projectId = it }
        PlanLabel("Goal")
        PlanChoiceChips(listOf("" to "None") +
            store.data.goals.map { it.id to it.title.ifBlank { "Untitled" } },
            goalId) { goalId = it }
        Field("Tags (comma separated)", tags, { tags = it })
        DateTimeField("Reminder", reminder, { reminder = it })
        Field("Estimate (minutes)", estimate, { v -> estimate = v.filter { it.isDigit() } }, numeric = true)
        PlanLabel("Recurrence")
        ChipRow(planRecurrences, recurrence) { recurrence = it }
        PlanSubtaskEditor(subtasks) { subtasks = it }
        if (recurrence != "None" && due == 0L)
            Text("Tip: set a due date so the next occurrence can be created when you complete this task.",
                color = pal.warning, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Cancel", Modifier.weight(1f)) { onDismiss() }
            PrimaryButton(if (existing == null) "Add task" else "Save changes", Modifier.weight(1f)) {
                when {
                    title.isBlank() -> nav.toast("Title is required")
                    start != 0L && due != 0L && start > due -> nav.toast("Start must be before the due date")
                    reminder != 0L && reminder <= nowMs() -> nav.toast("Reminder time is in the past")
                    else -> {
                        val cleanSubs = subtasks.filter { it.title.isNotBlank() }
                            .map { it.copy(title = it.title.trim()) }.toMutableList()
                        val task = existing ?: TaskItem().also { store.data.tasks.add(it) }
                        task.title = title.trim(); task.desc = desc.trim()
                        task.due = due; task.start = start; task.priority = priority
                        task.category = category.ifBlank { "Personal" }
                        task.listName = listName.trim().ifBlank { "Inbox" }
                        task.projectId = projectId; task.goalId = goalId
                        task.tags = tags.trim(); task.reminder = reminder
                        task.estimateMin = estimate.toIntOrNull() ?: 0
                        task.recurrence = recurrence; task.subtasks = cleanSubs
                        planScheduleTask(ctx, task)
                        store.save()
                        nav.toast(if (existing == null) "Task added" else "Task saved")
                        onDismiss()
                    }
                }
            }
        }
        if (existing != null) {
            GhostButton("Delete task", Modifier.fillMaxWidth()) { confirmDelete = true }
        }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Delete task?",
        "\"${existing.title}\" will be permanently deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            planDeleteTask(store, nav, ctx, existing)
            onDismiss()
        })
}

@Composable
fun TaskDetailScreen(store: Store, nav: Nav, id: String) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    store.version
    val task = store.data.tasks.firstOrNull { it.id == id }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var subtaskDraft by remember { mutableStateOf("") }

    if (task == null) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            BackHeader("Task", nav.back)
            EmptyState(Icons.Filled.Assignment, "Task not found",
                "This task may have been deleted.", "Go back") { nav.back() }
        }
        return
    }
    val project = store.data.projects.firstOrNull { it.id == task.projectId }
    val goal = store.data.goals.firstOrNull { it.id == task.goalId }
    val (dueText, overdue) = planDueLabel(task)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BackHeader("Task detail", nav.back) {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Filled.Edit, "Edit task", tint = pal.accent)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 2.dp)) {
                            CheckCircle(task.done) { planToggleTask(store, nav, ctx, task) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(task.title.ifBlank { "Untitled task" }, color = pal.text,
                                fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                textDecoration = if (task.done) TextDecoration.LineThrough else null)
                            if (task.desc.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(task.desc, color = pal.muted, fontSize = 15.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TagPill(task.priority, priorityColor(task.priority, pal))
                        TagPill(task.category)
                        TagPill(task.listName)
                        if (task.archived) TagPill("Archived", pal.warning)
                        if (task.done) TagPill("Completed", pal.success)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionHeader("Schedule")
                    PlanDetailRow(Icons.Filled.Today, "Due",
                        if (task.due == 0L) "No due date" else fmtDateTime(task.due),
                        if (overdue) pal.error else null)
                    if (task.start != 0L)
                        PlanDetailRow(Icons.Filled.Schedule, "Start", fmtDateTime(task.start))
                    if (task.reminder != 0L)
                        PlanDetailRow(Icons.Filled.Notifications, "Reminder", fmtDateTime(task.reminder))
                    if (task.recurrence != "None")
                        PlanDetailRow(Icons.Filled.Repeat, "Recurrence", task.recurrence)
                    if (task.estimateMin > 0)
                        PlanDetailRow(Icons.Filled.Schedule, "Estimate",
                            if (task.estimateMin >= 60) "${task.estimateMin / 60}h ${task.estimateMin % 60}m"
                            else "${task.estimateMin} min")
                    if (task.tags.isNotBlank())
                        PlanDetailRow(Icons.Filled.Flag, "Tags", task.tags)
                    PlanDetailRow(Icons.Filled.Assignment, "Created", fmtDateTime(task.created))
                    if (task.done && task.completedAt != 0L)
                        PlanDetailRow(Icons.Filled.CheckCircle, "Completed", fmtDateTime(task.completedAt))
                    Text(dueText, color = if (overdue) pal.error else pal.muted, fontSize = 13.sp)
                }
            }
            if (project != null || goal != null) item {
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionHeader("Linked to")
                    if (project != null) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { nav.go(Route("projectDetail", project.id)) }
                            .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Folder, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(project.title, color = pal.text, fontWeight = FontWeight.SemiBold)
                            Text("Project · ${project.status}", color = pal.muted, fontSize = 12.sp)
                        }
                        Icon(Icons.Filled.ArrowForward, "Open project", tint = pal.muted, modifier = Modifier.size(18.dp))
                    }
                    if (goal != null) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { nav.go(Route("goalDetail", goal.id)) }
                            .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TrackChanges, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(goal.title, color = pal.text, fontWeight = FontWeight.SemiBold)
                            Text("Goal · ${(goalProgress(goal, store.data) * 100).toInt()}%",
                                color = pal.muted, fontSize = 12.sp)
                        }
                        Icon(Icons.Filled.ArrowForward, "Open goal", tint = pal.muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionHeader("Subtasks" +
                        if (task.subtasks.isNotEmpty())
                            " · ${task.subtasks.count { it.done }}/${task.subtasks.size}" else "")
                    if (task.subtasks.isNotEmpty()) {
                        ProgressBar(task.subtasks.count { it.done }.toFloat() / task.subtasks.size)
                        Spacer(Modifier.height(8.dp))
                    } else {
                        Text("Break this task into smaller steps.", color = pal.muted, fontSize = 14.sp)
                    }
                    task.subtasks.toList().forEach { s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            CheckCircle(s.done) { s.done = !s.done; store.save() }
                            Spacer(Modifier.width(10.dp))
                            Text(s.title, color = if (s.done) pal.muted else pal.text, fontSize = 15.sp,
                                modifier = Modifier.weight(1f),
                                textDecoration = if (s.done) TextDecoration.LineThrough else null)
                            IconButton(onClick = {
                                task.subtasks.removeAll { it.id == s.id }; store.save()
                                nav.toast("Subtask removed")
                            }) {
                                Icon(Icons.Filled.Delete, "Delete subtask", tint = pal.error,
                                    modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { Field("Add subtask", subtaskDraft, { subtaskDraft = it }) }
                        IconButton(onClick = {
                            if (subtaskDraft.isBlank()) nav.toast("Type a subtask first")
                            else {
                                task.subtasks.add(SubTask(title = subtaskDraft.trim()))
                                subtaskDraft = ""; store.save()
                            }
                        }) { Icon(Icons.Filled.Add, "Add subtask", tint = pal.accent) }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(if (task.done) "Reopen task" else "Mark complete",
                        Modifier.fillMaxWidth()) { planToggleTask(store, nav, ctx, task) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton("Edit", Modifier.weight(1f)) { editing = true }
                        GhostButton("Duplicate", Modifier.weight(1f)) {
                            planDuplicateTask(store, nav, ctx, task)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton(if (task.archived) "Restore" else "Archive", Modifier.weight(1f)) {
                            task.archived = !task.archived
                            if (task.archived) Notify.cancel(ctx, "task-${task.id}")
                            else planScheduleTask(ctx, task)
                            store.save()
                            nav.toast(if (task.archived) "Task archived" else "Task restored")
                        }
                        GhostButton("Delete", Modifier.weight(1f)) { confirmDelete = true }
                    }
                }
            }
        }
    }
    if (editing) TaskEditorSheet(store, nav, task) { editing = false }
    if (confirmDelete) ConfirmDialog("Delete task?",
        "\"${task.title}\" will be permanently deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            planDeleteTask(store, nav, ctx, task)
            nav.back()
        })
}

@Composable
private fun PlanDetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector,
                          label: String, value: String, valueColor: Color? = null) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = pal.accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = pal.muted, fontSize = 14.sp, modifier = Modifier.width(96.dp))
        Text(value, color = valueColor ?: pal.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

// ============================== goals ==============================

private val planGoalCategories = listOf("Personal", "Health", "Career", "Study", "Finance", "Fitness", "Other")
private val planProgressTypes = listOf("Percentage", "Numeric target", "Milestone-based", "Checklist-based")

@Composable
private fun PlanGoalCard(store: Store, nav: Nav, goal: Goal) {
    val pal = LocalPal.current
    val progress = goalProgress(goal, store.data)
    GlassCard(Modifier.fillMaxWidth(), onClick = { nav.go(Route("goalDetail", goal.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(pal.accentSoft),
                contentAlignment = Alignment.Center) {
                Text(goal.icon.ifBlank { "◎" }, color = pal.accent, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(goal.title.ifBlank { "Untitled goal" }, color = pal.text, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (goal.done) TextDecoration.LineThrough else null)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TagPill(goal.category)
                    if (goal.done) TagPill("Completed", pal.success)
                }
                Spacer(Modifier.height(6.dp))
                Text(planRemainingLabel(goal.target) +
                    if (goal.milestones.isNotEmpty())
                        " · ${goal.milestones.count { it.done }}/${goal.milestones.size} milestones" else "",
                    color = pal.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            ProgressRing(progress, size = 62)
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(progress, color = if (goal.done) pal.success else null)
        Spacer(Modifier.height(6.dp))
        Text(when (goal.progressType) {
            "Numeric target" -> "${planFmtNum(goal.currentValue)} / ${planFmtNum(goal.targetValue)}"
            "Milestone-based" -> "${goal.milestones.count { it.done }} of ${goal.milestones.size} milestones done"
            "Checklist-based" -> {
                val linked = store.data.tasks.filter { it.goalId == goal.id && !it.archived }
                "${linked.count { it.done }} of ${linked.size} linked tasks done"
            }
            else -> "${planFmtNum(goal.currentValue)}% complete"
        }, color = pal.muted, fontSize = 12.sp)
    }
}

@Composable
fun GoalsScreen(store: Store, nav: Nav) {
    store.version
    var category by remember { mutableStateOf("All") }
    var showEditor by remember { mutableStateOf(false) }
    val categories = listOf("All") + (planGoalCategories + store.data.goals.map { it.category }).distinct()
    val goals = store.data.goals.filter { category == "All" || it.category == category }
    val active = goals.filter { !it.done }
        .sortedWith(compareBy({ if (it.target == 0L) Long.MAX_VALUE else it.target }, { it.title.lowercase() }))
    val completed = goals.filter { it.done }.sortedByDescending { it.completedAt }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenTitle("Goals",
                    "${active.size} active · ${completed.size} completed")
            }
            item { ChipRow(categories, category) { category = it } }
            if (goals.isEmpty()) {
                item {
                    EmptyState(Icons.Filled.TrackChanges,
                        if (category == "All") "No goals yet" else "No $category goals",
                        "Set a goal and track progress with milestones, numbers or linked tasks.",
                        "Add goal") { showEditor = true }
                }
            } else {
                if (active.isNotEmpty()) {
                    item { SectionHeader("Active") }
                    items(active, key = { it.id }) { PlanGoalCard(store, nav, it) }
                }
                if (completed.isNotEmpty()) {
                    item { SectionHeader("Completed") }
                    items(completed, key = { it.id }) { PlanGoalCard(store, nav, it) }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp)) {
            AddFab("Add goal") { showEditor = true }
        }
    }
    if (showEditor) GoalEditorSheet(store, nav, null) { showEditor = false }
}

@Composable
fun GoalEditorSheet(store: Store, nav: Nav, existing: Goal?, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.desc ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Personal") }
    var start by remember { mutableLongStateOf(existing?.start ?: nowMs()) }
    var target by remember { mutableLongStateOf(existing?.target ?: 0L) }
    var progressType by remember { mutableStateOf(existing?.progressType ?: "Percentage") }
    var targetValue by remember {
        mutableStateOf(existing?.targetValue?.let { planFmtNum(it) } ?: "100")
    }
    var currentValue by remember {
        mutableStateOf(existing?.currentValue?.let { planFmtNum(it) } ?: "0")
    }
    var icon by remember { mutableStateOf(existing?.icon ?: "◎") }
    var milestones by remember {
        mutableStateOf<List<Milestone>>(existing?.milestones?.map { it.copy() } ?: emptyList())
    }
    var confirmDelete by remember { mutableStateOf(false) }

    fun decimal(v: String) = v.filter { it.isDigit() || it == '.' }

    EditorSheet(if (existing == null) "New goal" else "Edit goal", onDismiss) {
        Field("Title *", title, { title = it })
        Field("Description", desc, { desc = it }, singleLine = false, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { Field("Icon", icon, { icon = it.take(3) }) }
            Box(Modifier.weight(2f)) {
                Field("Custom category", if (category in planGoalCategories) "" else category,
                    { if (it.isNotBlank()) category = it })
            }
        }
        PlanLabel("Category")
        ChipRow((planGoalCategories + category).distinct(), category) { category = it }
        DateField("Start date", start, { start = it })
        DateField("Target date", target, { target = it })
        PlanLabel("Progress type")
        ChipRow(planProgressTypes, progressType) { progressType = it }
        when (progressType) {
            "Numeric target" -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    Field("Current value", currentValue, { currentValue = decimal(it) }, numeric = true)
                }
                Box(Modifier.weight(1f)) {
                    Field("Target value", targetValue, { targetValue = decimal(it) }, numeric = true)
                }
            }
            "Percentage" -> Field("Current progress (%)", currentValue,
                { currentValue = decimal(it) }, numeric = true)
            "Milestone-based" -> Text("Progress is calculated from completed milestones below.",
                color = pal.muted, fontSize = 13.sp)
            else -> Text("Progress is calculated from tasks linked to this goal.",
                color = pal.muted, fontSize = 13.sp)
        }
        PlanMilestoneEditor(milestones) { milestones = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Cancel", Modifier.weight(1f)) { onDismiss() }
            PrimaryButton(if (existing == null) "Add goal" else "Save changes", Modifier.weight(1f)) {
                val tv = targetValue.toDoubleOrNull()
                val cv = currentValue.toDoubleOrNull()
                when {
                    title.isBlank() -> nav.toast("Title is required")
                    target != 0L && start != 0L && target < start ->
                        nav.toast("Target date must be after the start date")
                    progressType == "Numeric target" && (tv == null || tv <= 0) ->
                        nav.toast("Enter a target value greater than 0")
                    cv == null || cv < 0 -> nav.toast("Enter a valid current value")
                    progressType == "Percentage" && cv > 100 ->
                        nav.toast("Percentage cannot be more than 100")
                    else -> {
                        val goal = existing ?: Goal().also { store.data.goals.add(it) }
                        goal.title = title.trim(); goal.desc = desc.trim()
                        goal.category = category.ifBlank { "Personal" }
                        goal.start = start; goal.target = target
                        goal.progressType = progressType
                        goal.targetValue = if (progressType == "Percentage") 100.0 else (tv ?: 100.0)
                        goal.currentValue = cv
                        goal.icon = icon.trim().ifBlank { "◎" }
                        goal.milestones = milestones.filter { it.title.isNotBlank() }
                            .map { it.copy(title = it.title.trim()) }.toMutableList()
                        store.save()
                        nav.toast(if (existing == null) "Goal added" else "Goal saved")
                        onDismiss()
                    }
                }
            }
        }
        if (existing != null)
            GhostButton("Delete goal", Modifier.fillMaxWidth()) { confirmDelete = true }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Delete goal?",
        "\"${existing.title}\" will be permanently deleted. Linked tasks and projects will be unlinked.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            store.data.tasks.forEach { if (it.goalId == existing.id) it.goalId = "" }
            store.data.projects.forEach { if (it.goalId == existing.id) it.goalId = "" }
            store.data.goals.removeAll { it.id == existing.id }
            store.save(); nav.toast("Goal deleted"); onDismiss()
        })
}

@Composable
fun GoalDetailScreen(store: Store, nav: Nav, id: String) {
    val pal = LocalPal.current
    store.version
    val goal = store.data.goals.firstOrNull { it.id == id }
    var editing by remember { mutableStateOf(false) }
    var addingTask by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (goal == null) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            BackHeader("Goal", nav.back)
            EmptyState(Icons.Filled.TrackChanges, "Goal not found",
                "This goal may have been deleted.", "Go back") { nav.back() }
        }
        return
    }
    val progress = goalProgress(goal, store.data)
    val linkedTasks = store.data.tasks.filter { it.goalId == goal.id && !it.archived }
        .sortedWith(compareBy({ it.done }, { if (it.due == 0L) Long.MAX_VALUE else it.due }))
    val linkedProjects = store.data.projects.filter { it.goalId == goal.id && !it.archived }
    // Habit has no goalId in the model; related habits are matched by category.
    val relatedHabits = store.data.habits.filter { !it.archived && it.category == goal.category }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackHeader("Goal detail", nav.back) {
                IconButton(onClick = { editing = true }) {
                    Icon(Icons.Filled.Edit, "Edit goal", tint = pal.accent)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(progress, size = 92, label = goal.progressType)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${goal.icon} ${goal.title}", color = pal.text, fontSize = 21.sp,
                            fontWeight = FontWeight.Bold)
                        if (goal.desc.isNotBlank())
                            Text(goal.desc, color = pal.muted, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagPill(goal.category)
                            if (goal.done) TagPill("Completed", pal.success)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                ProgressBar(progress, color = if (goal.done) pal.success else null)
                Spacer(Modifier.height(10.dp))
                PlanDetailRow(Icons.Filled.Today, "Started", fmtDate(goal.start))
                PlanDetailRow(Icons.Filled.Flag, "Target",
                    if (goal.target == 0L) "No target date"
                    else "${fmtDate(goal.target)} · ${planRemainingLabel(goal.target)}")
                PlanDetailRow(Icons.Filled.TrackChanges, "Progress", when (goal.progressType) {
                    "Numeric target" -> "${planFmtNum(goal.currentValue)} / ${planFmtNum(goal.targetValue)}"
                    "Milestone-based" -> "${goal.milestones.count { it.done }}/${goal.milestones.size} milestones"
                    "Checklist-based" -> "${linkedTasks.count { it.done }}/${linkedTasks.size} linked tasks"
                    else -> "${planFmtNum(goal.currentValue)}%"
                })
            }
        }
        if (goal.progressType == "Percentage" || goal.progressType == "Numeric target") item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionHeader("Update progress")
                val cap = if (goal.progressType == "Percentage") 100.0 else goal.targetValue
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    listOf(-5.0, -1.0, 1.0, 5.0).forEach { step ->
                        GhostButton(if (step > 0) "+${step.toInt()}" else "${step.toInt()}",
                            Modifier.weight(1f)) {
                            goal.currentValue = (goal.currentValue + step).coerceIn(0.0, cap)
                            if (goal.currentValue >= cap && cap > 0 && !goal.done) {
                                goal.done = true; goal.completedAt = nowMs()
                                nav.toast("Goal reached — marked complete")
                            } else nav.toast("Progress: ${planFmtNum(goal.currentValue)}")
                            store.save()
                        }
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionHeader("Milestones")
                PlanMilestoneList(store, nav, goal.milestones)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Linked tasks", color = pal.text, fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { addingTask = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp)); Text("Add task", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (linkedTasks.isEmpty()) {
            item {
                EmptyState(Icons.Filled.Assignment, "No linked tasks",
                    "Add a task to move this goal forward.", "Add task") { addingTask = true }
            }
        } else {
            items(linkedTasks, key = { it.id }) { PlanTaskRow(store, nav, it) }
        }
        if (linkedProjects.isNotEmpty()) {
            item { SectionHeader("Linked projects") }
            items(linkedProjects, key = { it.id }) { p ->
                GlassCard(Modifier.fillMaxWidth(),
                    onClick = { nav.go(Route("projectDetail", p.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Folder, null, tint = pal.accent)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, color = pal.text, fontWeight = FontWeight.SemiBold)
                            Text("${p.status} · ${(projectProgress(p, store.data) * 100).toInt()}%",
                                color = pal.muted, fontSize = 12.sp)
                        }
                        Icon(Icons.Filled.ArrowForward, "Open project", tint = pal.muted,
                            modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(projectProgress(p, store.data))
                }
            }
        }
        if (relatedHabits.isNotEmpty()) {
            item { SectionHeader("Related habits · ${goal.category}") }
            items(relatedHabits, key = { it.id }) { h ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(h.icon.ifBlank { "✓" }, color = pal.accent, fontSize = 18.sp,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(h.name, color = pal.text, fontWeight = FontWeight.SemiBold)
                            Text("${h.frequency} · ${habitStreak(h, store.data.habitLogs)} day streak",
                                color = pal.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(if (goal.done) "Reopen goal" else "Mark goal complete",
                    Modifier.fillMaxWidth()) {
                    goal.done = !goal.done
                    goal.completedAt = if (goal.done) nowMs() else 0
                    if (goal.done && goal.progressType == "Percentage") goal.currentValue = 100.0
                    if (goal.done && goal.progressType == "Numeric target")
                        goal.currentValue = goal.targetValue
                    store.save()
                    nav.toast(if (goal.done) "Goal completed" else "Goal reopened")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("Edit", Modifier.weight(1f)) { editing = true }
                    GhostButton("Delete", Modifier.weight(1f)) { confirmDelete = true }
                }
            }
        }
    }
    if (editing) GoalEditorSheet(store, nav, goal) { editing = false }
    if (addingTask) TaskEditorSheet(store, nav, null, presetGoalId = goal.id) { addingTask = false }
    if (confirmDelete) ConfirmDialog("Delete goal?",
        "\"${goal.title}\" will be permanently deleted. Linked tasks and projects will be unlinked.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            store.data.tasks.forEach { if (it.goalId == goal.id) it.goalId = "" }
            store.data.projects.forEach { if (it.goalId == goal.id) it.goalId = "" }
            store.data.goals.removeAll { it.id == goal.id }
            store.save(); nav.toast("Goal deleted"); nav.back()
        })
}

// ============================== projects ==============================

private val planProjectStatuses = listOf("Not Started", "In Progress", "On Hold", "Completed")

@Composable
private fun PlanProjectCard(store: Store, nav: Nav, project: Project) {
    val pal = LocalPal.current
    val progress = projectProgress(project, store.data)
    val tasks = store.data.tasks.filter { it.projectId == project.id && !it.archived }
    val goal = store.data.goals.firstOrNull { it.id == project.goalId }
    GlassCard(Modifier.fillMaxWidth(), onClick = { nav.go(Route("projectDetail", project.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(pal.accentSoft),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Folder, null, tint = pal.accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(project.title.ifBlank { "Untitled project" }, color = pal.text, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${project.category} · ${tasks.count { it.done }}/${tasks.size} tasks" +
                    if (goal != null) " · Goal: ${goal.title}" else "",
                    color = pal.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TagPill(project.status, when (project.status) {
                "Completed" -> pal.success; "On Hold" -> pal.warning; else -> pal.accent
            })
        }
        if (project.desc.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(project.desc, color = pal.muted, fontSize = 13.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ProgressBar(progress) }
            Spacer(Modifier.width(8.dp))
            Text("${(progress * 100).toInt()}%", color = pal.text, fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(if (project.deadline == 0L) "No deadline"
            else "Deadline ${fmtDate(project.deadline)} · ${planRemainingLabel(project.deadline)}",
            color = if (project.deadline != 0L && project.deadline < startOfDay(nowMs()) &&
                project.status != "Completed") pal.error else pal.muted, fontSize = 12.sp)
    }
}

/** Board columns with task cards and move left/right. [columns] is the ordered union to show. */
@Composable
private fun PlanBoard(
    store: Store, nav: Nav, columns: List<String>, tasks: List<TaskItem>,
    showProjectName: Boolean
) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    if (columns.isEmpty()) {
        EmptyState(Icons.Filled.ViewKanban, "No board columns",
            "Create a project to start using the board.")
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        columns.forEach { column ->
            val columnTasks = tasks.filter { it.boardColumn == column }
                .sortedWith(compareBy({ it.done }, { planPriorityRank(it.priority) }))
            Column(Modifier.width(258.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(column, color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TagPill(columnTasks.size.toString())
                }
                Spacer(Modifier.height(8.dp))
                if (columnTasks.isEmpty()) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("No tasks here", color = pal.muted, fontSize = 13.sp)
                    }
                }
                columnTasks.forEach { task ->
                    val idx = columns.indexOf(column)
                    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        onClick = { nav.go(Route("taskDetail", task.id)) }) {
                        Row(verticalAlignment = Alignment.Top) {
                            Box(Modifier.padding(top = 2.dp)) {
                                CheckCircle(task.done) { planToggleTask(store, nav, ctx, task) }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(task.title.ifBlank { "Untitled task" }, color = pal.text,
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textDecoration = if (task.done) TextDecoration.LineThrough else null)
                                val (dueText, overdue) = planDueLabel(task)
                                Text(dueText, color = if (overdue) pal.error else pal.muted, fontSize = 11.sp)
                                if (showProjectName) {
                                    val pName = store.data.projects
                                        .firstOrNull { it.id == task.projectId }?.title
                                    if (pName != null)
                                        Text(pName, color = pal.muted, fontSize = 11.sp, maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(4.dp))
                                TagPill(task.priority, priorityColor(task.priority, pal))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = {
                                if (idx > 0) {
                                    val target = columns[idx - 1]
                                    task.boardColumn = target
                                    store.data.projects.firstOrNull { it.id == task.projectId }
                                        ?.let { if (target !in it.columns) it.columns.add(target) }
                                    store.save(); nav.toast("Moved to $target")
                                }
                            }, enabled = idx > 0) {
                                Icon(Icons.Filled.KeyboardArrowLeft, "Move left",
                                    tint = if (idx > 0) pal.accent else pal.muted)
                            }
                            IconButton(onClick = {
                                if (idx < columns.lastIndex) {
                                    val target = columns[idx + 1]
                                    task.boardColumn = target
                                    store.data.projects.firstOrNull { it.id == task.projectId }
                                        ?.let { if (target !in it.columns) it.columns.add(target) }
                                    store.save(); nav.toast("Moved to $target")
                                }
                            }, enabled = idx < columns.lastIndex) {
                                Icon(Icons.Filled.KeyboardArrowRight, "Move right",
                                    tint = if (idx < columns.lastIndex) pal.accent else pal.muted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    store.version
    var mode by remember { mutableStateOf("List") }
    var showEditor by remember { mutableStateOf(false) }
    val projects = store.data.projects.filter { !it.archived }
    val archived = store.data.projects.filter { it.archived }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenTitle("Projects",
                    "${projects.size} active · ${projects.count { it.status == "Completed" }} completed")
            }
            item { ChipRow(listOf("List", "Board", "Timeline"), mode) { mode = it } }
            if (projects.isEmpty() && archived.isEmpty()) {
                item {
                    EmptyState(Icons.Filled.Folder, "No projects yet",
                        "Group tasks, milestones and notes into a project with a board and deadline.",
                        "Add project") { showEditor = true }
                }
            } else when (mode) {
                "Board" -> item {
                    val columns = mutableListOf<String>()
                    projects.forEach { p -> p.columns.forEach { if (it !in columns) columns.add(it) } }
                    val boardTasks = store.data.tasks.filter { t ->
                        !t.archived && projects.any { it.id == t.projectId }
                    }
                    boardTasks.forEach { if (it.boardColumn !in columns) columns.add(it.boardColumn) }
                    if (boardTasks.isEmpty()) {
                        EmptyState(Icons.Filled.ViewKanban, "Board is empty",
                            "Tasks linked to a project will appear here as cards you can move between columns.")
                    } else {
                        PlanBoard(store, nav, columns, boardTasks, showProjectName = true)
                    }
                }
                "Timeline" -> {
                    val sorted = projects.sortedWith(compareBy(
                        { if (it.deadline == 0L) Long.MAX_VALUE else it.deadline },
                        { it.title.lowercase() }))
                    if (sorted.isEmpty()) {
                        item {
                            EmptyState(Icons.Filled.Timeline, "Nothing on the timeline",
                                "Active projects sorted by deadline will appear here.",
                                "Add project") { showEditor = true }
                        }
                    } else {
                        items(sorted, key = { it.id }) { p ->
                            Row(Modifier.fillMaxWidth()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(64.dp)) {
                                    Text(if (p.deadline == 0L) "—" else fmtDateShort(p.deadline),
                                        color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(if (p.deadline == 0L) "No date"
                                        else SimpleDateFormat("yyyy", Locale.getDefault()).format(p.deadline),
                                        color = pal.muted, fontSize = 11.sp)
                                    Box(Modifier.width(2.dp).height(46.dp).background(pal.border))
                                }
                                Box(Modifier.weight(1f)) { PlanProjectCard(store, nav, p) }
                            }
                        }
                    }
                }
                else -> {
                    val sorted = projects.sortedWith(compareBy(
                        { it.status == "Completed" },
                        { if (it.deadline == 0L) Long.MAX_VALUE else it.deadline }))
                    items(sorted, key = { it.id }) { PlanProjectCard(store, nav, it) }
                }
            }
            if (archived.isNotEmpty() && mode == "List") {
                item { SectionHeader("Archived") }
                items(archived, key = { it.id }) { PlanProjectCard(store, nav, it) }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp)) {
            AddFab("Add project") { showEditor = true }
        }
    }
    if (showEditor) ProjectEditorSheet(store, nav, null) { showEditor = false }
}

@Composable
fun ProjectEditorSheet(store: Store, nav: Nav, existing: Project?, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.desc ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Personal") }
    var deadline by remember { mutableLongStateOf(existing?.deadline ?: 0L) }
    var status by remember { mutableStateOf(existing?.status ?: "In Progress") }
    var goalId by remember { mutableStateOf(existing?.goalId ?: "") }
    var milestones by remember {
        mutableStateOf<List<Milestone>>(existing?.milestones?.map { it.copy() } ?: emptyList())
    }
    var columns by remember {
        mutableStateOf(existing?.columns?.toList()
            ?: listOf("Not Started", "In Progress", "On Hold", "Completed"))
    }
    var newColumn by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    EditorSheet(if (existing == null) "New project" else "Edit project", onDismiss) {
        Field("Title *", title, { title = it })
        Field("Description", desc, { desc = it }, singleLine = false, minLines = 2)
        PlanLabel("Category")
        ChipRow((planCategories + category).distinct(), category) { category = it }
        Field("Custom category", if (category in planCategories) "" else category,
            { if (it.isNotBlank()) category = it })
        DateField("Deadline", deadline, { deadline = it })
        PlanLabel("Status")
        ChipRow(planProjectStatuses, status) { status = it }
        PlanLabel("Linked goal")
        PlanChoiceChips(listOf("" to "None") +
            store.data.goals.map { it.id to it.title.ifBlank { "Untitled" } },
            goalId) { goalId = it }
        PlanMilestoneEditor(milestones) { milestones = it }
        PlanLabel("Board columns")
        columns.forEach { col ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ViewKanban, null, tint = pal.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(col, color = pal.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    if (columns.size <= 1) nav.toast("A project needs at least one column")
                    else columns = columns - col
                }) {
                    Icon(Icons.Filled.Close, "Remove column", tint = pal.error,
                        modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field("New column", newColumn, { newColumn = it }) }
            IconButton(onClick = {
                val name = newColumn.trim()
                when {
                    name.isBlank() -> nav.toast("Type a column name first")
                    name in columns -> nav.toast("That column already exists")
                    else -> { columns = columns + name; newColumn = "" }
                }
            }) { Icon(Icons.Filled.Add, "Add column", tint = pal.accent) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Cancel", Modifier.weight(1f)) { onDismiss() }
            PrimaryButton(if (existing == null) "Add project" else "Save changes",
                Modifier.weight(1f)) {
                if (title.isBlank()) nav.toast("Title is required")
                else {
                    val project = existing ?: Project(colorIdx = store.data.projects.size % 6)
                        .also { store.data.projects.add(it) }
                    project.title = title.trim(); project.desc = desc.trim()
                    project.category = category.ifBlank { "Personal" }
                    project.deadline = deadline; project.status = status
                    project.goalId = goalId
                    project.milestones = milestones.filter { it.title.isNotBlank() }
                        .map { it.copy(title = it.title.trim()) }.toMutableList()
                    project.columns = columns.toMutableList()
                    store.save()
                    nav.toast(if (existing == null) "Project added" else "Project saved")
                    onDismiss()
                }
            }
        }
        if (existing != null)
            GhostButton("Delete project", Modifier.fillMaxWidth()) { confirmDelete = true }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Delete project?",
        "\"${existing.title}\" will be permanently deleted. Its tasks and notes will be unlinked, not deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            store.data.tasks.forEach { if (it.projectId == existing.id) it.projectId = "" }
            store.data.notes.forEach { if (it.projectId == existing.id) it.projectId = "" }
            store.data.projects.removeAll { it.id == existing.id }
            store.save(); nav.toast("Project deleted"); onDismiss()
        })
}

@Composable
fun ProjectDetailScreen(store: Store, nav: Nav, id: String) {
    val pal = LocalPal.current
    store.version
    val project = store.data.projects.firstOrNull { it.id == id }
    var editing by remember { mutableStateOf(false) }
    var addingTask by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (project == null) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            BackHeader("Project", nav.back)
            EmptyState(Icons.Filled.Folder, "Project not found",
                "This project may have been deleted.", "Go back") { nav.back() }
        }
        return
    }
    val progress = projectProgress(project, store.data)
    val tasks = store.data.tasks.filter { it.projectId == project.id && !it.archived }
        .sortedWith(compareBy({ it.done }, { if (it.due == 0L) Long.MAX_VALUE else it.due }))
    val notes = store.data.notes.filter { it.projectId == project.id && !it.archived }
        .sortedByDescending { it.updated }
    val goal = store.data.goals.firstOrNull { it.id == project.goalId }
    val boardColumns = (project.columns + tasks.map { it.boardColumn }).distinct()

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackHeader("Project detail", nav.back) {
                IconButton(onClick = { editing = true }) {
                    Icon(Icons.Filled.Edit, "Edit project", tint = pal.accent)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(progress, size = 84, label = "done")
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(project.title.ifBlank { "Untitled project" }, color = pal.text,
                            fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        if (project.desc.isNotBlank())
                            Text(project.desc, color = pal.muted, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagPill(project.status, when (project.status) {
                                "Completed" -> pal.success; "On Hold" -> pal.warning; else -> pal.accent
                            })
                            TagPill(project.category)
                            if (project.archived) TagPill("Archived", pal.warning)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                ProgressBar(progress)
                Spacer(Modifier.height(10.dp))
                PlanDetailRow(Icons.Filled.Today, "Deadline",
                    if (project.deadline == 0L) "No deadline"
                    else "${fmtDate(project.deadline)} · ${planRemainingLabel(project.deadline)}")
                PlanDetailRow(Icons.Filled.Assignment, "Tasks",
                    "${tasks.count { it.done }}/${tasks.size} completed")
                PlanDetailRow(Icons.Filled.Flag, "Milestones",
                    "${project.milestones.count { it.done }}/${project.milestones.size} completed")
                if (goal != null) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable { nav.go(Route("goalDetail", goal.id)) }
                        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.TrackChanges, null, tint = pal.accent,
                        modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(goal.title, color = pal.text, fontWeight = FontWeight.SemiBold)
                        Text("Linked goal · ${(goalProgress(goal, store.data) * 100).toInt()}%",
                            color = pal.muted, fontSize = 12.sp)
                    }
                    Icon(Icons.Filled.ArrowForward, "Open goal", tint = pal.muted,
                        modifier = Modifier.size(18.dp))
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionHeader("Milestones")
                PlanMilestoneList(store, nav, project.milestones)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tasks", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = { addingTask = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp)); Text("Add task", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (tasks.isEmpty()) {
            item {
                EmptyState(Icons.Filled.Assignment, "No tasks in this project",
                    "Add the first task to get moving.", "Add task") { addingTask = true }
            }
        } else {
            items(tasks, key = { it.id }) { PlanTaskRow(store, nav, it) }
        }
        item { SectionHeader("Board") }
        item {
            if (tasks.isEmpty())
                Text("Add tasks to use the board. Columns: ${boardColumns.joinToString(" · ")}",
                    color = pal.muted, fontSize = 14.sp)
            else PlanBoard(store, nav, boardColumns, tasks, showProjectName = false)
        }
        item { SectionHeader("Notes") }
        if (notes.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("No notes linked to this project yet. Link a note from the note editor.",
                        color = pal.muted, fontSize = 14.sp)
                }
            }
        } else {
            items(notes, key = { it.id }) { note ->
                GlassCard(Modifier.fillMaxWidth(),
                    onClick = { nav.go(Route("noteEditor", note.id)) }) {
                    Text(note.title.ifBlank { "Untitled note" }, color = pal.text,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    if (note.body.isNotBlank())
                        Text(note.body, color = pal.muted, fontSize = 13.sp, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text("Updated ${fmtDateTime(note.updated)}", color = pal.muted, fontSize = 11.sp)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("Edit", Modifier.weight(1f)) { editing = true }
                    GhostButton(if (project.archived) "Restore" else "Archive",
                        Modifier.weight(1f)) {
                        project.archived = !project.archived
                        store.save()
                        nav.toast(if (project.archived) "Project archived" else "Project restored")
                    }
                }
                GhostButton("Delete project", Modifier.fillMaxWidth()) { confirmDelete = true }
            }
        }
    }
    if (editing) ProjectEditorSheet(store, nav, project) { editing = false }
    if (addingTask) TaskEditorSheet(store, nav, null, presetProjectId = project.id) {
        addingTask = false
    }
    if (confirmDelete) ConfirmDialog("Delete project?",
        "\"${project.title}\" will be permanently deleted. Its tasks and notes will be unlinked, not deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            store.data.tasks.forEach { if (it.projectId == project.id) it.projectId = "" }
            store.data.notes.forEach { if (it.projectId == project.id) it.projectId = "" }
            store.data.projects.removeAll { it.id == project.id }
            store.save(); nav.toast("Project deleted"); nav.back()
        })
}

// ============================== calendar / events ==============================

/** Occurrence start times of [e] inside [from, to), expanding recurrence. */
private fun planEventOccurrences(e: EventItem, from: Long, to: Long): List<Long> {
    if (e.recurrence == "None")
        return if (e.start in from until to) listOf(e.start) else emptyList()
    val out = mutableListOf<Long>()
    var cur = if (e.start < from) nextRecurrence(e.start, e.recurrence, from - 1) else e.start
    var guard = 0
    while (cur in 1 until to && guard++ < 400) {
        if (cur >= from) out.add(cur)
        val next = nextRecurrence(cur, e.recurrence, cur)
        if (next <= cur) break
        cur = next
    }
    return out
}

private data class PlanAgendaItem(val at: Long, val event: EventItem?, val task: TaskItem?)

private fun planDayItems(data: AppData, day: Long): List<PlanAgendaItem> {
    val from = startOfDay(day); val to = addDays(from, 1)
    val events = data.events.flatMap { e ->
        planEventOccurrences(e, from, to).map { occ ->
            PlanAgendaItem(if (e.allDay) from else occ, e, null)
        }
    }
    val tasks = data.tasks.filter { !it.archived && it.due in from until to }
        .map { PlanAgendaItem(it.due, null, it) }
    return (events + tasks).sortedBy { it.at }
}

/** Ids of non-all-day events on [day] that overlap another event that day. */
private fun planConflictIds(data: AppData, day: Long): Set<String> {
    val from = startOfDay(day); val to = addDays(from, 1)
    val spans = data.events.filter { !it.allDay }.flatMap { e ->
        planEventOccurrences(e, from, to).map { occ -> Triple(e.id, occ, occ + (e.end - e.start)) }
    }
    val bad = mutableSetOf<String>()
    for (i in spans.indices) for (j in i + 1 until spans.size) {
        val a = spans[i]; val b = spans[j]
        if (a.first != b.first && a.second < b.third && b.second < a.third) {
            bad.add(a.first); bad.add(b.first)
        }
    }
    return bad
}

@Composable
private fun PlanEventRow(event: EventItem, occurrenceStart: Long = event.start,
                         conflict: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPal.current
    val duration = event.end - event.start
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(pal.accentSoft),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Event, null, tint = pal.accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title.ifBlank { "Untitled event" }, color = pal.text, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (event.allDay) "All day · ${fmtDate(occurrenceStart)}"
                    else "${fmtTime(occurrenceStart)} – ${fmtTime(occurrenceStart + duration)}",
                    color = pal.muted, fontSize = 13.sp)
                if (event.location.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, null, tint = pal.muted,
                            modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(event.location, color = pal.muted, fontSize = 12.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TagPill(event.category)
                    if (event.recurrence != "None") TagPill("Repeats ${event.recurrence}")
                    if (conflict) TagPill("Conflict", pal.error)
                }
            }
            if (conflict) Icon(Icons.Filled.Warning, "Overlaps another event", tint = pal.error,
                modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun CalendarScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    store.version
    val data = store.data
    var mode by remember { mutableStateOf("Month") }
    var selectedDay by remember { mutableLongStateOf(startOfDay(nowMs())) }
    var monthAnchor by remember {
        mutableLongStateOf(calOf(nowMs()).apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis)
    }
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    val weekStart = data.settings.weekStart.coerceIn(1, 7) // 1 = Monday .. 7 = Sunday
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val orderedDayNames = (0 until 7).map { dayNames[(weekStart - 1 + it) % 7] }

    fun monthStartOf(ms: Long): Long = calOf(ms).apply {
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun dotsFor(from: Long, to: Long): Pair<Set<String>, Set<String>> {
        val eventDays = data.events.flatMap { planEventOccurrences(it, from, to) }
            .map { dateKey(it) }.toSet()
        val taskDays = data.tasks.filter { !it.archived && !it.done && it.due in from until to }
            .map { dateKey(it.due) }.toSet()
        return eventDays to taskDays
    }

    @Composable
    fun DayCell(day: Long, inMonth: Boolean, eventDays: Set<String>, taskDays: Set<String>,
                modifier: Modifier = Modifier) {
        val isSelected = startOfDay(day) == selectedDay
        val isToday = isToday(day)
        Column(
            modifier.aspectRatio(0.92f).clip(RoundedCornerShape(12.dp))
                .background(if (isSelected) pal.accent else Color.Transparent)
                .border(if (isToday && !isSelected) 1.dp else 0.dp,
                    if (isToday) pal.accent else Color.Transparent, RoundedCornerShape(12.dp))
                .clickable {
                    selectedDay = startOfDay(day)
                    monthAnchor = monthStartOf(day)
                }
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(calOf(day).get(Calendar.DAY_OF_MONTH).toString(),
                color = when {
                    isSelected -> if (pal.dark) Color(0xFF17131F) else Color.White
                    !inMonth -> pal.muted.copy(alpha = 0.45f)
                    else -> pal.text
                },
                fontSize = 14.sp, fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal)
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (dateKey(day) in eventDays)
                    Box(Modifier.size(5.dp).clip(CircleShape)
                        .background(if (isSelected) Color.White else pal.accent))
                if (dateKey(day) in taskDays)
                    Box(Modifier.size(5.dp).clip(CircleShape)
                        .background(if (isSelected) Color.White else pal.warning))
            }
        }
    }

    @Composable
    fun DayList(day: Long) {
        val items = planDayItems(data, day)
        val conflicts = planConflictIds(data, day)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isToday(day)) "Today · ${fmtDate(day)}" else fmtDate(day),
                    color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
                Text("${items.count { it.event != null }} events · ${items.count { it.task != null }} tasks",
                    color = pal.muted, fontSize = 12.sp)
            }
            if (conflicts.isNotEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = pal.error,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Schedule conflict: ${conflicts.size} events overlap on this day.",
                            color = pal.error, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (items.isEmpty()) {
                EmptyState(Icons.Filled.CalendarMonth, "Nothing scheduled",
                    "No events or tasks due on this day.", "Add event") { showEditor = true }
            } else {
                items.forEach { item ->
                    if (item.event != null) {
                        PlanEventRow(item.event, item.at, item.event.id in conflicts) {
                            nav.go(Route("eventDetail", item.event.id))
                        }
                    } else if (item.task != null) {
                        PlanTaskRow(store, nav, item.task)
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenTitle("Calendar", fmtDate(nowMs())) }
            item { SearchField(query, { query = it }, "Search events") }
            item { ChipRow(listOf("Day", "Week", "Month", "Agenda"), mode) { mode = it } }

            if (query.isNotBlank()) {
                val q = query.trim().lowercase()
                val results = data.events.filter { e ->
                    listOf(e.title, e.desc, e.location, e.category).any { it.lowercase().contains(q) }
                }.sortedBy { it.start }
                if (results.isEmpty()) {
                    item {
                        EmptyState(Icons.Filled.Event, "No events found",
                            "Nothing matches \"$query\".", "Clear search") { query = "" }
                    }
                } else {
                    item { SectionHeader("${results.size} event(s) found") }
                    items(results, key = { it.id }) { e ->
                        PlanEventRow(e) { nav.go(Route("eventDetail", e.id)) }
                    }
                }
            } else when (mode) {
                "Month" -> {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    monthAnchor = calOf(monthAnchor)
                                        .apply { add(Calendar.MONTH, -1) }.timeInMillis
                                }) {
                                    Icon(Icons.Filled.KeyboardArrowLeft, "Previous month", tint = pal.text)
                                }
                                Text(SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(monthAnchor),
                                    color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    selectedDay = startOfDay(nowMs())
                                    monthAnchor = monthStartOf(nowMs())
                                }, colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                                    Text("Today", fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(onClick = {
                                    monthAnchor = calOf(monthAnchor)
                                        .apply { add(Calendar.MONTH, 1) }.timeInMillis
                                }) {
                                    Icon(Icons.Filled.KeyboardArrowRight, "Next month", tint = pal.text)
                                }
                            }
                            Row(Modifier.fillMaxWidth()) {
                                orderedDayNames.forEach { name ->
                                    Text(name, color = pal.muted, fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            val offset = (calDay(calOf(monthAnchor)) - weekStart + 7) % 7
                            val gridStart = addDays(monthAnchor, -offset)
                            val daysInMonth = calOf(monthAnchor)
                                .getActualMaximum(Calendar.DAY_OF_MONTH)
                            val cellCount = ((offset + daysInMonth + 6) / 7) * 7
                            val (eventDays, taskDays) = dotsFor(gridStart, addDays(gridStart, cellCount))
                            (0 until cellCount step 7).forEach { rowStart ->
                                Row(Modifier.fillMaxWidth()) {
                                    (0 until 7).forEach { col ->
                                        val day = addDays(gridStart, rowStart + col)
                                        DayCell(day,
                                            calOf(day).get(Calendar.MONTH) ==
                                                calOf(monthAnchor).get(Calendar.MONTH),
                                            eventDays, taskDays, Modifier.weight(1f))
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(pal.accent))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Event", color = pal.muted, fontSize = 11.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(pal.warning))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Task due", color = pal.muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    item { DayList(selectedDay) }
                }
                "Week" -> {
                    item {
                        val weekOffset = (calDay(calOf(selectedDay)) - weekStart + 7) % 7
                        val weekStartDay = addDays(selectedDay, -weekOffset)
                        val (eventDays, taskDays) = dotsFor(weekStartDay, addDays(weekStartDay, 7))
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { selectedDay = addDays(selectedDay, -7) }) {
                                    Icon(Icons.Filled.KeyboardArrowLeft, "Previous week", tint = pal.text)
                                }
                                Text("${fmtDateShort(weekStartDay)} – ${fmtDateShort(addDays(weekStartDay, 6))}",
                                    color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = { selectedDay = startOfDay(nowMs()) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                                    Text("Today", fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(onClick = { selectedDay = addDays(selectedDay, 7) }) {
                                    Icon(Icons.Filled.KeyboardArrowRight, "Next week", tint = pal.text)
                                }
                            }
                            Row(Modifier.fillMaxWidth()) {
                                (0 until 7).forEach { i ->
                                    val day = addDays(weekStartDay, i)
                                    Column(Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(orderedDayNames[i], color = pal.muted, fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold)
                                        DayCell(day, true, eventDays, taskDays, Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                    item { DayList(selectedDay) }
                }
                "Day" -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedDay = addDays(selectedDay, -1) }) {
                                Icon(Icons.Filled.KeyboardArrowLeft, "Previous day", tint = pal.text)
                            }
                            Text(fmtDate(selectedDay), color = pal.text, fontSize = 17.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { selectedDay = startOfDay(nowMs()) },
                                colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                                Text("Today", fontWeight = FontWeight.SemiBold)
                            }
                            IconButton(onClick = { selectedDay = addDays(selectedDay, 1) }) {
                                Icon(Icons.Filled.KeyboardArrowRight, "Next day", tint = pal.text)
                            }
                        }
                    }
                    item { DayList(selectedDay) }
                }
                else -> { // Agenda: next 30 days, grouped by date
                    val from = startOfDay(nowMs()); val to = addDays(from, 30)
                    val agenda = mutableListOf<PlanAgendaItem>()
                    data.events.forEach { e ->
                        planEventOccurrences(e, from, to).forEach { occ ->
                            agenda.add(PlanAgendaItem(if (e.allDay) startOfDay(occ) else occ, e, null))
                        }
                    }
                    data.tasks.filter { !it.archived && !it.done && it.due in from until to }
                        .forEach { agenda.add(PlanAgendaItem(it.due, null, it)) }
                    val sorted = agenda.sortedBy { it.at }.take(80)
                    if (sorted.isEmpty()) {
                        item {
                            EmptyState(Icons.Filled.CalendarMonth, "Agenda is clear",
                                "No events or due tasks in the next 30 days.", "Add event") {
                                showEditor = true
                            }
                        }
                    } else {
                        sorted.groupBy { dateKey(it.at) }.forEach { (_, dayItems) ->
                            val day = startOfDay(dayItems.first().at)
                            val conflicts = planConflictIds(data, day)
                            item(key = "agenda-$day") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (isToday(day)) "Today · ${fmtDate(day)}" else fmtDate(day),
                                        color = pal.text, fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (conflicts.isNotEmpty())
                                        TagPill("Conflict", pal.error)
                                }
                            }
                            items(dayItems, key = { (it.event?.id ?: it.task?.id ?: "") + it.at }) { item ->
                                if (item.event != null) {
                                    PlanEventRow(item.event, item.at, item.event.id in conflicts) {
                                        nav.go(Route("eventDetail", item.event.id))
                                    }
                                } else if (item.task != null) {
                                    PlanTaskRow(store, nav, item.task)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp)) {
            AddFab("Add event") { showEditor = true }
        }
    }
    if (showEditor) {
        val preset = if (isToday(selectedDay) && selectedDay + 9 * 3600_000L < nowMs())
            nowMs() + 3600_000L else selectedDay + 9 * 3600_000L
        EventEditorSheet(store, nav, null, presetStart = preset) { showEditor = false }
    }
}

@Composable
fun EventEditorSheet(store: Store, nav: Nav, existing: EventItem?,
                     presetStart: Long = 0, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val initialStart = existing?.start ?: if (presetStart != 0L) presetStart else nowMs() + 3600_000L
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.desc ?: "") }
    var start by remember { mutableLongStateOf(initialStart) }
    var end by remember { mutableLongStateOf(existing?.end ?: initialStart + 3600_000L) }
    var allDay by remember { mutableStateOf(existing?.allDay ?: false) }
    var location by remember { mutableStateOf(existing?.location ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Personal") }
    var reminderMin by remember { mutableStateOf((existing?.reminderMin ?: 15).toString()) }
    var recurrence by remember { mutableStateOf(existing?.recurrence ?: "None") }
    var confirmDelete by remember { mutableStateOf(false) }

    EditorSheet(if (existing == null) "New event" else "Edit event", onDismiss) {
        Field("Title *", title, { title = it })
        Field("Description", desc, { desc = it }, singleLine = false, minLines = 2)
        ToggleRow("All day", "Event lasts the whole day", allDay) { on ->
            allDay = on
            if (on) {
                start = startOfDay(start)
                end = addDays(start, 1) - 60000L
            } else if (end <= start) {
                end = start + 3600_000L
            }
        }
        DateTimeField("Start", start, { v ->
            val shift = v - start
            start = v
            if (end <= v) end = v + 3600_000L else if (allDay) end += shift
        }, allowClear = false)
        DateTimeField("End", end, { end = it }, allowClear = false)
        if (end > start) {
            val mins = ((end - start) / 60000L).toInt()
            Text("Duration: " + when {
                allDay -> "All day"
                mins >= 1440 -> "${mins / 1440} day(s) ${mins % 1440 / 60}h"
                mins >= 60 -> "${mins / 60}h ${mins % 60}m"
                else -> "$mins min"
            }, color = pal.muted, fontSize = 13.sp)
        }
        Field("Location", location, { location = it })
        PlanLabel("Category")
        ChipRow((planCategories + category).distinct(), category) { category = it }
        Field("Custom category", if (category in planCategories) "" else category,
            { if (it.isNotBlank()) category = it })
        PlanLabel("Reminder before start")
        PlanChoiceChips(
            listOf("0" to "At start", "5" to "5 min", "15" to "15 min", "30" to "30 min",
                "60" to "1 hour", "1440" to "1 day"),
            reminderMin) { reminderMin = it }
        PlanLabel("Recurrence")
        ChipRow(planRecurrences, recurrence) { recurrence = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Cancel", Modifier.weight(1f)) { onDismiss() }
            PrimaryButton(if (existing == null) "Add event" else "Save changes",
                Modifier.weight(1f)) {
                when {
                    title.isBlank() -> nav.toast("Title is required")
                    end <= start -> nav.toast("End must be after the start")
                    else -> {
                        val event = existing ?: EventItem().also { store.data.events.add(it) }
                        event.title = title.trim(); event.desc = desc.trim()
                        event.start = start; event.end = end; event.allDay = allDay
                        event.location = location.trim()
                        event.category = category.ifBlank { "Personal" }
                        event.reminderMin = reminderMin.toIntOrNull() ?: 15
                        event.recurrence = recurrence
                        planScheduleEvent(ctx, event)
                        store.save()
                        nav.toast(if (existing == null) "Event added" else "Event saved")
                        onDismiss()
                    }
                }
            }
        }
        if (existing != null)
            GhostButton("Delete event", Modifier.fillMaxWidth()) { confirmDelete = true }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Delete event?",
        "\"${existing.title}\" will be permanently deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            Notify.cancel(ctx, "event-${existing.id}")
            store.data.events.removeAll { it.id == existing.id }
            store.save(); nav.toast("Event deleted"); onDismiss()
        })
}

@Composable
fun EventDetailScreen(store: Store, nav: Nav, id: String) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    store.version
    val event = store.data.events.firstOrNull { it.id == id }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (event == null) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            BackHeader("Event", nav.back)
            EmptyState(Icons.Filled.Event, "Event not found",
                "This event may have been deleted.", "Go back") { nav.back() }
        }
        return
    }
    val conflicts = planConflictIds(store.data, event.start)
    val nextOccurrence = if (event.recurrence != "None")
        planEventOccurrences(event, nowMs(), addDays(nowMs(), 366)).firstOrNull() else null

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackHeader("Event detail", nav.back) {
                IconButton(onClick = { editing = true }) {
                    Icon(Icons.Filled.Edit, "Edit event", tint = pal.accent)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                        .background(pal.accentSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Event, null, tint = pal.accent,
                            modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(event.title.ifBlank { "Untitled event" }, color = pal.text,
                            fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (event.desc.isNotBlank())
                            Text(event.desc, color = pal.muted, fontSize = 15.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagPill(event.category)
                            if (event.allDay) TagPill("All day")
                            if (event.id in conflicts) TagPill("Conflict", pal.error)
                        }
                    }
                }
                if (event.id in conflicts) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = pal.error,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("This event overlaps another event on the same day.",
                            color = pal.error, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionHeader("Details")
                PlanDetailRow(Icons.Filled.Today, "Start",
                    if (event.allDay) fmtDate(event.start) else fmtDateTime(event.start))
                PlanDetailRow(Icons.Filled.Schedule, "End",
                    if (event.allDay) fmtDate(event.end) else fmtDateTime(event.end))
                if (event.location.isNotBlank())
                    PlanDetailRow(Icons.Filled.LocationOn, "Location", event.location)
                PlanDetailRow(Icons.Filled.Notifications, "Reminder", when (event.reminderMin) {
                    0 -> "At start"; 60 -> "1 hour before"; 1440 -> "1 day before"
                    else -> "${event.reminderMin} min before"
                })
                if (event.recurrence != "None") {
                    PlanDetailRow(Icons.Filled.Repeat, "Recurrence", event.recurrence)
                    if (nextOccurrence != null)
                        PlanDetailRow(Icons.Filled.ArrowForward, "Next",
                            fmtDateTime(nextOccurrence))
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Edit event", Modifier.fillMaxWidth()) { editing = true }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("Duplicate", Modifier.weight(1f)) {
                        val duration = event.end - event.start
                        val newStart = if (event.start > nowMs()) event.start
                            else addDays(startOfDay(nowMs()), 1) +
                                (event.start - startOfDay(event.start))
                        val copy = event.copy(id = newId(), title = event.title + " copy",
                            start = newStart, end = newStart + duration)
                        store.data.events.add(copy)
                        planScheduleEvent(ctx, copy)
                        store.save(); nav.toast("Event duplicated")
                        nav.go(Route("eventDetail", copy.id))
                    }
                    GhostButton("Delete", Modifier.weight(1f)) { confirmDelete = true }
                }
            }
        }
    }
    if (editing) EventEditorSheet(store, nav, event) { editing = false }
    if (confirmDelete) ConfirmDialog("Delete event?",
        "\"${event.title}\" will be permanently deleted.",
        onDismiss = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            Notify.cancel(ctx, "event-${event.id}")
            store.data.events.removeAll { it.id == event.id }
            store.save(); nav.toast("Event deleted"); nav.back()
        })
}

// ============================== planner section (Plan tab) ==============================

@Composable
fun PlannerSection(store: Store, nav: Nav) {
    val pal = LocalPal.current
    store.version
    val data = store.data
    var addingTask by remember { mutableStateOf(false) }
    var addingEvent by remember { mutableStateOf(false) }
    var showAllOverdue by remember { mutableStateOf(false) }
    val today = startOfDay(nowMs())
    val items = planDayItems(data, today)
    val conflicts = planConflictIds(data, today)
    val overdue = data.tasks.filter {
        !it.archived && !it.done && it.due != 0L && startOfDay(it.due) < today
    }.sortedBy { it.due }
    val dueToday = data.tasks.filter { !it.archived && it.due in today until addDays(today, 1) }
    val doneToday = dueToday.count { it.done }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Today's planner", color = pal.text, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold)
                Text(fmtDate(today) + " · ${items.count { it.event != null }} events · " +
                    "$doneToday/${dueToday.size} tasks done",
                    color = pal.muted, fontSize = 13.sp)
            }
            if (dueToday.isNotEmpty()) ProgressRing(
                doneToday.toFloat() / dueToday.size, size = 54)
        }
        if (conflicts.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, null, tint = pal.error,
                        modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Schedule conflict today: ${conflicts.size} events overlap.",
                        color = pal.error, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (overdue.isNotEmpty()) {
            SectionHeader("Overdue · ${overdue.size}")
            (if (showAllOverdue) overdue else overdue.take(5)).forEach { PlanTaskRow(store, nav, it) }
            if (overdue.size > 5)
                TextButton(onClick = { showAllOverdue = !showAllOverdue },
                    colors = ButtonDefaults.textButtonColors(contentColor = pal.accent)) {
                    Text(if (showAllOverdue) "Show fewer" else "View all ${overdue.size} overdue tasks",
                        fontWeight = FontWeight.SemiBold)
                }
        }
        SectionHeader("Time blocks")
        if (items.isEmpty()) {
            EmptyState(Icons.Filled.CalendarMonth, "A clear day",
                "No events or tasks due today. Plan something below.", "Add event") {
                addingEvent = true
            }
        } else {
            items.forEach { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.width(72.dp).padding(top = 14.dp),
                        horizontalAlignment = Alignment.End) {
                        Text(when {
                            item.event?.allDay == true -> "All day"
                            else -> fmtTime(item.at)
                        }, color = pal.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (item.event != null && !item.event.allDay)
                            Text(fmtTime(item.at + (item.event.end - item.event.start)),
                                color = pal.muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(9.dp).clip(CircleShape)
                            .background(if (item.event != null) pal.accent else pal.warning))
                        Box(Modifier.width(2.dp).height(52.dp).background(pal.border))
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (item.event != null) {
                            PlanEventRow(item.event, item.at, item.event.id in conflicts) {
                                nav.go(Route("eventDetail", item.event.id))
                            }
                        } else if (item.task != null) {
                            PlanTaskRow(store, nav, item.task)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Add task", Modifier.weight(1f)) { addingTask = true }
            GhostButton("Add event", Modifier.weight(1f)) { addingEvent = true }
        }
    }
    if (addingTask) TaskEditorSheet(store, nav, null) { addingTask = false }
    if (addingEvent) EventEditorSheet(store, nav, null,
        presetStart = nowMs() + 3600_000L) { addingEvent = false }
}
