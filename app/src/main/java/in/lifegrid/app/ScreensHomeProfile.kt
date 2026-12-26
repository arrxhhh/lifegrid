package `in`.lifegrid.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// ---------- shared private helpers ----------

@Composable
private fun LgPage(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun LgWidgetHeader(title: String, actionLabel: String = "", onAction: (() -> Unit)? = null) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (actionLabel.isNotBlank() && onAction != null)
            Text(actionLabel, color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onAction() }.padding(4.dp))
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun LgEmptyLine(text: String, actionLabel: String, onAction: () -> Unit) {
    val pal = LocalPal.current
    Text(text, color = pal.muted, fontSize = 14.sp)
    Spacer(Modifier.height(6.dp))
    Text(actionLabel, color = pal.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable { onAction() }.padding(vertical = 4.dp))
}

@Composable
private fun LgMenuRow(icon: ImageVector, label: String, subtitle: String = "", onClick: () -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.card)
            .border(1.dp, pal.border, RoundedCornerShape(16.dp)).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(pal.accentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = pal.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Text(subtitle, color = pal.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = pal.muted, modifier = Modifier.size(20.dp))
    }
}

private fun lgMonthLabel(offset: Int): Pair<String, String> {
    val c = Calendar.getInstance().apply { add(Calendar.MONTH, offset) }
    val key = SimpleDateFormat("yyyy-MM", Locale.US).format(c.timeInMillis)
    val label = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(c.timeInMillis)
    return key to label
}

private fun lgMonthShort(offset: Int): String {
    val c = Calendar.getInstance().apply { add(Calendar.MONTH, offset) }
    return SimpleDateFormat("MMM", Locale.getDefault()).format(c.timeInMillis)
}

