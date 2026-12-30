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
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("task_reminders", "Напоминания о задачах", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            manager.notify((id % Int.MAX_VALUE).toInt(), NotificationCompat.Builder(context, "task_reminders")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("365 LEVELS")
                .setContentText(title)
                .setAutoCancel(true)
                .build())
        }
    }
}
