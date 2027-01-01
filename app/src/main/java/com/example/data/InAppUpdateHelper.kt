package com.example.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.util.Log
import androidx.core.content.IntentCompat
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "GitHubInAppUpdate"
private const val VERSION = "approved_version"
private const val DOWNLOAD = "download_id"
private const val SESSION = "session_id"
private const val ASKED = "permission_requested"

enum class UpdateFeedbackEvent {
    UP_TO_DATE, UPDATE_AVAILABLE, CHECK_FAILED, PERMISSION_NEEDED, UPDATE_CANCELLED, UPDATE_FAILED
}

data class InAppUpdateUiState(
    val isChecking: Boolean = false,
    val availableVersion: String? = null,
    val isDownloading: Boolean = false,
    val isInstalling: Boolean = false,
    val isDownloadedReadyToInstall: Boolean = false,
    val lastFeedback: UpdateFeedbackEvent? = null,
    val feedbackToken: Long? = null
) {
    val busy get() = isChecking || isDownloading || isInstalling
}

class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (id <= 0) return
        val result = goAsync()
        InAppUpdateController.get(context).downloadCompleted(id) { result.finish() }
    }
}

class UpdateResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        InAppUpdateController.get(context).installResult(intent) { result.finish() }
    }
}

// One process-wide queue serializes download broadcasts, activity resumes and installer results.
// Only a tap on Update can create an approved version. No URL is accepted from an intent.
class InAppUpdateController internal constructor(
    private val app: Context,
    private val findLatest: () -> UpdatePackage? = { latestUpdate() }
) {
    companion object {
        private var instance: InAppUpdateController? = null
        @Synchronized fun get(context: Context): InAppUpdateController =
            instance ?: InAppUpdateController(context.applicationContext).also { instance = it }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val prefs = app.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val downloads by lazy { app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }
    private val apk get() = File(app.cacheDir, "hisabkhata-update.apk")
    private val downloadId get() = prefs.getLong(DOWNLOAD, -1L)
    private val sessionId get() = prefs.getInt(SESSION, -1)
    private var runningSession = -1
    private var available: UpdatePackage? = null
    private val ui = MutableStateFlow(InAppUpdateUiState())
    val state = ui.asStateFlow()
    private val prompt = MutableStateFlow<Intent?>(null)
    val pendingPrompt = prompt.asStateFlow()

    // Dismissing a transient notice must not erase the result in Settings.
    fun acknowledgeFeedback(token: Long) = ui.update {
        if (it.feedbackToken == token) it.copy(feedbackToken = null) else it
    }

    fun checkForUpdates(manualCheck: Boolean) {
        if (ui.value.busy || ui.value.isDownloadedReadyToInstall) return
        enqueue {
            if (prefs.contains(VERSION)) {
                continueUpdate()
                if (prefs.contains(VERSION)) return@enqueue
            }
            ui.value = InAppUpdateUiState(isChecking = true)
            available = null
            val feedback = try {
                available = findLatest()
                if (available == null) UpdateFeedbackEvent.UP_TO_DATE else UpdateFeedbackEvent.UPDATE_AVAILABLE
            } catch (error: Exception) {
                Log.w(TAG, "Release check failed", error)
                UpdateFeedbackEvent.CHECK_FAILED
            }
            idle(feedback, announce = manualCheck || available != null)
        }
    }

    fun startAvailableUpdate() = enqueue {
        if (prefs.contains(VERSION)) {
            if (ui.value.isDownloadedReadyToInstall) continueUpdate(retry = true)
            return@enqueue
        }
        val update = available ?: return@enqueue
        ui.value = InAppUpdateUiState(isDownloading = true)
        apk.delete()
        val request = DownloadManager.Request(Uri.parse(update.url))
            .setTitle(app.getString(R.string.app_name))
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
        val id = downloads.enqueue(request)
        check(id > 0)
        check(prefs.edit().clear().putString(VERSION, update.version).putLong(DOWNLOAD, id).commit())
    }

    fun onResume() = enqueue { continueUpdate() }

    fun downloadCompleted(id: Long, done: () -> Unit) = enqueue(done) {
        // The public broadcast is a wake-up only. Re-query our persisted DownloadManager row.
        if (id == downloadId) continueUpdate()
    }

    private fun continueUpdate(retry: Boolean = false) {
        val version = prefs.getString(VERSION, null) ?: return
        if (!newerVersion(version, BuildConfig.VERSION_NAME)) {
            finish(null)
            return
        }
        val session = sessionId
        if (session >= 0) {
            if (runningSession == session) return
            // An installer dialog may outlive our process. Never replay a cancelled
            // confirmation automatically. A fresh tap can retry from the private APK.
            if (!retry) {
                ready(null)
                return
            }
            runCatching { app.packageManager.packageInstaller.abandonSession(session) }
            check(prefs.edit().remove(SESSION).commit())
        }
        if (downloadId > 0 && !stageDownload(downloadId)) return
        if (prompt.value != null) return
        ui.value = InAppUpdateUiState(isInstalling = true)
        verifyUpdate(app, apk, version)
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            if (!retry && prefs.getBoolean(ASKED, false)) {
                ready(UpdateFeedbackEvent.PERMISSION_NEEDED)
                return
            }
            check(prefs.edit().putBoolean(ASKED, true).commit())
            prompt.value = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
            return
        }
        commitUpdate(app, apk) { id ->
            check(prefs.edit().putInt(SESSION, id).commit())
            runningSession = id
        }
    }

    private fun stageDownload(id: Long): Boolean {
        val status = downloads.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        }
        check(status != DownloadManager.STATUS_FAILED)
        if (status != DownloadManager.STATUS_SUCCESSFUL) {
            ui.value = InAppUpdateUiState(isDownloading = true)
            return false
        }
        ParcelFileDescriptor.AutoCloseInputStream(downloads.openDownloadedFile(id)).use { input ->
            apk.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var size = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n == -1) break
                    size += n
                    check(size <= MAX_APK_SIZE)
                    output.write(buffer, 0, n)
                }
            }
        }
        check(prefs.edit().remove(DOWNLOAD).commit())
        runCatching { downloads.remove(id) }
        return true
    }

    fun installResult(intent: Intent, done: () -> Unit) = enqueue(done) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        if (id < 0 || id != sessionId) return@enqueue
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                runningSession = id
                ui.value = InAppUpdateUiState(isInstalling = true)
                prompt.value = requireNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java))
            }
            PackageInstaller.STATUS_SUCCESS -> finish(null)
            PackageInstaller.STATUS_FAILURE_ABORTED -> finish(UpdateFeedbackEvent.UPDATE_CANCELLED)
            else -> finish(UpdateFeedbackEvent.UPDATE_FAILED)
        }
    }

    // Consume once, only from a resumed Activity, including after the app was backgrounded.
    fun launchPrompt(intent: Intent, launch: (Intent) -> Unit) {
        if (!prompt.compareAndSet(intent, null)) return
        try {
            launch(intent)
        } catch (error: Exception) {
            Log.w(TAG, "Android install prompt unavailable", error)
            enqueue { finish(UpdateFeedbackEvent.UPDATE_FAILED) }
        }
    }

    private fun ready(event: UpdateFeedbackEvent?) {
        ui.value = InAppUpdateUiState(isDownloadedReadyToInstall = true, lastFeedback = event, feedbackToken = System.nanoTime())
    }

    private fun idle(event: UpdateFeedbackEvent?, announce: Boolean = true) {
        ui.value = InAppUpdateUiState(
            availableVersion = available?.version,
            lastFeedback = event,
            feedbackToken = if (announce && event != null) System.nanoTime() else null
        )
    }

    private fun finish(event: UpdateFeedbackEvent?) {
        val download = downloadId
        val session = sessionId
        if (download > 0) runCatching { downloads.remove(download) }
        if (session >= 0 && event != null) runCatching { app.packageManager.packageInstaller.abandonSession(session) }
        if (event == null) available = null
        prefs.edit().clear().commit()
        runningSession = -1
        prompt.value = null
        apk.delete()
        idle(event)
    }

    private fun enqueue(done: () -> Unit = {}, action: () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (error: Exception) {
                Log.w(TAG, "Could not complete app update", error)
                finish(UpdateFeedbackEvent.UPDATE_FAILED)
            } finally {
                done()
            }
        }
    }
}
