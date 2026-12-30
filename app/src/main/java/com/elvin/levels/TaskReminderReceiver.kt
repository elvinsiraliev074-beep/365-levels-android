package com.elvin.levels

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("task_id", -1L)
        if (id <= 0L) return
        val title = intent.getStringExtra("task_title") ?: "Пора выполнить задачу"
        val db = LevelDatabase(context)
        when (intent.action) {
            ACTION_DONE -> {
                val task = db.tasks().firstOrNull { it.id == id }
                db.setTaskDone(id, true)
                TaskReminderScheduler.cancel(context, id)
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(id.toInt())
                if (task != null && task.repeatDaily) {
                    val tomorrow = java.time.LocalDate.now().plusDays(1).toString()
                    val nextId = db.saveTask(null, task.title, task.details, tomorrow, task.dueTime, true, task.priority, task.reminderTime)
                    db.tasks().firstOrNull { it.id == nextId }?.let { TaskReminderScheduler.schedule(context, it) }
                }
                db.close()
                return
            }
            ACTION_SNOOZE -> {
                TaskReminderScheduler.snooze(context, id, title)
                db.close()
                return
            }
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("task_reminders", "Напоминания о задачах", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            val doneIntent = Intent(context, TaskReminderReceiver::class.java).setAction(ACTION_DONE)
                .putExtra("task_id", id).putExtra("task_title", title)
            val snoozeIntent = Intent(context, TaskReminderReceiver::class.java).setAction(ACTION_SNOOZE)
                .putExtra("task_id", id).putExtra("task_title", title)
            val donePending = android.app.PendingIntent.getBroadcast(context, (id % Int.MAX_VALUE).toInt() + 1, doneIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            val snoozePending = android.app.PendingIntent.getBroadcast(context, (id % Int.MAX_VALUE).toInt() + 2, snoozeIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            manager.notify(id.toInt(), NotificationCompat.Builder(context, "task_reminders")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("365 LEVELS")
                .setContentText(title)
                .setAutoCancel(true)
                .addAction(0, "Готово", donePending)
                .addAction(0, "Через 10 минут", snoozePending)
                .build())
        }
        db.close()
    }

    companion object {
        private const val ACTION_DONE = "com.elvin.levels.TASK_DONE"
        private const val ACTION_SNOOZE = "com.elvin.levels.TASK_SNOOZE"
    }
}
