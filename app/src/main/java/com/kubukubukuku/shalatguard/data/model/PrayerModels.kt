package com.kubukubukuku.shalatguard.data.model

import java.time.LocalDate
import java.time.ZonedDateTime

enum class PrayerType(
    val key: String,
    val displayName: String,
) {
    SUBUH("subuh", "Subuh"),
    DZUHUR("dzuhur", "Dzuhur"),
    ASHAR("ashar", "Ashar"),
    MAGHRIB("maghrib", "Maghrib"),
    ISYA("isya", "Isya");

    companion object {
        fun fromKey(key: String?): PrayerType? = entries.firstOrNull { it.key == key }
    }
}

data class PrayerBlockConfig(
    val enabled: Boolean = true,
    val preAdhanMinutes: Int = 1,
    val blockDurationMinutes: Int = 15,
)

data class UserSettings(
    val isProtectionEnabled: Boolean = true,
    val latitude: Double = DEFAULT_LATITUDE,
    val longitude: Double = DEFAULT_LONGITUDE,
    val locationName: String = DEFAULT_LOCATION_NAME,
    val isUsingDefaultLocation: Boolean = true,
    val prayerConfigs: Map<PrayerType, PrayerBlockConfig> = defaultPrayerConfigs(),
    val lastDismissedSessionKey: String = "",
    val autoDndEnabled: Boolean = true,
    val preBlockReminderEnabled: Boolean = true,
    val preBlockReminderMinutes: Int = 5,
    val allowCallAndAlarmBypass: Boolean = true,
    val jumatModeEnabled: Boolean = true,
    val jumatPreAdhanMinutes: Int = 10,
    val jumatBlockDurationMinutes: Int = 45,
) {
    fun configFor(type: PrayerType): PrayerBlockConfig =
        prayerConfigs[type] ?: PrayerBlockConfig()

    companion object {
        const val DEFAULT_LATITUDE = -6.2846
        const val DEFAULT_LONGITUDE = 106.8414
        const val DEFAULT_LOCATION_NAME = "Pasar Minggu, Jakarta Selatan"

        fun defaultPrayerConfigs(): Map<PrayerType, PrayerBlockConfig> =
            PrayerType.entries.associateWith { PrayerBlockConfig() }
    }
}

data class PrayerTimeEntry(
    val type: PrayerType,
    val adhanTime: ZonedDateTime,
    val blockStartTime: ZonedDateTime,
    val blockEndTime: ZonedDateTime,
    val config: PrayerBlockConfig,
    val sessionKey: String,
    val displayLabel: String = type.displayName,
    val isJumatSession: Boolean = false,
)

data class DailyPrayerSchedule(
    val date: LocalDate,
    val entries: List<PrayerTimeEntry>,
)
