package com.elvin.levels

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Habit(
    val id: Long, val name: String, val category: String, val days: Set<Int>,
    val archived: Boolean, val reminderTime: String?
)
data class Entry(val habitId: Long, val date: String, val done: Boolean, val skipped: Boolean = false)
data class TaskItem(
    val id: Long, val title: String, val details: String, val dueDate: String,
    val dueTime: String?, val repeatDaily: Boolean, val priority: Int,
    val done: Boolean, val reminderTime: String?
)
data class StickyNote(
    val id: Long, val title: String, val body: String, val color: Int,
    val pinned: Boolean, val updatedAt: Long, val folder: String = "Общее"
)
data class ProjectItem(val id: Long, val name: String, val description: String, val status: Int, val updatedAt: Long)
data class FinanceItem(val id: Long, val title: String, val amount: Long, val category: String, val income: Boolean, val date: String)
data class BudgetItem(val id: Long, val category: String, val month: String, val limitAmount: Long)
data class SavingsGoal(val id: Long, val name: String, val target: Long, val saved: Long, val targetDate: String?)

class LevelDatabase(context: Context) : SQLiteOpenHelper(context, "levels.db", null, 7) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE habits(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, category TEXT NOT NULL, days TEXT NOT NULL, archived INTEGER NOT NULL DEFAULT 0, reminder_time TEXT)")
        db.execSQL("CREATE TABLE entries(habit_id INTEGER NOT NULL, date TEXT NOT NULL, done INTEGER NOT NULL, skipped INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(habit_id,date), FOREIGN KEY(habit_id) REFERENCES habits(id) ON DELETE CASCADE)")
        createOrganizerTables(db)
        createWorkspaceTables(db)
        createPlanningTables(db)
    }

    private fun createPlanningTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS budgets(id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, month TEXT NOT NULL, limit_amount INTEGER NOT NULL, UNIQUE(category,month))")
        db.execSQL("CREATE TABLE IF NOT EXISTS savings(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, target INTEGER NOT NULL, saved INTEGER NOT NULL DEFAULT 0, target_date TEXT)")
    }

    private fun createWorkspaceTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS projects(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', status INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS finance(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, amount INTEGER NOT NULL, category TEXT NOT NULL, income INTEGER NOT NULL, date TEXT NOT NULL)")
    }

    private fun createOrganizerTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, details TEXT NOT NULL DEFAULT '', due_date TEXT NOT NULL, due_time TEXT, repeat_daily INTEGER NOT NULL DEFAULT 0, priority INTEGER NOT NULL DEFAULT 1, done INTEGER NOT NULL DEFAULT 0, reminder_time TEXT, deleted INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL DEFAULT '', body TEXT NOT NULL, color INTEGER NOT NULL DEFAULT 0, pinned INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, folder TEXT NOT NULL DEFAULT 'Общее')")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE habits ADD COLUMN reminder_time TEXT")
        if (oldVersion < 3) createOrganizerTables(db)
        if (oldVersion < 4) createWorkspaceTables(db)
        if (oldVersion < 5) db.execSQL("ALTER TABLE entries ADD COLUMN skipped INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 6) createPlanningTables(db)
        if (oldVersion < 7) db.execSQL("ALTER TABLE notes ADD COLUMN folder TEXT NOT NULL DEFAULT 'Общее'")
    }

    fun habits(includeArchived: Boolean = false): List<Habit> {
        val out = mutableListOf<Habit>()
        readableDatabase.query("habits", null, if (includeArchived) null else "archived=0", null, null, null, "id DESC").use { c ->
            while (c.moveToNext()) out += Habit(c.getLong(0), c.getString(1), c.getString(2),
                c.getString(3).split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet(),
                c.getInt(4) == 1, c.getString(5))
        }
        return out
    }

    fun save(id: Long?, name: String, category: String, days: Set<Int>, reminderTime: String?): Long {
        require(name.isNotBlank() && days.isNotEmpty() && days.all { it in 1..7 })
        require(reminderTime == null || validTime(reminderTime))
        val values = ContentValues().apply {
            put("name", name.trim()); put("category", category.trim().ifBlank { "Личное" })
            put("days", days.sorted().joinToString(","))
            if (reminderTime == null) putNull("reminder_time") else put("reminder_time", reminderTime)
        }
        return if (id == null) writableDatabase.insertOrThrow("habits", null, values) else {
            writableDatabase.update("habits", values, "id=?", arrayOf(id.toString())); id
        }
    }

    fun archive(id: Long, archived: Boolean) {
        writableDatabase.update("habits", ContentValues().apply { put("archived", if (archived) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }

    fun entries(): List<Entry> {
        val out = mutableListOf<Entry>()
        readableDatabase.rawQuery("SELECT habit_id,date,done,skipped FROM entries ORDER BY date", null).use { c ->
            while (c.moveToNext()) out += Entry(c.getLong(0), c.getString(1), c.getInt(2) == 1, c.getInt(3) == 1)
        }
        return out
    }

    fun mark(id: Long, date: LocalDate, done: Boolean) {
        val habit = habits(true).firstOrNull { it.id == id } ?: return
        if (habit.archived || date.dayOfWeek.value !in habit.days) return
        val values = ContentValues().apply { put("habit_id", id); put("date", date.toString()); put("done", if (done) 1 else 0); put("skipped", 0) }
        writableDatabase.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun skip(id: Long, date: LocalDate, skipped: Boolean) {
        val habit = habits(true).firstOrNull { it.id == id } ?: return
        if (habit.archived || date.dayOfWeek.value !in habit.days) return
        val values = ContentValues().apply {
            put("habit_id", id); put("date", date.toString())
            put("done", 0); put("skipped", if (skipped) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun rolloverDailyTasks(today: LocalDate) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val previous = tasks().filter { it.repeatDaily && it.dueDate < today.toString() }
            previous.forEach { task ->
                val old = ContentValues().apply { put("repeat_daily", 0) }
                db.update("tasks", old, "id=?", arrayOf(task.id.toString()))
                val next = ContentValues().apply {
                    put("title", task.title)
                    put("details", task.details)
                    put("due_date", today.toString())
                    if (task.dueTime == null) putNull("due_time") else put("due_time", task.dueTime)
                    put("done", 0)
                    put("priority", task.priority)
                    put("repeat_daily", 1)
                    if (task.reminderTime == null) putNull("reminder_time") else put("reminder_time", task.reminderTime)
                    put("deleted", 0)
                }
                db.insertOrThrow("tasks", null, next)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun tasks(includeDeleted: Boolean = false): List<TaskItem> {
        val out = mutableListOf<TaskItem>()
        readableDatabase.query("tasks", null, if (includeDeleted) null else "deleted=0", null, null, null, "due_date ASC, priority DESC, id DESC").use { c ->
            while (c.moveToNext()) out += TaskItem(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                c.getString(4), c.getInt(5) == 1, c.getInt(6), c.getInt(7) == 1, c.getString(8))
        }
        return out
    }

    fun saveTask(id: Long?, title: String, details: String, dueDate: String, dueTime: String?,
                 repeatDaily: Boolean, priority: Int, reminderTime: String?): Long {
        require(title.isNotBlank() && title.length <= 160 && details.length <= 4000)
        LocalDate.parse(dueDate)
        require(dueTime == null || validTime(dueTime))
        require(reminderTime == null || validTime(reminderTime))
        require(priority in 0..2)
        val v = ContentValues().apply {
            put("title", title.trim()); put("details", details.trim()); put("due_date", dueDate)
            if (dueTime == null) putNull("due_time") else put("due_time", dueTime)
            put("repeat_daily", if (repeatDaily) 1 else 0); put("priority", priority)
            if (reminderTime == null) putNull("reminder_time") else put("reminder_time", reminderTime)
            put("deleted", 0)
        }
        return if (id == null) writableDatabase.insertOrThrow("tasks", null, v) else {
            writableDatabase.update("tasks", v, "id=?", arrayOf(id.toString())); id
        }
    }

    fun setTaskDone(id: Long, done: Boolean) {
        writableDatabase.update("tasks", ContentValues().apply { put("done", if (done) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }

    fun deleteTask(id: Long) {
        writableDatabase.update("tasks", ContentValues().apply { put("deleted", 1) }, "id=?", arrayOf(id.toString()))
    }

    fun undoDeleteTask(id: Long) {
        writableDatabase.update("tasks", ContentValues().apply { put("deleted", 0) }, "id=?", arrayOf(id.toString()))
    }

    fun saveNote(id: Long?, title: String, body: String, color: Int, pinned: Boolean, folder: String = "Общее"): Long {
        require(title.length <= 120 && body.isNotBlank() && body.length <= 12000 && color in 0..7 && folder.isNotBlank() && folder.length <= 40)
        val v = ContentValues().apply {
            put("title", title.trim()); put("body", body.trim()); put("color", color)
            put("pinned", if (pinned) 1 else 0); put("updated_at", System.currentTimeMillis()); put("folder", folder.trim())
        }
        return if (id == null) writableDatabase.insertOrThrow("notes", null, v) else {
            writableDatabase.update("notes", v, "id=?", arrayOf(id.toString())); id
        }
    }

    fun notes(): List<StickyNote> {
        val out = mutableListOf<StickyNote>()
        readableDatabase.query("notes", null, null, null, null, null, "pinned DESC, updated_at DESC").use { c ->
            while (c.moveToNext()) out += StickyNote(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3), c.getInt(4) == 1, c.getLong(5), c.getString(6))
        }
        return out
    }

    fun deleteNote(id: Long) { writableDatabase.delete("notes", "id=?", arrayOf(id.toString())) }


    fun projects(): List<ProjectItem> {
        val out = mutableListOf<ProjectItem>()
        readableDatabase.query("projects", null, null, null, null, null, "updated_at DESC").use { c ->
            while (c.moveToNext()) out += ProjectItem(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3), c.getLong(4))
        }
        return out
    }

    fun saveProject(id: Long?, name: String, description: String, status: Int): Long {
        require(name.isNotBlank() && name.length <= 120 && description.length <= 2000 && status in 0..2)
        val values = ContentValues().apply { put("name", name.trim()); put("description", description.trim()); put("status", status); put("updated_at", System.currentTimeMillis()) }
        return if (id == null) writableDatabase.insertOrThrow("projects", null, values) else {
            writableDatabase.update("projects", values, "id=?", arrayOf(id.toString())); id
        }
    }

    fun deleteProject(id: Long) { writableDatabase.delete("projects", "id=?", arrayOf(id.toString())) }

    fun financeItems(): List<FinanceItem> {
        val out = mutableListOf<FinanceItem>()
        readableDatabase.query("finance", null, null, null, null, null, "date DESC, id DESC").use { c ->
            while (c.moveToNext()) out += FinanceItem(c.getLong(0), c.getString(1), c.getLong(2), c.getString(3), c.getInt(4) == 1, c.getString(5))
        }
        return out
    }

    fun addFinance(title: String, amount: Long, category: String, income: Boolean, date: String) {
        require(title.isNotBlank() && title.length <= 120 && amount > 0 && category.isNotBlank() && category.length <= 60)
        LocalDate.parse(date)
        val values = ContentValues().apply { put("title", title.trim()); put("amount", amount); put("category", category.trim()); put("income", if (income) 1 else 0); put("date", date) }
        writableDatabase.insertOrThrow("finance", null, values)
    }

    fun updateFinance(id: Long, title: String, amount: Long, category: String, income: Boolean, date: String) {
        require(title.isNotBlank() && title.length <= 120 && amount > 0 && category.isNotBlank() && category.length <= 60)
        LocalDate.parse(date)
        val values = ContentValues().apply { put("title", title.trim()); put("amount", amount); put("category", category.trim()); put("income", if (income) 1 else 0); put("date", date) }
        writableDatabase.update("finance", values, "id=?", arrayOf(id.toString()))
    }

    fun deleteFinance(id: Long) { writableDatabase.delete("finance", "id=?", arrayOf(id.toString())) }

    fun budgets(month: String): List<BudgetItem> {
        val out = mutableListOf<BudgetItem>()
        readableDatabase.query("budgets", null, "month=?", arrayOf(month), null, null, "category COLLATE NOCASE").use { c ->
            while (c.moveToNext()) out += BudgetItem(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
        }
        return out
    }

    fun saveBudget(category: String, month: String, limit: Long) {
        require(category.isNotBlank() && category.length <= 60 && month.matches(Regex("^\\d{4}-\\d{2}$")) && limit > 0)
        val values = ContentValues().apply { put("category", category.trim()); put("month", month); put("limit_amount", limit) }
        writableDatabase.insertWithOnConflict("budgets", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteBudget(id: Long) { writableDatabase.delete("budgets", "id=?", arrayOf(id.toString())) }

    fun savingsGoals(): List<SavingsGoal> {
        val out = mutableListOf<SavingsGoal>()
        readableDatabase.query("savings", null, null, null, null, null, "id DESC").use { c ->
            while (c.moveToNext()) out += SavingsGoal(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3), c.getString(4))
        }
        return out
    }

    fun saveSavingsGoal(id: Long?, name: String, target: Long, saved: Long, targetDate: String?): Long {
        require(name.isNotBlank() && name.length <= 120 && target > 0 && saved in 0..target)
        if (targetDate != null) LocalDate.parse(targetDate)
        val values = ContentValues().apply { put("name", name.trim()); put("target", target); put("saved", saved); if (targetDate == null) putNull("target_date") else put("target_date", targetDate) }
        return if (id == null) writableDatabase.insertOrThrow("savings", null, values) else {
            writableDatabase.update("savings", values, "id=?", arrayOf(id.toString())); id
        }
    }

    fun deleteSavingsGoal(id: Long) { writableDatabase.delete("savings", "id=?", arrayOf(id.toString())) }

    fun backup(): String {
        val root = JSONObject()
        val habitArray = JSONArray()
        habits(true).forEach { h -> habitArray.put(JSONObject().put("id", h.id).put("name", h.name).put("category", h.category)
            .put("days", JSONArray(h.days.sorted())).put("archived", h.archived).put("reminderTime", h.reminderTime)) }
        val entryArray = JSONArray()
        entries().forEach { e -> entryArray.put(JSONObject().put("habitId", e.habitId).put("date", e.date).put("done", e.done).put("skipped", e.skipped)) }
        val taskArray = JSONArray()
        tasks(true).forEach { t -> taskArray.put(JSONObject().put("id", t.id).put("title", t.title).put("details", t.details)
            .put("dueDate", t.dueDate).put("dueTime", t.dueTime).put("repeatDaily", t.repeatDaily).put("priority", t.priority)
            .put("done", t.done).put("reminderTime", t.reminderTime).put("deleted", t.id in deletedTaskIds())) }
        val noteArray = JSONArray()
        notes().forEach { n -> noteArray.put(JSONObject().put("id", n.id).put("title", n.title).put("body", n.body)
             .put("color", n.color).put("pinned", n.pinned).put("updatedAt", n.updatedAt).put("folder", n.folder)) }
        val projectArray = JSONArray()
        projects().forEach { p -> projectArray.put(JSONObject().put("name", p.name).put("description", p.description).put("status", p.status).put("updatedAt", p.updatedAt)) }
        val financeArray = JSONArray()
        financeItems().forEach { f -> financeArray.put(JSONObject().put("title", f.title).put("amount", f.amount).put("category", f.category).put("income", f.income).put("date", f.date)) }
        val budgetArray = JSONArray()
        readableDatabase.query("budgets", null, null, null, null, null, null).use { c -> while (c.moveToNext()) budgetArray.put(JSONObject().put("category", c.getString(1)).put("month", c.getString(2)).put("limit", c.getLong(3))) }
        val savingsArray = JSONArray()
        savingsGoals().forEach { g -> savingsArray.put(JSONObject().put("name", g.name).put("target", g.target).put("saved", g.saved).put("targetDate", g.targetDate)) }
        return root.put("format", 6).put("habits", habitArray).put("entries", entryArray)
            .put("tasks", taskArray).put("notes", noteArray).put("projects", projectArray).put("finance", financeArray).put("budgets", budgetArray).put("savings", savingsArray).toString(2)
    }

    private fun deletedTaskIds(): Set<Long> {
        val ids = mutableSetOf<Long>()
        readableDatabase.rawQuery("SELECT id FROM tasks WHERE deleted=1", null).use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        return ids
    }

    fun restore(json: String) {
        require(json.length <= 10_000_000) { "Backup file is too large" }
        val root = JSONObject(json)
        val format = root.getInt("format")
        require(format in 1..6)
        val habitArray = root.getJSONArray("habits")
        val entryArray = root.getJSONArray("entries")
        val taskArray = root.optJSONArray("tasks") ?: JSONArray()
        val noteArray = root.optJSONArray("notes") ?: JSONArray()
        val projectArray = root.optJSONArray("projects") ?: JSONArray()
        val financeArray = root.optJSONArray("finance") ?: JSONArray()
        val budgetArray = root.optJSONArray("budgets") ?: JSONArray()
        val savingsArray = root.optJSONArray("savings") ?: JSONArray()
        require(habitArray.length() <= 1000 && entryArray.length() <= 100000 && taskArray.length() <= 10000 && noteArray.length() <= 10000 && projectArray.length() <= 10000 && financeArray.length() <= 100000 && budgetArray.length() <= 10000 && savingsArray.length() <= 10000)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val ids = mutableMapOf<Long, Long>()
            val seenOldIds = mutableSetOf<Long>()
            for (i in 0 until habitArray.length()) {
                val h = habitArray.getJSONObject(i); val oldId = h.getLong("id")
                require(oldId > 0 && seenOldIds.add(oldId))
                val name = h.getString("name").trim(); val category = h.optString("category", "Личное").trim().ifBlank { "Личное" }
                require(name.isNotBlank() && name.length <= 100 && category.length <= 60)
                val dayArray = h.getJSONArray("days")
                val days = (0 until dayArray.length()).map { dayArray.getInt(it) }.toSet()
                require(days.isNotEmpty() && days.all { it in 1..7 })
                val rawTime = h.optString("reminderTime", "")
                require(rawTime.isBlank() || validTime(rawTime))
                val values = ContentValues().apply {
                    put("name", name); put("category", category); put("days", days.sorted().joinToString(","))
                    put("archived", if (h.optBoolean("archived")) 1 else 0)
                    if (rawTime.isBlank()) putNull("reminder_time") else put("reminder_time", rawTime)
                }
                val existing = db.rawQuery("SELECT id FROM habits WHERE name=? AND category=?", arrayOf(name, category))
                val newId = if (existing.moveToFirst()) { val existingId = existing.getLong(0); db.update("habits", values, "id=?", arrayOf(existingId.toString())); existingId }
                    else db.insertOrThrow("habits", null, values)
                existing.close(); ids[oldId] = newId
            }
            for (i in 0 until entryArray.length()) {
                val e = entryArray.getJSONObject(i); val mappedId = ids[e.getLong("habitId")] ?: continue
                val date = LocalDate.parse(e.getString("date")); val done = e.getBoolean("done")
                val values = ContentValues().apply { put("habit_id", mappedId); put("date", date.toString()); put("done", if (done) 1 else 0); put("skipped", if (e.optBoolean("skipped")) 1 else 0) }
                db.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            for (i in 0 until taskArray.length()) {
                val t = taskArray.getJSONObject(i); val title = t.getString("title").trim()
                val date = t.getString("dueDate"); LocalDate.parse(date)
                val dueTime = t.optString("dueTime", "").takeIf { it.isNotBlank() }
                val reminder = t.optString("reminderTime", "").takeIf { it.isNotBlank() }
                require(title.isNotBlank() && title.length <= 160 && (dueTime == null || validTime(dueTime)) && (reminder == null || validTime(reminder)))
                val values = ContentValues().apply {
                    put("title", title); put("details", t.optString("details", "")); put("due_date", date)
                    if (dueTime == null) putNull("due_time") else put("due_time", dueTime)
                    put("repeat_daily", if (t.optBoolean("repeatDaily")) 1 else 0); put("priority", t.optInt("priority", 1).coerceIn(0,2))
                    put("done", if (t.optBoolean("done")) 1 else 0)
                    if (reminder == null) putNull("reminder_time") else put("reminder_time", reminder)
                    put("deleted", if (t.optBoolean("deleted")) 1 else 0)
                }
                val existing = db.rawQuery("SELECT id FROM tasks WHERE title=? AND due_date=? AND details=?", arrayOf(title, date, t.optString("details", "")))
                if (!existing.moveToFirst()) db.insertOrThrow("tasks", null, values)
                existing.close()
            }
            for (i in 0 until noteArray.length()) {
                val n = noteArray.getJSONObject(i); val body = n.getString("body")
                require(body.isNotBlank() && body.length <= 12000)
                val values = ContentValues().apply {
                    put("title", n.optString("title", "").take(120)); put("body", body); put("color", n.optInt("color", 0).coerceIn(0,7))
                    put("pinned", if (n.optBoolean("pinned")) 1 else 0); put("updated_at", n.optLong("updatedAt", System.currentTimeMillis())); put("folder", n.optString("folder", "Общее").trim().ifBlank { "Общее" }.take(40))
                }
                val existing = db.rawQuery("SELECT id FROM notes WHERE title=? AND body=?", arrayOf(n.optString("title", ""), body))
                if (!existing.moveToFirst()) db.insertOrThrow("notes", null, values)
                existing.close()
            }
            for (i in 0 until projectArray.length()) {
                val p = projectArray.getJSONObject(i); val name = p.getString("name").trim()
                require(name.isNotBlank() && name.length <= 120)
                val exists = db.rawQuery("SELECT id FROM projects WHERE name=?", arrayOf(name))
                if (!exists.moveToFirst()) db.insertOrThrow("projects", null, ContentValues().apply {
                    put("name", name); put("description", p.optString("description", "").take(2000)); put("status", p.optInt("status", 0).coerceIn(0,2)); put("updated_at", p.optLong("updatedAt", System.currentTimeMillis()))
                })
                exists.close()
            }
            for (i in 0 until financeArray.length()) {
                val f = financeArray.getJSONObject(i); val title = f.getString("title").trim(); val amount = f.getLong("amount")
                val date = f.getString("date"); LocalDate.parse(date)
                require(title.isNotBlank() && title.length <= 120 && amount > 0)
                val category = f.optString("category", "Другое").take(60)
                val exists = db.rawQuery("SELECT id FROM finance WHERE title=? AND amount=? AND date=? AND income=?", arrayOf(title, amount.toString(), date, if(f.optBoolean("income")) "1" else "0"))
                if (!exists.moveToFirst()) db.insertOrThrow("finance", null, ContentValues().apply {
                    put("title", title); put("amount", amount); put("category", category); put("income", if(f.optBoolean("income")) 1 else 0); put("date", date)
                })
                exists.close()
            }

            for (i in 0 until budgetArray.length()) {
                val b = budgetArray.getJSONObject(i); val category = b.getString("category").trim()
                val month = b.getString("month"); val limit = b.getLong("limit")
                require(category.isNotBlank() && category.length <= 60 && month.matches(Regex("^\\d{4}-\\d{2}$")) && limit > 0)
                db.insertWithOnConflict("budgets", null, ContentValues().apply { put("category", category); put("month", month); put("limit_amount", limit) }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            for (i in 0 until savingsArray.length()) {
                val g = savingsArray.getJSONObject(i); val name = g.getString("name").trim()
                val target = g.getLong("target"); val saved = g.getLong("saved")
                val date = g.optString("targetDate", "").takeIf { it.isNotBlank() }
                require(name.isNotBlank() && name.length <= 120 && target > 0 && saved in 0..target)
                if (date != null) LocalDate.parse(date)
                val exists = db.rawQuery("SELECT id FROM savings WHERE name=? AND target=?", arrayOf(name, target.toString()))
                if (!exists.moveToFirst()) db.insertOrThrow("savings", null, ContentValues().apply { put("name", name); put("target", target); put("saved", saved); if (date == null) putNull("target_date") else put("target_date", date) })
                exists.close()
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    private fun validTime(value: String) = value.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))
}
