package com.elvin.levels

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Habit(
    val id: Long,
    val name: String,
    val category: String,
    val days: Set<Int>,
    val archived: Boolean,
    val reminderTime: String?
)
data class Entry(val habitId: Long, val date: String, val done: Boolean)

class LevelDatabase(context: Context) : SQLiteOpenHelper(context, "levels.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE habits(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, category TEXT NOT NULL, days TEXT NOT NULL, archived INTEGER NOT NULL DEFAULT 0, reminder_time TEXT)")
        db.execSQL("CREATE TABLE entries(habit_id INTEGER NOT NULL, date TEXT NOT NULL, done INTEGER NOT NULL, PRIMARY KEY(habit_id,date), FOREIGN KEY(habit_id) REFERENCES habits(id) ON DELETE CASCADE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE habits ADD COLUMN reminder_time TEXT")
    }

    fun habits(includeArchived: Boolean = false): List<Habit> {
        val out = mutableListOf<Habit>()
        val where = if (includeArchived) null else "archived=0"
        readableDatabase.query("habits", null, where, null, null, null, "id DESC").use { c ->
            while (c.moveToNext()) {
                out += Habit(
                    c.getLong(0), c.getString(1), c.getString(2),
                    c.getString(3).split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet(),
                    c.getInt(4) == 1, c.getString(5)
                )
            }
        }
        return out
    }

    fun save(id: Long?, name: String, category: String, days: Set<Int>, reminderTime: String?): Long {
        require(name.isNotBlank() && days.isNotEmpty() && days.all { it in 1..7 })
        require(reminderTime == null || reminderTime.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$")))
        val values = ContentValues().apply {
            put("name", name.trim())
            put("category", category.trim().ifBlank { "Личное" })
            put("days", days.sorted().joinToString(","))
            if (reminderTime == null) putNull("reminder_time") else put("reminder_time", reminderTime)
        }
        return if (id == null) writableDatabase.insertOrThrow("habits", null, values) else {
            writableDatabase.update("habits", values, "id=?", arrayOf(id.toString()))
            id
        }
    }

    fun archive(id: Long, archived: Boolean) {
        writableDatabase.update("habits", ContentValues().apply { put("archived", if (archived) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }

    fun entries(): List<Entry> {
        val out = mutableListOf<Entry>()
        readableDatabase.rawQuery("SELECT habit_id,date,done FROM entries ORDER BY date", null).use { c ->
            while (c.moveToNext()) out += Entry(c.getLong(0), c.getString(1), c.getInt(2) == 1)
        }
        return out
    }

    fun mark(id: Long, date: LocalDate, done: Boolean) {
        val habit = habits(true).firstOrNull { it.id == id } ?: return
        if (habit.archived || date.dayOfWeek.value !in habit.days) return
        val values = ContentValues().apply {
            put("habit_id", id)
            put("date", date.toString())
            put("done", if (done) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun backup(): String {
        val root = JSONObject()
        val habitArray = JSONArray()
        habits(true).forEach { h ->
            habitArray.put(JSONObject()
                .put("id", h.id)
                .put("name", h.name)
                .put("category", h.category)
                .put("days", JSONArray(h.days.sorted()))
                .put("archived", h.archived)
                .put("reminderTime", h.reminderTime))
        }
        val entryArray = JSONArray()
        entries().forEach { e ->
            entryArray.put(JSONObject().put("habitId", e.habitId).put("date", e.date).put("done", e.done))
        }
        return root.put("format", 1).put("habits", habitArray).put("entries", entryArray).toString(2)
    }

    fun restore(json: String) {
        require(json.length <= 5_000_000) { "Backup file is too large" }
        val root = JSONObject(json)
        require(root.getInt("format") == 1)
        val habitArray = root.getJSONArray("habits")
        val entryArray = root.getJSONArray("entries")
        require(habitArray.length() <= 1000 && entryArray.length() <= 100000)

        val db = writableDatabase
        db.beginTransaction()
        try {
            val ids = mutableMapOf<Long, Long>()
            val seenOldIds = mutableSetOf<Long>()
            for (i in 0 until habitArray.length()) {
                val h = habitArray.getJSONObject(i)
                val oldId = h.getLong("id")
                require(oldId > 0 && seenOldIds.add(oldId))
                val name = h.getString("name").trim()
                val category = h.optString("category", "Личное").trim().ifBlank { "Личное" }
                require(name.isNotBlank() && name.length <= 100 && category.length <= 60)
                val dayArray = h.getJSONArray("days")
                val days = (0 until dayArray.length()).map { dayArray.getInt(it) }.toSet()
                require(days.isNotEmpty() && days.all { it in 1..7 })
                val rawTime = h.optString("reminderTime", "")
                require(rawTime.isBlank() || rawTime.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$")))

                val values = ContentValues().apply {
                    put("name", name)
                    put("category", category)
                    put("days", days.sorted().joinToString(","))
                    put("archived", if (h.optBoolean("archived")) 1 else 0)
                    if (rawTime.isBlank()) putNull("reminder_time") else put("reminder_time", rawTime)
                }
                val existing = db.rawQuery(
                    "SELECT id FROM habits WHERE name=? AND category=?",
                    arrayOf(name, category)
                )
                val newId = if (existing.moveToFirst()) {
                    val existingId = existing.getLong(0)
                    db.update("habits", values, "id=?", arrayOf(existingId.toString()))
                    existingId
                } else db.insertOrThrow("habits", null, values)
                existing.close()
                ids[oldId] = newId
            }

            for (i in 0 until entryArray.length()) {
                val e = entryArray.getJSONObject(i)
                val mappedId = ids[e.getLong("habitId")] ?: continue
                val date = LocalDate.parse(e.getString("date"))
                val done = e.getBoolean("done")
                val values = ContentValues().apply {
                    put("habit_id", mappedId)
                    put("date", date.toString())
                    put("done", if (done) 1 else 0)
                }
                db.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
