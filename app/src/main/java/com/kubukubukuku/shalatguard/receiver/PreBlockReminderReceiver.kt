package com.kubukubukuku.shalatguard.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kubukubukuku.shalatguard.MainActivity
import com.kubukubukuku.shalatguard.R
import com.kubukubukuku.shalatguard.alarm.AlarmScheduler
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PreBlockReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pengingat Sebelum Blokir",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Memberitahu pengguna beberapa menit sebelum layar otomatis terkunci untuk shalat."
        }
        nm.createNotificationChannel(channel)

        val prayerName = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_NAME) ?: "Shalat"
        val reminderMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_REMINDER_MINUTES, 5)
            .coerceAtLeast(1)
        val blockStartMillis = intent.getLongExtra(
            AlarmScheduler.EXTRA_BLOCK_START_MILLIS,
            System.currentTimeMillis() + reminderMinutes * 60_000L,
        )
        val adhanMillis = intent.getLongExtra(
            AlarmScheduler.EXTRA_ADHAN_TIME_MILLIS,
            blockStartMillis,
        )

        val zone = ZoneId.systemDefault()
        val blockStartText = Instant.ofEpochMilli(blockStartMillis).atZone(zone).format(TIME_FORMATTER)
        val adhanText = Instant.ofEpochMilli(adhanMillis).atZone(zone).format(TIME_FORMATTER)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mosque_crescent)
            .setContentTitle("$reminderMinutes Menit Menuju Fokus $prayerName")
            .setContentText(
                "Layar akan dikunci pukul $blockStartText (Azan $adhanText). Segera simpan pekerjaan Anda.",
            )
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Layar akan dikunci otomatis pukul $blockStartText (Azan $adhanText). Segera selesaikan atau simpan aktivitas penting Anda.",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setTimeoutAfter(reminderMinutes * 60_000L)
            .setContentIntent(pendingIntent)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "shalat_guard_reminder_channel"
        private const val NOTIFICATION_ID = 4042
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
