package com.personal.tiknotortak.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.tiknotortak.data.AppDatabase
import com.personal.tiknotortak.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        SyncWorker.enqueue(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppDatabase.getInstance(context)
                    .taskDao()
                    .getScheduledActive()
                    .forEach { ReminderScheduler.schedule(context, it) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
