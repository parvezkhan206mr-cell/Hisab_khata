package com.example.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File

private const val TAG = "GitHubInAppUpdate"
private const val RELEASE_API = "https://api.github.com/repos/parvezkhan206mr-cell/Hisab_khata/releases/latest"

enum class UpdateFeedbackEvent {
    UP_TO_DATE, UPDATE_AVAILABLE, UPDATE_READY_TO_INSTALL,
    PLAY_STORE_UNAVAILABLE, UPDATE_CANCELLED, UPDATE_FAILED
}

data class InAppUpdateUiState(
    val isChecking: Boolean = false,
    val updateAvailable: Boolean = false,
    val availableVersionCode: Int? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float? = null,
    val isDownloadedReadyToInstall: Boolean = false,
    val lastFeedback: UpdateFeedbackEvent? = null,
    val feedbackToken: Long = 0L
)

class InAppUpdateController(context: Context) {
    private val appContext = context.applicationContext
    private val downloadManager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private var latestApkUrl: String? = null
    private var downloadId: Long? = null
    private var listenerRegistered = false
    private val _state = MutableStateFlow(InAppUpdateUiState())
    val state: StateFlow<InAppUpdateUiState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != downloadId) return
            val query = DownloadManager.Query().setFilterById(id)
            downloadManager.query(query).use { cursor ->
                if (!cursor.moveToFirst()) return
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    _state.update { it.copy(isDownloading = false, downloadProgress = 1f, isDownloadedReadyToInstall = true, lastFeedback = UpdateFeedbackEvent.UPDATE_READY_TO_INSTALL, feedbackToken = System.nanoTime()) }
                    installDownloadedApk()
                } else {
                    _state.update { it.copy(isDownloading = false, lastFeedback = UpdateFeedbackEvent.UPDATE_FAILED, feedbackToken = System.nanoTime()) }
                }
            }
        }
    }

    fun registerListener() {
        if (listenerRegistered) return
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else @Suppress("DEPRECATION") appContext.registerReceiver(receiver, filter)
            listenerRegistered = true
        }.onFailure { Log.w(TAG, "Receiver registration failed", it) }
    }

    fun unregisterListener() {
        if (listenerRegistered) {
            runCatching { appContext.unregisterReceiver(receiver) }
            listenerRegistered = false
        }
    }

    fun checkForUpdates(
        manualCheck: Boolean,
        autoStartImmediate: Boolean = false,
        launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    ) {
        if (_state.value.isChecking) return
        _state.update { it.copy(isChecking = true) }
        Thread {
            try {
                val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "HisabKhata-Android")
                }
                val release = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                connection.disconnect()
                val assets = release.getJSONArray("assets")
                var apk: String? = null
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", true)) {
                        apk = asset.optString("browser_download_url").takeIf { it.startsWith("https://") }
                        if (apk != null) break
                    }
                }
                val tag = release.optString("tag_name").removePrefix("v").removeSuffix("-build")
                val current = appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName.orEmpty()
                if (apk.isNullOrBlank()) {
                    _state.update { it.copy(isChecking = false, lastFeedback = if (manualCheck) UpdateFeedbackEvent.UPDATE_FAILED else it.lastFeedback, feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken) }
                } else if (tag == current || tag.isBlank()) {
                    _state.update { it.copy(isChecking = false, updateAvailable = false, latestApkUrl = null, lastFeedback = if (manualCheck) UpdateFeedbackEvent.UP_TO_DATE else it.lastFeedback, feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken) }
                } else {
                    latestApkUrl = apk
                    _state.update { it.copy(isChecking = false, updateAvailable = true, availableVersionCode = null, lastFeedback = if (manualCheck) UpdateFeedbackEvent.UPDATE_AVAILABLE else it.lastFeedback, feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken) }
                }
            } catch (error: Exception) {
                Log.w(TAG, "GitHub release check failed", error)
                _state.update { it.copy(isChecking = false, lastFeedback = if (manualCheck) UpdateFeedbackEvent.UPDATE_FAILED else it.lastFeedback, feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken) }
            }
        }.start()
    }

    fun startAvailableUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val url = latestApkUrl
        if (url.isNullOrBlank()) {
            checkForUpdates(manualCheck = true)
            return
        }
        runCatching {
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle("HisabKhata update")
                .setDescription("Downloading the latest APK")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, "hisabkhata-update.apk")
            downloadId = downloadManager.enqueue(request)
            _state.update { it.copy(isDownloading = true, downloadProgress = null, lastFeedback = null) }
        }.onFailure {
            Log.w(TAG, "APK download could not start", it)
            _state.update { it.copy(isDownloading = false, lastFeedback = UpdateFeedbackEvent.UPDATE_FAILED, feedbackToken = System.nanoTime()) }
        }
    }

    fun completeFlexibleUpdate() = installDownloadedApk()

    private fun installDownloadedApk() {
        val id = downloadId ?: return
        val query = DownloadManager.Query().setFilterById(id)
        downloadManager.query(query).use { cursor ->
            if (!cursor.moveToFirst()) return
            val uriString = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            val file = File(Uri.parse(uriString).path ?: return)
            if (!file.exists()) return
            if (android.os.Build.VERSION.SDK_INT >= 26 && !appContext.packageManager.canRequestPackageInstalls()) {
                val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${appContext.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(settings)
                return
            }
            val contentUri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val install = Intent(Intent.ACTION_VIEW).setDataAndType(contentUri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            appContext.startActivity(install)
        }
    }

    fun onUpdateFlowResult(resultCode: Int) {
        if (resultCode != android.app.Activity.RESULT_OK) {
            _state.update { it.copy(isDownloading = false, lastFeedback = UpdateFeedbackEvent.UPDATE_CANCELLED, feedbackToken = System.nanoTime()) }
        }
    }

    fun clearFeedback() { _state.update { it.copy(lastFeedback = null) } }
}
