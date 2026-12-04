package com.akshat.staffregister.ui.settings

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.akshat.staffregister.AppContainer
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Creates a backup file and opens the share sheet (Drive, WhatsApp, email...). */
suspend fun createAndShareBackup(context: Context, container: AppContainer) {
    val file = container.backupRepository.exportToFile(File(context.cacheDir, "backups"))
    shareFile(context, file)
}

private fun shareFile(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, file.name)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Save or send backup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun formatDateTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()))

/** "never", "today", "yesterday" or "N days ago". */
fun backupStatusLabel(lastBackupAt: Long, now: Long = System.currentTimeMillis()): String {
    if (lastBackupAt <= 0) return "never"
    val days = (now - lastBackupAt) / 86_400_000L
    return when {
        days <= 0 -> "today"
        days == 1L -> "yesterday"
        else -> "$days days ago"
    }
}
