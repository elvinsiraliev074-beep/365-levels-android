package com.elvin.levels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Reminder rescheduling will be enabled when per-habit reminder times are added to the data model.
    }
}
