package com.kubukubukuku.shalatguard.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kubukubukuku.shalatguard.BuildConfig
import com.kubukubukuku.shalatguard.data.model.PrayerBlockConfig
import com.kubukubukuku.shalatguard.data.model.PrayerType
import com.kubukubukuku.shalatguard.data.model.UserSettings
import com.kubukubukuku.shalatguard.ui.MainUiState
import com.kubukubukuku.shalatguard.ui.UpdateUiState
import com.kubukubukuku.shalatguard.ui.components.PermissionStatusCard
import com.kubukubukuku.shalatguard.ui.theme.ShalatSemanticColors
import com.kubukubukuku.shalatguard.updater.UpdateCheckResult
import com.kubukubukuku.shalatguard.util.OemBatteryHelper
import java.io.File
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onUpdatePrayerConfig: (PrayerType, PrayerBlockConfig) -> Unit,
    onToggleAutoDnd: (Boolean) -> Unit,
    onUpdatePreBlockReminder: (Boolean, Int) -> Unit,
    onToggleCallAndAlarmBypass: (Boolean) -> Unit,
    onUpdateJumatConfig: (Boolean, Int, Int) -> Unit,
    onRefreshLocation: () -> Unit,
    onResetDefaultLocation: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestDndPolicy: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Pengaturan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                PermissionStatusCard(
                    permissions = uiState.permissions,
                    onRequestOverlay = onRequestOverlay,
                    onRequestExactAlarm = onRequestExactAlarm,
                    onRequestLocation = onRequestLocation,
                    onRequestNotification = onRequestNotification,
                    onRequestDndPolicy = onRequestDndPolicy,
                    onRequestBatteryOptimization = onRequestBatteryOptimization,
                )
            }

            item {
                FocusAndComfortCard(
                    settings = uiState.settings,
                    dndPolicyGranted = uiState.permissions.dndPolicyGranted,
                    onToggleAutoDnd = onToggleAutoDnd,
                    onRequestDndPolicy = onRequestDndPolicy,
                    onUpdatePreBlockReminder = onUpdatePreBlockReminder,
                    onToggleCallAndAlarmBypass = onToggleCallAndAlarmBypass,
                )
            }

            item {
                JumatConfigCard(
                    settings = uiState.settings,
                    onUpdateJumatConfig = onUpdateJumatConfig,
                )
            }

            item {
                OemBatteryGuideCard(
                    batteryOptimizationIgnored = uiState.permissions.batteryOptimizationIgnored,
                    onRequestBatteryOptimization = onRequestBatteryOptimization,
                    onOpenAutoStartSettings = onOpenAutoStartSettings,
                )
            }

            item {
                BankingCompatibilityCard()
            }

            item {
                LocationAndMethodCard(
                    uiState = uiState,
                    onRefreshLocation = onRefreshLocation,
                    onResetDefaultLocation = onResetDefaultLocation,
                )
            }

            item {
                Column {
                    Text(
                        text = "Jeda & Durasi Blokir Per Waktu Shalat",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Atur jeda sebelum azan (default 1 menit) dan durasi layar terkunci (default 15 menit).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(
                items = PrayerType.entries,
                key = { it.key },
            ) { type ->
                val config = uiState.settings.configFor(type)
                PrayerConfigCard(
                    type = type,
                    config = config,
                    onConfigChange = { updated -> onUpdatePrayerConfig(type, updated) },
                )
            }

            item {
                AppUpdateCard(
                    updateState = uiState.updateState,
                    onCheckUpdates = onCheckUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onInstallDownloadedApk = onInstallDownloadedApk,
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun FocusAndComfortCard(
    settings: UserSettings,
    dndPolicyGranted: Boolean,
    onToggleAutoDnd: (Boolean) -> Unit,
    onRequestDndPolicy: () -> Unit,
    onUpdatePreBlockReminder: (Boolean, Int) -> Unit,
    onToggleCallAndAlarmBypass: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Fokus & Kenyamanan Ibadah",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))

            // 1. Auto-DND
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mode Jangan Ganggu (Auto-DND)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Otomatis senyapkan notifikasi saat blokir shalat aktif dan kembalikan sesudahnya (alarm pagi tetap bunyi).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.autoDndEnabled,
                    onCheckedChange = { enabled ->
                        onToggleAutoDnd(enabled)
                        if (enabled && !dndPolicyGranted) {
                            onRequestDndPolicy()
                        }
                    },
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // 2. Pre-block reminder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengingat Sebelum Blokir",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Kirim notifikasi sebelum layar terkunci agar pekerjaan sempat disimpan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.preBlockReminderEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePreBlockReminder(enabled, settings.preBlockReminderMinutes)
                    },
                )
            }

            if (settings.preBlockReminderEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                StepperRow(
                    label = "Waktu peringatan sebelum blokir",
                    valueText = "${settings.preBlockReminderMinutes} menit",
                    onDecrement = {
                        if (settings.preBlockReminderMinutes > 1) {
                            onUpdatePreBlockReminder(true, settings.preBlockReminderMinutes - 1)
                        }
                    },
                    onIncrement = {
                        if (settings.preBlockReminderMinutes < 15) {
                            onUpdatePreBlockReminder(true, settings.preBlockReminderMinutes + 1)
                        }
                    },
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // 3. Call & morning alarm bypass
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengecualian Panggilan & Alarm",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Otomatis jeda layar saat ada telepon masuk/VoIP serta sediakan tombol Jeda 1 Menit untuk mematikan alarm Subuh.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.allowCallAndAlarmBypass,
                    onCheckedChange = onToggleCallAndAlarmBypass,
                )
            }
        }
    }
}

