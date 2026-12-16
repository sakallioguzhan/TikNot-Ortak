package com.personal.tiknotortak.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.personal.tiknotortak.MainActivity
import com.personal.tiknotortak.data.AppDatabase
import com.personal.tiknotortak.data.SharedTaskEntity
import com.personal.tiknotortak.data.SyncPrefs
import com.personal.tiknotortak.notifications.NotificationHelper
import com.personal.tiknotortak.notifications.ReminderScheduler
import com.personal.tiknotortak.sync.SupabaseSync
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TaskIdKey = ActionParameters.Key<String>("task_id")

class TikNotWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TikNotWidget()
}

class TikNotWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val config = SyncPrefs.load(context)
        val items = AppDatabase.getInstance(context).taskDao().getWidgetTasks(config.myRole)
        provideContent {
            GlanceTheme {
                WidgetContent(items = items, myRole = config.myRole)
            }
        }
    }
}

@Composable
private fun WidgetContent(items: List<SharedTaskEntity>, myRole: String) {
    val timeFormatter = SimpleDateFormat("dd MMM HH:mm", Locale("tr", "TR"))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TikNot Ortak (${items.size})",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity<MainActivity>())
            )
            Text(
                text = " ↻ ",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .padding(horizontal = 4.dp)
                    .clickable(actionRunCallback<RefreshWidgetAction>())
            )
            Text(
                text = " + Ekle ",
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable(actionStartActivity<MainActivity>())
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        if (items.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Sana atanmış aktif madde yok ✓",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(items, itemId = { it.id.hashCode().toLong() }) { item ->
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(GlanceTheme.colors.secondaryContainer)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clickable(
                                    actionRunCallback<MarkDoneWidgetAction>(
                                        actionParametersOf(TaskIdKey to item.id)
                                    )
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "○",
                                style = TextStyle(
                                    color = GlanceTheme.colors.primary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = item.title,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onSecondaryContainer,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                val subtitle = buildString {
                                    append(if (item.assignee == "BOTH") "İkimiz" else if (item.assignee == myRole) "Bana" else "Eşime")
                                    item.reminderTimeMillis?.let {
                                        append(" · ")
                                        append(timeFormatter.format(Date(it)))
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class MarkDoneWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[TaskIdKey] ?: return
        val dao = AppDatabase.getInstance(context).taskDao()
        val existing = dao.getById(taskId) ?: return
        val updated = existing.copy(isDone = true, updatedAt = System.currentTimeMillis())
        dao.upsert(updated)
        ReminderScheduler.cancel(context, taskId)
        NotificationHelper.cancelNotification(context, taskId)
        SupabaseSync.pushTask(context, updated)
        TikNotWidget().updateAll(context)
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        SupabaseSync.syncAll(context, notifyNewPartnerTasks = false)
    }
}
