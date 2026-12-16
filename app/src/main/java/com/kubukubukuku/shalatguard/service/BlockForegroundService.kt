package com.kubukubukuku.shalatguard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.kubukubukuku.shalatguard.MainActivity
import com.kubukubukuku.shalatguard.R
import com.kubukubukuku.shalatguard.alarm.AlarmScheduler
import com.kubukubukuku.shalatguard.data.repository.SettingsRepository
import com.kubukubukuku.shalatguard.overlay.BlockOverlayManager
import com.kubukubukuku.shalatguard.util.DndController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class BlockForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var overlayManager: BlockOverlayManager? = null
    private var isTestSession: Boolean = false
    private var activeAutoDndEnabled: Boolean = false
    private var activeNotifTitle: String = ""
    private var activeNotifBody: String = ""
    private var screenOnReceiverRegistered = false

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) {
                overlayManager?.refreshTickNow()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (!screenOnReceiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOnReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(screenOnReceiver, filter)
            }
            screenOnReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_BLOCK -> {
                stopBlockAndSelf()
                return START_NOT_STICKY
            }

            ACTION_START_TEST_BLOCK -> {
                isTestSession = true
                activeAutoDndEnabled = false
                activeNotifTitle = "ShalatGuard • Mode Uji Coba"
                activeNotifBody = "Layar blokir aktif selama 30 detik."
                val endTimeMillis = System.currentTimeMillis() + TEST_DURATION_MILLIS
                startForegroundCompat(
                    title = activeNotifTitle,
                    body = activeNotifBody,
                )
                serviceScope.launch {
                    val settings = SettingsRepository.getInstance(applicationContext).getSettingsSnapshot()
                    withContext(Dispatchers.Main) {
                        showOverlayOrStop(
                            prayerName = "Tes",
                            subtitle = "Simulasi layar fokus shalat selama 30 detik untuk memastikan tampilan, tombol jeda panggilan/alarm, dan akses darurat berjalan lancar.",
                            endTimeMillis = endTimeMillis,
                            isTestMode = true,
                            allowCallAndAlarmBypass = settings.allowCallAndAlarmBypass,
                        )
                    }
                }
            }

            ACTION_START_PRAYER_BLOCK, null -> {
                isTestSession = false
                val prayerName = intent?.getStringExtra(AlarmScheduler.EXTRA_PRAYER_NAME) ?: "Shalat"
                val durationMinutes = intent?.getIntExtra(AlarmScheduler.EXTRA_DURATION_MINUTES, 15) ?: 15
                val adhanMillis = intent?.getLongExtra(
                    AlarmScheduler.EXTRA_ADHAN_TIME_MILLIS,
                    System.currentTimeMillis(),
                ) ?: System.currentTimeMillis()
                val fallbackEnd = System.currentTimeMillis() + durationMinutes.coerceAtLeast(1) * 60_000L
                val endTimeMillis = intent?.getLongExtra(
                    AlarmScheduler.EXTRA_END_TIME_MILLIS,
                    fallbackEnd,
                ) ?: fallbackEnd

                val adhanTimeText = Instant.ofEpochMilli(adhanMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(TIME_FORMATTER)

                val notifTitle = if (prayerName.startsWith("Shalat", ignoreCase = true)) {
                    "Waktu $prayerName"
                } else {
                    "Waktu Shalat $prayerName"
                }
                val notifBody = "Mode fokus ibadah aktif (Azan $adhanTimeText)."
                activeNotifTitle = notifTitle
                activeNotifBody = notifBody

                startForegroundCompat(
                    title = notifTitle,
                    body = notifBody,
                )

                // Chain-schedule next prayer, activate Auto-DND if enabled, and show overlay
                serviceScope.launch {
                    val settings = SettingsRepository.getInstance(applicationContext).getSettingsSnapshot()
                    activeAutoDndEnabled = settings.autoDndEnabled
                    AlarmScheduler.scheduleNextPrayer(applicationContext, settings)

                    if (endTimeMillis <= System.currentTimeMillis()) {
                        withContext(Dispatchers.Main) { stopBlockAndSelf() }
                        return@launch
                    }

                    DndController.activateForBlock(applicationContext, settings.autoDndEnabled)

                    val subtitle = if (prayerName.startsWith("Shalat", ignoreCase = true)) {
                        "Jadwal Azan pukul $adhanTimeText. Mari luangkan waktu untuk beribadah dengan khusyuk."
                    } else {
                        "Jadwal Azan $prayerName pukul $adhanTimeText. Mari luangkan waktu sejenak untuk beribadah dengan khusyuk."
                    }

                    withContext(Dispatchers.Main) {
                        showOverlayOrStop(
                            prayerName = prayerName,
                            subtitle = subtitle,
                            endTimeMillis = endTimeMillis,
                            isTestMode = false,
                            allowCallAndAlarmBypass = settings.allowCallAndAlarmBypass,
                        )
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun showOverlayOrStop(
        prayerName: String,
        subtitle: String,
        endTimeMillis: Long,
        isTestMode: Boolean,
        allowCallAndAlarmBypass: Boolean,
    ) {
        if (!Settings.canDrawOverlays(this)) {
            stopBlockAndSelf()
            return
        }

        overlayManager?.dismiss()
        val manager = BlockOverlayManager(
            context = this,
            onTimerFinished = {
                stopBlockAndSelf()
            },
            onEmergencyPauseStarted = { _, durationMinutes, resumeAtMillis ->
                DndController.restoreAfterBlock(applicationContext)
                val resumeTimeText = Instant.ofEpochMilli(resumeAtMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(TIME_FORMATTER)
                val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notifManager.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        title = "Jeda Darurat ($durationMinutes Menit)",
                        body = "Layar akan terkunci kembali pukul $resumeTimeText.",
                    ),
                )
            },
            onEmergencyPauseEnded = {
                if (!isTestSession) {
                    DndController.activateForBlock(applicationContext, activeAutoDndEnabled)
                }
                val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notifManager.notify(
                    NOTIFICATION_ID,
                    buildNotification(activeNotifTitle, activeNotifBody),
                )
            },
        )
        overlayManager = manager
        _isBlocking.value = true
        manager.show(
            prayerName = prayerName,
            subtitle = subtitle,
            endTimeMillis = endTimeMillis,
            isTestMode = isTestMode,
            allowCallAndAlarmBypass = allowCallAndAlarmBypass,
        )
    }

    private fun stopBlockAndSelf() {
        DndController.restoreAfterBlock(applicationContext)
        overlayManager?.dismiss()
        overlayManager = null
        _isBlocking.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(title: String, body: String) {
        val notification = buildNotification(title, body)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mosque_crescent)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Layar Fokus Shalat",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Menampilkan status aktif saat layar diblokir untuk waktu shalat."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        DndController.restoreAfterBlock(applicationContext)
        overlayManager?.dismiss()
        overlayManager = null
        _isBlocking.value = false
        if (screenOnReceiverRegistered) {
            try {
                unregisterReceiver(screenOnReceiver)
            } catch (_: IllegalArgumentException) {
            }
            screenOnReceiverRegistered = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START_PRAYER_BLOCK = "com.kubukubukuku.shalatguard.action.START_PRAYER_BLOCK"
        const val ACTION_START_TEST_BLOCK = "com.kubukubukuku.shalatguard.action.START_TEST_BLOCK"
        const val ACTION_STOP_BLOCK = "com.kubukubukuku.shalatguard.action.STOP_BLOCK"

        private const val CHANNEL_ID = "shalat_guard_block_channel"
        private const val NOTIFICATION_ID = 4041
        private const val TEST_DURATION_MILLIS = 30_000L

        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        private val _isBlocking = MutableStateFlow(false)
        val isBlocking: StateFlow<Boolean> = _isBlocking.asStateFlow()
    }
}
