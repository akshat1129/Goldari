package com.akshat.staffregister.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akshat.staffregister.data.backup.BackupFormatException
import com.akshat.staffregister.data.backup.BackupSnapshot
import com.akshat.staffregister.ui.common.rememberContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit

private const val STALE_AFTER_DAYS = 7L

@Composable
fun BackupSection() {
    val context = LocalContext.current
    val container = rememberContainer()
    val repo = container.backupRepository
    val scope = rememberCoroutineScope()
    val lastBackup by container.backupSettings.lastBackupAt.collectAsStateWithLifecycle()
    val safetyCopyAt by container.backupSettings.safetyCopyAt.collectAsStateWithLifecycle()

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<BackupSnapshot?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                try {
                    pending = repo.parseAndValidate(readText(context, uri))
                } catch (e: BackupFormatException) {
                    message = e.message
                } catch (e: Exception) {
                    message = "Could not read that file."
                } finally {
                    busy = false
                }
            }
        }
    }

    val daysSince = if (lastBackup == 0L) null
    else ChronoUnit.DAYS.between(Instant.ofEpochMilli(lastBackup), Instant.now())
    val stale = daysSince == null || daysSince >= STALE_AFTER_DAYS

    Column {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ListItem(
            headlineContent = { Text("Last backup") },
            supportingContent = {
                Text(
                    if (lastBackup == 0L) "No backup yet. If this phone is lost or reset, all records are lost."
                    else formatDateTime(lastBackup) + if (stale) " (${daysSince} days ago)" else "",
                    color = if (stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        ListItem(
            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) {
                scope.launch {
                    busy = true
                    try {
                        createAndShareBackup(context, container)
                    } catch (e: Exception) {
                        message = "Could not create the backup file."
                    } finally {
                        busy = false
                    }
                }
            },
            headlineContent = { Text("Back up now") },
            supportingContent = { Text("Creates a backup file you can save to Google Drive, send on WhatsApp or email") }
        )
        ListItem(
            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { picker.launch(arrayOf("*/*")) },
            headlineContent = { Text("Restore from backup file") },
            supportingContent = { Text("Replaces all data on this phone with a saved backup") }
        )
        if (safetyCopyAt > 0L) {
            ListItem(
                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) {
                    scope.launch {
                        busy = true
                        try {
                            pending = repo.parseAndValidate(repo.readSafetyCopy())
                        } catch (e: BackupFormatException) {
                            message = e.message
                        } catch (e: Exception) {
                            message = "Could not read the saved copy."
                        } finally {
                            busy = false
                        }
                    }
                },
                headlineContent = { Text("Undo last restore or delete") },
                supportingContent = {
                    Text("Brings back the data as it was on ${formatDateTime(safetyCopyAt)}, before the last restore or permanent delete")
                }
            )
        }
    }

    message?.let {
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }
        )
    }

    pending?.let { snapshot ->
        val manualEntries = snapshot.ledger.count { it.attendanceRecordId == null }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "Backup from ${formatDateTime(snapshot.createdAt)}:\n" +
                        "• ${snapshot.employees.size} employees\n" +
                        "• ${snapshot.attendance.size} attendance days\n" +
                        "• $manualEntries payments and advances\n\n" +
                        "Restoring replaces ALL data currently on this phone. If you are unsure, tap Cancel and use \"Back up now\" first."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch {
                        busy = true
                        message = try {
                            val summary = repo.restore(snapshot)
                            "Restored ${summary.employees} employees, ${summary.attendanceDays} attendance days and " +
                                "${summary.entries} payments." +
                                if (summary.wageLinkWarnings > 0)
                                    "\n\nNote: ${summary.wageLinkWarnings} days have a wage entry that doesn't match their attendance. Open those days in the register to review."
                                else ""
                        } catch (e: Exception) {
                            "Restore failed. Your existing data was not changed."
                        }
                        busy = false
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
        )
    }
}

private suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
        ?: throw java.io.IOException("Cannot open file")
}
