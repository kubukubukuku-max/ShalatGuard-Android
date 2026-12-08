package com.kubukubukuku.shalatguard.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Locale

data class OemBatteryGuide(
    val brandLabel: String,
    val steps: List<String>,
)

object OemBatteryHelper {

    fun getDeviceGuide(): OemBatteryGuide {
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)
        val brand = Build.BRAND.lowercase(Locale.US)
        val combined = "$manufacturer $brand"

        return when {
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") -> {
                OemBatteryGuide(
                    brandLabel = "Xiaomi / Redmi / POCO (MIUI / HyperOS)",
                    steps = listOf(
                        "Aktifkan 'Mulai Otomatis' (Autostart) untuk ShalatGuard.",
                        "Di Pengaturan Aplikasi > Penghemat Baterai, pilih 'Tidak ada pembatasan'.",
                        "Di layar Recent Apps, kunci kartu ShalatGuard (ikon gembok) agar tidak terhapus otomatis.",
                    ),
                )
            }

            combined.contains("oppo") || combined.contains("realme") || combined.contains("oneplus") -> {
                OemBatteryGuide(
                    brandLabel = "OPPO / Realme / OnePlus (ColorOS)",
                    steps = listOf(
                        "Buka Info Aplikasi > Penggunaan Baterai > aktifkan 'Izinkan aktivitas latar belakang'.",
                        "Aktifkan 'Mulai Otomatis' (Auto-launch) pada Pengelola Aplikasi.",
                        "Pastikan izin 'Tampilkan di atas aplikasi lain' selalu aktif.",
                    ),
                )
            }

            combined.contains("vivo") || combined.contains("iqoo") -> {
                OemBatteryGuide(
                    brandLabel = "Vivo / iQOO (FuntouchOS / OriginOS)",
                    steps = listOf(
                        "Buka Pengaturan > Baterai > Konsumsi Daya Latar Belakang Tinggi > aktifkan ShalatGuard.",
                        "Di iManager > Manajemen Aplikasi > Mulai Otomatis, aktifkan ShalatGuard.",
                    ),
                )
            }

            combined.contains("samsung") -> {
                OemBatteryGuide(
                    brandLabel = "Samsung (One UI)",
                    steps = listOf(
                        "Buka Info Aplikasi > Baterai > pilih 'Tidak dibatasi' (Unrestricted).",
                        "Di Perawatan Perangkat > Baterai > Batas Penggunaan Latar Belakang, masukkan ShalatGuard ke 'Aplikasi tidak pernah tidur'.",
                    ),
                )
            }

            else -> {
                OemBatteryGuide(
                    brandLabel = Build.MANUFACTURER.replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                    },
                    steps = listOf(
                        "Pilih 'Tidak dibatasi' (Unrestricted) pada menu Penggunaan Baterai aplikasi ShalatGuard.",
                        "Aktifkan opsi Autostart / Jalankan di Latar Belakang jika tersedia di sistem Anda.",
                    ),
                )
            }
        }
    }

    fun openAutoStartOrAppSettings(context: Context) {
        val candidates = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        )

        for (component in candidates) {
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolveInfo = context.packageManager.resolveActivity(intent, 0)
            if (resolveInfo != null) {
                val started = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (started) return
            }
        }

        PermissionHelper.openAppDetailsSettings(context)
    }
}
