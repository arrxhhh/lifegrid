package `in`.lifegrid.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()
fun nowMs(): Long = System.currentTimeMillis()

data class SubTask(var id: String = newId(), var title: String = "", var done: Boolean = false)
data class Milestone(var id: String = newId(), var title: String = "", var done: Boolean = false, var due: Long = 0)

data class TaskItem(
    var id: String = newId(), var title: String = "", var desc: String = "",
    var due: Long = 0, var start: Long = 0, var priority: String = "Normal",
    var category: String = "Personal", var projectId: String = "", var goalId: String = "",
    var tags: String = "", var reminder: Long = 0, var estimateMin: Int = 0,
    var recurrence: String = "None", var subtasks: MutableList<SubTask> = mutableListOf(),
    var done: Boolean = false, var archived: Boolean = false, var created: Long = nowMs(),
    var completedAt: Long = 0, var listName: String = "Inbox", var boardColumn: String = "Not Started",
    var sortOrder: Int = 0
)

data class Goal(
    var id: String = newId(), var title: String = "", var desc: String = "",
    var category: String = "Personal", var start: Long = nowMs(), var target: Long = 0,
    var progressType: String = "Percentage", var targetValue: Double = 100.0, var currentValue: Double = 0.0,
    var milestones: MutableList<Milestone> = mutableListOf(),
    var icon: String = "◎", var done: Boolean = false, var created: Long = nowMs(), var completedAt: Long = 0
)

data class Project(
    var id: String = newId(), var title: String = "", var desc: String = "",
    var category: String = "Personal", var deadline: Long = 0, var status: String = "In Progress",
    var columns: MutableList<String> = mutableListOf("Not Started", "In Progress", "On Hold", "Completed"),
    var milestones: MutableList<Milestone> = mutableListOf(), var goalId: String = "",
    var colorIdx: Int = 0, var created: Long = nowMs(), var archived: Boolean = false
)

data class EventItem(
    var id: String = newId(), var title: String = "", var desc: String = "",
    var start: Long = nowMs(), var end: Long = nowMs() + 3600_000, var location: String = "",
    var category: String = "Personal", var reminderMin: Int = 15, var recurrence: String = "None",
    var allDay: Boolean = false
)

data class Habit(
    var id: String = newId(), var name: String = "", var icon: String = "✓",
    var category: String = "Health", var frequency: String = "Daily", var weekdays: String = "1,2,3,4,5,6,7",
    var timesPerWeek: Int = 3, var target: Int = 1, var reminderTime: String = "",
    var desc: String = "", var startDate: Long = nowMs(), var routineId: String = "",
    var archived: Boolean = false, var created: Long = nowMs()
)

data class HabitLog(var id: String = newId(), var habitId: String = "", var dateKey: String = "", var state: String = "Completed", var value: Int = 1)
data class Routine(var id: String = newId(), var name: String = "", var habitIds: MutableList<String> = mutableListOf())

data class FocusSession(
    var id: String = newId(), var label: String = "", var taskId: String = "", var mode: String = "Pomodoro",
    var plannedMin: Int = 25, var startedAt: Long = nowMs(), var endedAt: Long = 0,
    var actualSec: Int = 0, var completed: Boolean = false
)

data class Txn(
    var id: String = newId(), var type: String = "Expense", var amount: Double = 0.0,
    var title: String = "", var date: Long = nowMs(), var category: String = "Food",
    var method: String = "Cash", var notes: String = "", var account: String = "Main",
    var toAccount: String = "", var recurring: String = "None", var reminderDays: Int = 0
)

data class Budget(var id: String = newId(), var category: String = "Overall", var limit: Double = 0.0)

data class Note(
    var id: String = newId(), var title: String = "", var body: String = "", var type: String = "Plain text",
    var tags: String = "", var folder: String = "Notes", var pinned: Boolean = false,
    var favourite: Boolean = false, var archived: Boolean = false,
    var checks: MutableList<SubTask> = mutableListOf(), var linkedNoteId: String = "",
    var projectId: String = "", var created: Long = nowMs(), var updated: Long = nowMs()
)

data class JournalEntry(
    var id: String = newId(), var date: Long = nowMs(), var title: String = "", var body: String = "",
    var highlights: String = "", var lessons: String = "", var gratitude: String = "",
    var place: String = "", var photoUri: String = "", var isMemory: Boolean = false
)

