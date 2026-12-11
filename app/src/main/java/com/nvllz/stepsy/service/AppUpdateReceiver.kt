package com.nvllz.stepsy.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nvllz.stepsy.util.WidgetManager

class AppUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val serviceIntent = Intent(context, MotionService::class.java)
            context.startForegroundService(serviceIntent)
            // Redraw the widgets with the new version's layouts, even if counting is off.
            WidgetManager.updateAllWidgets(context, immediate = true)
        }
    }
}