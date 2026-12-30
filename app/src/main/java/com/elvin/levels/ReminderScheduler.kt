package com.elvin.levels

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    fun scheduleNext(context: Context, habit: Habit) {
        cancel(context, habit.id)
        val rawTime = habit.reminderTime ?: return
        if (habit.archived) return
        val time = runCatching { LocalTime.parse(rawTime) }.getOrNull() ?: return
        val now = LocalDateTime.now()
        var candidate: LocalDateTime? = null
        for (offset in 0..7) {
            val date = LocalDate.now().plusDays(offset.toLong())
            if (date.dayOfWeek.value !in habit.days) continue
            val next = LocalDateTime.of(date, time)
            if (next.isAfter(now)) { candidate = next; break }
        }
        val next = candidate ?: return
        val intent = Intent(context, ReminderReceiver::class.java).putExtra("habit_id", habit.id).putExtra("habit_name", habit.name)
        val pending = PendingIntent.getBroadcast(context, habit.id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pending)
    }

    fun cancel(context: Context, id: Long) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(context, id.toInt(), intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
            pending.cancel()
        }
    }

    fun scheduleAll(context: Context, db: LevelDatabase) {
        db.habits(true).forEach { habit -> if (habit.archived) cancel(context, habit.id) else scheduleNext(context, habit) }
    }
}
