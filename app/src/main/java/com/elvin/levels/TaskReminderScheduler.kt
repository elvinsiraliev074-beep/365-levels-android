package com.elvin.levels

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object TaskReminderScheduler {
    private fun requestCode(id: Long) = (100000 + (id % 1000000000L)).toInt()

    fun schedule(context: Context, task: TaskItem) {
        cancel(context, task.id)
        val raw = task.reminderTime ?: return
        if (task.done) return
        val time = runCatching { LocalTime.parse(raw) }.getOrNull() ?: return
        val date = runCatching { LocalDate.parse(task.dueDate) }.getOrNull() ?: return
        val at = LocalDateTime.of(date, time)
        if (!at.isAfter(LocalDateTime.now())) return
        val intent = Intent(context, TaskReminderReceiver::class.java)
            .putExtra("task_id", task.id).putExtra("task_title", task.title)
        val pending = PendingIntent.getBroadcast(context, requestCode(task.id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pending)
    }

    fun cancel(context: Context, id: Long) {
        val intent = Intent(context, TaskReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(context, requestCode(id), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
            pending.cancel()
        }
    }

    fun snooze(context: Context, id: Long, title: String) {\n        val intent = Intent(context, TaskReminderReceiver::class.java).putExtra("task_id", id).putExtra("task_title", title)\n        val pending = PendingIntent.getBroadcast(context, requestCode(id), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)\n        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager\n        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 10 * 60 * 1000L, pending)\n    }\n\n    fun scheduleAll(context: Context, db: LevelDatabase) {
        db.tasks().forEach { schedule(context, it) }
    }
}