data class ReminderItem(
    var id: String = newId(), var title: String = "", var body: String = "", var at: Long = nowMs() + 3600_000,
    var repeat: String = "None", var done: Boolean = false, var linkedType: String = "", var linkedId: String = ""
)

data class Settings(
    var name: String = "", var onboarded: Boolean = false, var theme: String = "Dark",
    var accent: String = "Lavender", var glass: Float = 0.85f, var radius: Int = 24,
    var compact: Boolean = false, var weekStart: Int = 1, var language: String = "English",
    var pinHash: String = "", var pinSalt: String = "", var biometric: Boolean = false,
    var autoLockMin: Int = 5, var quietStart: String = "22:00", var quietEnd: String = "07:00",
    var quietEnabled: Boolean = false, var notifEnabled: Boolean = true,
    var widgets: MutableList<String> = defaultWidgets(), var hiddenWidgets: MutableList<String> = mutableListOf(),
    var wideWidgets: MutableList<String> = mutableListOf("Daily Progress", "Weekly Overview"),
    var currency: String = "₹", var profileImageUri: String = "", var recentSearches: MutableList<String> = mutableListOf(),
    var focusWorkMin: Int = 25, var focusBreakMin: Int = 5, var focusLongBreakMin: Int = 15
)

fun defaultWidgets(): MutableList<String> = mutableListOf(
    "Daily Progress", "Today's Tasks", "Upcoming Events", "Habit Overview", "Active Goals",
    "Focus Timer", "Monthly Spending", "Quick Notes", "Weekly Overview", "Project Progress",
    "Important Reminders", "Personal Statistics", "Recent Memories", "Daily Reflection"
)

data class FocusState(
    var active: Boolean = false, var running: Boolean = false, var mode: String = "Pomodoro",
    var label: String = "", var taskId: String = "", var plannedMin: Int = 25,
    var endsAt: Long = 0, var remainingSec: Int = 1500, var startedAt: Long = 0,
    var phase: String = "Focus", var cyclesDone: Int = 0, var elapsedSec: Int = 0
)

class AppData {
    var tasks = mutableListOf<TaskItem>()
    var goals = mutableListOf<Goal>()
    var projects = mutableListOf<Project>()
    var events = mutableListOf<EventItem>()
    var habits = mutableListOf<Habit>()
    var habitLogs = mutableListOf<HabitLog>()
    var routines = mutableListOf<Routine>()
    var focusSessions = mutableListOf<FocusSession>()
    var txns = mutableListOf<Txn>()
    var budgets = mutableListOf<Budget>()
    var notes = mutableListOf<Note>()
    var journal = mutableListOf<JournalEntry>()
    var reminders = mutableListOf<ReminderItem>()
    var settings = Settings()
    var focus = FocusState()
}

