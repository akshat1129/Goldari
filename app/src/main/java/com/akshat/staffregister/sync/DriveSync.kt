package com.akshat.staffregister.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.akshat.staffregister.StaffApp
import com.akshat.staffregister.data.backup.DriveAuthException
import com.akshat.staffregister.data.backup.DriveRunResult
import com.akshat.staffregister.data.backup.DriveStore
import com.akshat.staffregister.domain.DriveFile
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Google sign-in for the app's own Drive area (drive.appdata: only files this app made). */
object DriveAuth {
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    fun request(): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    /**
     * An access token without showing anything, once the owner has signed in from Settings.
     * Throws [DriveAuthException] when the owner needs to sign in (again).
     */
    suspend fun token(context: Context): String {
        val result = try {
            Identity.getAuthorizationClient(context).authorize(request()).await()
        } catch (e: Exception) {
            throw DriveAuthException("Google sign-in is not available: ${e.message ?: "unknown error"}")
        }
        if (result.hasResolution()) throw DriveAuthException("Sign in to Google again in Settings → Backup.")
        return result.accessToken ?: throw DriveAuthException("Google did not give access to Drive.")
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

/** Google Drive REST (v3) in the appDataFolder, with plain HTTPS: no extra library. */
class HttpDriveStore(private val token: suspend () -> String) : DriveStore {
    private val api = "https://www.googleapis.com/drive/v3/files"

    override suspend fun list(): List<DriveFile> {
        val json = JSONObject(
            call("GET", "$api?spaces=appDataFolder&pageSize=200&fields=files(id,name,createdTime)&orderBy=createdTime%20desc")
        )
        val files = json.optJSONArray("files") ?: return emptyList()
        return (0 until files.length()).map { i ->
            val f = files.getJSONObject(i)
            DriveFile(f.getString("id"), f.getString("name"), Instant.parse(f.getString("createdTime")).toEpochMilli())
        }
    }

    override suspend fun upload(name: String, text: String): DriveFile {
        val boundary = "staff-register-" + UUID.randomUUID()
        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put("appDataFolder"))
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json\r\n\r\n$text\r\n--$boundary--\r\n"
        val res = JSONObject(
            call(
                "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,createdTime",
                body.toByteArray(Charsets.UTF_8), "multipart/related; boundary=$boundary"
            )
        )
        return DriveFile(res.getString("id"), res.getString("name"), Instant.parse(res.getString("createdTime")).toEpochMilli())
    }

    override suspend fun download(id: String): String = call("GET", "$api/$id?alt=media")

    override suspend fun delete(id: String) {
        call("DELETE", "$api/$id")
    }

    private suspend fun call(method: String, url: String, body: ByteArray? = null, contentType: String? = null): String {
        val bearer = token()
        return withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 20_000
                conn.readTimeout = 60_000
                conn.setRequestProperty("Authorization", "Bearer $bearer")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", contentType)
                    conn.setFixedLengthStreamingMode(body.size)
                    conn.outputStream.use { it.write(body) }
                }
                val code = conn.responseCode
                val text = (if (code < 400) conn.inputStream else conn.errorStream)?.use { it.bufferedReader().readText() } ?: ""
                when {
                    code == 401 || (code == 403 && text.contains("insufficient", ignoreCase = true)) ->
                        throw DriveAuthException("Sign in to Google again in Settings → Backup.")
                    code >= 500 || code == 429 -> throw IOException("Drive is busy ($code)")
                    code >= 400 -> throw IllegalStateException("Drive refused the request ($code)")
                }
                text
            } finally {
                conn.disconnect()
            }
        }
    }
}

/** The background job: one Drive backup. Waits for the internet and retries by itself. */
class DriveBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as StaffApp).container
        if (!container.driveSettings.enabled) return Result.success()
        val store = HttpDriveStore { DriveAuth.token(applicationContext) }
        return when (container.driveBackup.backUp(store)) {
            DriveRunResult.DONE -> Result.success()
            DriveRunResult.RETRY -> if (runAttemptCount < 5) Result.retry() else Result.failure()
            DriveRunResult.FAILED -> Result.failure()
        }
    }
}

/** When Drive backups run: once a day, 15 minutes after a burst of changes settles, and on request. */
object DriveScheduler {
    private const val DAILY = "drive-backup-daily"
    private const val AFTER_CHANGE = "drive-backup-after-change"
    private const val NOW = "drive-backup-now"
    const val SETTLE_MINUTES = 15L

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            listOf(DAILY, AFTER_CHANGE, NOW).forEach { wm.cancelUniqueWork(it) }
            return
        }
        val daily = PeriodicWorkRequestBuilder<DriveBackupWorker>(1, TimeUnit.DAYS)
            .setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, daily)
    }

    /** Each change pushes the run back, so a busy hour of entries gives one upload, after it settles. */
    fun afterChange(context: Context) {
        val work = OneTimeWorkRequestBuilder<DriveBackupWorker>()
            .setInitialDelay(SETTLE_MINUTES, TimeUnit.MINUTES)
            .setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(AFTER_CHANGE, ExistingWorkPolicy.REPLACE, work)
    }

    fun now(context: Context) {
        val work = OneTimeWorkRequestBuilder<DriveBackupWorker>()
            .setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, work)
    }
}
