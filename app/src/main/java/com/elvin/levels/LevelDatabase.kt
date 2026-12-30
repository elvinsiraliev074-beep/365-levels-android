package com.elvin.levels

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

data class Habit(val id: Long, val name: String, val category: String, val days: Set<Int>, val archived: Boolean)
data class Entry(val habitId: Long, val date: String, val done: Boolean)

class LevelDatabase(context: Context) : SQLiteOpenHelper(context, "levels.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE habits(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, category TEXT NOT NULL, days TEXT NOT NULL, archived INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE entries(habit_id INTEGER NOT NULL, date TEXT NOT NULL, done INTEGER NOT NULL, PRIMARY KEY(habit_id,date), FOREIGN KEY(habit_id) REFERENCES habits(id) ON DELETE CASCADE)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun habits(includeArchived: Boolean = false): List<Habit> {
        val out = mutableListOf<Habit>()
        val where = if (includeArchived) null else "archived=0"
        readableDatabase.query("habits", null, where, null, null, null, "id DESC").use { c ->
            while (c.moveToNext()) out += Habit(c.getLong(0), c.getString(1), c.getString(2),
                c.getString(3).split(",").mapNotNull { it.toIntOrNull() }.toSet(), c.getInt(4) == 1)
        }
        return out
    }
    fun save(id: Long?, name: String, category: String, days: Set<Int>) {
        val v = ContentValues().apply { put("name", name.trim()); put("category", category); put("days", days.sorted().joinToString(",")) }
        return if (id == null) writableDatabase.insert("habits", null, v) else { writableDatabase.update("habits", v, "id=?", arrayOf(id.toString())); id }
    }
    fun archive(id: Long, archived: Boolean) { writableDatabase.update("habits", ContentValues().apply { put("archived", if (archived) 1 else 0) }, "id=?", arrayOf(id.toString())) }
    fun delete(id: Long) { writableDatabase.delete("habits", "id=?", arrayOf(id.toString())) }
    fun entries(): List<Entry> {
        val out = mutableListOf<Entry>()
        readableDatabase.rawQuery("SELECT habit_id,date,done FROM entries", null).use { c ->
            while (c.moveToNext()) out += Entry(c.getLong(0), c.getString(1), c.getInt(2) == 1)
        }
        return out
    }
    fun mark(id: Long, date: LocalDate, done: Boolean) {
        val habit = habits(true).firstOrNull { it.id == id } ?: return
        if (date.dayOfWeek.value !in habit.days) return
        val v = ContentValues().apply { put("habit_id", id); put("date", date.toString()); put("done", if (done) 1 else 0) }
        writableDatabase.insertWithOnConflict("entries", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun backup(): String {
        val root = JSONObject()
        val hs = JSONArray()
        habits(true).forEach { h -> hs.put(JSONObject().put("id",h.id).put("name",h.name).put("category",h.category).put("days",JSONArray(h.days.sorted())).put("archived",h.archived).put("reminderTime",h.reminderTime)) }
        val es = JSONArray()
        entries().forEach { e -> es.put(JSONObject().put("habitId",e.habitId).put("date",e.date).put("done",e.done)) }
        return root.put("format",1).put("habits",hs).put("entries",es).toString(2)
    }
    fun restore(json: String) {
        val root = JSONObject(json)
        require(root.getInt("format") == 1)
        val hs = root.getJSONArray("habits"); val es = root.getJSONArray("entries")
        require(hs.length() <= 1000 && es.length() <= 100000)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val ids = mutableMapOf<Long,Long>()
            for (i in 0 until hs.length()) {
                val h = hs.getJSONObject(i); val old = h.getLong("id")
                val daysArray = h.getJSONArray("days")
                val days = (0 until daysArray.length()).map { daysArray.getInt(it) }.filter { it in 1..7 }.toSet()
                require(h.getString("name").isNotBlank() && days.isNotEmpty())
                val v = ContentValues().apply { put("name",h.getString("name")); put("category",h.optString("category","Other")); put("days",days.joinToString(",")); put("archived",if(h.optBoolean("archived")) 1 else 0); val time=h.optString("reminderTime",""); if(time.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))) put("reminder_time",time) }
                val existing = db.rawQuery("SELECT id FROM habits WHERE name=? AND category=?", arrayOf(h.getString("name"),h.optString("category","Other")))
                val newId = if (existing.moveToFirst()) {
                    val existingId = existing.getLong(0)
                    db.update("habits", v, "id=?", arrayOf(existingId.toString()))
                    existingId
                } else db.insert("habits",null,v)
                existing.close()
                require(newId > 0)
                ids[old]=newId
            }
            for (i in 0 until es.length()) {
                val e=es.getJSONObject(i); val mapped=ids[e.getLong("habitId")] ?: continue
                val date=LocalDate.parse(e.getString("date")); val v=ContentValues().apply { put("habit_id",mapped); put("date",date.toString()); put("done",if(e.getBoolean("done")) 1 else 0) }
                db.insertWithOnConflict("entries",null,v,SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}
