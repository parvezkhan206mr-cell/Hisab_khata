package com.example.data

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val TAG = "InAppUpdate"
private const val IMMEDIATE_PRIORITY_THRESHOLD = 4
private const val IMMEDIATE_STALENESS_DAYS_THRESHOLD = 7

enum class UpdateFeedbackEvent {
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    UPDATE_READY_TO_INSTALL,
    PLAY_STORE_UNAVAILABLE,
    UPDATE_CANCELLED,
    UPDATE_FAILED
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

    private val appUpdateManager: AppUpdateManager =
        AppUpdateManagerFactory.create(context.applicationContext)

    private var cachedAppUpdateInfo: AppUpdateInfo? = null
    private var preferredUpdateType: Int = AppUpdateType.FLEXIBLE
    private var listenerRegistered = false

    private val _state = MutableStateFlow(InAppUpdateUiState())
    val state: StateFlow<InAppUpdateUiState> = _state.asStateFlow()

    private val installStateListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.PENDING -> {
                _state.update {
                    it.copy(
                        isDownloading = true,
                        downloadProgress = null,
                        isDownloadedReadyToInstall = false
                    )
                }
            }

            InstallStatus.DOWNLOADING -> {
                val total = installState.totalBytesToDownload()
                val progress = if (total > 0L) {
                    (installState.bytesDownloaded().toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else {
                    null
                }
                _state.update {
                    it.copy(
                        isDownloading = true,
                        downloadProgress = progress,
                        isDownloadedReadyToInstall = false
                    )
                }
            }

            InstallStatus.DOWNLOADED -> {
                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        isDownloadedReadyToInstall = true,
                        lastFeedback = UpdateFeedbackEvent.UPDATE_READY_TO_INSTALL,
                        feedbackToken = System.nanoTime()
                    )
                }
            }

            InstallStatus.INSTALLED -> {
                _state.update {
                    InAppUpdateUiState()
                }
            }

            InstallStatus.FAILED -> {
                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        lastFeedback = UpdateFeedbackEvent.UPDATE_FAILED,
                        feedbackToken = System.nanoTime()
                    )
                }
            }

            InstallStatus.CANCELED -> {
                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        lastFeedback = UpdateFeedbackEvent.UPDATE_CANCELLED,
                        feedbackToken = System.nanoTime()
                    )
                }
            }

            else -> Unit
        }
    }

    fun registerListener() {
        if (!listenerRegistered) {
            runCatching { appUpdateManager.registerListener(installStateListener) }
                .onSuccess { listenerRegistered = true }
                .onFailure { Log.w(TAG, "Failed to register update listener", it) }
        }
    }

    fun unregisterListener() {
        if (listenerRegistered) {
            runCatching { appUpdateManager.unregisterListener(installStateListener) }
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

        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                cachedAppUpdateInfo = info
                val availability = info.updateAvailability()

                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            availableVersionCode = info.availableVersionCode(),
                            isDownloading = false,
                            downloadProgress = 1f,
                            isDownloadedReadyToInstall = true,
                            lastFeedback = UpdateFeedbackEvent.UPDATE_READY_TO_INSTALL,
                            feedbackToken = System.nanoTime()
                        )
                    }
                    return@addOnSuccessListener
                }

                if (availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS && launcher != null) {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            availableVersionCode = info.availableVersionCode()
                        )
                    }
                    launchUpdateFlow(info, AppUpdateType.IMMEDIATE, launcher)
                    return@addOnSuccessListener
                }

                if (availability == UpdateAvailability.UPDATE_AVAILABLE) {
                    val shouldUseImmediate = shouldPreferImmediate(info)
                    val chosenType = when {
                        shouldUseImmediate && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
                        info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                        else -> AppUpdateType.FLEXIBLE
                    }
                    preferredUpdateType = chosenType

                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            availableVersionCode = info.availableVersionCode(),
                            lastFeedback = if (manualCheck) UpdateFeedbackEvent.UPDATE_AVAILABLE else it.lastFeedback,
                            feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken
                        )
                    }

                    if ((manualCheck || (autoStartImmediate && chosenType == AppUpdateType.IMMEDIATE)) && launcher != null) {
                        launchUpdateFlow(info, chosenType, launcher)
                    }
                } else {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = false,
                            availableVersionCode = null,
                            lastFeedback = if (manualCheck) UpdateFeedbackEvent.UP_TO_DATE else it.lastFeedback,
                            feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken
                        )
                    }
                }
            }
            .addOnFailureListener { error ->
                val isUnavailable = error is InstallException && (
                    error.errorCode == InstallErrorCode.ERROR_APP_NOT_OWNED ||
                        error.errorCode == InstallErrorCode.ERROR_API_NOT_AVAILABLE ||
                        error.errorCode == InstallErrorCode.ERROR_PLAY_STORE_NOT_FOUND
                    )
                Log.w(TAG, "Update check failed: ${error.localizedMessage}")
                _state.update {
                    it.copy(
                        isChecking = false,
                        lastFeedback = if (manualCheck) {
                            if (isUnavailable) {
                                UpdateFeedbackEvent.PLAY_STORE_UNAVAILABLE
                            } else {
                                UpdateFeedbackEvent.UPDATE_FAILED
                            }
                        } else {
                            it.lastFeedback
                        },
                        feedbackToken = if (manualCheck) System.nanoTime() else it.feedbackToken
                    )
                }
            }
    }

    fun startAvailableUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val info = cachedAppUpdateInfo
        if (info == null) {
            checkForUpdates(manualCheck = true, autoStartImmediate = true, launcher = launcher)
            return
        }
        val chosenType = when {
            preferredUpdateType == AppUpdateType.IMMEDIATE && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> AppUpdateType.FLEXIBLE
        }
        launchUpdateFlow(info, chosenType, launcher)
    }

    fun completeFlexibleUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
            .onFailure { err ->
                Log.w(TAG, "Failed to complete update: ${err.localizedMessage}")
                _state.update {
                    it.copy(
                        lastFeedback = UpdateFeedbackEvent.UPDATE_FAILED,
                        feedbackToken = System.nanoTime()
                    )
                }
            }
    }

    fun onUpdateFlowResult(resultCode: Int) {
        if (resultCode != android.app.Activity.RESULT_OK) {
            _state.update {
                it.copy(
                    isDownloading = false,
                    lastFeedback = UpdateFeedbackEvent.UPDATE_CANCELLED,
                    feedbackToken = System.nanoTime()
                )
            }
        }
    }

    fun clearFeedback() {
        _state.update { it.copy(lastFeedback = null) }
    }

    private fun shouldPreferImmediate(info: AppUpdateInfo): Boolean {
        val staleness = info.clientVersionStalenessDays() ?: 0
        return info.updatePriority() >= IMMEDIATE_PRIORITY_THRESHOLD ||
            staleness >= IMMEDIATE_STALENESS_DAYS_THRESHOLD
    }

    private fun launchUpdateFlow(
        info: AppUpdateInfo,
        updateType: Int,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        runCatching {
            val options = AppUpdateOptions.newBuilder(updateType).build()
            appUpdateManager.startUpdateFlowForResult(info, launcher, options)
        }.onFailure { err ->
            Log.w(TAG, "Unable to launch update flow: ${err.localizedMessage}")
            _state.update {
                it.copy(
                    lastFeedback = UpdateFeedbackEvent.UPDATE_FAILED,
                    feedbackToken = System.nanoTime()
                )
            }
        }
    }
}
