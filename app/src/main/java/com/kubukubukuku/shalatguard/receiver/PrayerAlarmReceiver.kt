package com.kubukubukuku.shalatguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.kubukubukuku.shalatguard.alarm.AlarmScheduler
import com.kubukubukuku.shalatguard.service.BlockForegroundService

class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKELOCK_TAG,
        )
        wakeLock?.apply {
            setReferenceCounted(false)
            acquire(WAKELOCK_TIMEOUT_MS)
        }

        val prayerName = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_NAME) ?: "Shalat"
        val durationMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_DURATION_MINUTES, 15)
        val sessionKey = intent.getStringExtra(AlarmScheduler.EXTRA_SESSION_KEY) ?: ""
        val adhanTimeMillis = intent.getLongExtra(
            AlarmScheduler.EXTRA_ADHAN_TIME_MILLIS,
            System.currentTimeMillis(),
        )
        val defaultEnd = System.currentTimeMillis() + durationMinutes.coerceAtLeast(1) * 60_000L
        val endTimeMillis = intent.getLongExtra(AlarmScheduler.EXTRA_END_TIME_MILLIS, defaultEnd)

        val serviceIntent = Intent(context, BlockForegroundService::class.java).apply {
            action = BlockForegroundService.ACTION_START_PRAYER_BLOCK
            putExtra(AlarmScheduler.EXTRA_PRAYER_NAME, prayerName)
            putExtra(AlarmScheduler.EXTRA_DURATION_MINUTES, durationMinutes)
            putExtra(AlarmScheduler.EXTRA_SESSION_KEY, sessionKey)
            putExtra(AlarmScheduler.EXTRA_ADHAN_TIME_MILLIS, adhanTimeMillis)
            putExtra(AlarmScheduler.EXTRA_END_TIME_MILLIS, endTimeMillis)
        }

        ContextCompat.startForegroundService(context, serviceIntent)
    }

    companion object {
        private const val WAKELOCK_TAG = "ShalatGuard:PrayerAlarmWakeLock"
        private const val WAKELOCK_TIMEOUT_MS = 10_000L
    }
}
