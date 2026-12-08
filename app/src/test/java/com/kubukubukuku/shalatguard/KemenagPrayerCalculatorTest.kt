package com.kubukubukuku.shalatguard

import com.kubukubukuku.shalatguard.data.model.PrayerBlockConfig
import com.kubukubukuku.shalatguard.data.model.PrayerType
import com.kubukubukuku.shalatguard.data.model.UserSettings
import com.kubukubukuku.shalatguard.domain.KemenagPrayerCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

class KemenagPrayerCalculatorTest {

    @Test
    fun calculatesJakartaScheduleWithinKemenagRange() {
        val jakartaZone = ZoneId.of("Asia/Jakarta")
        val date = LocalDate.of(2026, 12, 8)
        val settings = UserSettings(
            latitude = KemenagPrayerCalculator.DEFAULT_LATITUDE,
            longitude = KemenagPrayerCalculator.DEFAULT_LONGITUDE,
            locationName = KemenagPrayerCalculator.DEFAULT_LOCATION_NAME,
        )

        val schedule = KemenagPrayerCalculator.calculateDailySchedule(
            date = date,
            settings = settings,
            zoneId = jakartaZone,
        )

        assertEquals(5, schedule.entries.size)

        val adhanTimes = schedule.entries.associate { it.type to it.adhanTime.toLocalTime() }

        // Ensure strict chronological order
        for (i in 0 until schedule.entries.size - 1) {
            assertTrue(
                "Prayer ${schedule.entries[i].type} must precede ${schedule.entries[i + 1].type}",
                schedule.entries[i].adhanTime.isBefore(schedule.entries[i + 1].adhanTime),
            )
        }

        // Expected Kemenag RI times for Pasar Minggu, Jakarta Selatan on 8 Dec 2026 (+/- 3 min tolerance)
        assertCloseTo(LocalTime.of(4, 8), adhanTimes.getValue(PrayerType.SUBUH))
        assertCloseTo(LocalTime.of(11, 47), adhanTimes.getValue(PrayerType.DZUHUR))
        assertCloseTo(LocalTime.of(15, 13), adhanTimes.getValue(PrayerType.ASHAR))
        assertCloseTo(LocalTime.of(18, 1), adhanTimes.getValue(PrayerType.MAGHRIB))
        assertCloseTo(LocalTime.of(19, 17), adhanTimes.getValue(PrayerType.ISYA))
    }

    @Test
    fun respectsPreAdhanAndBlockDurationOffsets() {
        val jakartaZone = ZoneId.of("Asia/Jakarta")
        val date = LocalDate.of(2026, 12, 8)
        val customConfigs = UserSettings.defaultPrayerConfigs().toMutableMap().apply {
            put(PrayerType.MAGHRIB, PrayerBlockConfig(enabled = true, preAdhanMinutes = 3, blockDurationMinutes = 20))
        }
        val settings = UserSettings(prayerConfigs = customConfigs)

        val schedule = KemenagPrayerCalculator.calculateDailySchedule(date, settings, jakartaZone)
        val maghrib = schedule.entries.first { it.type == PrayerType.MAGHRIB }

        assertEquals(maghrib.adhanTime.minusMinutes(3), maghrib.blockStartTime)
        assertEquals(maghrib.blockStartTime.plusMinutes(20), maghrib.blockEndTime)
    }

    @Test
    fun appliesFridayJumatScheduleOnlyOnFridayWhenEnabled() {
        val jakartaZone = ZoneId.of("Asia/Jakarta")
        val tuesday = LocalDate.of(2026, 12, 8)
        val friday = LocalDate.of(2026, 12, 11)

        val enabledSettings = UserSettings(
            jumatModeEnabled = true,
            jumatPreAdhanMinutes = 10,
            jumatBlockDurationMinutes = 45,
        )

        val tuesdayDzuhur = KemenagPrayerCalculator.calculateDailySchedule(tuesday, enabledSettings, jakartaZone)
            .entries.first { it.type == PrayerType.DZUHUR }
        assertFalse(tuesdayDzuhur.isJumatSession)
        assertEquals("Dzuhur", tuesdayDzuhur.displayLabel)
        assertEquals(15, tuesdayDzuhur.config.blockDurationMinutes)

        val fridayJumat = KemenagPrayerCalculator.calculateDailySchedule(friday, enabledSettings, jakartaZone)
            .entries.first { it.type == PrayerType.DZUHUR }
        assertTrue(fridayJumat.isJumatSession)
        assertEquals("Shalat Jumat", fridayJumat.displayLabel)
        assertEquals(fridayJumat.adhanTime.minusMinutes(10), fridayJumat.blockStartTime)
        assertEquals(fridayJumat.blockStartTime.plusMinutes(45), fridayJumat.blockEndTime)

        val disabledSettings = enabledSettings.copy(jumatModeEnabled = false)
        val fridayDisabled = KemenagPrayerCalculator.calculateDailySchedule(friday, disabledSettings, jakartaZone)
            .entries.first { it.type == PrayerType.DZUHUR }
        assertFalse(fridayDisabled.isJumatSession)
        assertEquals("Dzuhur", fridayDisabled.displayLabel)
        assertEquals(15, fridayDisabled.config.blockDurationMinutes)
    }

    private fun assertCloseTo(expected: LocalTime, actual: LocalTime, toleranceMinutes: Long = 3L) {
        val diffMinutes = abs((expected.toSecondOfDay() - actual.toSecondOfDay()) / 60L)
        assertTrue("Expected around $expected but got $actual", diffMinutes <= toleranceMinutes)
    }
}
