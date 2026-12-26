package `in`.lifegrid.app

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class LogicTest {
    private fun ms(y: Int, mo: Int, d: Int, h: Int = 9): Long =
        Calendar.getInstance().apply { set(y, mo - 1, d, h, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    @Test fun recurrenceDaily() {
        val from = ms(2026, 1, 1)
        val next = nextRecurrence(from, "Daily", ms(2026, 1, 3))
        assertEquals(dateKey(ms(2026, 1, 4)), dateKey(next))
    }

    @Test fun recurrenceMonthly() {
        val next = nextRecurrence(ms(2026, 1, 15), "Monthly", ms(2026, 2, 20))
        assertEquals(dateKey(ms(2026, 3, 15)), dateKey(next))
    }

    @Test fun recurrenceEveryNDays() {
        val next = nextRecurrence(ms(2026, 1, 1), "Every 3 days", ms(2026, 1, 5))
        assertEquals(dateKey(ms(2026, 1, 7)), dateKey(next))
    }

    @Test fun financeTransfersExcluded() {
        val txns = listOf(
            Txn(type = "Income", amount = 1000.0, date = ms(2026, 1, 5)),
            Txn(type = "Expense", amount = 250.0, date = ms(2026, 1, 6)),
            Txn(type = "Transfer", amount = 400.0, date = ms(2026, 1, 7)),
            Txn(type = "Expense", amount = 999.0, date = ms(2026, 2, 1))
        )
        val t = financeTotals(txns, "2026-01")
        assertEquals(1000.0, t.income, 0.001)
        assertEquals(250.0, t.expense, 0.001)
        assertEquals(750.0, t.savings, 0.001)
    }

    @Test fun habitStreaks() {
        val h = Habit(name = "Read", startDate = addDays(nowMs(), -10))
        val logs = listOf(0, 1, 2, 4).map {
            HabitLog(habitId = h.id, dateKey = dateKey(addDays(nowMs(), -it)), state = "Completed")
        }
        assertEquals(3, habitStreak(h, logs))
        assertEquals(3, habitLongestStreak(h, logs))
    }

    @Test fun goalProgressTypes() {
        val data = AppData()
        val numeric = Goal(progressType = "Numeric target", targetValue = 200.0, currentValue = 50.0)
        assertEquals(0.25f, goalProgress(numeric, data), 0.001f)
        val mile = Goal(progressType = "Milestone-based",
            milestones = mutableListOf(Milestone(done = true), Milestone(done = false)))
        assertEquals(0.5f, goalProgress(mile, data), 0.001f)
        val pct = Goal(progressType = "Percentage", currentValue = 130.0)
        assertEquals(1f, goalProgress(pct, data), 0.001f)
    }

    @Test fun pinHashing() {
        assertEquals(hashPin("1234", "salt"), hashPin("1234", "salt"))
        assertNotEquals(hashPin("1234", "salt"), hashPin("1235", "salt"))
        assertNotEquals(hashPin("1234", "salt"), hashPin("1234", "other"))
    }

    @Test fun searchAcrossModules() {
        val data = AppData()
        data.tasks.add(TaskItem(title = "Learn Python"))
        data.notes.add(Note(title = "Python notes", body = "loops"))
        data.txns.add(Txn(title = "Python course", type = "Expense", amount = 10.0))
        val hits = searchAll(data, "python")
        assertEquals(3, hits.size)
        assertTrue(searchAll(data, "zzz").isEmpty())
        assertTrue(searchAll(data, "").isEmpty())
    }

    @Test fun csvEscaping() {
        val data = AppData()
        data.txns.add(Txn(title = "Food, \"special\"", type = "Expense", amount = 12.5, date = ms(2026, 1, 2)))
        val csv = transactionsCsv(data)
        assertTrue(csv.contains("\"Food, \"\"special\"\"\""))
    }
}
