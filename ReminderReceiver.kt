package com.personal.tiknotortak.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.personal.tiknotortak.data.AppDatabase
import com.personal.tiknotortak.sync.SupabaseSync
import com.personal.tiknotortak.widget.TikNotWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return

        when (intent.action) {
            ACTION_MARK_DONE -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = AppDatabase.getInstance(context).taskDao()
                        val existing = dao.getById(taskId)
                        if (existing != null) {
                            val updated = existing.copy(isDone = true, updatedAt = System.currentTimeMillis())
                            dao.upsert(updated)
                            ReminderScheduler.cancel(context, taskId)
                            NotificationHelper.cancelNotification(context, taskId)
                            SupabaseSync.pushTask(context, updated)
                            TikNotWidget().updateAll(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            else -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Hatırlatma"
                val note = intent.getStringExtra(EXTRA_NOTE) ?: ""
                NotificationHelper.showReminderNotification(context, taskId, title, note)
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER = "com.personal.tiknotortak.ACTION_TRIGGER"
        const val ACTION_MARK_DONE = "com.personal.tiknotortak.ACTION_MARK_DONE"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_NOTE = "extra_note"
    }
}
