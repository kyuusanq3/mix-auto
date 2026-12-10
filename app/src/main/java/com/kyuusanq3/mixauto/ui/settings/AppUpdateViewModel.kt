package com.kyuusanq3.mixauto.ui.settings

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kyuusanq3.mixauto.data.map.EmbeddedMapHost
import com.kyuusanq3.mixauto.data.update.AppUpdateRepository
import com.kyuusanq3.mixauto.data.update.ManualApkInstaller
import com.kyuusanq3.mixauto.data.update.UpdateInfo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class AppUpdateState {
    data object Idle : AppUpdateState()
    data object Checking : AppUpdateState()
    data object UpToDate : AppUpdateState()
    data class Available(val versionName: String) : AppUpdateState()
    data class Downloading(val progress: Float) : AppUpdateState()
    data class ReadyToInstall(val apkFile: File) : AppUpdateState()
    data class Error(val message: String) : AppUpdateState()
    data object Importing : AppUpdateState()
    data class ManualReady(
        val apkFile: File,
        val versionName: String,
        val versionCode: Long,
    ) : AppUpdateState()
    data object Installing : AppUpdateState()
}

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppUpdateRepository(application)

    private val _uiState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val uiState: StateFlow<AppUpdateState> = _uiState.asStateFlow()

    private val _showDownloadOffer = MutableStateFlow(false)
    val showDownloadOffer: StateFlow<Boolean> = _showDownloadOffer.asStateFlow()

    private val _showInstallOffer = MutableStateFlow(false)
    val showInstallOffer: StateFlow<Boolean> = _showInstallOffer.asStateFlow()

    private var availableUpdate: UpdateInfo? = null
    private var pendingAutoPrompt = false
    private var bootAutoCheckDone = false

    init {
        viewModelScope.launch {
            ManualApkInstaller.results.collect { message ->
                onManualInstallResult(message)
            }
        }
    }

    fun checkForUpdate(autoPrompt: Boolean = false) {
        if (autoPrompt && bootAutoCheckDone) return

        if (_uiState.value is AppUpdateState.Checking ||
            _uiState.value is AppUpdateState.Downloading ||
            _uiState.value is AppUpdateState.Importing ||
            _uiState.value is AppUpdateState.Installing
        ) {
            return
        }

        if (autoPrompt) {
            bootAutoCheckDone = true
        }
        pendingAutoPrompt = autoPrompt

        viewModelScope.launch {
            _uiState.value = AppUpdateState.Checking
            val result = withContext(Dispatchers.IO) { repository.checkForUpdate() }
            result.fold(
                onSuccess = { update ->
                    if (update != null) {
                        availableUpdate = update
                        _uiState.value = AppUpdateState.Available(update.versionName)
                        if (pendingAutoPrompt) {
                            _showDownloadOffer.value = true
                        }
                    } else {
                        availableUpdate = null
                        _uiState.value = AppUpdateState.UpToDate
                    }
                    pendingAutoPrompt = false
                },
                onFailure = { error ->
                    pendingAutoPrompt = false
                    _uiState.value = AppUpdateState.Error(
                        error.message ?: "Could not check for updates",
                    )
                },
            )
        }
    }

    fun downloadUpdate() {
        if (_uiState.value is AppUpdateState.Downloading) return
        if (availableUpdate == null && _uiState.value !is AppUpdateState.Available) return

        _showDownloadOffer.value = false

        viewModelScope.launch {
            _uiState.value = AppUpdateState.Downloading(progress = 0f)
            var lastReportedPercent = -1
            val apkUrl = availableUpdate?.apkUrl
            if (apkUrl.isNullOrEmpty()) {
                _uiState.value = AppUpdateState.Error("Download failed")
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                repository.downloadApk(apkUrl) { progress ->
                    val percent = (progress * 100).roundToInt()
                    if (progress < 1f && percent == lastReportedPercent) return@downloadApk
                    lastReportedPercent = percent
                    _uiState.value = AppUpdateState.Downloading(progress = progress)
                }
            }
            result.fold(
                onSuccess = { apkFile ->
                    _uiState.value = AppUpdateState.ReadyToInstall(apkFile)
                    _showInstallOffer.value = true
                },
                onFailure = { error ->
                    _uiState.value = AppUpdateState.Error(
                        error.message ?: "Download failed",
                    )
                },
            )
        }
    }

    fun dismissDownloadOffer() {
        _showDownloadOffer.value = false
    }

    fun dismissInstallOffer() {
        _showInstallOffer.value = false
    }

    fun clearAutoPrompts() {
        _showDownloadOffer.value = false
        _showInstallOffer.value = false
    }

    fun importManualApk(uri: Uri) {
        if (_uiState.value is AppUpdateState.Importing ||
            _uiState.value is AppUpdateState.Installing
        ) {
            return
        }
        viewModelScope.launch {
            _uiState.value = AppUpdateState.Importing
            val imported = withContext(Dispatchers.IO) {
                ManualApkInstaller.importApk(getApplication(), uri)
            }
            val file = imported.getOrElse { error ->
                _uiState.value = AppUpdateState.Error(error.message ?: "Could not read the file")
                return@launch
            }
            val checked = withContext(Dispatchers.IO) {
                ManualApkInstaller.validate(getApplication(), file)
            }
            checked.fold(
                onSuccess = { info ->
                    _uiState.value = AppUpdateState.ManualReady(
                        apkFile = file,
                        versionName = info.versionName,
                        versionCode = info.versionCode,
                    )
                },
                onFailure = { error ->
                    _uiState.value = AppUpdateState.Error(error.message ?: "Could not read this APK")
                },
            )
        }
    }

    fun installManualApk() {
        val ready = _uiState.value as? AppUpdateState.ManualReady ?: return
        if (!ensureCanInstallPackages()) return
        _uiState.value = AppUpdateState.Installing
        // Drop the embedded display on the main thread before the session copy.
        EmbeddedMapHost.active?.release()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                ManualApkInstaller.install(getApplication(), ready.apkFile)
            } catch (t: Throwable) {
                _uiState.value = AppUpdateState.Error(t.message ?: "Install failed")
            }
        }
    }

    fun onManualInstallResult(message: String) {
        _uiState.value = AppUpdateState.Error(message)
    }

    fun clearManualUpdate() {
        val ready = _uiState.value as? AppUpdateState.ManualReady
        _uiState.value = AppUpdateState.Idle
        ready?.apkFile?.delete()
    }

    /** Opens the unknown-sources screen and leaves [AppUpdateState.ManualReady] in place. */
    private fun ensureCanInstallPackages(): Boolean {
        val app = getApplication<Application>()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        if (app.packageManager.canRequestPackageInstalls()) return true
        try {
            app.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:" + app.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (_: ActivityNotFoundException) {
            return true
        }
        return false
    }
}
