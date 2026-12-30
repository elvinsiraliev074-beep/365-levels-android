package com.elvin.levels

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate

class ProgressWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context, manager, ids)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, ProgressWidgetProvider::class.java))
            updateAll(context, manager, ids)
        }

        private fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val db = LevelDatabase(context)
            val today = LocalDate.now()
            val active = db.habits().filter { today.dayOfWeek.value in it.days }
            val entries = db.entries()
            val done = active.count { habit ->
                entries.any { it.habitId == habit.id && it.date == today.toString() && it.done }
            }
            val views = RemoteViews(context.packageName, R.layout.widget_progress)
            views.setTextViewText(R.id.widget_title, "365 LEVELS")
            views.setTextViewText(R.id.widget_count, "$done / ${active.size} привычек")
            views.setProgressBar(R.id.widget_progress, active.size.coerceAtLeast(1), done, false)
            val open = PendingIntent.getActivity(
                context, 365, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            ids.forEach { manager.updateAppWidget(it, views) }
            db.close()
        }
    }
}