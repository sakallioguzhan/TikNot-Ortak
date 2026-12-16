package com.personal.tiknotortak

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import com.personal.tiknotortak.data.AppDatabase
import com.personal.tiknotortak.data.SharedTaskEntity
import com.personal.tiknotortak.data.SyncConfig
import com.personal.tiknotortak.data.SyncPrefs
import com.personal.tiknotortak.notifications.NotificationHelper
import com.personal.tiknotortak.notifications.ReminderScheduler
import com.personal.tiknotortak.sync.SupabaseSync
import com.personal.tiknotortak.sync.SyncWorker
import com.personal.tiknotortak.widget.TikNotWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TaskFilter(val label: String) {
    ALL("Tümü"),
    ME("Bana"),
    PARTNER("Eşime"),
    BOTH("İkimize"),
    MARKET("Market")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        SyncWorker.enqueue(this)

        setContent {
            TikNotOrtakTheme {
                TikNotOrtakApp()
            }
        }
    }
}

@Composable
private fun TikNotOrtakTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(primary = Color(0xFF2DD4BF), secondary = Color(0xFF5EEAD4))
        else -> lightColorScheme(primary = Color(0xFF0F766E), secondary = Color(0xFF14B8A6))
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TikNotOrtakApp() {
    val context = LocalContext.current
    val dao = remember { AppDatabase.getInstance(context).taskDao() }
    val tasks by dao.observeVisible().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(SyncPrefs.load(context)) }
    var filter by remember { mutableStateOf(TaskFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(!config.isConfigured) }
    var syncStatus by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun triggerSync() {
        if (!config.isConfigured) return
        scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) { syncStatus = "Eşitleniyor..." }
            val result = SupabaseSync.syncAll(context, notifyNewPartnerTasks = false)
            withContext(Dispatchers.Main) {
                syncStatus = if (result.isSuccess) "Güncel" else "Çevrimdışı"
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        triggerSync()
    }

    val filtered = remember(tasks, filter, config) {
        when (filter) {
            TaskFilter.ALL -> tasks
            TaskFilter.ME -> tasks.filter { it.assignee == config.myRole || it.assignee == "BOTH" }
            TaskFilter.PARTNER -> tasks.filter { it.assignee == config.partnerRole }
            TaskFilter.BOTH -> tasks.filter { it.assignee == "BOTH" }
            TaskFilter.MARKET -> tasks.filter { it.category == "market" }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("TikNot Ortak", fontWeight = FontWeight.Bold)
                        val sub = if (config.isConfigured) {
                            "Oda: ${config.roomCode} · Kişi ${config.myRole}" +
                                if (syncStatus.isNotBlank()) " · $syncStatus" else ""
                        } else {
                            "Yerel mod (Ayarlardan eşleştir)"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { triggerSync() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Eşitle")
                    }
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Ayarlar")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Görev ekle")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                TaskFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Bu görünümde görev yok. + ile ekleyebilirsin.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        TaskRow(
                            item = item,
                            myRole = config.myRole,
                            onToggle = { checked ->
                                scope.launch(Dispatchers.IO) {
                                    val updated = item.copy(
                                        isDone = checked,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                    dao.upsert(updated)
                                    if (checked) {
                                        ReminderScheduler.cancel(context, item.id)
                                        NotificationHelper.cancelNotification(context, item.id)
                                    } else {
                                        ReminderScheduler.schedule(context, updated)
                                    }
                                    SupabaseSync.pushTask(context, updated)
                                    TikNotWidget().updateAll(context)
                                }
                            },
                            onDelete = {
                                scope.launch(Dispatchers.IO) {
                                    val updated = item.copy(
                                        deleted = true,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                    dao.upsert(updated)
                                    ReminderScheduler.cancel(context, item.id)
                                    NotificationHelper.cancelNotification(context, item.id)
                                    SupabaseSync.pushTask(context, updated)
                                    TikNotWidget().updateAll(context)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            config = config,
            onDismiss = { showAddDialog = false },
            onSave = { title, note, assignee, category, reminderMillis ->
                showAddDialog = false
                scope.launch(Dispatchers.IO) {
                    val entity = SharedTaskEntity(
                        roomCode = config.roomCode,
                        title = title,
                        note = note,
                        assignee = assignee,
                        category = category,
                        createdBy = config.myRole,
                        reminderTimeMillis = reminderMillis,
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsert(entity)
                    if (assignee == config.myRole || assignee == "BOTH") {
                        ReminderScheduler.schedule(context, entity)
                    }
                    SupabaseSync.pushTask(context, entity)
                    TikNotWidget().updateAll(context)
                }
            }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            current = config,
            onDismiss = { showSettingsDialog = false },
            onSave = { newConfig ->
                SyncPrefs.save(context, newConfig)
                config = newConfig
                showSettingsDialog = false
                triggerSync()
            }
        )
    }
}

@Composable
private fun TaskRow(
    item: SharedTaskEntity,
    myRole: String,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("tr", "TR")) }
    val assigneeText = when (item.assignee) {
        "BOTH" -> "İkimize"
        myRole -> "Bana"
        else -> "Eşime"
    }
    val categoryText = when (item.category) {
        "market" -> " · Market"
        "rutin" -> " · Rutin"
        else -> ""
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isDone) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.isDone, onCheckedChange = onToggle)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                )
                if (item.note.isNotBlank()) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$assigneeText$categoryText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    item.reminderTimeMillis?.let { millis ->
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.height(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatter.format(Date(millis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Sil",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    config: SyncConfig,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long?) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var assignee by remember { mutableStateOf("BOTH") }
    var category by remember { mutableStateOf("genel") }
    var reminderMillis by remember { mutableStateOf<Long?>(null) }
    val formatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("tr", "TR")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Ortak Görev") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Başlık") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Kısa not (isteğe bağlı)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        config.myRole to "Bana",
                        config.partnerRole to "Eşime",
                        "BOTH" to "İkimize"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = assignee == code,
                            onClick = { assignee = code },
                            label = { Text(label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "genel" to "Genel",
                        "market" to "Market",
                        "rutin" to "Rutin"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = category == code,
                            onClick = { category = code },
                            label = { Text(label) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            val now = Calendar.getInstance()
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            val cal = Calendar.getInstance().apply {
                                                set(y, m, d, h, min, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            reminderMillis = cal.timeInMillis
                                        },
                                        now.get(Calendar.HOUR_OF_DAY),
                                        now.get(Calendar.MINUTE),
                                        true
                                    ).show()
                                },
                                now.get(Calendar.YEAR),
                                now.get(Calendar.MONTH),
                                now.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                    ) {
                        Icon(Icons.Default.Alarm, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(reminderMillis?.let { formatter.format(Date(it)) } ?: "Saat ekle")
                    }
                    if (reminderMillis != null) {
                        TextButton(onClick = { reminderMillis = null }) { Text("Sil") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = { onSave(title.trim(), note.trim(), assignee, category, reminderMillis) }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
private fun SettingsDialog(
    current: SyncConfig,
    onDismiss: () -> Unit,
    onSave: (SyncConfig) -> Unit
) {
    val context = LocalContext.current
    var url by remember { mutableStateOf(current.supabaseUrl) }
    var key by remember { mutableStateOf(current.anonKey) }
    var room by remember { mutableStateOf(current.roomCode) }
    var role by remember { mutableStateOf(current.myRole) }
    var pwaUrl by remember { mutableStateOf(current.pwaUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Supabase Ortak Oda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Supabase URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Supabase Anon Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Ortak Oda Kodu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = role == "A", onClick = { role = "A" }, label = { Text("Ben Kişi A") })
                    FilterChip(selected = role == "B", onClick = { role = "B" }, label = { Text("Ben Kişi B") })
                }
                OutlinedTextField(
                    value = pwaUrl,
                    onValueChange = { pwaUrl = it },
                    label = { Text("iPhone PWA Adresi (davet için)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (url.isNotBlank() && key.isNotBlank() && room.isNotBlank() && pwaUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val inviteRole = if (role == "A") "B" else "A"
                            val base = pwaUrl.trim().trimEnd('/')
                            val link = "$base/?url=${URLEncoder.encode(url.trim(), "UTF-8")}" +
                                "&key=${URLEncoder.encode(key.trim(), "UTF-8")}" +
                                "&room=${URLEncoder.encode(room.trim(), "UTF-8")}&role=$inviteRole"
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("TikNot Davet", link))
                            Toast.makeText(context, "Eşin için davet linki kopyalandı", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Eşim için davet linki kopyala")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(SyncConfig(url, key, room, role, pwaUrl)) }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}
