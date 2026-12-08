package com.kubukubukuku.shalatguard.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kubukubukuku.shalatguard.alarm.AlarmScheduler
import com.kubukubukuku.shalatguard.data.model.DailyPrayerSchedule
import com.kubukubukuku.shalatguard.data.model.PrayerBlockConfig
import com.kubukubukuku.shalatguard.data.model.PrayerTimeEntry
import com.kubukubukuku.shalatguard.data.model.PrayerType
import com.kubukubukuku.shalatguard.data.model.UserSettings
import com.kubukubukuku.shalatguard.data.repository.SettingsRepository
import com.kubukubukuku.shalatguard.domain.KemenagPrayerCalculator
import com.kubukubukuku.shalatguard.service.BlockForegroundService
import com.kubukubukuku.shalatguard.updater.GitHubUpdater
import com.kubukubukuku.shalatguard.updater.InstallLaunchResult
import com.kubukubukuku.shalatguard.updater.UpdateCheckResult
import com.kubukubukuku.shalatguard.util.LocationHelper
import com.kubukubukuku.shalatguard.util.PermissionHelper
import com.kubukubukuku.shalatguard.util.PermissionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Available(val info: UpdateCheckResult.UpdateAvailable) : UpdateUiState
    data class Downloading(
        val info: UpdateCheckResult.UpdateAvailable,
        val progressPercent: Int,
    ) : UpdateUiState

    data class ReadyToInstall(
        val info: UpdateCheckResult.UpdateAvailable,
        val apkFile: File,
    ) : UpdateUiState

    data class Error(val message: String) : UpdateUiState
}

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val todayDate: LocalDate = LocalDate.now(),
    val todaySchedule: DailyPrayerSchedule = KemenagPrayerCalculator.calculateDailySchedule(
        LocalDate.now(),
        UserSettings(),
    ),
    val highlightedPrayer: PrayerTimeEntry? = null,
    val isCurrentlyInPrayerWindow: Boolean = false,
    val countdownLabel: String = "Menuju waktu blokir",
    val countdownText: String = "--:--:--",
    val permissions: PermissionStatus = PermissionStatus(),
    val isOverlayBlockingNow: Boolean = false,
    val isFetchingLocation: Boolean = false,
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val statusMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = SettingsRepository.getInstance(appContext)

    private val _uiState = MutableStateFlow(
        MainUiState(permissions = PermissionHelper.checkAll(appContext)),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val tickerFlow = flow {
        while (true) {
            emit(ZonedDateTime.now())
            delay(1_000L)
        }
    }

    init {
        viewModelScope.launch {
            combine(
                repository.settingsFlow,
                tickerFlow,
                BlockForegroundService.isBlocking,
            ) { settings, now, isBlocking ->
                Triple(settings, now, isBlocking)
            }.collect { (settings, now, isBlocking) ->
                val today = now.toLocalDate()
                val schedule = KemenagPrayerCalculator.calculateDailySchedule(today, settings, now.zone)
                val highlighted = KemenagPrayerCalculator.findDisplayHighlightPrayer(now, settings, now.zone)

                val inWindow = highlighted != null &&
                    !now.isBefore(highlighted.blockStartTime) &&
                    now.isBefore(highlighted.blockEndTime)

                val countdownTarget = when {
                    highlighted == null -> null
                    inWindow -> highlighted.blockEndTime
                    else -> highlighted.blockStartTime
                }

                val countdownText = if (countdownTarget != null) {
                    formatCountdown(Duration.between(now, countdownTarget))
                } else {
                    "--:--:--"
                }

                val countdownLabel = when {
                    highlighted == null -> "Tidak ada jadwal aktif"
                    inWindow -> "Sisa durasi fokus ${highlighted.displayLabel}"
                    else -> "Blokir ${highlighted.displayLabel} dimulai dalam"
                }

                _uiState.update { state ->
                    state.copy(
                        settings = settings,
                        todayDate = today,
                        todaySchedule = schedule,
                        highlightedPrayer = highlighted,
                        isCurrentlyInPrayerWindow = inWindow,
                        countdownLabel = countdownLabel,
                        countdownText = countdownText,
                        isOverlayBlockingNow = isBlocking,
                    )
                }
            }
        }

        refreshPermissionsAndSchedule()
    }

    fun refreshPermissionsAndSchedule() {
        val status = PermissionHelper.checkAll(appContext)
        _uiState.update { it.copy(permissions = status) }
        viewModelScope.launch {
            AlarmScheduler.scheduleNextPrayer(appContext)
        }
    }

    fun toggleProtection(enabled: Boolean) {
        viewModelScope.launch {
            repository.setProtectionEnabled(enabled)
            val updated = repository.getSettingsSnapshot()
            AlarmScheduler.scheduleNextPrayer(appContext, updated)
            showMessage(
                if (enabled) "Penjadwalan ShalatGuard diaktifkan."
                else "Penjadwalan otomatis dinonaktifkan sementara.",
            )
        }
    }

    fun updatePrayerConfig(type: PrayerType, config: PrayerBlockConfig) {
        viewModelScope.launch {
            repository.updatePrayerConfig(type, config)
            val updated = repository.getSettingsSnapshot()
            AlarmScheduler.scheduleNextPrayer(appContext, updated)
        }
    }

    fun toggleAutoDnd(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoDndEnabled(enabled)
        }
    }

    fun updatePreBlockReminder(enabled: Boolean, minutes: Int) {
        viewModelScope.launch {
            repository.updatePreBlockReminder(enabled, minutes)
            val updated = repository.getSettingsSnapshot()
            AlarmScheduler.scheduleNextPrayer(appContext, updated)
        }
    }

    fun toggleCallAndAlarmBypass(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAllowCallAndAlarmBypass(enabled)
        }
    }

    fun updateJumatConfig(
        enabled: Boolean,
        preAdhanMinutes: Int,
        blockDurationMinutes: Int,
    ) {
        viewModelScope.launch {
            repository.updateJumatConfig(enabled, preAdhanMinutes, blockDurationMinutes)
            val updated = repository.getSettingsSnapshot()
            AlarmScheduler.scheduleNextPrayer(appContext, updated)
        }
    }

    fun refreshGpsLocation() {
        if (_uiState.value.isFetchingLocation) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingLocation = true) }
            val resolved = LocationHelper.fetchCurrentLocation(appContext)
            if (resolved != null) {
                repository.updateLocation(
                    latitude = resolved.latitude,
                    longitude = resolved.longitude,
                    locationName = resolved.displayName,
                    isUsingDefault = false,
                )
                val updated = repository.getSettingsSnapshot()
                AlarmScheduler.scheduleNextPrayer(appContext, updated)
                showMessage("Lokasi diperbarui: ${resolved.displayName}")
            } else {
                showMessage("Lokasi GPS belum ditemukan. Menggunakan koordinat yang tersimpan.")
            }
            _uiState.update { it.copy(isFetchingLocation = false) }
        }
    }

    fun resetDefaultLocation() {
        viewModelScope.launch {
            repository.resetToDefaultLocation()
            val updated = repository.getSettingsSnapshot()
            AlarmScheduler.scheduleNextPrayer(appContext, updated)
            showMessage("Lokasi dikembalikan ke Pasar Minggu, Jakarta Selatan.")
        }
    }

    fun triggerTestBlock() {
        val status = PermissionHelper.checkAll(appContext)
        _uiState.update { it.copy(permissions = status) }
        if (!status.overlayGranted) {
            showMessage("Aktifkan izin Display Over Other Apps terlebih dahulu.")
            PermissionHelper.openOverlaySettings(appContext)
            return
        }
        val intent = Intent(appContext, BlockForegroundService::class.java).apply {
            action = BlockForegroundService.ACTION_START_TEST_BLOCK
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun checkForUpdates() {
        if (_uiState.value.updateState is UpdateUiState.Checking ||
            _uiState.value.updateState is UpdateUiState.Downloading
        ) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(updateState = UpdateUiState.Checking) }
            val newState = when (val result = GitHubUpdater.checkForUpdate()) {
                is UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate(result.currentVersion)
                is UpdateCheckResult.UpdateAvailable -> UpdateUiState.Available(result)
                is UpdateCheckResult.Error -> UpdateUiState.Error(result.message)
            }
            _uiState.update { it.copy(updateState = newState) }
        }
    }

    fun downloadAndInstallUpdate(info: UpdateCheckResult.UpdateAvailable) {
        viewModelScope.launch {
            _uiState.update { it.copy(updateState = UpdateUiState.Downloading(info, 0)) }
            try {
                val apkFile = GitHubUpdater.downloadApk(
                    context = appContext,
                    downloadUrl = info.apkDownloadUrl,
                    fileName = info.apkFileName,
                ) { percent ->
                    _uiState.update {
                        it.copy(updateState = UpdateUiState.Downloading(info, percent))
                    }
                }
                _uiState.update { it.copy(updateState = UpdateUiState.ReadyToInstall(info, apkFile)) }
                launchApkInstaller(apkFile)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateUiState.Error(
                            t.localizedMessage ?: "Gagal mengunduh file APK pembaruan.",
                        ),
                    )
                }
            }
        }
    }

    fun installDownloadedApk(apkFile: File) {
        launchApkInstaller(apkFile)
    }

    private fun launchApkInstaller(apkFile: File) {
        when (GitHubUpdater.installApk(appContext, apkFile)) {
            InstallLaunchResult.LAUNCHED -> {
                showMessage("Membuka pemasang APK ShalatGuard...")
            }

            InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> {
                showMessage("Izinkan pemasangan dari sumber ini, lalu ketuk Pasang APK lagi.")
            }

            InstallLaunchResult.FAILED -> {
                showMessage("Gagal membuka pemasang paket APK.")
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun formatCountdown(duration: Duration): String {
        val totalSeconds = duration.seconds.coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}