@Composable
private fun LgCategoryBars(store: Store, month: String) {
    val pal = LocalPal.current
    val expenses = store.data.txns.filter { it.type == "Expense" && monthKey(it.date) == month }
    if (expenses.isEmpty()) {
        Text("No expenses recorded for this month.", color = pal.muted, fontSize = 14.sp)
        return
    }
    val byCat = expenses.groupBy { it.category }
        .map { it.key to it.value.sumOf { t -> t.amount } }
        .sortedByDescending { it.second }
    val max = byCat.maxOf { it.second }.coerceAtLeast(1.0)
    val total = byCat.sumOf { it.second }
    byCat.forEach { (cat, amt) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(cat, color = pal.text, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(fmtMoney(amt, store.data.settings.currency), color = pal.muted, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            TagPill("${if (total > 0) (amt / total * 100).toInt() else 0}%")
        }
        Spacer(Modifier.height(4.dp))
        ProgressBar((amt / max).toFloat())
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun LgBudgetProgress(store: Store, budget: Budget, month: String) {
    val pal = LocalPal.current
    val spent = store.data.txns.filter {
        it.type == "Expense" && monthKey(it.date) == month &&
            (budget.category == "Overall" || it.category == budget.category)
    }.sumOf { it.amount }
    val frac = if (budget.limit > 0) (spent / budget.limit).toFloat() else 0f
    val over = budget.limit > 0 && spent > budget.limit
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(budget.category, color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(
            "${fmtMoney(spent, store.data.settings.currency)} / ${fmtMoney(budget.limit, store.data.settings.currency)}",
            color = if (over) pal.error else pal.muted, fontSize = 13.sp
        )
    }
    Spacer(Modifier.height(5.dp))
    ProgressBar(frac, color = if (over) pal.error else if (frac > 0.85f) pal.warning else pal.accent)
    if (over) {
        Spacer(Modifier.height(4.dp))
        Text("Over budget by ${fmtMoney(spent - budget.limit, store.data.settings.currency)}", color = pal.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- Splash ----------

@Composable
fun SplashScreen() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF23232F), Color(0xFF171722), Color(0xFF0E0E13)))
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Image(
                painter = painterResource(R.drawable.logo_symbol),
                contentDescription = "LifeGrid logo",
                modifier = Modifier.size(150.dp).clip(RoundedCornerShape(36.dp))
            )
            Spacer(Modifier.height(28.dp))
            Text("LifeGrid", color = Color(0xFFF4F2EE), fontSize = 42.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Your Life. One Connected Space.", color = Color(0xFFA7A7B5), fontSize = 16.sp)
        }
    }
}

// ---------- Onboarding ----------

@Composable
fun OnboardingScreen(store: Store, nav: Nav, onDone: () -> Unit) {
    val pal = LocalPal.current
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(store.data.settings.name) }
    val pages = listOf(
        Triple(Icons.Filled.GridView, "Everything in one place",
            "Tasks, goals, projects, habits, focus, finance, notes and journal — connected in a single calm space."),
        Triple(Icons.Filled.Insights, "See your life clearly",
            "A dashboard you arrange yourself, honest analytics from your own records, and reminders that respect your quiet hours."),
        Triple(Icons.Filled.Lock, "Private by design",
            "LifeGrid is offline-first. Your data stays on this device — no account, no cloud, no tracking. Export a backup whenever you like.")
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            if (page < 2) Text("Skip", color = pal.accent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                modifier = Modifier.clickable { page = 2 }.padding(8.dp))
        }
        Spacer(Modifier.height(24.dp))
        if (page == 0) {
            Image(painterResource(R.drawable.logo_symbol), "LifeGrid logo",
                Modifier.size(120.dp).clip(RoundedCornerShape(30.dp)))
            Spacer(Modifier.height(18.dp))
            Text("LifeGrid", color = pal.text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text("Your Life. One Connected Space.", color = pal.muted, fontSize = 15.sp)
            Spacer(Modifier.height(28.dp))
        } else {
            Box(Modifier.size(92.dp).clip(CircleShape).background(pal.accentSoft), contentAlignment = Alignment.Center) {
                Icon(pages[page].first, null, tint = pal.accent, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(28.dp))
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text(pages[page].second, color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(pages[page].third, color = pal.muted, fontSize = 15.sp, lineHeight = 22.sp)
            if (page == 0) {
                Spacer(Modifier.height(16.dp))
                listOf(
                    Icons.Filled.CheckCircle to "Plan tasks, events and goals",
                    Icons.Filled.Timer to "Focus sessions with gentle reminders",
                    Icons.Filled.AccountBalanceWallet to "Track spending and budgets",
                    Icons.Filled.AutoStories to "Notes, journal and memories"
                ).forEach { (icon, label) ->
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(label, color = pal.text, fontSize = 14.sp)
                    }
                }
            }
            if (page == 2) {
                Spacer(Modifier.height(18.dp))
                Field("Your name", name, { name = it })
                Text("Used only for your greeting on this device.", color = pal.muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { i ->
                Box(Modifier.size(if (i == page) 22.dp else 8.dp, 8.dp).clip(RoundedCornerShape(50))
                    .background(if (i == page) pal.accent else pal.border))
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page > 0) GhostButton("Back", Modifier.weight(1f)) { page-- }
            PrimaryButton(if (page < 2) "Next" else "Get Started", Modifier.weight(1f)) {
                if (page < 2) page++
                else {
                    store.data.settings.name = name.trim()
                    store.data.settings.onboarded = true
                    store.save()
                    nav.toast(if (name.isBlank()) "Welcome to LifeGrid" else "Welcome, ${name.trim()}")
                    onDone()
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

// ---------- Home ----------

@Composable
fun HomeScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val data = store.data
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"; else -> "Good night"
    }
    val name = data.settings.name.trim()
    val pendingReminders = data.reminders.count { !it.done && it.at <= addDays(startOfDay(nowMs()), 1) }
    val widgets = data.settings.widgets.filter { it !in data.settings.hiddenWidgets }

    LgPage {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo_symbol), "LifeGrid",
                    Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).clickable { nav.tab("Profile") })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (name.isBlank()) greeting else "$greeting, $name",
                        color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(fmtDate(nowMs()), color = pal.muted, fontSize = 13.sp)
                }
                IconButton(onClick = { nav.go(Route("search")) }) {
                    Icon(Icons.Filled.Search, "Search", tint = pal.text)
                }
                Box {
                    IconButton(onClick = { nav.go(Route("notifications")) }) {
                        Icon(Icons.Filled.Notifications, "Notifications", tint = pal.text)
                    }
                    if (pendingReminders > 0) Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(9.dp)
                            .clip(CircleShape).background(pal.error)
                    )
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(pal.accentSoft)
                        .clickable { nav.tab("Profile") },
                    contentAlignment = Alignment.Center
                ) {
                    Text(name.firstOrNull()?.uppercase() ?: "L", color = pal.accent,
                        fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
        }
        if (widgets.isEmpty()) item {
            EmptyState(Icons.Filled.GridView, "Your dashboard is empty",
                "All widgets are hidden. Bring some back to see your day at a glance.",
                "Customize dashboard") { nav.go(Route("dashboardCustomize")) }
        }
        items(widgets) { widget -> LgHomeWidget(store, nav, widget) }
        item {
            GhostButton("Customize dashboard", Modifier.fillMaxWidth()) { nav.go(Route("dashboardCustomize")) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LgHomeWidget(store: Store, nav: Nav, widget: String) {
    val pal = LocalPal.current
    val data = store.data
    val todayKey = dateKey(nowMs())
    GlassCard(Modifier.fillMaxWidth()) {
        when (widget) {
            "Daily Progress" -> {
                val tasksToday = data.tasks.filter { !it.archived && (isToday(it.due) || isToday(it.completedAt)) }
                val tasksDone = tasksToday.count { it.done }
                val habitsToday = data.habits.filter { !it.archived && habitScheduledOn(it, nowMs()) }
                val habitsDone = habitsToday.count { h ->
                    data.habitLogs.any { it.habitId == h.id && it.dateKey == todayKey && it.state != "Skipped" }
                }
                val total = tasksToday.size + habitsToday.size
                val done = tasksDone + habitsDone
                LgWidgetHeader("Daily Progress", "Plan") { nav.tab("Plan") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(if (total == 0) 0f else done.toFloat() / total, 96, "today")
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text("$tasksDone of ${tasksToday.size} tasks done", color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text("$habitsDone of ${habitsToday.size} habits done", color = pal.muted, fontSize = 14.sp)
                        if (total == 0) {
                            Spacer(Modifier.height(6.dp))
                            LgEmptyLine("Nothing scheduled for today yet.", "Add a task") { nav.go(Route("taskEditor")) }
                        } else if (done == total) {
                            Spacer(Modifier.height(6.dp))
                            Text("Everything for today is complete. Well done.", color = pal.success, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            "Today's Tasks" -> {
                val tasks = data.tasks.filter { !it.archived && (isToday(it.due) || (it.due in 1 until startOfDay(nowMs()) && !it.done)) }
                    .sortedWith(compareBy({ it.done }, { it.due })).take(5)
                LgWidgetHeader("Today's Tasks", "Add") { nav.go(Route("taskEditor")) }
                if (tasks.isEmpty()) LgEmptyLine("No tasks due today.", "Add your first task") { nav.go(Route("taskEditor")) }
                tasks.forEach { task ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        CheckCircle(task.done) {
                            task.done = !task.done
                            task.completedAt = if (task.done) nowMs() else 0
                            store.save()
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f).clickable { nav.go(Route("taskDetail", task.id)) }.padding(vertical = 2.dp)) {
                            Text(task.title.ifBlank { "Untitled task" },
                                color = if (task.done) pal.muted else pal.text, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val overdue = !task.done && task.due in 1 until startOfDay(nowMs())
                            Text(
                                (if (overdue) "Overdue · " else "") + task.category +
                                    if (task.due != 0L) " · ${fmtDateShort(task.due)}" else "",
                                color = if (overdue) pal.error else pal.muted, fontSize = 12.sp
                            )
                        }
                        TagPill(task.priority, priorityColor(task.priority, pal))
                    }
                }
            }
            "Upcoming Events" -> {
                val events = data.events.filter { it.end >= nowMs() }.sortedBy { it.start }.take(3)
                LgWidgetHeader("Upcoming Events", "Calendar") { nav.tab("Plan") }
                if (events.isEmpty()) LgEmptyLine("No upcoming events.", "Plan your week") { nav.tab("Plan") }
                events.forEach { e ->
                    Row(Modifier.fillMaxWidth().clickable { nav.go(Route("eventDetail", e.id)) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(pal.accentSoft),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Event, null, tint = pal.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.title.ifBlank { "Untitled event" }, color = pal.text, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fmtDateTime(e.start) + if (e.location.isNotBlank()) " · ${e.location}" else "",
                                color = pal.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            "Habit Overview" -> {
                val habits = data.habits.filter { !it.archived && habitScheduledOn(it, nowMs()) }
                LgWidgetHeader("Habit Overview", "All habits") { nav.go(Route("habits")) }
                if (habits.isEmpty()) LgEmptyLine("No habits scheduled today.", "Create a habit") { nav.go(Route("habits")) }
                habits.take(5).forEach { h ->
                    val log = data.habitLogs.firstOrNull { it.habitId == h.id && it.dateKey == todayKey }
                    val done = log != null && log.state != "Skipped"
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        CheckCircle(done) {
                            if (done) data.habitLogs.removeAll { it.habitId == h.id && it.dateKey == todayKey }
                            else data.habitLogs.add(HabitLog(habitId = h.id, dateKey = todayKey, state = "Completed", value = h.target))
                            store.save()
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f).clickable { nav.go(Route("habitDetail", h.id)) }) {
                            Text("${h.icon}  ${h.name}", color = pal.text, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${habitStreak(h, data.habitLogs)} day streak · ${log?.state ?: "Not done yet"}",
                                color = pal.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
            "Active Goals" -> {
                val goals = data.goals.filter { !it.done }.sortedByDescending { it.created }.take(3)
                LgWidgetHeader("Active Goals", "All goals") { nav.go(Route("goals")) }
                if (goals.isEmpty()) LgEmptyLine("No active goals yet.", "Set a goal") { nav.go(Route("goals")) }
                goals.forEach { g ->
                    Column(Modifier.fillMaxWidth().clickable { nav.go(Route("goalDetail", g.id)) }.padding(vertical = 5.dp)) {
                        Row {
                            Text("${g.icon}  ${g.title.ifBlank { "Untitled goal" }}", color = pal.text, fontSize = 15.sp,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${(goalProgress(g, data) * 100).toInt()}%", color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(5.dp))
                        ProgressBar(goalProgress(g, data))
                    }
                }
            }
            "Focus Timer" -> {
                val mins = data.focusSessions.filter { isToday(it.startedAt) }.sumOf { it.actualSec } / 60
                val sessions = data.focusSessions.count { isToday(it.startedAt) && it.completed }
                LgWidgetHeader("Focus Timer", "Open") { nav.tab("Focus") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("$mins min focused today", color = pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("$sessions completed session${if (sessions == 1) "" else "s"}", color = pal.muted, fontSize = 13.sp)
                    }
                    PrimaryButton("Start") { nav.tab("Focus") }
                }
            }
            "Monthly Spending" -> {
                val totals = financeTotals(data.txns)
                val overall = data.budgets.firstOrNull { it.category == "Overall" }
                LgWidgetHeader("Monthly Spending", "Finance") { nav.go(Route("finance")) }
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Income", color = pal.muted, fontSize = 12.sp)
                        Text(fmtMoney(totals.income, data.settings.currency), color = pal.success, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Expenses", color = pal.muted, fontSize = 12.sp)
                        Text(fmtMoney(totals.expense, data.settings.currency), color = pal.error, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Savings", color = pal.muted, fontSize = 12.sp)
                        Text(fmtMoney(totals.savings, data.settings.currency),
                            color = if (totals.savings >= 0) pal.text else pal.error, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                if (overall != null && overall.limit > 0) {
                    Spacer(Modifier.height(12.dp))
                    LgBudgetProgress(store, overall, monthKey(nowMs()))
                } else {
                    Spacer(Modifier.height(8.dp))
                    LgEmptyLine("No overall budget set for this month.", "Set a budget") { nav.go(Route("budgets")) }
                }
            }
            "Quick Notes" -> {
                val notes = data.notes.filter { !it.archived }
                    .sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updated }).take(3)
                LgWidgetHeader("Quick Notes", "New note") { nav.go(Route("noteEditor")) }
                if (notes.isEmpty()) LgEmptyLine("No notes yet.", "Write a note") { nav.go(Route("noteEditor")) }
                notes.forEach { n ->
                    Column(Modifier.fillMaxWidth().clickable { nav.go(Route("noteEditor", n.id)) }.padding(vertical = 5.dp)) {
                        Text(n.title.ifBlank { "Untitled" }, color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (n.body.isNotBlank()) Text(n.body, color = pal.muted, fontSize = 13.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            "Weekly Overview" -> {
                val values = (6 downTo 0).map { back ->
                    val day = addDays(startOfDay(nowMs()), -back)
                    data.tasks.count { it.done && dateKey(it.completedAt) == dateKey(day) }.toFloat()
                }
                val labels = (6 downTo 0).map {
                    SimpleDateFormat("EEE", Locale.getDefault())
                        .format(addDays(startOfDay(nowMs()), -it)).take(1)
                }
                LgWidgetHeader("Weekly Overview", "Analytics") { nav.go(Route("analytics")) }
                Text("Tasks completed, last 7 days · ${values.sum().toInt()} total", color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                BarChart(values, labels)
            }
            "Project Progress" -> {
                val projects = data.projects.filter { !it.archived && it.status != "Completed" }
                    .sortedByDescending { it.created }.take(3)
                LgWidgetHeader("Project Progress", "Spaces") { nav.tab("Spaces") }
                if (projects.isEmpty()) LgEmptyLine("No active projects.", "Open Spaces") { nav.tab("Spaces") }
                projects.forEach { p ->
                    Column(Modifier.fillMaxWidth().clickable { nav.go(Route("projectDetail", p.id)) }.padding(vertical = 5.dp)) {
                        Row {
                            Text(p.title.ifBlank { "Untitled project" }, color = pal.text, fontSize = 15.sp,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${(projectProgress(p, data) * 100).toInt()}%", color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(5.dp))
                        ProgressBar(projectProgress(p, data))
                        if (p.deadline != 0L) Text("Due ${fmtDateShort(p.deadline)} · ${p.status}", color = pal.muted, fontSize = 12.sp)
                    }
                }
            }
            "Important Reminders" -> {
                val reminders = data.reminders.filter { !it.done }.sortedBy { it.at }.take(3)
                val overdue = data.tasks.filter { !it.done && !it.archived && it.due in 1 until startOfDay(nowMs()) }
                    .sortedBy { it.due }.take(3)
                LgWidgetHeader("Important Reminders", "All") { nav.go(Route("notifications")) }
                if (reminders.isEmpty() && overdue.isEmpty())
                    LgEmptyLine("Nothing urgent. You're all caught up.", "Create a reminder") { nav.go(Route("notifications")) }
                overdue.forEach { t ->
                    Row(Modifier.fillMaxWidth().clickable { nav.go(Route("taskDetail", t.id)) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = pal.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title.ifBlank { "Untitled task" }, color = pal.text, fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Overdue since ${fmtDateShort(t.due)}", color = pal.error, fontSize = 12.sp)
                        }
                    }
                }
                reminders.forEach { r ->
                    Row(Modifier.fillMaxWidth().clickable { nav.go(Route("notifications")) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Alarm, null, tint = pal.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title.ifBlank { "Reminder" }, color = pal.text, fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fmtDateTime(r.at), color = if (r.at < nowMs()) pal.error else pal.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
            "Personal Statistics" -> {
                LgWidgetHeader("Personal Statistics", "Analytics") { nav.go(Route("analytics")) }
                val stats = listOf(
                    "Tasks done" to data.tasks.count { it.done }.toString(),
                    "Active goals" to data.goals.count { !it.done }.toString(),
                    "Habits" to data.habits.count { !it.archived }.toString(),
                    "Focus hours" to String.format(Locale.getDefault(), "%.1f", data.focusSessions.sumOf { it.actualSec } / 3600.0),
                    "Notes" to data.notes.count { !it.archived }.toString(),
                    "Journal entries" to data.journal.size.toString()
                )
                stats.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        row.forEach { (label, value) ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(value, color = pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(label, color = pal.muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            "Recent Memories" -> {
                val memories = data.journal.filter { it.isMemory }.sortedByDescending { it.date }.take(3)
                LgWidgetHeader("Recent Memories", "Journal") { nav.go(Route("journal")) }
                if (memories.isEmpty()) LgEmptyLine("No memories saved yet.", "Open journal") { nav.go(Route("journal")) }
                memories.forEach { m ->
                    Column(Modifier.fillMaxWidth().clickable { nav.go(Route("journal")) }.padding(vertical = 5.dp)) {
                        Text(m.title.ifBlank { "Memory" }, color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(fmtDate(m.date) + if (m.place.isNotBlank()) " · ${m.place}" else "",
                            color = pal.muted, fontSize = 12.sp)
                        if (m.body.isNotBlank()) Text(m.body, color = pal.muted, fontSize = 13.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            "Daily Reflection" -> {
                val entry = data.journal.filter { isToday(it.date) }.maxByOrNull { it.date }
                LgWidgetHeader("Daily Reflection", "Journal") { nav.go(Route("journal")) }
                if (entry == null) {
                    LgEmptyLine("Take a minute to reflect on today — what are you grateful for?",
                        "Write today's reflection") { nav.go(Route("journal")) }
                } else {
                    if (entry.gratitude.isNotBlank()) {
                        Text("Grateful for", color = pal.muted, fontSize = 12.sp)
                        Text(entry.gratitude, color = pal.text, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (entry.body.isNotBlank())
                        Text(entry.body, color = pal.muted, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (entry.gratitude.isBlank() && entry.body.isBlank())
                        LgEmptyLine("Today's entry is still empty.", "Continue writing") { nav.go(Route("journal")) }
                }
            }
            else -> {
                LgWidgetHeader(widget)
                Text("This widget is not available in this version.", color = pal.muted, fontSize = 14.sp)
            }
        }
    }
}

// ---------- Dashboard customize ----------

@Composable
fun DashboardCustomizeScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val settings = store.data.settings

    fun applyPreset(name: String) {
        val visible = when (name) {
            "Minimal" -> listOf("Daily Progress", "Today's Tasks", "Habit Overview", "Focus Timer")
            "Productivity" -> listOf("Today's Tasks", "Focus Timer", "Active Goals", "Project Progress",
                "Weekly Overview", "Habit Overview", "Upcoming Events", "Important Reminders", "Daily Progress")
            "Finance" -> listOf("Monthly Spending", "Daily Progress", "Today's Tasks",
                "Important Reminders", "Personal Statistics", "Weekly Overview")
            else -> defaultWidgets()
        }
        val rest = defaultWidgets().filter { it !in visible }
        settings.widgets = (visible + rest).toMutableList()
        settings.hiddenWidgets = rest.toMutableList()
        store.save()
        nav.toast("$name layout applied")
    }

    LgPage {
        item { BackHeader("Customize Dashboard", nav.back) }
        item {
            Text("Reorder widgets, hide the ones you don't need, and mark wide widgets. Changes save instantly.",
                color = pal.muted, fontSize = 14.sp)
        }
        item {
            SectionHeader("Presets")
            ChipRow(listOf("Default", "Minimal", "Productivity", "Finance"), "") { applyPreset(it) }
            Spacer(Modifier.height(10.dp))
            GhostButton("Restore default layout", Modifier.fillMaxWidth()) { applyPreset("Default") }
        }
        items(settings.widgets.toList()) { widget ->
            val index = settings.widgets.indexOf(widget)
            val hidden = widget in settings.hiddenWidgets
            val wide = widget in settings.wideWidgets
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(widget, color = if (hidden) pal.muted else pal.text,
                            fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(listOfNotNull(
                            if (hidden) "Hidden" else "Visible",
                            if (wide) "Wide" else null
                        ).joinToString(" · "), color = pal.muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = {
                        if (index > 0) {
                            val tmp = settings.widgets[index - 1]
                            settings.widgets[index - 1] = widget
                            settings.widgets[index] = tmp
                            store.save()
                        }
                    }, enabled = index > 0) {
                        Icon(Icons.Filled.ArrowUpward, "Move up", tint = if (index > 0) pal.text else pal.border)
                    }
                    IconButton(onClick = {
                        if (index < settings.widgets.lastIndex) {
                            val tmp = settings.widgets[index + 1]
                            settings.widgets[index + 1] = widget
                            settings.widgets[index] = tmp
                            store.save()
                        }
                    }, enabled = index < settings.widgets.lastIndex) {
                        Icon(Icons.Filled.ArrowDownward, "Move down",
                            tint = if (index < settings.widgets.lastIndex) pal.text else pal.border)
                    }
                    IconButton(onClick = {
                        if (hidden) settings.hiddenWidgets.remove(widget) else settings.hiddenWidgets.add(widget)
                        store.save()
                    }) {
                        Icon(if (hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            if (hidden) "Show widget" else "Hide widget", tint = pal.accent)
                    }
                }
                ToggleRow("Wide widget", "Span the full dashboard width", wide) { on ->
                    if (on) { if (widget !in settings.wideWidgets) settings.wideWidgets.add(widget) }
                    else settings.wideWidgets.remove(widget)
                    store.save()
                }
            }
        }
    }
}

// ---------- Finance ----------

private val lgExpenseCats = listOf("Food", "Transport", "Shopping", "Bills", "Health", "Education", "Entertainment", "Home", "Other")
private val lgIncomeCats = listOf("Salary", "Business", "Freelance", "Interest", "Gift", "Other")
private val lgMethods = listOf("Cash", "Card", "UPI", "Bank Transfer", "Other")

@Composable
fun FinanceScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val data = store.data
    var monthOffset by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("All") }
    var series by remember { mutableStateOf("Expense") }
    var editing by remember { mutableStateOf<Txn?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val (month, monthLabel) = lgMonthLabel(monthOffset)
    val totals = financeTotals(data.txns, month)
    val monthTxns = data.txns.filter { monthKey(it.date) == month }
        .filter { typeFilter == "All" || it.type == typeFilter }
        .filter {
            query.isBlank() || it.title.contains(query, true) ||
                it.category.contains(query, true) || it.notes.contains(query, true)
        }
        .sortedByDescending { it.date }
    val grouped = monthTxns.groupBy { dateKey(it.date) }
    val recurring = data.txns.filter { it.recurring != "None" }.sortedByDescending { it.date }

    Box(Modifier.fillMaxSize()) {
        LgPage {
            item { BackHeader("Finance", nav.back) }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthOffset-- }) {
                        Icon(Icons.Filled.ChevronLeft, "Previous month", tint = pal.text)
                    }
                    Text(monthLabel, color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    if (monthOffset != 0) Text("Today", color = pal.accent, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { monthOffset = 0 }.padding(6.dp))
                    IconButton(onClick = { monthOffset++ }) {
                        Icon(Icons.Filled.ChevronRight, "Next month", tint = pal.text)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        Triple("Income", totals.income, pal.success),
                        Triple("Expenses", totals.expense, pal.error),
                        Triple("Savings", totals.savings, if (totals.savings >= 0) pal.accent else pal.error)
                    ).forEach { (label, amount, color) ->
                        GlassCard(Modifier.weight(1f)) {
                            Text(label, color = pal.muted, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(fmtMoney(amount, data.settings.currency), color = color,
                                fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    LgWidgetHeader("Budgets", "Manage") { nav.go(Route("budgets")) }
                    if (data.budgets.isEmpty())
                        LgEmptyLine("No budgets yet. Set a monthly limit to stay on track.", "Create a budget") {
                            nav.go(Route("budgets"))
                        }
                    data.budgets.sortedBy { if (it.category == "Overall") "" else it.category }.forEach { b ->
                        LgBudgetProgress(store, b, month)
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    LgWidgetHeader("Spending by category", "Analytics") { nav.go(Route("financeAnalytics")) }
                    LgCategoryBars(store, month)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    LgWidgetHeader("Last 6 months", "Analytics") { nav.go(Route("financeAnalytics")) }
                    ChipRow(listOf("Income", "Expense"), series) { series = it }
                    Spacer(Modifier.height(10.dp))
                    val values = (-5..0).map { off ->
                        val t = financeTotals(data.txns, lgMonthLabel(off).first)
                        (if (series == "Income") t.income else t.expense).toFloat()
                    }
                    BarChart(values, (-5..0).map { lgMonthShort(it) },
                        color = if (series == "Income") pal.success else pal.error)
                    Spacer(Modifier.height(8.dp))
                    Text("Savings trend", color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    (-5..0).reversed().forEach { off ->
                        val t = financeTotals(data.txns, lgMonthLabel(off).first)
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(lgMonthLabel(off).second, color = pal.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(fmtMoney(t.savings, data.settings.currency),
                                color = if (t.savings >= 0) pal.success else pal.error, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            if (recurring.isNotEmpty()) item {
                GlassCard(Modifier.fillMaxWidth()) {
                    LgWidgetHeader("Recurring")
                    recurring.forEach { t ->
                        Row(Modifier.fillMaxWidth().clickable { editing = t; showEditor = true }.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Repeat, null, tint = pal.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title.ifBlank { t.category }, color = pal.text, fontSize = 14.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${t.recurring} · next ${fmtDateShort(nextRecurrence(t.date, t.recurring).takeIf { it > 0 } ?: t.date)}",
                                    color = pal.muted, fontSize = 12.sp)
                            }
                            Text(fmtMoney(t.amount, data.settings.currency), color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            item {
                SectionHeader("Transactions")
                SearchField(query, { query = it }, "Search transactions")
                Spacer(Modifier.height(10.dp))
                ChipRow(listOf("All", "Income", "Expense", "Transfer"), typeFilter) { typeFilter = it }
            }
            if (monthTxns.isEmpty()) item {
                EmptyState(Icons.Filled.AccountBalanceWallet, "No transactions",
                    if (query.isNotBlank() || typeFilter != "All") "Nothing matches this search or filter."
                    else "Add your first income or expense for $monthLabel.",
                    "Add transaction") { editing = null; showEditor = true }
            }
            grouped.forEach { (day, txns) ->
                item {
                    Text(fmtDate(txns.first().date), color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                items(txns) { t ->
                    GlassCard(Modifier.fillMaxWidth(), onClick = { editing = t; showEditor = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(
                                when (t.type) {
                                    "Income" -> pal.success.copy(alpha = 0.16f)
                                    "Transfer" -> pal.accentSoft
                                    else -> pal.error.copy(alpha = 0.14f)
                                }), contentAlignment = Alignment.Center) {
                                Icon(when (t.type) {
                                    "Income" -> Icons.Filled.ArrowDownward
                                    "Transfer" -> Icons.Filled.SwapHoriz
                                    else -> Icons.Filled.ArrowUpward
                                }, null, tint = when (t.type) {
                                    "Income" -> pal.success; "Transfer" -> pal.accent; else -> pal.error
                                }, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title.ifBlank { t.category }, color = pal.text, fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${t.category} · ${t.method} · ${t.account}" +
                                    if (t.type == "Transfer" && t.toAccount.isNotBlank()) " → ${t.toAccount}" else "",
                                    color = pal.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                (if (t.type == "Expense") "-" else if (t.type == "Income") "+" else "") +
                                    fmtMoney(t.amount, data.settings.currency),
                                color = when (t.type) { "Income" -> pal.success; "Expense" -> pal.error; else -> pal.text },
                                fontSize = 15.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GhostButton("Budgets", Modifier.weight(1f)) { nav.go(Route("budgets")) }
                    GhostButton("Analytics", Modifier.weight(1f)) { nav.go(Route("financeAnalytics")) }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 88.dp)) {
            AddFab("Add") { editing = null; showEditor = true }
        }
    }
    if (showEditor) TxnEditorSheet(store, nav, editing) { showEditor = false; editing = null }
}

@Composable
fun TxnEditorSheet(store: Store, nav: Nav, existing: Txn?, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val context = LocalContext.current
    var type by remember { mutableStateOf(existing?.type ?: "Expense") }
    var amount by remember { mutableStateOf(existing?.amount?.takeIf { it > 0 }?.let {
        if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var date by remember { mutableLongStateOf(existing?.date ?: nowMs()) }
    val baseCats = if (type == "Income") lgIncomeCats else lgExpenseCats
    var category by remember {
        mutableStateOf(existing?.category?.takeIf { it in lgExpenseCats || it in lgIncomeCats } ?: "Food")
    }
    var customCategory by remember {
        mutableStateOf(existing?.category?.takeIf { it !in lgExpenseCats && it !in lgIncomeCats } ?: "")
    }
    var useCustom by remember { mutableStateOf(customCategory.isNotBlank()) }
    var method by remember { mutableStateOf(existing?.method ?: "Cash") }
    var account by remember { mutableStateOf(existing?.account ?: "Main") }
    var toAccount by remember { mutableStateOf(existing?.toAccount ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var recurring by remember { mutableStateOf(existing?.recurring ?: "None") }
    var reminderDays by remember { mutableStateOf(existing?.reminderDays?.takeIf { it > 0 }?.toString() ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    EditorSheet(if (existing == null) "Add transaction" else "Edit transaction", onDismiss) {
        ChipRow(listOf("Expense", "Income", "Transfer"), type) {
            type = it
            if (!useCustom) category = if (it == "Income") "Salary" else "Food"
        }
        Field("Amount (${store.data.settings.currency})", amount, { amount = it }, numeric = true)
        Field("Title", title, { title = it })
        DateField("Date", date, { if (it != 0L) date = it }, allowClear = false)
        Text("Category", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        ChipRow(baseCats + "Custom", if (useCustom) "Custom" else category) {
            if (it == "Custom") useCustom = true else { useCustom = false; category = it }
        }
        if (useCustom) Field("Custom category", customCategory, { customCategory = it })
        Text("Payment method", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        ChipRow(lgMethods, method) { method = it }
        Field("Account", account, { account = it })
        if (type == "Transfer") Field("To account", toAccount, { toAccount = it })
        Field("Notes", notes, { notes = it }, singleLine = false, minLines = 2)
        Text("Recurring", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        ChipRow(listOf("None", "Daily", "Weekly", "Monthly", "Yearly"), recurring) { recurring = it }
        if (recurring != "None")
            Field("Remind me (days before, optional)", reminderDays,
                { reminderDays = it.filter { c -> c.isDigit() } }, numeric = true)
        PrimaryButton(if (existing == null) "Add transaction" else "Save changes", Modifier.fillMaxWidth()) {
            val amt = amount.trim().toDoubleOrNull()
            val cat = if (useCustom) customCategory.trim() else category
            when {
                amt == null || amt <= 0 -> nav.toast("Enter an amount greater than zero")
                title.isBlank() -> nav.toast("Give this transaction a title")
                cat.isBlank() -> nav.toast("Enter a category")
                account.isBlank() -> nav.toast("Enter an account name")
                type == "Transfer" && toAccount.isBlank() -> nav.toast("Enter the destination account")
                type == "Transfer" && toAccount.trim().equals(account.trim(), true) ->
                    nav.toast("Source and destination accounts must differ")
                else -> {
                    val txn = existing ?: Txn().also { store.data.txns.add(it) }
                    txn.type = type; txn.amount = amt; txn.title = title.trim(); txn.date = date
                    txn.category = cat; txn.method = method; txn.account = account.trim()
                    txn.toAccount = if (type == "Transfer") toAccount.trim() else ""
                    txn.notes = notes.trim(); txn.recurring = recurring
                    txn.reminderDays = if (recurring == "None") 0 else reminderDays.toIntOrNull() ?: 0
                    if (recurring != "None" && txn.reminderDays > 0) {
                        val base = if (date > nowMs()) date else nextRecurrence(date, recurring)
                        var at = (if (base > 0) base else nowMs() + 86400000L) - txn.reminderDays * 86400000L
                        if (at <= nowMs()) at = nowMs() + 3600000L
                        val rem = store.data.reminders.firstOrNull {
                            it.linkedType == "Transaction" && it.linkedId == txn.id
                        } ?: ReminderItem(linkedType = "Transaction", linkedId = txn.id)
                            .also { store.data.reminders.add(it) }
                        rem.title = "Upcoming: ${txn.title}"
                        rem.body = "${fmtMoney(amt, store.data.settings.currency)} · $cat · due ${fmtDate(base)}"
                        rem.at = at; rem.done = false; rem.repeat = recurring
                        store.save()
                        Notify.schedule(context, "rem-${rem.id}", rem.title, rem.body, at, "reminder", rem.id)
                    } else store.save()
                    nav.toast(if (existing == null) "Transaction added" else "Transaction saved")
                    onDismiss()
                }
            }
        }
        if (existing != null) GhostButton("Delete transaction", Modifier.fillMaxWidth()) { confirmDelete = true }
    }
    if (confirmDelete && existing != null) ConfirmDialog(
        "Delete transaction?", "\"${existing.title}\" will be permanently deleted.",
        onDismiss = { confirmDelete = false }
    ) {
        store.data.reminders.filter { it.linkedType == "Transaction" && it.linkedId == existing.id }
            .forEach { Notify.cancel(context, "rem-${it.id}") }
        store.data.reminders.removeAll { it.linkedType == "Transaction" && it.linkedId == existing.id }
        store.data.txns.removeAll { it.id == existing.id }
        store.save()
        confirmDelete = false
        nav.toast("Transaction deleted")
        onDismiss()
    }
}

@Composable
fun BudgetsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    var editing by remember { mutableStateOf<Budget?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Budget?>(null) }
    val month = monthKey(nowMs())

    Box(Modifier.fillMaxSize()) {
        LgPage {
            item { BackHeader("Budgets", nav.back) }
            item {
                Text("Monthly limits for ${lgMonthLabel(0).second}. Progress uses this month's expenses.",
                    color = pal.muted, fontSize = 14.sp)
            }
            if (store.data.budgets.isEmpty()) item {
                EmptyState(Icons.Filled.AccountBalanceWallet, "No budgets yet",
                    "Set an overall limit or a limit per category.", "Create a budget") {
                    editing = null; showEditor = true
                }
            }
            items(store.data.budgets.sortedBy { if (it.category == "Overall") "" else it.category }) { b ->
                GlassCard(Modifier.fillMaxWidth(), onClick = { editing = b; showEditor = true }) {
                    LgBudgetProgress(store, b, month)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tap to edit", color = pal.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        DeleteIconButton { deleting = b }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 88.dp)) {
            AddFab("Budget") { editing = null; showEditor = true }
        }
    }
    if (showEditor) {
        var category by remember {
            mutableStateOf(editing?.category?.takeIf { it == "Overall" || it in lgExpenseCats } ?: "Overall")
        }
        var custom by remember {
            mutableStateOf(editing?.category?.takeIf { it != "Overall" && it !in lgExpenseCats } ?: "")
        }
        var useCustom by remember { mutableStateOf(custom.isNotBlank()) }
        var limit by remember { mutableStateOf(editing?.limit?.takeIf { it > 0 }?.let {
            if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
        EditorSheet(if (editing == null) "New budget" else "Edit budget", { showEditor = false }) {
            Text("Category", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            ChipRow(listOf("Overall") + lgExpenseCats + "Custom", if (useCustom) "Custom" else category) {
                if (it == "Custom") useCustom = true else { useCustom = false; category = it }
            }
            if (useCustom) Field("Custom category", custom, { custom = it })
            Field("Monthly limit (${store.data.settings.currency})", limit, { limit = it }, numeric = true)
            PrimaryButton("Save budget", Modifier.fillMaxWidth()) {
                val cat = if (useCustom) custom.trim() else category
                val lim = limit.trim().toDoubleOrNull()
                when {
                    cat.isBlank() -> nav.toast("Enter a category")
                    lim == null || lim <= 0 -> nav.toast("Enter a limit greater than zero")
                    store.data.budgets.any { it.category.equals(cat, true) && it.id != editing?.id } ->
                        nav.toast("A budget for $cat already exists")
                    else -> {
                        val b = editing ?: Budget().also { store.data.budgets.add(it) }
                        b.category = cat; b.limit = lim
                        store.save()
                        nav.toast("Budget saved")
                        showEditor = false
                    }
                }
            }
        }
    }
    deleting?.let { b ->
        ConfirmDialog("Delete budget?", "The ${b.category} budget will be removed.",
            onDismiss = { deleting = null }) {
            store.data.budgets.removeAll { it.id == b.id }
            store.save()
            deleting = null
            nav.toast("Budget deleted")
        }
    }
}

@Composable
fun FinanceAnalyticsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val data = store.data
    var series by remember { mutableStateOf("Expense") }
    val weekValues = (6 downTo 0).map { back ->
        val day = dateKey(addDays(startOfDay(nowMs()), -back))
        data.txns.filter { it.type == "Expense" && dateKey(it.date) == day }.sumOf { it.amount }.toFloat()
    }
    val weekLabels = (6 downTo 0).map {
        SimpleDateFormat("EEE", Locale.getDefault()).format(addDays(startOfDay(nowMs()), -it)).take(1)
    }
    LgPage {
        item { BackHeader("Finance Analytics", nav.back) }
        if (data.txns.isEmpty()) item {
            EmptyState(Icons.Filled.BarChart, "No finance data yet",
                "Add transactions and your spending patterns will appear here.", "Open Finance") {
                nav.go(Route("finance"))
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Weekly spending")
                Text("Expenses, last 7 days · ${fmtMoney(weekValues.sum().toDouble(), data.settings.currency)} total",
                    color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                BarChart(weekValues, weekLabels, color = pal.error)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Monthly income vs expense")
                ChipRow(listOf("Income", "Expense"), series) { series = it }
                Spacer(Modifier.height(10.dp))
                val values = (-5..0).map { off ->
                    val t = financeTotals(data.txns, lgMonthLabel(off).first)
                    (if (series == "Income") t.income else t.expense).toFloat()
                }
                BarChart(values, (-5..0).map { lgMonthShort(it) },
                    color = if (series == "Income") pal.success else pal.error)
                Spacer(Modifier.height(10.dp))
                (-5..0).reversed().forEach { off ->
                    val t = financeTotals(data.txns, lgMonthLabel(off).first)
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(lgMonthShort(off), color = pal.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("+${fmtMoney(t.income, data.settings.currency)}", color = pal.success, fontSize = 13.sp)
                        Spacer(Modifier.width(12.dp))
                        Text("-${fmtMoney(t.expense, data.settings.currency)}", color = pal.error, fontSize = 13.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(fmtMoney(t.savings, data.settings.currency),
                            color = if (t.savings >= 0) pal.text else pal.error,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Category breakdown · ${lgMonthLabel(0).second}")
                LgCategoryBars(store, monthKey(nowMs()))
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Savings trend")
                val savings = (-5..0).map { financeTotals(data.txns, lgMonthLabel(it).first).savings }
                BarChart(savings.map { maxOf(it, 0.0).toFloat() }, (-5..0).map { lgMonthShort(it) }, color = pal.success)
                Spacer(Modifier.height(8.dp))
                Text("Six-month savings: ${fmtMoney(savings.sum(), data.settings.currency)}",
                    color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                val best = savings.indices.maxByOrNull { savings[it] }
                if (best != null && savings[best] > 0)
                    Text("Best month: ${lgMonthLabel(best - 5).second} (${fmtMoney(savings[best], data.settings.currency)})",
                        color = pal.muted, fontSize = 13.sp)
            }
        }
    }
}

// ---------- Analytics ----------

@Composable
fun AnalyticsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val data = store.data
    var period by remember { mutableStateOf("Weekly") }
    val days = when (period) { "Monthly" -> 30; "Yearly" -> 365; else -> 7 }
    val since = addDays(startOfDay(nowMs()), -(days - 1))

    fun buckets(values: List<Pair<Long, Float>>): Pair<List<Float>, List<String>> = when (period) {
        "Monthly" -> {
            val v = (4 downTo 0).map { back ->
                val start = addDays(startOfDay(nowMs()), -(back * 7 + 6))
                val end = addDays(start, 7)
                values.filter { it.first in start until end }.sumOf { it.second.toDouble() }.toFloat()
            }
            v to listOf("4w ago", "3w", "2w", "1w", "Now")
        }
        "Yearly" -> {
            val v = (-11..0).map { off ->
                val key = lgMonthLabel(off).first
                values.filter { monthKey(it.first) == key }.sumOf { it.second.toDouble() }.toFloat()
            }
            v to (-11..0).map { lgMonthShort(it).take(1) }
        }
        else -> {
            val v = (6 downTo 0).map { back ->
                val key = dateKey(addDays(startOfDay(nowMs()), -back))
                values.filter { dateKey(it.first) == key }.sumOf { it.second.toDouble() }.toFloat()
            }
            v to (6 downTo 0).map {
                SimpleDateFormat("EEE", Locale.getDefault()).format(addDays(startOfDay(nowMs()), -it)).take(1)
            }
        }
    }

    val taskPoints = data.tasks.filter { it.done && it.completedAt >= since }
        .map { it.completedAt to 1f }
    val focusPoints = data.focusSessions.filter { it.startedAt >= since }
        .map { it.startedAt to it.actualSec / 3600f }
    val (taskValues, taskLabels) = buckets(taskPoints)
    val (focusValues, _) = buckets(focusPoints)
    val habits = data.habits.filter { !it.archived }
    val consistency = if (habits.isEmpty()) 0f
        else habits.map { habitConsistency(it, data.habitLogs, days.coerceAtMost(90)) }.average().toFloat()
    val spending = data.txns.filter { it.type == "Expense" && it.date >= since }.sumOf { it.amount }
    val income = data.txns.filter { it.type == "Income" && it.date >= since }.sumOf { it.amount }
    val projects = data.projects.filter { !it.archived }
    val projectAvg = if (projects.isEmpty()) 0f
        else projects.map { projectProgress(it, data) }.average().toFloat()
    val hasData = data.tasks.isNotEmpty() || data.habits.isNotEmpty() || data.focusSessions.isNotEmpty() ||
        data.txns.isNotEmpty() || data.goals.isNotEmpty() || data.projects.isNotEmpty()

    // heatmap: activity per day, last 84 days (tasks completed + habit logs + focus sessions)
    val activity = (83 downTo 0).map { back ->
        val key = dateKey(addDays(startOfDay(nowMs()), -back))
        data.tasks.count { it.done && dateKey(it.completedAt) == key } +
            data.habitLogs.count { it.dateKey == key && it.state != "Skipped" } +
            data.focusSessions.count { it.completed && dateKey(it.startedAt) == key }
    }
    val maxActivity = activity.maxOrNull()?.coerceAtLeast(1) ?: 1

    LgPage {
        item { BackHeader("Analytics", nav.back) }
        item { ChipRow(listOf("Weekly", "Monthly", "Yearly"), period) { period = it } }
        if (!hasData) item {
            EmptyState(Icons.Filled.Insights, "Nothing to analyse yet",
                "Complete a task, habit or focus session and your patterns will show up here.",
                "Go to Plan") { nav.tab("Plan") }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Tasks completed")
                Text("${taskPoints.size} in this period", color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                BarChart(taskValues, taskLabels)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    Text("Goals achieved", color = pal.muted, fontSize = 12.sp)
                    Text(data.goals.count { it.done }.toString(), color = pal.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("${data.goals.count { !it.done }} active", color = pal.muted, fontSize = 12.sp)
                }
                GlassCard(Modifier.weight(1f)) {
                    Text("Habit consistency", color = pal.muted, fontSize = 12.sp)
                    Text("${(consistency * 100).toInt()}%", color = pal.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("across ${habits.size} habit${if (habits.size == 1) "" else "s"}", color = pal.muted, fontSize = 12.sp)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Focus hours")
                Text(String.format(Locale.getDefault(), "%.1f hours in this period", focusPoints.sumOf { it.second.toDouble() }),
                    color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                BarChart(focusValues, taskLabels, color = pal.success)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    Text("Spending", color = pal.muted, fontSize = 12.sp)
                    Text(fmtMoney(spending, data.settings.currency), color = pal.error, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Income ${fmtMoney(income, data.settings.currency)}", color = pal.muted, fontSize = 12.sp)
                }
                GlassCard(Modifier.weight(1f)) {
                    Text("Project completion", color = pal.muted, fontSize = 12.sp)
                    Text("${(projectAvg * 100).toInt()}%", color = pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${projects.count { it.status == "Completed" }} of ${projects.size} completed",
                        color = pal.muted, fontSize = 12.sp)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Activity · last 12 weeks")
                Text("Tasks completed, habits and focus sessions per day", color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (0 until 12).forEach { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            (0 until 7).forEach { day ->
                                val v = activity[week * 7 + day]
                                Box(
                                    Modifier.size(18.dp).clip(RoundedCornerShape(5.dp))
                                        .background(
                                            if (v == 0) pal.border
                                            else pal.accent.copy(alpha = 0.3f + 0.7f * v / maxActivity)
                                        )
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Less", color = pal.muted, fontSize = 11.sp)
                    Spacer(Modifier.width(6.dp))
                    listOf(0.15f, 0.4f, 0.65f, 1f).forEach { a ->
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(pal.accent.copy(alpha = a)))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text("More · ${activity.sum()} activities", color = pal.muted, fontSize = 11.sp)
                }
            }
        }
        item {
            GhostButton("Finance analytics", Modifier.fillMaxWidth()) { nav.go(Route("financeAnalytics")) }
        }
    }
}

// ---------- Search ----------

@Composable
fun SearchScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    var query by remember { mutableStateOf("") }
    val hits = remember(query, store.version) { searchAll(store.data, query) }
    val grouped = hits.groupBy { it.kind }

    fun saveRecent(q: String) {
        val trimmed = q.trim()
        if (trimmed.isBlank()) return
        store.data.settings.recentSearches.removeAll { it.equals(trimmed, true) }
        store.data.settings.recentSearches.add(0, trimmed)
        while (store.data.settings.recentSearches.size > 10)
            store.data.settings.recentSearches.removeAt(store.data.settings.recentSearches.lastIndex)
        store.save()
    }

    fun open(hit: SearchHit) {
        saveRecent(query)
        when (hit.kind) {
            "Task" -> nav.go(Route("taskDetail", hit.id))
            "Project" -> nav.go(Route("projectDetail", hit.id))
            "Goal" -> nav.go(Route("goalDetail", hit.id))
            "Note" -> nav.go(Route("noteEditor", hit.id))
            "Event" -> nav.go(Route("eventDetail", hit.id))
            "Habit" -> nav.go(Route("habitDetail", hit.id))
            "Journal", "Memory" -> nav.go(Route("journal"))
            "Transaction" -> nav.go(Route("finance"))
            "Reminder" -> nav.go(Route("notifications"))
            else -> nav.toast(hit.title)
        }
    }

    LgPage {
        item { BackHeader("Search", nav.back) }
        item {
            SearchField(query, { query = it }, "Search tasks, notes, goals…")
            if (query.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Save this search", color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { saveRecent(query); nav.toast("Search saved") }.padding(4.dp))
            }
        }
        if (query.isBlank()) {
            if (store.data.settings.recentSearches.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent searches", color = pal.text, fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("Clear", color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                store.data.settings.recentSearches.clear(); store.save()
                            }.padding(4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    // chips wrap in rows of three for reliability
                    store.data.settings.recentSearches.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 8.dp)) {
                            row.forEach { recent ->
                                Box(Modifier.clip(RoundedCornerShape(50)).background(pal.card)
                                    .border(1.dp, pal.border, RoundedCornerShape(50))
                                    .clickable { query = recent }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.History, null, tint = pal.muted, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(recent, color = pal.text, fontSize = 13.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                EmptyState(Icons.Filled.Search, "Search everything",
                    "Tasks, projects, goals, notes, events, habits, journal, transactions and reminders — all on this device.")
            }
        } else if (hits.isEmpty()) {
            item {
                EmptyState(Icons.Filled.SearchOff, "No results for \"$query\"",
                    "Try a different word, or check the spelling.")
            }
        } else {
            item {
                Text("${hits.size} result${if (hits.size == 1) "" else "s"}", color = pal.muted, fontSize = 13.sp)
            }
            grouped.forEach { (kind, kindHits) ->
                item { SectionHeader(kind) }
                items(kindHits) { hit ->
                    GlassCard(Modifier.fillMaxWidth(), onClick = { open(hit) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(pal.accentSoft),
                                contentAlignment = Alignment.Center) {
                                Icon(when (kind) {
                                    "Task" -> Icons.Filled.CheckCircle
                                    "Project" -> Icons.Filled.Folder
                                    "Goal" -> Icons.Filled.Flag
                                    "Note" -> Icons.Filled.StickyNote2
                                    "Event" -> Icons.Filled.Event
                                    "Habit" -> Icons.Filled.Repeat
                                    "Transaction" -> Icons.Filled.AccountBalanceWallet
                                    "Reminder" -> Icons.Filled.Alarm
                                    else -> Icons.Filled.AutoStories
                                }, null, tint = pal.accent, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(hit.title, color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (hit.subtitle.isNotBlank())
                                    Text(hit.subtitle, color = pal.muted, fontSize = 12.sp, maxLines = 1)
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = pal.muted, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------- Notifications / reminders ----------

@Composable
fun NotificationsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val context = LocalContext.current
    var permTick by remember { mutableIntStateOf(0) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permTick++
        nav.toast(if (granted) "Notifications allowed" else "Notifications not allowed — reminders will stay in the app")
    }
    val needsPermission = Build.VERSION.SDK_INT >= 33
    val hasPermission = !needsPermission || ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
    @Suppress("UNUSED_EXPRESSION") permTick

    var editing by remember { mutableStateOf<ReminderItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val upcoming = store.data.reminders.filter { !it.done }.sortedBy { it.at }
    val done = store.data.reminders.filter { it.done }.sortedByDescending { it.at }

    Box(Modifier.fillMaxSize()) {
        LgPage {
            item { BackHeader("Notifications", nav.back) }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (hasPermission) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                            null, tint = if (hasPermission) pal.success else pal.warning, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(when {
                                !needsPermission -> "Notifications are on for this Android version"
                                hasPermission -> "Notification permission granted"
                                else -> "Notification permission not granted"
                            }, color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(if (store.data.settings.notifEnabled) "Reminders are enabled in LifeGrid"
                                else "Reminders are turned off in settings",
                                color = pal.muted, fontSize = 12.sp)
                        }
                    }
                    if (needsPermission && !hasPermission) {
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton("Allow notifications", Modifier.fillMaxWidth()) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val s = store.data.settings
                    Text(
                        if (s.quietEnabled) "Quiet hours: ${s.quietStart} – ${s.quietEnd}"
                        else "Quiet hours are off",
                        color = pal.muted, fontSize = 13.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Notification settings", color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { nav.go(Route("notificationSettings")) }.padding(vertical = 4.dp))
                }
            }
            item { SectionHeader("Upcoming reminders") }
            if (upcoming.isEmpty()) item {
                EmptyState(Icons.Filled.Alarm, "No upcoming reminders",
                    "Create one and LifeGrid will nudge you at the right time.", "New reminder") {
                    editing = null; showEditor = true
                }
            }
            items(upcoming) { r ->
                GlassCard(Modifier.fillMaxWidth(), onClick = { editing = r; showEditor = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Alarm, null,
                            tint = if (r.at < nowMs()) pal.error else pal.accent, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title.ifBlank { "Reminder" }, color = pal.text, fontSize = 15.sp,
                                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fmtDateTime(r.at) + if (r.repeat != "None") " · repeats ${r.repeat.lowercase()}" else "",
                                color = if (r.at < nowMs()) pal.error else pal.muted, fontSize = 12.sp)
                            if (r.body.isNotBlank()) Text(r.body, color = pal.muted, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("Snooze 10m", Modifier.weight(1f)) {
                            r.at = nowMs() + 10 * 60000L
                            store.save()
                            Notify.schedule(context, "rem-${r.id}", r.title, r.body, r.at, "reminder", r.id)
                            nav.toast("Snoozed for 10 minutes")
                        }
                        GhostButton("Complete", Modifier.weight(1f)) {
                            r.done = true
                            store.save()
                            Notify.cancel(context, "rem-${r.id}")
                            nav.toast("Reminder completed")
                        }
                        IconButton(onClick = {
                            Notify.cancel(context, "rem-${r.id}")
                            store.data.reminders.removeAll { it.id == r.id }
                            store.save()
                            nav.toast("Reminder deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete reminder", tint = pal.error) }
                    }
                }
            }
            if (done.isNotEmpty()) {
                item { SectionHeader("Completed") }
                items(done) { r ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = pal.success, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.title.ifBlank { "Reminder" }, color = pal.muted, fontSize = 14.sp, maxLines = 1)
                                Text(fmtDateTime(r.at), color = pal.muted, fontSize = 12.sp)
                            }
                            Text("Restore", color = pal.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    r.done = false
                                    if (r.at <= nowMs()) r.at = nowMs() + 3600000L
                                    store.save()
                                    Notify.schedule(context, "rem-${r.id}", r.title, r.body, r.at, "reminder", r.id)
                                    nav.toast("Reminder restored")
                                }.padding(6.dp))
                            DeleteIconButton {
                                store.data.reminders.removeAll { it.id == r.id }
                                store.save()
                                nav.toast("Reminder deleted")
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 88.dp)) {
            AddFab("Reminder") { editing = null; showEditor = true }
        }
    }

    if (showEditor) {
        var title by remember { mutableStateOf(editing?.title ?: "") }
        var body by remember { mutableStateOf(editing?.body ?: "") }
        var at by remember { mutableLongStateOf(editing?.at ?: (nowMs() + 3600000L)) }
        var repeat by remember { mutableStateOf(editing?.repeat ?: "None") }
        EditorSheet(if (editing == null) "New reminder" else "Edit reminder", { showEditor = false }) {
            Field("Title", title, { title = it })
            Field("Details (optional)", body, { body = it }, singleLine = false, minLines = 2)
            DateTimeField("Remind me at", at, { if (it != 0L) at = it }, allowClear = false)
            Text("Repeat", color = pal.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            ChipRow(listOf("None", "Daily", "Weekly", "Monthly", "Yearly"), repeat) { repeat = it }
            PrimaryButton(if (editing == null) "Create reminder" else "Save reminder", Modifier.fillMaxWidth()) {
                when {
                    title.isBlank() -> nav.toast("Give the reminder a title")
                    at <= nowMs() -> nav.toast("Pick a time in the future")
                    else -> {
                        val r = editing ?: ReminderItem().also { store.data.reminders.add(it) }
                        r.title = title.trim(); r.body = body.trim(); r.at = at
                        r.repeat = repeat; r.done = false
                        store.save()
                        if (store.data.settings.notifEnabled)
                            Notify.schedule(context, "rem-${r.id}", r.title, r.body, r.at, "reminder", r.id)
                        nav.toast(if (store.data.settings.notifEnabled) "Reminder set for ${fmtDateTime(at)}"
                            else "Reminder saved — notifications are off in settings")
                        showEditor = false
                    }
                }
            }
        }
    }
}

// ---------- Profile ----------

@Composable
fun ProfileScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val data = store.data
    var name by remember(data.settings.name) { mutableStateOf(data.settings.name) }

    LgPage {
        item { ScreenTitle("Profile", "Your space, your settings") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(pal.accentSoft),
                        contentAlignment = Alignment.Center) {
                        Text(data.settings.name.trim().firstOrNull()?.uppercase() ?: "L",
                            color = pal.accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(data.settings.name.ifBlank { "LifeGrid user" }, color = pal.text,
                            fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${data.tasks.count { it.done }} tasks done · ${data.goals.count { !it.done }} active goals",
                            color = pal.muted, fontSize = 13.sp)
                    }
                    Image(painterResource(R.drawable.logo_symbol), "LifeGrid",
                        Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)))
                }
                Spacer(Modifier.height(14.dp))
                Field("Your name", name, { name = it })
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Save name", Modifier.fillMaxWidth()) {
                    if (name.isBlank()) nav.toast("Name can't be empty")
                    else {
                        data.settings.name = name.trim()
                        store.save()
                        nav.toast("Name saved")
                    }
                }
            }
        }
        item { SectionHeader("Your life") }
        item { LgMenuRow(Icons.Filled.AccountBalanceWallet, "Finance", "Income, expenses and budgets") { nav.go(Route("finance")) } }
        item { LgMenuRow(Icons.Filled.Insights, "Analytics", "Patterns from your own records") { nav.go(Route("analytics")) } }
        item { LgMenuRow(Icons.Filled.Repeat, "Habits", "${data.habits.count { !it.archived }} active habits") { nav.go(Route("habits")) } }
        item { LgMenuRow(Icons.Filled.AutoStories, "Journal", "${data.journal.size} entries and memories") { nav.go(Route("journal")) } }
        item { LgMenuRow(Icons.Filled.Search, "Global Search", "Find anything in LifeGrid") { nav.go(Route("search")) } }
        item { LgMenuRow(Icons.Filled.Notifications, "Notifications & Reminders",
            "${data.reminders.count { !it.done }} upcoming") { nav.go(Route("notifications")) } }
        item { SectionHeader("Settings") }
        item { LgMenuRow(Icons.Filled.Palette, "Appearance", "${data.settings.theme} · ${data.settings.accent}") { nav.go(Route("appearance")) } }
        item { LgMenuRow(Icons.Filled.NotificationsActive, "Notification Settings",
            if (data.settings.notifEnabled) "Reminders on" else "Reminders off") { nav.go(Route("notificationSettings")) } }
        item { LgMenuRow(Icons.Filled.Language, "Language", data.settings.language) { nav.go(Route("language")) } }
        item { SectionHeader("Data & security") }
        item { LgMenuRow(Icons.Filled.Shield, "Privacy", "Local-only, explained honestly") { nav.go(Route("privacy")) } }
        item { LgMenuRow(Icons.Filled.Lock, "Security",
            if (data.settings.pinHash.isBlank()) "No PIN set" else "PIN protection on") { nav.go(Route("security")) } }
        item { LgMenuRow(Icons.Filled.Backup, "Backup & Restore", "Export or restore a JSON backup") { nav.go(Route("backup")) } }
        item { LgMenuRow(Icons.Filled.FileDownload, "Data Export", "CSV, Markdown and JSON") { nav.go(Route("export")) } }
        item { SectionHeader("About") }
        item { LgMenuRow(Icons.Filled.Info, "About LifeGrid", "Version 1.0.0") { nav.go(Route("about")) } }
    }
}

// ---------- Appearance ----------

@Composable
fun AppearanceScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val s = store.data.settings
    var currency by remember(s.currency) { mutableStateOf(s.currency) }

    LgPage {
        item { BackHeader("Appearance", nav.back) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Preview")
                Text("LifeGrid", color = pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Your Life. One Connected Space.", color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                ProgressBar(0.65f)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagPill(s.theme); TagPill(s.accent)
                    if (s.compact) TagPill("Compact")
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Theme")
                ChipRow(listOf("Dark", "Light", "System"), s.theme) {
                    s.theme = it; store.save()
                }
                Spacer(Modifier.height(14.dp))
                LgWidgetHeader("Accent colour")
                ChipRow(listOf("Lavender", "Violet", "Silver", "Emerald", "Amber", "Rose"), s.accent) {
                    s.accent = it; store.save()
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Glass intensity")
                Text("${(s.glass * 100).toInt()}% — how solid cards look", color = pal.muted, fontSize = 13.sp)
                Slider(
                    value = s.glass, onValueChange = { s.glass = it; store.save() },
                    valueRange = 0.3f..1f,
                    colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent)
                )
                Spacer(Modifier.height(8.dp))
                LgWidgetHeader("Corner radius")
                Text("${s.radius} dp", color = pal.muted, fontSize = 13.sp)
                Slider(
                    value = s.radius.toFloat(),
                    onValueChange = { s.radius = it.toInt().coerceIn(8, 36); store.save() },
                    valueRange = 8f..36f, steps = 27,
                    colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent)
                )
                ToggleRow("Compact layout", "Tighter spacing across lists", s.compact) {
                    s.compact = it; store.save()
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Week starts on")
                val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                ChipRow(days, days.getOrElse(s.weekStart - 1) { "Monday" }) {
                    s.weekStart = days.indexOf(it) + 1; store.save()
                }
                Spacer(Modifier.height(14.dp))
                LgWidgetHeader("Currency symbol")
                Field("Currency (e.g. ₹, $, €)", currency, { currency = it.take(4) })
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Save currency", Modifier.fillMaxWidth()) {
                    if (currency.isBlank()) nav.toast("Enter a currency symbol")
                    else {
                        s.currency = currency.trim(); store.save()
                        nav.toast("Currency set to ${s.currency}")
                    }
                }
            }
        }
    }
}

// ---------- Notification settings ----------

@Composable
fun NotificationSettingsScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val context = LocalContext.current
    val s = store.data.settings
    var quietStart by remember(s.quietStart) { mutableStateOf(s.quietStart) }
    var quietEnd by remember(s.quietEnd) { mutableStateOf(s.quietEnd) }
    var permTick by remember { mutableIntStateOf(0) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permTick++
        nav.toast(if (granted) "Notifications allowed" else "Notifications not allowed")
    }
    val needsPermission = Build.VERSION.SDK_INT >= 33
    val hasPermission = !needsPermission || ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
    @Suppress("UNUSED_EXPRESSION") permTick
    val timeRegex = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    LgPage {
        item { BackHeader("Notification Settings", nav.back) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                ToggleRow("Reminders", "Task, event, habit and custom reminders", s.notifEnabled) { on ->
                    s.notifEnabled = on
                    store.save()
                    if (on) {
                        Notify.rescheduleAll(context)
                        nav.toast("Reminders on")
                    } else {
                        store.data.reminders.forEach { Notify.cancel(context, "rem-${it.id}") }
                        store.data.tasks.forEach { Notify.cancel(context, "task-${it.id}") }
                        store.data.events.forEach { Notify.cancel(context, "event-${it.id}") }
                        store.data.habits.forEach { Notify.cancel(context, "habit-${it.id}") }
                        Notify.cancel(context, "focus-end")
                        nav.toast("All reminders cancelled")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(when {
                    !needsPermission -> "This Android version does not need a notification permission."
                    hasPermission -> "System notification permission: granted."
                    else -> "System notification permission: not granted — reminders cannot appear."
                }, color = pal.muted, fontSize = 13.sp)
                if (needsPermission && !hasPermission) {
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Allow notifications", Modifier.fillMaxWidth()) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Quiet hours")
                ToggleRow("Enable quiet hours", "Reminders wait until quiet hours end", s.quietEnabled) {
                    s.quietEnabled = it; store.save()
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) { Field("Start (HH:mm)", quietStart, { quietStart = it.take(5) }) }
                    Box(Modifier.weight(1f)) { Field("End (HH:mm)", quietEnd, { quietEnd = it.take(5) }) }
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Save quiet hours", Modifier.fillMaxWidth()) {
                    when {
                        !timeRegex.matches(quietStart.trim()) -> nav.toast("Start must look like 22:00")
                        !timeRegex.matches(quietEnd.trim()) -> nav.toast("End must look like 07:00")
                        quietStart.trim() == quietEnd.trim() -> nav.toast("Start and end can't be the same")
                        else -> {
                            s.quietStart = quietStart.trim(); s.quietEnd = quietEnd.trim()
                            store.save()
                            nav.toast("Quiet hours ${s.quietStart} – ${s.quietEnd} saved")
                        }
                    }
                }
            }
        }
        item {
            GhostButton("View reminders", Modifier.fillMaxWidth()) { nav.go(Route("notifications")) }
        }
    }
}

// ---------- Privacy ----------

@Composable
fun PrivacyScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val d = store.data
    var confirmClear by remember { mutableStateOf(false) }
    val counts = listOf(
        "Tasks" to d.tasks.size, "Goals" to d.goals.size, "Projects" to d.projects.size,
        "Events" to d.events.size, "Habits" to d.habits.size, "Notes" to d.notes.size,
        "Journal entries" to d.journal.size, "Transactions" to d.txns.size,
        "Reminders" to d.reminders.size, "Focus sessions" to d.focusSessions.size
    )

    LgPage {
        item { BackHeader("Privacy", nav.back) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, null, tint = pal.accent, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Your data stays on this device", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "LifeGrid is offline-first and local-only. There is no account, no cloud sync, " +
                        "no analytics and no tracking. Everything you create is stored in one file in " +
                        "the app's private storage on this phone, and nothing leaves the device unless " +
                        "you export a backup or share something yourself.\n\n" +
                        "That also means: if you lose this phone or clear the app's data without a backup, " +
                        "your LifeGrid data is gone. Export a backup from time to time and keep it somewhere safe.",
                    color = pal.muted, fontSize = 14.sp, lineHeight = 21.sp
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("What's stored here")
                counts.forEach { (label, count) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(label, color = pal.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(count.toString(), color = pal.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("${counts.sumOf { it.second }} records in total", color = pal.muted, fontSize = 12.sp)
            }
        }
        item {
            GhostButton("Export a backup", Modifier.fillMaxWidth()) { nav.go(Route("backup")) }
            Spacer(Modifier.height(10.dp))
            GhostButton("Export data (CSV / Markdown / JSON)", Modifier.fillMaxWidth()) { nav.go(Route("export")) }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Clear all data")
                Text("Permanently deletes every task, goal, note, transaction and record on this device. " +
                    "Your name and onboarding stay. This cannot be undone.",
                    color = pal.muted, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal.error, contentColor = Color.White)
                ) { Text("Clear all data", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
    if (confirmClear) ConfirmDialog(
        "Clear all data?",
        "Every record in LifeGrid will be permanently deleted from this device. Export a backup first if you might want it back.",
        confirmLabel = "Clear everything",
        onDismiss = { confirmClear = false }
    ) {
        val name = store.data.settings.name
        val onboarded = store.data.settings.onboarded
        val fresh = AppData()
        fresh.settings.name = name
        fresh.settings.onboarded = onboarded
        store.data = fresh
        store.save()
        confirmClear = false
        nav.toast("All data cleared")
    }
}

// ---------- Security ----------

@Composable
fun SecurityScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val s = store.data.settings
    val hasPin = s.pinHash.isNotBlank()
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf(false) }

    fun validPin(p: String) = p.length in 4..6 && p.all { it.isDigit() }

    LgPage {
        item { BackHeader("Security", nav.back) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (hasPin) Icons.Filled.Lock else Icons.Filled.LockOpen, null,
                        tint = if (hasPin) pal.success else pal.warning, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(if (hasPin) "PIN protection is on" else "No PIN set",
                            color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Your PIN is stored only as a salted hash — never in plain text.",
                            color = pal.muted, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader(if (hasPin) "Change PIN" else "Set a PIN")
                if (hasPin) {
                    Field("Current PIN", current, { current = it.filter { c -> c.isDigit() }.take(6) }, numeric = true)
                    Spacer(Modifier.height(10.dp))
                }
                Field("New PIN (4–6 digits)", newPin, { newPin = it.filter { c -> c.isDigit() }.take(6) }, numeric = true)
                Spacer(Modifier.height(10.dp))
                Field("Confirm new PIN", confirmPin, { confirmPin = it.filter { c -> c.isDigit() }.take(6) }, numeric = true)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(if (hasPin) "Change PIN" else "Set PIN", Modifier.fillMaxWidth()) {
                    when {
                        hasPin && hashPin(current, s.pinSalt) != s.pinHash -> nav.toast("Current PIN is incorrect")
                        !validPin(newPin) -> nav.toast("PIN must be 4–6 digits")
                        newPin != confirmPin -> nav.toast("PINs don't match")
                        else -> {
                            val saltBytes = ByteArray(16)
                            SecureRandom().nextBytes(saltBytes)
                            val salt = saltBytes.joinToString("") { "%02x".format(it) }
                            s.pinSalt = salt
                            s.pinHash = hashPin(newPin, salt)
                            store.save()
                            current = ""; newPin = ""; confirmPin = ""
                            nav.toast("PIN saved")
                        }
                    }
                }
                if (hasPin) {
                    Spacer(Modifier.height(10.dp))
                    GhostButton("Remove PIN", Modifier.fillMaxWidth()) { confirmRemove = true }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                ToggleRow("Biometric unlock",
                    "Use this device's fingerprint or face unlock at the lock screen (PIN stays as fallback)",
                    s.biometric) { on ->
                    when {
                        on && !hasPin -> nav.toast("Set a PIN first — it's the fallback if biometrics fail")
                        else -> { s.biometric = on; store.save() }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LgWidgetHeader("Auto-lock")
                Text("Lock LifeGrid after this long in the background", color = pal.muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("Immediately", "1 min", "5 min", "15 min", "30 min"),
                    when (s.autoLockMin) {
                        0 -> "Immediately"; 1 -> "1 min"; 15 -> "15 min"; 30 -> "30 min"; else -> "5 min"
                    }) {
                    s.autoLockMin = when (it) {
                        "Immediately" -> 0; "1 min" -> 1; "15 min" -> 15; "30 min" -> 30; else -> 5
                    }
                    store.save()
                    nav.toast("Auto-lock: $it")
                }
            }
        }
    }
    if (confirmRemove) {
        var verify by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { confirmRemove = false }, containerColor = pal.cardStrong,
            title = { Text("Remove PIN?", color = pal.text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Anyone with this phone will be able to open LifeGrid. Enter your current PIN to confirm.",
                        color = pal.muted)
                    Spacer(Modifier.height(12.dp))
                    Field("Current PIN", verify, { verify = it.filter { c -> c.isDigit() }.take(6) }, numeric = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (hashPin(verify, s.pinSalt) == s.pinHash) {
                        s.pinHash = ""; s.pinSalt = ""; s.biometric = false
                        store.save()
                        confirmRemove = false
                        nav.toast("PIN removed")
                    } else nav.toast("PIN is incorrect")
                }) { Text("Remove", color = pal.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text("Cancel", color = pal.text) }
            }
        )
    }
}

// ---------- Backup & Restore ----------

@Composable
fun BackupScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val context = LocalContext.current
    val d = store.data
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var importSummary by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) {
            nav.toast("Export cancelled")
        } else {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(store.exportJson().toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Could not open the file")
                lastResult = "Backup exported ${fmtDateTime(nowMs())}"
                nav.toast("Backup exported")
            } catch (e: Exception) {
                nav.toast("Export failed: ${e.message ?: "unknown error"}")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            nav.toast("Import cancelled")
        } else {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read the file")
                val (valid, message) = validateBackup(text)
                if (valid) {
                    pendingImport = text
                    importSummary = message
                } else {
                    lastResult = message
                    nav.toast(message)
                }
            } catch (e: Exception) {
                nav.toast("Import failed: ${e.message ?: "could not read file"}")
            }
        }
    }

    LgPage {
        item { BackHeader("Backup & Restore", nav.back) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("What's in your backup")
                val counts = listOf(
                    "Tasks" to d.tasks.size, "Goals" to d.goals.size, "Projects" to d.projects.size,
                    "Events" to d.events.size, "Habits" to d.habits.size, "Notes" to d.notes.size,
                    "Journal" to d.journal.size, "Transactions" to d.txns.size,
                    "Reminders" to d.reminders.size, "Focus sessions" to d.focusSessions.size
                )
                counts.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        row.forEach { (label, count) ->
                            Text("$label: $count", color = pal.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (lastResult.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(lastResult, color = pal.success, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Export backup")
                Text("One JSON file with everything — records, settings and dashboard layout. " +
                    "Keep it somewhere safe; anyone with the file can read it.",
                    color = pal.muted, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Export backup (JSON)", Modifier.fillMaxWidth()) {
                    exportLauncher.launch("lifegrid-backup-${dateKey(nowMs())}.json")
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Restore from backup")
                Text("Pick a LifeGrid backup file. It's checked first, and nothing changes until you confirm. " +
                    "Before restoring, LifeGrid keeps a private pre-restore copy of your current data on this device.",
                    color = pal.muted, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(12.dp))
                GhostButton("Choose backup file", Modifier.fillMaxWidth()) {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            }
        }
    }

    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null }, containerColor = pal.cardStrong,
            title = { Text("Restore this backup?", color = pal.text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "$importSummary\n\nRestoring replaces everything currently in LifeGrid. " +
                        "A pre-restore copy of your current data is kept on this device first.",
                    color = pal.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        val restored = appDataFromJson(JSONObject(text))
                        store.replaceAll(restored)
                        Notify.rescheduleAll(context)
                        lastResult = "Restored ${fmtDateTime(nowMs())} · $importSummary"
                        nav.toast("Backup restored")
                    } catch (e: Exception) {
                        nav.toast("Restore failed: ${e.message ?: "unknown error"}")
                    }
                    pendingImport = null
                }) { Text("Restore", color = pal.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("Cancel", color = pal.text) }
            }
        )
    }
}

// ---------- Export ----------

@Composable
fun ExportScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val context = LocalContext.current
    var lastResult by remember { mutableStateOf("") }

    fun writeTo(uri: android.net.Uri?, content: String, label: String) {
        if (uri == null) {
            nav.toast("Export cancelled")
            return
        }
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Could not open the file")
            lastResult = "$label exported ${fmtDateTime(nowMs())}"
            nav.toast("$label exported")
        } catch (e: Exception) {
            nav.toast("Export failed: ${e.message ?: "unknown error"}")
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { writeTo(it, transactionsCsv(store.data), "Transactions CSV") }
    val mdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { writeTo(it, notesMarkdown(store.data), "Notes & journal Markdown") }
    val jsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { writeTo(it, store.exportJson(), "Full JSON") }

    LgPage {
        item { BackHeader("Data Export", nav.back) }
        item {
            Text("Your data, in open formats you can use anywhere. Files are written only where you choose.",
                color = pal.muted, fontSize = 14.sp)
            if (lastResult.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(lastResult, color = pal.success, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Transactions (CSV)")
                Text("${store.data.txns.size} transactions — opens in Excel, Sheets or any spreadsheet.",
                    color = pal.muted, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Export CSV", Modifier.fillMaxWidth()) {
                    if (store.data.txns.isEmpty()) nav.toast("No transactions to export yet")
                    else csvLauncher.launch("lifegrid-transactions-${dateKey(nowMs())}.csv")
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Notes & Journal (Markdown)")
                Text("${store.data.notes.count { !it.archived }} notes and ${store.data.journal.size} journal entries as readable Markdown.",
                    color = pal.muted, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Export Markdown", Modifier.fillMaxWidth()) {
                    if (store.data.notes.isEmpty() && store.data.journal.isEmpty())
                        nav.toast("No notes or journal entries yet")
                    else mdLauncher.launch("lifegrid-notes-${dateKey(nowMs())}.md")
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Everything (JSON)")
                Text("The complete LifeGrid backup — the same file Backup & Restore uses.",
                    color = pal.muted, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Export JSON", Modifier.fillMaxWidth()) {
                    jsonLauncher.launch("lifegrid-backup-${dateKey(nowMs())}.json")
                }
                Spacer(Modifier.height(10.dp))
                GhostButton("Open Backup & Restore", Modifier.fillMaxWidth()) { nav.go(Route("backup")) }
            }
        }
    }
}

// ---------- Language ----------

@Composable
fun LanguageScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    val s = store.data.settings
    val languages = listOf("English", "Hindi", "Urdu", "Arabic", "Spanish", "French", "German", "Portuguese")
    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    LgPage {
        item { BackHeader("Language", nav.back) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Preferred language")
                languages.chunked(4).forEach { row ->
                    ChipRow(row, s.language) {
                        s.language = it
                        store.save()
                        nav.toast("Language preference saved: $it")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    "Honest note: this saves your language preference. The interface itself is " +
                        "currently in English — full UI translation isn't available yet, so nothing " +
                        "will change on screen today. Your choice is kept for when translations arrive.",
                    color = pal.muted, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                LgWidgetHeader("Week starts on")
                ChipRow(days, days.getOrElse(s.weekStart - 1) { "Monday" }) {
                    s.weekStart = days.indexOf(it) + 1
                    store.save()
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("Time zone", color = pal.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(TimeZone.getDefault().id, color = pal.muted, fontSize = 14.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text("LifeGrid uses your device's time zone for reminders and dates.",
                    color = pal.muted, fontSize = 12.sp)
            }
        }
    }
}

// ---------- About ----------

@Composable
fun AboutScreen(store: Store, nav: Nav) {
    val pal = LocalPal.current
    @Suppress("UNUSED_EXPRESSION") store.version
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth()) { BackHeader("About", nav.back) }
        Spacer(Modifier.height(24.dp))
        Image(painterResource(R.drawable.logo_symbol), "LifeGrid logo",
            Modifier.size(128.dp).clip(RoundedCornerShape(32.dp)))
        Spacer(Modifier.height(20.dp))
        Text("LifeGrid", color = pal.text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("Your Life. One Connected Space.", color = pal.muted, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        TagPill("Version 1.0.0")
        Spacer(Modifier.height(24.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "LifeGrid brings your tasks, goals, projects, habits, focus sessions, finances, " +
                    "notes and journal together in one calm, connected space — so you can see your " +
                    "whole life at a glance instead of juggling five apps.\n\n" +
                    "It is offline-first by design: no account, no cloud, no tracking. Your data lives " +
                    "on this device, and you can export it in open formats (JSON, CSV, Markdown) at any time.",
                color = pal.muted, fontSize = 14.sp, lineHeight = 21.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            LgWidgetHeader("Open source")
            Text(
                "LifeGrid is built with open-source software, including Kotlin, Jetpack Compose " +
                    "and Material 3, and is released in that same spirit — your data formats are open " +
                    "and documented by the export files themselves.",
                color = pal.muted, fontSize = 14.sp, lineHeight = 21.sp
            )
        }
        Spacer(Modifier.height(20.dp))
        GhostButton("Privacy", Modifier.fillMaxWidth()) { nav.go(Route("privacy")) }
        Spacer(Modifier.height(10.dp))
        GhostButton("Backup & Restore", Modifier.fillMaxWidth()) { nav.go(Route("backup")) }
        Spacer(Modifier.height(40.dp))
    }
}
