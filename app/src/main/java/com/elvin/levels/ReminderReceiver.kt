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

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("habit_id", -1L)
        if (id <= 0L) return
        val title = intent.getStringExtra("habit_name") ?: "Пора выполнить привычку"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("habit_reminders", "Напоминания о привычках", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            val notification = NotificationCompat.Builder(context, "habit_reminders")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("365 LEVELS")
                .setContentText(title)
                .setAutoCancel(true)
                .build()
            manager.notify(id.toInt(), notification)
        }
        val db = LevelDatabase(context)
        db.habits(true).firstOrNull { it.id == id }?.let { ReminderScheduler.scheduleNext(context, it) }
        db.close()
    }
}
