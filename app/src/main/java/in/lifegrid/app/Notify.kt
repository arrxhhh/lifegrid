package `in`.lifegrid.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject
import java.io.File
import java.util.Calendar

object Notify {
    const val CHANNEL = "lifegrid_reminders"
    const val FOCUS_CHANNEL = "lifegrid_focus"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Task, event, habit and custom reminders"
        })
        nm.createNotificationChannel(NotificationChannel(FOCUS_CHANNEL, "Focus sessions", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Focus timer completion"
        })
    }

    private fun pending(context: Context, id: String, title: String, body: String, kind: String, linkedId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            setAction("in.lifegrid.REMIND.$id")
            putExtra("id", id); putExtra("title", title); putExtra("body", body)
            putExtra("kind", kind); putExtra("linkedId", linkedId)
        }
        return PendingIntent.getBroadcast(context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(context: Context, id: String, title: String, body: String, atMs: Long, kind: String = "reminder", linkedId: String = "") {
        if (atMs <= nowMs()) return
        ensureChannels(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pending(context, id, title, body, kind, linkedId))
        } catch (_: Exception) {}
    }

    fun cancel(context: Context, id: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        try { am.cancel(pending(context, id, "", "", "", "")) } catch (_: Exception) {}
    }

    fun rescheduleAll(context: Context) {
        val data = loadData(context) ?: return
        if (!data.settings.notifEnabled) return
        data.reminders.filter { !it.done && it.at > nowMs() }.forEach {
            schedule(context, "rem-${it.id}", it.title, it.body, it.at, "reminder", it.id)
        }
        data.tasks.filter { !it.done && !it.archived && it.reminder > nowMs() }.forEach {
            schedule(context, "task-${it.id}", it.title, "Task reminder", it.reminder, "task", it.id)
        }
        data.events.filter { it.start > nowMs() }.forEach { e ->
            val at = e.start - e.reminderMin * 60000L
            if (at > nowMs()) schedule(context, "event-${e.id}", e.title,
                "Starts ${fmtTime(e.start)}" + if (e.location.isNotBlank()) " · ${e.location}" else "", at, "event", e.id)
        }
        data.habits.filter { !it.archived && it.reminderTime.isNotBlank() }.forEach { h ->
            nextTimeTodayOrTomorrow(h.reminderTime)?.let {
                schedule(context, "habit-${h.id}", h.name, "Habit reminder", it, "habit", h.id)
            }
        }
        if (data.focus.active && data.focus.running && data.focus.endsAt > nowMs()) {
            schedule(context, "focus-end", "Focus complete", data.focus.label.ifBlank { "Your session is done" },
                data.focus.endsAt, "focus", "")
        }
    }

    fun nextTimeTodayOrTomorrow(hhmm: String): Long? {
        val parts = hhmm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= nowMs()) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun inQuietHours(data: AppData): Boolean {
        if (!data.settings.quietEnabled) return false
        fun mins(s: String): Int? { val p = s.split(":"); if (p.size != 2) return null
            return (p[0].toIntOrNull() ?: return null) * 60 + (p[1].toIntOrNull() ?: return null) }
        val start = mins(data.settings.quietStart) ?: return false
        val end = mins(data.settings.quietEnd) ?: return false
        val c = Calendar.getInstance()
        val cur = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        return if (start <= end) cur in start until end else cur >= start || cur < end
    }

    fun loadData(context: Context): AppData? = try {
        val f = File(context.filesDir, "lifegrid.json")
        if (f.exists()) appDataFromJson(JSONObject(f.readText())) else null
    } catch (_: Exception) { null }

    fun saveData(context: Context, data: AppData) {
        try {
            val tmp = File(context.filesDir, "lifegrid.json.tmp")
            tmp.writeText(data.toJson().toString())
            val file = File(context.filesDir, "lifegrid.json")
            if (!tmp.renameTo(file)) { file.writeText(data.toJson().toString()); tmp.delete() }
        } catch (_: Exception) {}
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notify.ensureChannels(context)
        val action = intent.action ?: ""
        val data = Notify.loadData(context)
        if (action.startsWith("in.lifegrid.ACT.")) {
            handleAction(context, intent, data)
            return
        }
        val id = intent.getStringExtra("id") ?: return
        val title = intent.getStringExtra("title") ?: "LifeGrid"
        val body = intent.getStringExtra("body") ?: ""
        val kind = intent.getStringExtra("kind") ?: "reminder"
        val linkedId = intent.getStringExtra("linkedId") ?: ""
        if (data != null && Notify.inQuietHours(data) && kind != "focus") {
            // Re-deliver after quiet hours end (approx: +1 hour checks)
            Notify.schedule(context, id, title, body, nowMs() + 3600_000, kind, linkedId)
            return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(context, id.hashCode(), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun actionPending(act: String, code: Int): PendingIntent {
            val i = Intent(context, ReminderReceiver::class.java).apply {
                setAction("in.lifegrid.ACT.$act.$id")
                putExtra("id", id); putExtra("title", title); putExtra("body", body)
                putExtra("kind", kind); putExtra("linkedId", linkedId); putExtra("act", act)
            }
            return PendingIntent.getBroadcast(context, id.hashCode() + code, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val builder = NotificationCompat.Builder(context, if (kind == "focus") Notify.FOCUS_CHANNEL else Notify.CHANNEL)
            .setSmallIcon(R.drawable.logo_symbol)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
        if (kind != "focus") {
            builder.addAction(0, "Snooze 10m", actionPending("snooze", 1))
            builder.addAction(0, "Complete", actionPending("complete", 2))
            builder.addAction(0, "Dismiss", actionPending("dismiss", 3))
        }
        try {
            if (Build.VERSION.SDK_INT < 33 ||
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED) {
                NotificationManagerCompat.from(context).notify(id.hashCode(), builder.build())
            }
        } catch (_: Exception) {}
        // Re-arm daily habit reminders and repeating reminders
        if (data != null) {
            when (kind) {
                "habit" -> data.habits.firstOrNull { it.id == linkedId }?.let { h ->
                    Notify.nextTimeTodayOrTomorrow(h.reminderTime)?.let {
                        Notify.schedule(context, id, title, body, it, kind, linkedId)
                    }
                }
                "reminder" -> data.reminders.firstOrNull { it.id == linkedId }?.let { r ->
                    if (r.repeat != "None" && !r.done) {
                        val next = nextRecurrence(r.at, r.repeat)
                        if (next > 0) { r.at = next; Notify.saveData(context, data)
                            Notify.schedule(context, id, title, body, next, kind, linkedId) }
                    }
                }
            }
        }
    }

    private fun handleAction(context: Context, intent: Intent, data: AppData?) {
        val id = intent.getStringExtra("id") ?: return
        val act = intent.getStringExtra("act") ?: return
        val kind = intent.getStringExtra("kind") ?: ""
        val linkedId = intent.getStringExtra("linkedId") ?: ""
        NotificationManagerCompat.from(context).cancel(id.hashCode())
        when (act) {
            "snooze" -> Notify.schedule(context, id, intent.getStringExtra("title") ?: "LifeGrid",
                intent.getStringExtra("body") ?: "", nowMs() + 10 * 60000L, kind, linkedId)
            "complete" -> if (data != null) {
                when (kind) {
                    "reminder" -> data.reminders.firstOrNull { it.id == linkedId }?.done = true
                    "task" -> data.tasks.firstOrNull { it.id == linkedId }?.let { it.done = true; it.completedAt = nowMs() }
                    "habit" -> {
                        val key = dateKey(nowMs())
                        if (data.habitLogs.none { it.habitId == linkedId && it.dateKey == key })
                            data.habitLogs.add(HabitLog(habitId = linkedId, dateKey = key, state = "Completed"))
                    }
                }
                Notify.saveData(context, data)
            }
            "dismiss" -> {}
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notify.rescheduleAll(context)
    }
}
