package com.kubukubukuku.shalatguard.domain

import com.kubukubukuku.shalatguard.data.model.DailyPrayerSchedule
import com.kubukubukuku.shalatguard.data.model.PrayerBlockConfig
import com.kubukubukuku.shalatguard.data.model.PrayerTimeEntry
import com.kubukubukuku.shalatguard.data.model.PrayerType
import com.kubukubukuku.shalatguard.data.model.UserSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Offline astronomical prayer time calculator following Kemenag RI standards:
 * - Fajr (Subuh) depression angle: 20 degrees
 * - Isha (Isya) depression angle: 18 degrees
 * - Asr (Ashar): Syafi'i shadow factor 1
 * - Maghrib: horizon + atmospheric refraction (0.8333 degrees)
 * - Ihtiyat correction: +2 minutes on all 5 obligatory prayers
 */
object KemenagPrayerCalculator {

    const val DEFAULT_LATITUDE = UserSettings.DEFAULT_LATITUDE
    const val DEFAULT_LONGITUDE = UserSettings.DEFAULT_LONGITUDE
    const val DEFAULT_LOCATION_NAME = UserSettings.DEFAULT_LOCATION_NAME

    const val FAJR_ANGLE_DEG = 20.0
    const val ISHA_ANGLE_DEG = 18.0
    const val MAGHRIB_ANGLE_DEG = 0.8333
    const val IHTIYAT_MINUTES = 2L

    private data class SolarPosition(
        val declinationDeg: Double,
        val equationOfTimeHours: Double,
    )

    fun calculateDailySchedule(
        date: LocalDate,
        settings: UserSettings,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): DailyPrayerSchedule {
        val lat = settings.latitude.coerceIn(-65.0, 65.0)
        val lng = settings.longitude.coerceIn(-180.0, 180.0)
        val jd0 = julianDay(date)
        val tzOffsetHours = zoneId.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0

        val entries = PrayerType.entries.map { type ->
            val approxDayFraction = when (type) {
                PrayerType.SUBUH -> 5.0 / 24.0
                PrayerType.DZUHUR -> 12.0 / 24.0
                PrayerType.ASHAR -> 15.0 / 24.0
                PrayerType.MAGHRIB -> 18.0 / 24.0
                PrayerType.ISYA -> 19.0 / 24.0
            }

            val rawHours = computePrayerHour(
                type = type,
                jd = jd0 - lng / (15.0 * 24.0) + approxDayFraction,
                latitude = lat,
                longitude = lng,
                tzOffsetHours = tzOffsetHours,
            )

            val adhanTime = hoursToZonedDateTime(date, rawHours, zoneId).plusMinutes(IHTIYAT_MINUTES)
            val baseConfig = settings.configFor(type)
            val isFridayJumat = type == PrayerType.DZUHUR &&
                date.dayOfWeek == DayOfWeek.FRIDAY &&
                settings.jumatModeEnabled
            val effectiveConfig = if (isFridayJumat) {
                PrayerBlockConfig(
                    enabled = baseConfig.enabled,
                    preAdhanMinutes = settings.jumatPreAdhanMinutes,
                    blockDurationMinutes = settings.jumatBlockDurationMinutes,
                )
            } else {
                baseConfig
            }
            val preAdhan = effectiveConfig.preAdhanMinutes.coerceAtLeast(0).toLong()
            val duration = effectiveConfig.blockDurationMinutes.coerceAtLeast(1).toLong()
            val blockStartTime = adhanTime.minusMinutes(preAdhan)
            val blockEndTime = blockStartTime.plusMinutes(duration)
            val sessionKey = "${date}_${type.key}"

            PrayerTimeEntry(
                type = type,
                adhanTime = adhanTime,
                blockStartTime = blockStartTime,
                blockEndTime = blockEndTime,
                config = effectiveConfig,
                sessionKey = sessionKey,
                displayLabel = if (isFridayJumat) "Shalat Jumat" else type.displayName,
                isJumatSession = isFridayJumat,
            )
        }

        return DailyPrayerSchedule(date = date, entries = entries)
    }

    /**
     * Finds the next prayer to schedule for alarm triggers (strictly blockStartTime > now).
     */
    fun findNextAlarmTarget(
        now: ZonedDateTime,
        settings: UserSettings,
        zoneId: ZoneId = now.zone,
    ): PrayerTimeEntry? {
        val today = now.toLocalDate()
        val candidates = calculateDailySchedule(today, settings, zoneId).entries +
            calculateDailySchedule(today.plusDays(1), settings, zoneId).entries

        return candidates.firstOrNull { entry ->
            entry.config.enabled &&
                entry.blockStartTime.isAfter(now) &&
                entry.sessionKey != settings.lastDismissedSessionKey
        }
    }

