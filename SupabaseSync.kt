package com.personal.tiknotortak.sync

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.personal.tiknotortak.data.AppDatabase
import com.personal.tiknotortak.data.SharedTaskEntity
import com.personal.tiknotortak.data.SyncConfig
import com.personal.tiknotortak.data.SyncPrefs
import com.personal.tiknotortak.notifications.NotificationHelper
import com.personal.tiknotortak.notifications.ReminderScheduler
import com.personal.tiknotortak.widget.TikNotWidget
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object SupabaseSync {
    suspend fun pushTask(context: Context, task: SharedTaskEntity): Boolean {
        val config = SyncPrefs.load(context)
        if (!config.isConfigured) return false
        return runCatching {
            val endpoint = "${config.supabaseUrl}/rest/v1/shared_tasks"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                applyHeaders(config)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates")
            }
            val payload = JSONObject().apply {
                put("id", task.id)
                put("room_code", config.roomCode)
                put("title", task.title)
                put("note", task.note)
                put("assignee", task.assignee)
                put("category", task.category)
                put("created_by", task.createdBy)
                put("is_done", task.isDone)
                if (task.reminderTimeMillis != null) {
                    put("reminder_time_millis", task.reminderTimeMillis)
                } else {
                    put("reminder_time_millis", JSONObject.NULL)
                }
                put("updated_at", task.updatedAt)
                put("deleted", task.deleted)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)
    }

    suspend fun syncAll(context: Context, notifyNewPartnerTasks: Boolean): Result<Int> {
        val config = SyncPrefs.load(context)
        if (!config.isConfigured) return Result.success(0)

        return runCatching {
            val dao = AppDatabase.getInstance(context).taskDao()
            val localMap = dao.getAllRaw().associateBy { it.id }

            val encodedRoom = URLEncoder.encode(config.roomCode, "UTF-8")
            val endpoint = "${config.supabaseUrl}/rest/v1/shared_tasks?room_code=eq.$encodedRoom&select=*"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                applyHeaders(config)
            }
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                conn.disconnect()
                error("Supabase HTTP $responseCode")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val array = JSONArray(body)
            val remoteList = mutableListOf<SharedTaskEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                remoteList.add(
                    SharedTaskEntity(
                        id = obj.getString("id"),
                        roomCode = obj.optString("room_code", config.roomCode),
                        title = obj.getString("title"),
                        note = obj.optString("note", ""),
                        assignee = obj.optString("assignee", "BOTH"),
                        category = obj.optString("category", "genel"),
                        createdBy = obj.optString("created_by", "A"),
                        isDone = obj.optBoolean("is_done", false),
                        reminderTimeMillis = if (obj.isNull("reminder_time_millis")) null else obj.getLong("reminder_time_millis"),
                        updatedAt = obj.optLong("updated_at", 0L),
                        deleted = obj.optBoolean("deleted", false)
                    )
                )
            }

            val remoteMap = remoteList.associateBy { it.id }
            val toUpsertLocally = mutableListOf<SharedTaskEntity>()

            for (remote in remoteList) {
                val local = localMap[remote.id]
                if (local == null || remote.updatedAt >= local.updatedAt) {
                    toUpsertLocally.add(remote)
                    if (local == null &&
                        notifyNewPartnerTasks &&
                        !remote.deleted &&
                        !remote.isDone &&
                        remote.createdBy == config.partnerRole &&
                        (remote.assignee == config.myRole || remote.assignee == "BOTH")
                    ) {
                        NotificationHelper.showPartnerAssignedNotification(context, remote)
                    }
                    if (!remote.deleted && !remote.isDone &&
                        (remote.assignee == config.myRole || remote.assignee == "BOTH")
                    ) {
                        ReminderScheduler.schedule(context, remote)
                    } else {
                        ReminderScheduler.cancel(context, remote.id)
                    }
                }
            }

            if (toUpsertLocally.isNotEmpty()) {
                dao.upsertAll(toUpsertLocally)
            }

            // Push newer local items to Supabase
            for (local in localMap.values) {
                val remote = remoteMap[local.id]
                if (remote == null || local.updatedAt > remote.updatedAt) {
                    pushTask(context, local.copy(roomCode = config.roomCode))
                }
            }

            TikNotWidget().updateAll(context)
            remoteList.size
        }
    }

    private fun HttpURLConnection.applyHeaders(config: SyncConfig) {
        setRequestProperty("apikey", config.anonKey)
        setRequestProperty("Authorization", "Bearer ${config.anonKey}")
        setRequestProperty("x-room-code", config.roomCode)
    }
}
