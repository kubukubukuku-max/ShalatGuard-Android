package com.kubukubukuku.shalatguard.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.kubukubukuku.shalatguard.MainActivity
import com.kubukubukuku.shalatguard.data.model.PrayerTimeEntry
import com.kubukubukuku.shalatguard.data.model.UserSettings
import com.kubukubukuku.shalatguard.data.repository.SettingsRepository
import com.kubukubukuku.shalatguard.domain.KemenagPrayerCalculator
import com.kubukubukuku.shalatguard.receiver.PrayerAlarmReceiver
import com.kubukubukuku.shalatguard.receiver.PreBlockReminderReceiver
import java.time.ZonedDateTime

object AlarmScheduler {

    private const val REQUEST_CODE_PRAYER_ALARM = 1001
    private const val REQUEST_CODE_SHOW_ALARM = 1002
    private const val REQUEST_CODE_REMINDER_ALARM = 1003

    const val EXTRA_PRAYER_NAME = "extra_prayer_name"
    const val EXTRA_PRAYER_TYPE = "extra_prayer_type"
    const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
    const val EXTRA_SESSION_KEY = "extra_session_key"
    const val EXTRA_ADHAN_TIME_MILLIS = "extra_adhan_time_millis"
    const val EXTRA_END_TIME_MILLIS = "extra_end_time_millis"
    const val EXTRA_REMINDER_MINUTES = "extra_reminder_minutes"
    const val EXTRA_BLOCK_START_MILLIS = "extra_block_start_millis"

    suspend fun scheduleNextPrayer(
        context: Context,
        settingsOverride: UserSettings? = null,
    ): PrayerTimeEntry? {
        val appContext = context.applicationContext
        val settings = settingsOverride ?: SettingsRepository.getInstance(appContext).getSettingsSnapshot()

        if (!settings.isProtectionEnabled) {
            cancelScheduledAlarm(appContext)
            return null
        }

        val now = ZonedDateTime.now()
        val nextPrayer = KemenagPrayerCalculator.findNextAlarmTarget(now, settings)
        if (nextPrayer == null) {
            cancelScheduledAlarm(appContext)
            return null
        }

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerIntent = buildAlarmPendingIntent(appContext, nextPrayer)
        val showIntent = buildShowPendingIntent(appContext)
        val triggerAtMillis = nextPrayer.blockStartTime.toInstant().toEpochMilli()

        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canScheduleExact) {
            val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(alarmClockInfo, triggerIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                triggerIntent,
            )
        }

        scheduleOrCancelPreBlockReminder(
            context = appContext,
            alarmManager = alarmManager,
            entry = nextPrayer,
            settings = settings,
            triggerAtMillis = triggerAtMillis,
            canScheduleExact = canScheduleExact,
        )

        return nextPrayer
    }

    fun cancelScheduledAlarm(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(appContext, PrayerAlarmReceiver::class.java)
        val existing = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_PRAYER_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
        cancelReminderAlarm(appContext, alarmManager)
    }

    private fun scheduleOrCancelPreBlockReminder(
        context: Context,
        alarmManager: AlarmManager,
        entry: PrayerTimeEntry,
        settings: UserSettings,
        triggerAtMillis: Long,
        canScheduleExact: Boolean,
    ) {
        if (!settings.preBlockReminderEnabled || settings.preBlockReminderMinutes <= 0) {
            cancelReminderAlarm(context, alarmManager)
            return
        }

        val reminderMinutes = settings.preBlockReminderMinutes.coerceIn(1, 15)
        val reminderAtMillis = triggerAtMillis - reminderMinutes * 60_000L
        if (reminderAtMillis <= System.currentTimeMillis() + 5_000L) {
            cancelReminderAlarm(context, alarmManager)
            return
        }

        val reminderIntent = Intent(context, PreBlockReminderReceiver::class.java).apply {
            putExtra(EXTRA_PRAYER_NAME, entry.displayLabel)
            putExtra(EXTRA_REMINDER_MINUTES, reminderMinutes)
            putExtra(EXTRA_BLOCK_START_MILLIS, triggerAtMillis)
            putExtra(EXTRA_ADHAN_TIME_MILLIS, entry.adhanTime.toInstant().toEpochMilli())
        }
        val pendingReminder = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REMINDER_ALARM,
            reminderIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (canScheduleExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminderAtMillis,
                pendingReminder,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminderAtMillis,
                pendingReminder,
            )
        }
    }

    private fun cancelReminderAlarm(context: Context, alarmManager: AlarmManager) {
        val reminderIntent = Intent(context, PreBlockReminderReceiver::class.java)
        val existingReminder = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REMINDER_ALARM,
            reminderIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existingReminder != null) {
            alarmManager.cancel(existingReminder)
            existingReminder.cancel()
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        entry: PrayerTimeEntry,
    ): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            putExtra(EXTRA_PRAYER_NAME, entry.displayLabel)
            putExtra(EXTRA_PRAYER_TYPE, entry.type.key)
            putExtra(EXTRA_DURATION_MINUTES, entry.config.blockDurationMinutes)
            putExtra(EXTRA_SESSION_KEY, entry.sessionKey)
            putExtra(EXTRA_ADHAN_TIME_MILLIS, entry.adhanTime.toInstant().toEpochMilli())
            putExtra(EXTRA_END_TIME_MILLIS, entry.blockEndTime.toInstant().toEpochMilli())
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PRAYER_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildShowPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_SHOW_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
