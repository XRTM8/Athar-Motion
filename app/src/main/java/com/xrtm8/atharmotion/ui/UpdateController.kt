package com.xrtm8.atharmotion.ui

import android.app.Application
import com.xrtm8.atharmotion.BuildConfig
import com.xrtm8.atharmotion.data.PreferencesStore
import com.xrtm8.atharmotion.engine.AppUpdater
import com.xrtm8.atharmotion.engine.UpdateStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles in-app GitHub release checks, verified APK downloads, and banner dismissal state.
 */
internal class UpdateController(
    private val app: Application,
    private val prefs: PreferencesStore,
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<StudioUiState>,
) {
    private val downloadCancelled = AtomicBoolean(false)
    private val checkInFlight = AtomicBoolean(false)

    fun checkForUpdates(manual: Boolean = true) {
        if (!BuildConfig.ENABLE_SELF_UPDATE) return
        val current = uiState.value.updateStatus
        if (current is UpdateStatus.Checking || current is UpdateStatus.Downloading) return
        if (!checkInFlight.compareAndSet(false, true)) return
        if (manual) {
            uiState.update { it.copy(updateStatus = UpdateStatus.Checking, updateBannerVisible = true) }
        }
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    AppUpdater.checkLatestRelease()
                }
                result.onSuccess { info ->
                    prefs.saveLastUpdateCheckMs(System.currentTimeMillis())
                    if (info == null) {
                        uiState.update {
                            it.copy(
                                updateStatus = if (manual) UpdateStatus.UpToDate else UpdateStatus.Idle,
                                updateBannerVisible = manual,
                            )
                        }
                    } else {
                        val dismissed = prefs.dismissedUpdateVersionCode() == info.versionCode
                        uiState.update {
                            it.copy(
                                updateStatus = UpdateStatus.Available(info),
                                updateBannerVisible = manual || !dismissed,
                            )
                        }
                    }
                }.onFailure { error ->
                    if (manual) {
                        uiState.update {
                            it.copy(
                                updateStatus = UpdateStatus.Error(error.message ?: "Update check failed."),
                                updateBannerVisible = true,
                            )
                        }
                    }
                }
            } finally {
                checkInFlight.set(false)
            }
        }
    }

    fun startUpdateDownload() {
        val available = uiState.value.updateStatus as? UpdateStatus.Available ?: return
        downloadCancelled.set(false)
        uiState.update {
            it.copy(
                updateStatus = UpdateStatus.Downloading(available.info, 0f),
                updateBannerVisible = true,
            )
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                AppUpdater.downloadAndVerify(
                    context = app,
                    info = available.info,
                    isCancelled = { downloadCancelled.get() },
                ) { progress ->
                    uiState.update { state ->
                        if (state.updateStatus is UpdateStatus.Downloading) {
                            state.copy(updateStatus = UpdateStatus.Downloading(available.info, progress))
                        } else {
                            state
                        }
                    }
                }
            }
            result.onSuccess { apkFile ->
                uiState.update {
                    it.copy(
                        updateStatus = UpdateStatus.ReadyToInstall(available.info, apkFile),
                        updateBannerVisible = true,
                    )
                }
            }.onFailure { error ->
                if (downloadCancelled.get()) {
                    uiState.update { it.copy(updateStatus = UpdateStatus.Available(available.info), updateBannerVisible = false) }
                } else {
                    uiState.update {
                        it.copy(
                            updateStatus = UpdateStatus.Error(error.message ?: "Update verification failed."),
                            updateBannerVisible = true,
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        val current = uiState.value.updateStatus
        if (current is UpdateStatus.Downloading) {
            downloadCancelled.set(true)
        } else if (current is UpdateStatus.Available) {
            prefs.saveDismissedUpdateVersionCode(current.info.versionCode)
        }
        uiState.update { it.copy(updateBannerVisible = false) }
    }
}