    /**
     * Finds the currently active prayer block (if any) or the next upcoming enabled prayer
     * for display on the home dashboard.
     */
    fun findDisplayHighlightPrayer(
        now: ZonedDateTime,
        settings: UserSettings,
        zoneId: ZoneId = now.zone,
    ): PrayerTimeEntry? {
        val today = now.toLocalDate()
        val candidates = calculateDailySchedule(today, settings, zoneId).entries +
            calculateDailySchedule(today.plusDays(1), settings, zoneId).entries

        return candidates.firstOrNull { entry ->
            entry.config.enabled &&
                entry.blockEndTime.isAfter(now) &&
                entry.sessionKey != settings.lastDismissedSessionKey
        } ?: candidates.firstOrNull { entry ->
            entry.adhanTime.isAfter(now)
        }
    }

    private fun computePrayerHour(
        type: PrayerType,
        jd: Double,
        latitude: Double,
        longitude: Double,
        tzOffsetHours: Double,
    ): Double {
        val solar = sunPosition(jd)
        val midday = fixHour(12.0 - solar.equationOfTimeHours) + tzOffsetHours - (longitude / 15.0)

        return when (type) {
            PrayerType.SUBUH -> {
                midday - hourAngle(FAJR_ANGLE_DEG, latitude, solar.declinationDeg)
            }
            PrayerType.DZUHUR -> midday
            PrayerType.ASHAR -> {
                val shadowFactor = 1.0 // Syafi'i / Kemenag RI
                val asrAltitudeDeg = atanDeg(1.0 / (shadowFactor + tanDeg(abs(latitude - solar.declinationDeg))))
                midday + hourAngle(-asrAltitudeDeg, latitude, solar.declinationDeg)
            }
            PrayerType.MAGHRIB -> {
                midday + hourAngle(MAGHRIB_ANGLE_DEG, latitude, solar.declinationDeg)
            }
            PrayerType.ISYA -> {
                midday + hourAngle(ISHA_ANGLE_DEG, latitude, solar.declinationDeg)
            }
        }
    }

    private fun sunPosition(jd: Double): SolarPosition {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2.0 * g))
        val e = 23.439 - 0.00000036 * d

        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        var eqt = (q / 15.0) - fixHour(ra)
        while (eqt > 12.0) eqt -= 24.0
        while (eqt < -12.0) eqt += 24.0

        val decl = asinDeg(sinDeg(e) * sinDeg(l))
        return SolarPosition(declinationDeg = decl, equationOfTimeHours = eqt)
    }

    private fun hourAngle(depressionAngleDeg: Double, latitude: Double, declination: Double): Double {
        val numerator = -sinDeg(depressionAngleDeg) - sinDeg(latitude) * sinDeg(declination)
        val denominator = cosDeg(latitude) * cosDeg(declination)
        val ratio = (numerator / denominator).coerceIn(-1.0, 1.0)
        return acosDeg(ratio) / 15.0
    }

    private fun hoursToZonedDateTime(
        date: LocalDate,
        hoursValue: Double,
        zoneId: ZoneId,
    ): ZonedDateTime {
        val normalizedHours = fixHour(hoursValue)
        val totalMinutes = (normalizedHours * 60.0).roundToInt()
        val dayShift = floor(totalMinutes / 1440.0).toLong()
        val minuteOfDay = ((totalMinutes % 1440) + 1440) % 1440
        val localTime = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        return ZonedDateTime.of(date.plusDays(dayShift), localTime, zoneId)
    }

    private fun julianDay(date: LocalDate): Double {
        var year = date.year
        var month = date.monthValue
        val day = date.dayOfMonth
        if (month <= 2) {
            year -= 1
            month += 12
        }
        val a = floor(year / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + day + b - 1524.5
    }

    private fun fixAngle(angle: Double): Double = fixValue(angle, 360.0)

    private fun fixHour(hour: Double): Double = fixValue(hour, 24.0)

    private fun fixValue(value: Double, period: Double): Double {
        var result = value - period * floor(value / period)
        if (result < 0.0) result += period
        return result
    }

    private fun sinDeg(deg: Double): Double = sin(Math.toRadians(deg))
    private fun cosDeg(deg: Double): Double = cos(Math.toRadians(deg))
    private fun tanDeg(deg: Double): Double = tan(Math.toRadians(deg))
    private fun asinDeg(x: Double): Double = Math.toDegrees(asin(x.coerceIn(-1.0, 1.0)))
    private fun acosDeg(x: Double): Double = Math.toDegrees(acos(x.coerceIn(-1.0, 1.0)))
    private fun atanDeg(x: Double): Double = Math.toDegrees(atan(x))
    private fun atan2Deg(y: Double, x: Double): Double = Math.toDegrees(atan2(y, x))
}
