package com.elvin.levels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) {
            val db = LevelDatabase(context)
            db.rolloverDailyTasks(java.time.LocalDate.now())
            ReminderScheduler.scheduleAll(context, db)
            TaskReminderScheduler.scheduleAll(context, db)
            db.close()
        }
    }
}
