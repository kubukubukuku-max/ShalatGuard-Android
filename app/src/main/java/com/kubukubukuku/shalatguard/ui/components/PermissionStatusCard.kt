package com.kubukubukuku.shalatguard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kubukubukuku.shalatguard.ui.theme.ShalatSemanticColors
import com.kubukubukuku.shalatguard.util.PermissionStatus

@Composable
fun PermissionStatusCard(
    permissions: PermissionStatus,
    onRequestOverlay: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestDndPolicy: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    showOptionalProtections: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val allCoreGranted = permissions.allCoreGranted
    val successColor = ShalatSemanticColors.successColor()
    val warningColor = ShalatSemanticColors.warningColor()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (allCoreGranted) {
                successColor.copy(alpha = 0.35f)
            } else {
                warningColor.copy(alpha = 0.45f)
            },
        ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Status Izin Penting",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (allCoreGranted) {
                            "4 izin inti aktif. Status otomatis diperbarui saat kembali ke aplikasi."
                        } else {
                            "${permissions.missingCoreCount} izin inti perlu diaktifkan agar pemblokiran presisi."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (allCoreGranted) {
                        ShalatSemanticColors.successContainerColor()
                    } else {
                        ShalatSemanticColors.warningContainerColor()
                    },
                ) {
                    Text(
                        text = if (allCoreGranted) "4/4 Inti" else "${4 - permissions.missingCoreCount}/4",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (allCoreGranted) successColor else warningColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            PermissionRow(
                icon = Icons.Rounded.Layers,
                title = "Display Over Other Apps",
                subtitle = "Menampilkan layar fokus di atas aplikasi lain",
                granted = permissions.overlayGranted,
                onAllowClick = onRequestOverlay,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            PermissionRow(
                icon = Icons.Rounded.Alarm,
                title = "Exact Alarm",
                subtitle = "Jadwal tepat waktu menembus Doze Mode",
                granted = permissions.exactAlarmGranted,
                onAllowClick = onRequestExactAlarm,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            PermissionRow(
                icon = Icons.Rounded.LocationOn,
                title = "Lokasi (GPS)",
                subtitle = "Koordinat akurat jadwal shalat Kemenag RI",
                granted = permissions.locationGranted,
                onAllowClick = onRequestLocation,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            PermissionRow(
                icon = Icons.Rounded.Notifications,
                title = "Notifikasi",
                subtitle = "Pengingat sebelum blokir & layanan aktif",
                granted = permissions.notificationGranted,
                onAllowClick = onRequestNotification,
            )

            if (showOptionalProtections) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Perlindungan Tambahan (Disarankan)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(10.dp))

                PermissionRow(
                    icon = Icons.Rounded.NotificationsOff,
                    title = "Akses Jangan Ganggu (Auto-DND)",
                    subtitle = "Hening otomatis saat shalat, alarm pagi tetap bunyi",
                    granted = permissions.dndPolicyGranted,
                    onAllowClick = onRequestDndPolicy,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                PermissionRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Abaikan Optimasi Baterai",
                    subtitle = "Mencegah sistem mematikan penjadwalan di latar belakang",
                    granted = permissions.batteryOptimizationIgnored,
                    onAllowClick = onRequestBatteryOptimization,
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAllowClick: () -> Unit,
) {
    val successColor = ShalatSemanticColors.successColor()
    val warningColor = ShalatSemanticColors.warningColor()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Diizinkan",
                tint = successColor,
                modifier = Modifier.size(24.dp),
            )
        } else {
            FilledTonalButton(
                onClick = onAllowClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = ShalatSemanticColors.warningContainerColor(),
                    contentColor = warningColor,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Izinkan",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
