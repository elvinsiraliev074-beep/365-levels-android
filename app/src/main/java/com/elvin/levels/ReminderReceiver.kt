package com.elvin.levels

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("habit_reminders", "Напоминания о привычках", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val title = intent.getStringExtra("habit_name") ?: "Пора выполнить привычку"
        val notification = NotificationCompat.Builder(context, "habit_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("365 LEVELS")
            .setContentText(title)
            .setAutoCancel(true)
            .build()
        manager.notify(intent.getLongExtra("habit_id", 1L).toInt(), notification)
    }
}