// ---------- JSON helpers ----------
fun JSONObject.s(k: String, d: String = ""): String = optString(k, d)
fun JSONObject.l(k: String, d: Long = 0): Long = optLong(k, d)
fun JSONObject.i(k: String, d: Int = 0): Int = optInt(k, d)
fun JSONObject.dbl(k: String, d: Double = 0.0): Double = optDouble(k, d)
fun JSONObject.b(k: String, d: Boolean = false): Boolean = optBoolean(k, d)
fun JSONArray.objs(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray.strs(): MutableList<String> = (0 until length()).map { optString(it) }.toMutableList()
fun List<String>.toJsonArr(): JSONArray = JSONArray().also { a -> forEach { a.put(it) } }

fun SubTask.toJson() = JSONObject().put("id", id).put("title", title).put("done", done)
fun subFrom(o: JSONObject) = SubTask(o.s("id", newId()), o.s("title"), o.b("done"))
fun Milestone.toJson() = JSONObject().put("id", id).put("title", title).put("done", done).put("due", due)
fun mileFrom(o: JSONObject) = Milestone(o.s("id", newId()), o.s("title"), o.b("done"), o.l("due"))

fun AppData.toJson(): JSONObject {
    val o = JSONObject()
    o.put("app", "LifeGrid").put("schema", 1).put("exportedAt", nowMs())
    o.put("tasks", JSONArray().also { a -> tasks.forEach { t -> a.put(JSONObject()
        .put("id", t.id).put("title", t.title).put("desc", t.desc).put("due", t.due).put("start", t.start)
        .put("priority", t.priority).put("category", t.category).put("projectId", t.projectId).put("goalId", t.goalId)
        .put("tags", t.tags).put("reminder", t.reminder).put("estimateMin", t.estimateMin).put("recurrence", t.recurrence)
        .put("subtasks", JSONArray().also { s -> t.subtasks.forEach { s.put(it.toJson()) } })
        .put("done", t.done).put("archived", t.archived).put("created", t.created).put("completedAt", t.completedAt)
        .put("listName", t.listName).put("boardColumn", t.boardColumn).put("sortOrder", t.sortOrder)) } })
    o.put("goals", JSONArray().also { a -> goals.forEach { g -> a.put(JSONObject()
        .put("id", g.id).put("title", g.title).put("desc", g.desc).put("category", g.category)
        .put("start", g.start).put("target", g.target).put("progressType", g.progressType)
        .put("targetValue", g.targetValue).put("currentValue", g.currentValue)
        .put("milestones", JSONArray().also { s -> g.milestones.forEach { s.put(it.toJson()) } })
        .put("icon", g.icon).put("done", g.done).put("created", g.created).put("completedAt", g.completedAt)) } })
    o.put("projects", JSONArray().also { a -> projects.forEach { p -> a.put(JSONObject()
        .put("id", p.id).put("title", p.title).put("desc", p.desc).put("category", p.category)
        .put("deadline", p.deadline).put("status", p.status).put("columns", p.columns.toJsonArr())
        .put("milestones", JSONArray().also { s -> p.milestones.forEach { s.put(it.toJson()) } })
        .put("goalId", p.goalId).put("colorIdx", p.colorIdx).put("created", p.created).put("archived", p.archived)) } })
    o.put("events", JSONArray().also { a -> events.forEach { e -> a.put(JSONObject()
        .put("id", e.id).put("title", e.title).put("desc", e.desc).put("start", e.start).put("end", e.end)
        .put("location", e.location).put("category", e.category).put("reminderMin", e.reminderMin)
        .put("recurrence", e.recurrence).put("allDay", e.allDay)) } })
    o.put("habits", JSONArray().also { a -> habits.forEach { h -> a.put(JSONObject()
        .put("id", h.id).put("name", h.name).put("icon", h.icon).put("category", h.category)
        .put("frequency", h.frequency).put("weekdays", h.weekdays).put("timesPerWeek", h.timesPerWeek)
        .put("target", h.target).put("reminderTime", h.reminderTime).put("desc", h.desc)
        .put("startDate", h.startDate).put("routineId", h.routineId).put("archived", h.archived).put("created", h.created)) } })
    o.put("habitLogs", JSONArray().also { a -> habitLogs.forEach { l -> a.put(JSONObject()
        .put("id", l.id).put("habitId", l.habitId).put("dateKey", l.dateKey).put("state", l.state).put("value", l.value)) } })
    o.put("routines", JSONArray().also { a -> routines.forEach { r -> a.put(JSONObject()
        .put("id", r.id).put("name", r.name).put("habitIds", r.habitIds.toJsonArr())) } })
    o.put("focusSessions", JSONArray().also { a -> focusSessions.forEach { f -> a.put(JSONObject()
        .put("id", f.id).put("label", f.label).put("taskId", f.taskId).put("mode", f.mode)
        .put("plannedMin", f.plannedMin).put("startedAt", f.startedAt).put("endedAt", f.endedAt)
        .put("actualSec", f.actualSec).put("completed", f.completed)) } })
    o.put("txns", JSONArray().also { a -> txns.forEach { t -> a.put(JSONObject()
        .put("id", t.id).put("type", t.type).put("amount", t.amount).put("title", t.title).put("date", t.date)
        .put("category", t.category).put("method", t.method).put("notes", t.notes).put("account", t.account)
        .put("toAccount", t.toAccount).put("recurring", t.recurring).put("reminderDays", t.reminderDays)) } })
    o.put("budgets", JSONArray().also { a -> budgets.forEach { b -> a.put(JSONObject()
        .put("id", b.id).put("category", b.category).put("limit", b.limit)) } })
    o.put("notes", JSONArray().also { a -> notes.forEach { n -> a.put(JSONObject()
        .put("id", n.id).put("title", n.title).put("body", n.body).put("type", n.type).put("tags", n.tags)
        .put("folder", n.folder).put("pinned", n.pinned).put("favourite", n.favourite).put("archived", n.archived)
        .put("checks", JSONArray().also { s -> n.checks.forEach { s.put(it.toJson()) } })
        .put("linkedNoteId", n.linkedNoteId).put("projectId", n.projectId).put("created", n.created).put("updated", n.updated)) } })
    o.put("journal", JSONArray().also { a -> journal.forEach { j -> a.put(JSONObject()
        .put("id", j.id).put("date", j.date).put("title", j.title).put("body", j.body)
        .put("highlights", j.highlights).put("lessons", j.lessons).put("gratitude", j.gratitude)
        .put("place", j.place).put("photoUri", j.photoUri).put("isMemory", j.isMemory)) } })
    o.put("reminders", JSONArray().also { a -> reminders.forEach { r -> a.put(JSONObject()
        .put("id", r.id).put("title", r.title).put("body", r.body).put("at", r.at).put("repeat", r.repeat)
        .put("done", r.done).put("linkedType", r.linkedType).put("linkedId", r.linkedId)) } })
    val s = settings
    o.put("settings", JSONObject().put("name", s.name).put("onboarded", s.onboarded).put("theme", s.theme)
        .put("accent", s.accent).put("glass", s.glass.toDouble()).put("radius", s.radius).put("compact", s.compact)
        .put("weekStart", s.weekStart).put("language", s.language).put("pinHash", s.pinHash).put("pinSalt", s.pinSalt)
        .put("biometric", s.biometric).put("autoLockMin", s.autoLockMin).put("quietStart", s.quietStart)
        .put("quietEnd", s.quietEnd).put("quietEnabled", s.quietEnabled).put("notifEnabled", s.notifEnabled)
        .put("widgets", s.widgets.toJsonArr()).put("hiddenWidgets", s.hiddenWidgets.toJsonArr())
        .put("wideWidgets", s.wideWidgets.toJsonArr()).put("currency", s.currency)
        .put("profileImageUri", s.profileImageUri).put("recentSearches", s.recentSearches.toJsonArr())
        .put("focusWorkMin", s.focusWorkMin).put("focusBreakMin", s.focusBreakMin).put("focusLongBreakMin", s.focusLongBreakMin))
    val f = focus
    o.put("focus", JSONObject().put("active", f.active).put("running", f.running).put("mode", f.mode)
        .put("label", f.label).put("taskId", f.taskId).put("plannedMin", f.plannedMin).put("endsAt", f.endsAt)
        .put("remainingSec", f.remainingSec).put("startedAt", f.startedAt).put("phase", f.phase)
        .put("cyclesDone", f.cyclesDone).put("elapsedSec", f.elapsedSec))
    return o
}

fun appDataFromJson(o: JSONObject): AppData {
    val d = AppData()
    o.optJSONArray("tasks")?.objs()?.forEach { t -> d.tasks.add(TaskItem(
        t.s("id", newId()), t.s("title"), t.s("desc"), t.l("due"), t.l("start"), t.s("priority", "Normal"),
        t.s("category", "Personal"), t.s("projectId"), t.s("goalId"), t.s("tags"), t.l("reminder"),
        t.i("estimateMin"), t.s("recurrence", "None"),
        (t.optJSONArray("subtasks")?.objs()?.map { subFrom(it) } ?: emptyList()).toMutableList(),
        t.b("done"), t.b("archived"), t.l("created", nowMs()), t.l("completedAt"),
        t.s("listName", "Inbox"), t.s("boardColumn", "Not Started"), t.i("sortOrder"))) }
    o.optJSONArray("goals")?.objs()?.forEach { g -> d.goals.add(Goal(
        g.s("id", newId()), g.s("title"), g.s("desc"), g.s("category", "Personal"), g.l("start", nowMs()),
        g.l("target"), g.s("progressType", "Percentage"), g.dbl("targetValue", 100.0), g.dbl("currentValue"),
        (g.optJSONArray("milestones")?.objs()?.map { mileFrom(it) } ?: emptyList()).toMutableList(),
        g.s("icon", "◎"), g.b("done"), g.l("created", nowMs()), g.l("completedAt"))) }
    o.optJSONArray("projects")?.objs()?.forEach { p -> d.projects.add(Project(
        p.s("id", newId()), p.s("title"), p.s("desc"), p.s("category", "Personal"), p.l("deadline"),
        p.s("status", "In Progress"),
        p.optJSONArray("columns")?.strs()?.takeIf { it.isNotEmpty() } ?: mutableListOf("Not Started", "In Progress", "On Hold", "Completed"),
        (p.optJSONArray("milestones")?.objs()?.map { mileFrom(it) } ?: emptyList()).toMutableList(),
        p.s("goalId"), p.i("colorIdx"), p.l("created", nowMs()), p.b("archived"))) }
    o.optJSONArray("events")?.objs()?.forEach { e -> d.events.add(EventItem(
        e.s("id", newId()), e.s("title"), e.s("desc"), e.l("start", nowMs()), e.l("end", nowMs() + 3600_000),
        e.s("location"), e.s("category", "Personal"), e.i("reminderMin", 15), e.s("recurrence", "None"), e.b("allDay"))) }
    o.optJSONArray("habits")?.objs()?.forEach { h -> d.habits.add(Habit(
        h.s("id", newId()), h.s("name"), h.s("icon", "✓"), h.s("category", "Health"), h.s("frequency", "Daily"),
        h.s("weekdays", "1,2,3,4,5,6,7"), h.i("timesPerWeek", 3), h.i("target", 1), h.s("reminderTime"),
        h.s("desc"), h.l("startDate", nowMs()), h.s("routineId"), h.b("archived"), h.l("created", nowMs()))) }
    o.optJSONArray("habitLogs")?.objs()?.forEach { l -> d.habitLogs.add(HabitLog(
        l.s("id", newId()), l.s("habitId"), l.s("dateKey"), l.s("state", "Completed"), l.i("value", 1))) }
    o.optJSONArray("routines")?.objs()?.forEach { r -> d.routines.add(Routine(
        r.s("id", newId()), r.s("name"), r.optJSONArray("habitIds")?.strs() ?: mutableListOf())) }
    o.optJSONArray("focusSessions")?.objs()?.forEach { f -> d.focusSessions.add(FocusSession(
        f.s("id", newId()), f.s("label"), f.s("taskId"), f.s("mode", "Pomodoro"), f.i("plannedMin", 25),
        f.l("startedAt", nowMs()), f.l("endedAt"), f.i("actualSec"), f.b("completed"))) }
    o.optJSONArray("txns")?.objs()?.forEach { t -> d.txns.add(Txn(
        t.s("id", newId()), t.s("type", "Expense"), t.dbl("amount"), t.s("title"), t.l("date", nowMs()),
        t.s("category", "Food"), t.s("method", "Cash"), t.s("notes"), t.s("account", "Main"),
        t.s("toAccount"), t.s("recurring", "None"), t.i("reminderDays"))) }
    o.optJSONArray("budgets")?.objs()?.forEach { b -> d.budgets.add(Budget(b.s("id", newId()), b.s("category", "Overall"), b.dbl("limit"))) }
    o.optJSONArray("notes")?.objs()?.forEach { n -> d.notes.add(Note(
        n.s("id", newId()), n.s("title"), n.s("body"), n.s("type", "Plain text"), n.s("tags"),
        n.s("folder", "Notes"), n.b("pinned"), n.b("favourite"), n.b("archived"),
        (n.optJSONArray("checks")?.objs()?.map { subFrom(it) } ?: emptyList()).toMutableList(),
        n.s("linkedNoteId"), n.s("projectId"), n.l("created", nowMs()), n.l("updated", nowMs()))) }
    o.optJSONArray("journal")?.objs()?.forEach { j -> d.journal.add(JournalEntry(
        j.s("id", newId()), j.l("date", nowMs()), j.s("title"), j.s("body"), j.s("highlights"),
        j.s("lessons"), j.s("gratitude"), j.s("place"), j.s("photoUri"), j.b("isMemory"))) }
    o.optJSONArray("reminders")?.objs()?.forEach { r -> d.reminders.add(ReminderItem(
        r.s("id", newId()), r.s("title"), r.s("body"), r.l("at", nowMs()), r.s("repeat", "None"),
        r.b("done"), r.s("linkedType"), r.s("linkedId"))) }
    o.optJSONObject("settings")?.let { s ->
        d.settings = Settings(s.s("name"), s.b("onboarded"), s.s("theme", "Dark"), s.s("accent", "Lavender"),
            s.dbl("glass", 0.85).toFloat(), s.i("radius", 24), s.b("compact"), s.i("weekStart", 1),
            s.s("language", "English"), s.s("pinHash"), s.s("pinSalt"), s.b("biometric"), s.i("autoLockMin", 5),
            s.s("quietStart", "22:00"), s.s("quietEnd", "07:00"), s.b("quietEnabled"), s.b("notifEnabled", true),
            s.optJSONArray("widgets")?.strs()?.takeIf { it.isNotEmpty() } ?: defaultWidgets(),
            s.optJSONArray("hiddenWidgets")?.strs() ?: mutableListOf(),
            s.optJSONArray("wideWidgets")?.strs() ?: mutableListOf("Daily Progress", "Weekly Overview"),
            s.s("currency", "₹"), s.s("profileImageUri"),
            s.optJSONArray("recentSearches")?.strs() ?: mutableListOf(),
            s.i("focusWorkMin", 25), s.i("focusBreakMin", 5), s.i("focusLongBreakMin", 15))
    }
    o.optJSONObject("focus")?.let { f ->
        d.focus = FocusState(f.b("active"), f.b("running"), f.s("mode", "Pomodoro"), f.s("label"), f.s("taskId"),
            f.i("plannedMin", 25), f.l("endsAt"), f.i("remainingSec", 1500), f.l("startedAt"),
            f.s("phase", "Focus"), f.i("cyclesDone"), f.i("elapsedSec"))
    }
    return d
}

fun validateBackup(text: String): Pair<Boolean, String> {
    return try {
        val o = JSONObject(text)
        if (o.s("app") != "LifeGrid") return false to "This is not a LifeGrid backup file."
        val schema = o.i("schema", 0)
        if (schema < 1) return false to "Backup schema is missing."
        if (schema > 1) return false to "Backup was made by a newer LifeGrid version."
        val d = appDataFromJson(o)
        val total = d.tasks.size + d.goals.size + d.projects.size + d.events.size + d.habits.size +
            d.notes.size + d.journal.size + d.txns.size + d.reminders.size
        true to "Valid backup · $total records · exported ${fmtDateTime(o.l("exportedAt"))}"
    } catch (e: Exception) {
        false to "Invalid backup file: ${e.message ?: "could not parse"}"
    }
}

class Store(private val context: Context) {
    var data: AppData = AppData()
    var version by mutableIntStateOf(0)
    private val file: File get() = File(context.filesDir, "lifegrid.json")

    init { load() }

    fun load() {
        try {
            if (file.exists()) data = appDataFromJson(JSONObject(file.readText()))
        } catch (e: Exception) {
            try { file.copyTo(File(context.filesDir, "lifegrid-corrupt-${nowMs()}.json"), overwrite = true) } catch (_: Exception) {}
            data = AppData()
        }
    }

    fun save() {
        try {
            val tmp = File(context.filesDir, "lifegrid.json.tmp")
            tmp.writeText(data.toJson().toString())
            if (!tmp.renameTo(file)) { file.writeText(data.toJson().toString()); tmp.delete() }
        } catch (_: Exception) {}
        version++
    }

    fun replaceAll(newData: AppData) {
        try {
            if (file.exists()) file.copyTo(File(context.filesDir, "lifegrid-pre-restore.json"), overwrite = true)
        } catch (_: Exception) {}
        data = newData
        save()
    }

    fun exportJson(): String = data.toJson().toString(2)
}

// ---------- Date / logic ----------
fun calOf(ms: Long): Calendar = Calendar.getInstance().apply { timeInMillis = ms }
fun startOfDay(ms: Long): Long = calOf(ms).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
fun addDays(ms: Long, days: Int): Long = calOf(ms).apply { add(Calendar.DAY_OF_YEAR, days) }.timeInMillis
fun dateKey(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(ms)
fun fmtDate(ms: Long): String = if (ms == 0L) "No date" else SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(ms)
fun fmtDateShort(ms: Long): String = if (ms == 0L) "—" else SimpleDateFormat("d MMM", Locale.getDefault()).format(ms)
fun fmtTime(ms: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(ms)
fun fmtDateTime(ms: Long): String = if (ms == 0L) "—" else SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(ms)
fun monthKey(ms: Long): String = SimpleDateFormat("yyyy-MM", Locale.US).format(ms)
fun isToday(ms: Long): Boolean = ms != 0L && dateKey(ms) == dateKey(nowMs())

fun nextRecurrence(fromMs: Long, rule: String, afterMs: Long = nowMs()): Long {
    if (rule == "None" || fromMs == 0L) return 0
    val c = calOf(fromMs)
    var guard = 0
    while (c.timeInMillis <= afterMs && guard++ < 500) {
        when {
            rule == "Daily" -> c.add(Calendar.DAY_OF_YEAR, 1)
            rule == "Weekly" -> c.add(Calendar.WEEK_OF_YEAR, 1)
            rule == "Monthly" -> c.add(Calendar.MONTH, 1)
            rule == "Yearly" -> c.add(Calendar.YEAR, 1)
            rule.startsWith("Every ") -> {
                val n = rule.removePrefix("Every ").substringBefore(" ").toIntOrNull() ?: 1
                c.add(Calendar.DAY_OF_YEAR, n.coerceAtLeast(1))
            }
            rule.startsWith("Weekdays:") -> {
                val days = rule.removePrefix("Weekdays:").split(",").mapNotNull { it.trim().toIntOrNull() }
                do { c.add(Calendar.DAY_OF_YEAR, 1) } while (days.isNotEmpty() && calDay(c) !in days)
            }
            else -> return 0
        }
    }
    return c.timeInMillis
}
fun calDay(c: Calendar): Int = when (c.get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3; Calendar.THURSDAY -> 4
    Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6; else -> 7
}

fun habitScheduledOn(h: Habit, dayMs: Long): Boolean {
    if (startOfDay(dayMs) < startOfDay(h.startDate)) return false
    return when (h.frequency) {
        "Daily" -> true
        "Selected weekdays" -> calDay(calOf(dayMs)) in h.weekdays.split(",").mapNotNull { it.trim().toIntOrNull() }
        else -> true
    }
}

fun habitStreak(h: Habit, logs: List<HabitLog>): Int {
    val done = logs.filter { it.habitId == h.id && (it.state == "Completed" || it.state == "Partial") }.map { it.dateKey }.toSet()
    var streak = 0
    var day = startOfDay(nowMs())
    if (dateKey(day) !in done) day = addDays(day, -1)
    while (dateKey(day) in done) { streak++; day = addDays(day, -1) }
    return streak
}

fun habitLongestStreak(h: Habit, logs: List<HabitLog>): Int {
    val keys = logs.filter { it.habitId == h.id && (it.state == "Completed" || it.state == "Partial") }
        .map { it.dateKey }.distinct().sorted()
    var best = 0; var cur = 0; var prev: Long? = null
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    for (k in keys) {
        val t = try { fmt.parse(k)?.time } catch (_: Exception) { null } ?: continue
        cur = if (prev != null && startOfDay(t) - startOfDay(prev) == 86400000L) cur + 1 else 1
        best = maxOf(best, cur); prev = t
    }
    return best
}

fun habitConsistency(h: Habit, logs: List<HabitLog>, days: Int = 30): Float {
    var scheduled = 0; var done = 0
    val doneKeys = logs.filter { it.habitId == h.id && (it.state == "Completed" || it.state == "Partial") }.map { it.dateKey }.toSet()
    for (i in 0 until days) {
        val day = addDays(startOfDay(nowMs()), -i)
        if (habitScheduledOn(h, day)) { scheduled++; if (dateKey(day) in doneKeys) done++ }
    }
    return if (scheduled == 0) 0f else done.toFloat() / scheduled
}

fun goalProgress(g: Goal, data: AppData): Float {
    if (g.done) return 1f
    val p = when (g.progressType) {
        "Numeric target" -> if (g.targetValue <= 0) 0.0 else g.currentValue / g.targetValue
        "Milestone-based" -> if (g.milestones.isEmpty()) 0.0
            else g.milestones.count { it.done }.toDouble() / g.milestones.size
        "Checklist-based" -> {
            val linked = data.tasks.filter { it.goalId == g.id && !it.archived }
            if (linked.isEmpty()) g.currentValue / 100.0
            else linked.count { it.done }.toDouble() / linked.size
        }
        else -> g.currentValue / 100.0
    }
    return p.toFloat().coerceIn(0f, 1f)
}

fun projectProgress(p: Project, data: AppData): Float {
    val tasks = data.tasks.filter { it.projectId == p.id && !it.archived }
    val total = tasks.size + p.milestones.size
    if (total == 0) return if (p.status == "Completed") 1f else 0f
    val done = tasks.count { it.done } + p.milestones.count { it.done }
    return done.toFloat() / total
}

data class FinanceTotals(val income: Double, val expense: Double, val savings: Double)
fun financeTotals(txns: List<Txn>, month: String = monthKey(nowMs())): FinanceTotals {
    val inMonth = txns.filter { monthKey(it.date) == month }
    val inc = inMonth.filter { it.type == "Income" }.sumOf { it.amount }
    val exp = inMonth.filter { it.type == "Expense" }.sumOf { it.amount }
    return FinanceTotals(inc, exp, inc - exp)
}

fun fmtMoney(amount: Double, currency: String): String {
    val neg = amount < 0
    val v = kotlin.math.abs(amount)
    val s = if (v == v.toLong().toDouble()) String.format(Locale.getDefault(), "%,d", v.toLong())
        else String.format(Locale.getDefault(), "%,.2f", v)
    return (if (neg) "-" else "") + currency + s
}

fun hashPin(pin: String, salt: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

fun transactionsCsv(data: AppData): String {
    fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    val sb = StringBuilder("Date,Type,Title,Category,Amount,Method,Account,To Account,Notes\n")
    data.txns.sortedBy { it.date }.forEach { t ->
        sb.append(listOf(fmtDate(t.date), t.type, t.title, t.category, t.amount.toString(), t.method, t.account, t.toAccount, t.notes)
            .joinToString(",") { esc(it) }).append("\n")
    }
    return sb.toString()
}

fun notesMarkdown(data: AppData): String {
    val sb = StringBuilder("# LifeGrid Notes & Journal\n\n")
    data.notes.filter { !it.archived }.sortedByDescending { it.updated }.forEach { n ->
        sb.append("## ${n.title.ifBlank { "Untitled" }}\n\n")
        if (n.body.isNotBlank()) sb.append(n.body).append("\n\n")
        n.checks.forEach { c -> sb.append("- [${if (c.done) "x" else " "}] ${c.title}\n") }
        if (n.checks.isNotEmpty()) sb.append("\n")
    }
    data.journal.sortedByDescending { it.date }.forEach { j ->
        sb.append("## ${j.title.ifBlank { "Journal" }} — ${fmtDate(j.date)}\n\n")
        if (j.body.isNotBlank()) sb.append(j.body).append("\n\n")
        if (j.gratitude.isNotBlank()) sb.append("**Gratitude:** ${j.gratitude}\n\n")
        if (j.lessons.isNotBlank()) sb.append("**Lessons:** ${j.lessons}\n\n")
    }
    return sb.toString()
}

data class SearchHit(val kind: String, val id: String, val title: String, val subtitle: String)
fun searchAll(data: AppData, query: String): List<SearchHit> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    fun hit(kind: String, id: String, title: String, sub: String, vararg fields: String): SearchHit? =
        if (fields.any { it.lowercase().contains(q) }) SearchHit(kind, id, title.ifBlank { "Untitled" }, sub) else null
    val out = mutableListOf<SearchHit>()
    data.tasks.filter { !it.archived }.forEach { hit("Task", it.id, it.title, it.category, it.title, it.desc, it.tags, it.category)?.let(out::add) }
    data.projects.filter { !it.archived }.forEach { hit("Project", it.id, it.title, it.status, it.title, it.desc, it.category)?.let(out::add) }
    data.goals.forEach { hit("Goal", it.id, it.title, it.category, it.title, it.desc, it.category)?.let(out::add) }
    data.notes.filter { !it.archived }.forEach { hit("Note", it.id, it.title, it.folder, it.title, it.body, it.tags, it.folder)?.let(out::add) }
    data.events.forEach { hit("Event", it.id, it.title, fmtDateTime(it.start), it.title, it.desc, it.location, it.category)?.let(out::add) }
    data.habits.filter { !it.archived }.forEach { hit("Habit", it.id, it.name, it.category, it.name, it.desc, it.category)?.let(out::add) }
    data.journal.forEach { hit(if (it.isMemory) "Memory" else "Journal", it.id, it.title, fmtDate(it.date), it.title, it.body, it.place, it.highlights)?.let(out::add) }
    data.txns.forEach { hit("Transaction", it.id, it.title, "${it.type} · ${it.category}", it.title, it.category, it.notes)?.let(out::add) }
    data.reminders.filter { !it.done }.forEach { hit("Reminder", it.id, it.title, fmtDateTime(it.at), it.title, it.body)?.let(out::add) }
    return out
}
