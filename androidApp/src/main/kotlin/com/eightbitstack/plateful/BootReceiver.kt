package com.eightbitstack.plateful

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms don't survive a reboot, and an update can rename the class they start, so re-sync them from persisted state. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        AndroidContext.applicationContext = context.applicationContext
        val state = PlatefulRepository().state
        ReminderScheduler.sync(context, state)
        ConnectorJob.schedule(context)
    }
}