@Composable
private fun JumatConfigCard(
    settings: UserSettings,
    onUpdateJumatConfig: (Boolean, Int, Int) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jadwal Khusus Hari Jumat",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Otomatis mengganti durasi Dzuhur setiap hari Jumat untuk khutbah & Shalat Jumat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.jumatModeEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateJumatConfig(
                            enabled,
                            settings.jumatPreAdhanMinutes,
                            settings.jumatBlockDurationMinutes,
                        )
                    },
                )
            }

            if (settings.jumatModeEnabled) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                StepperRow(
                    label = "Jeda sebelum azan Jumat",
                    valueText = "${settings.jumatPreAdhanMinutes} menit",
                    onDecrement = {
                        if (settings.jumatPreAdhanMinutes > 0) {
                            onUpdateJumatConfig(
                                true,
                                settings.jumatPreAdhanMinutes - 1,
                                settings.jumatBlockDurationMinutes,
                            )
                        }
                    },
                    onIncrement = {
                        if (settings.jumatPreAdhanMinutes < 30) {
                            onUpdateJumatConfig(
                                true,
                                settings.jumatPreAdhanMinutes + 1,
                                settings.jumatBlockDurationMinutes,
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                StepperRow(
                    label = "Durasi blokir Shalat Jumat",
                    valueText = "${settings.jumatBlockDurationMinutes} menit",
                    onDecrement = {
                        if (settings.jumatBlockDurationMinutes > 15) {
                            onUpdateJumatConfig(
                                true,
                                settings.jumatPreAdhanMinutes,
                                settings.jumatBlockDurationMinutes - 5,
                            )
                        }
                    },
                    onIncrement = {
                        if (settings.jumatBlockDurationMinutes < 90) {
                            onUpdateJumatConfig(
                                true,
                                settings.jumatPreAdhanMinutes,
                                settings.jumatBlockDurationMinutes + 5,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun OemBatteryGuideCard(
    batteryOptimizationIgnored: Boolean,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
) {
    val guide = remember { OemBatteryHelper.getDeviceGuide() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Panduan Baterai • ${guide.brandLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            guide.steps.forEachIndexed { index, step ->
                Text(
                    text = "${index + 1}. $step",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!batteryOptimizationIgnored) {
                    Button(
                        onClick = onRequestBatteryOptimization,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Abaikan Baterai")
                    }
                }
                OutlinedButton(
                    onClick = onOpenAutoStartSettings,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Buka Autostart / Info App")
                }
            }
        }
    }
}

@Composable
private fun BankingCompatibilityCard() {
    val successColor = ShalatSemanticColors.successColor()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = ShalatSemanticColors.successContainerColor(),
        ),
        border = BorderStroke(1.dp, successColor.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = successColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Aman untuk Aplikasi Mobile Banking",
                    style = MaterialTheme.typography.titleMedium,
                    color = successColor,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ShalatGuard tidak memakai AccessibilityService, tidak membaca SMS/notifikasi/status panggilan telepon, dan selalu melepas layar overlay di luar waktu shalat sehingga aplikasi perbankan (BCA, BRImo, Livin', BSI, dll.) tetap bisa dibuka normal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun LocationAndMethodCard(
    uiState: MainUiState,
    onRefreshLocation: () -> Unit,
    onResetDefaultLocation: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Lokasi & Standar Kemenag RI",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${uiState.settings.locationName} (${
                    String.format(
                        Locale.US,
                        "%.4f, %.4f",
                        uiState.settings.latitude,
                        uiState.settings.longitude,
                    )
                })",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Parameter offline: Sudut Subuh 20° • Sudut Isya 18° • Ashar Syafi'i • Ihtiyat +2 menit untuk seluruh 5 waktu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onRefreshLocation,
                    enabled = !uiState.isFetchingLocation,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    if (uiState.isFetchingLocation) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ambil GPS")
                }

                OutlinedButton(
                    onClick = onResetDefaultLocation,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Default Jakarta")
                }
            }
        }
    }
}

@Composable
private fun PrayerConfigCard(
    type: PrayerType,
    config: PrayerBlockConfig,
    onConfigChange: (PrayerBlockConfig) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = type.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { checked ->
                        onConfigChange(config.copy(enabled = checked))
                    },
                )
            }

            if (config.enabled) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                StepperRow(
                    label = "Jeda sebelum azan",
                    valueText = "${config.preAdhanMinutes} menit",
                    onDecrement = {
                        if (config.preAdhanMinutes > 0) {
                            onConfigChange(config.copy(preAdhanMinutes = config.preAdhanMinutes - 1))
                        }
                    },
                    onIncrement = {
                        if (config.preAdhanMinutes < 15) {
                            onConfigChange(config.copy(preAdhanMinutes = config.preAdhanMinutes + 1))
                        }
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                StepperRow(
                    label = "Durasi blokir layar",
                    valueText = "${config.blockDurationMinutes} menit",
                    onDecrement = {
                        if (config.blockDurationMinutes > 1) {
                            onConfigChange(
                                config.copy(blockDurationMinutes = config.blockDurationMinutes - 1),
                            )
                        }
                    },
                    onIncrement = {
                        if (config.blockDurationMinutes < 60) {
                            onConfigChange(
                                config.copy(blockDurationMinutes = config.blockDurationMinutes + 1),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalIconButton(
                onClick = onDecrement,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Kurangi",
                    modifier = Modifier.size(18.dp),
                )
            }

            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            FilledTonalIconButton(
                onClick = onIncrement,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AppUpdateCard(
    updateState: UpdateUiState,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(
                        text = "Pembaruan Aplikasi",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Versi terpasang: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (updateState) {
                is UpdateUiState.Idle -> {
                    Button(
                        onClick = onCheckUpdates,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cek Pembaruan")
                    }
                }

                is UpdateUiState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Memeriksa rilis terbaru di GitHub...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                is UpdateUiState.UpToDate -> {
                    Text(
                        text = "ShalatGuard sudah menggunakan versi terbaru (v${updateState.currentVersion}).",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = ShalatSemanticColors.successColor(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Periksa Ulang")
                    }
                }

                is UpdateUiState.Available -> {
                    val info = updateState.info
                    Text(
                        text = "Pembaruan tersedia: v${info.latestVersion}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (info.releaseNotes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = info.releaseNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onDownloadUpdate(info) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Unduh & Pasang APK (v${info.latestVersion})")
                    }
                }

                is UpdateUiState.Downloading -> {
                    Text(
                        text = "Mengunduh ${updateState.info.apkFileName} (${updateState.progressPercent}%)...",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { updateState.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is UpdateUiState.ReadyToInstall -> {
                    Text(
                        text = "APK v${updateState.info.latestVersion} siap dipasang.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ShalatSemanticColors.successColor(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onInstallDownloadedApk(updateState.apkFile) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Pasang APK Sekarang")
                    }
                }

                is UpdateUiState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Coba Lagi")
                    }
                }
            }
        }
    }
}
