package com.kubukubukuku.shalatguard.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kubukubukuku.shalatguard.data.model.PrayerBlockConfig
import com.kubukubukuku.shalatguard.data.model.PrayerType
import com.kubukubukuku.shalatguard.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "shalat_guard_prefs")

class SettingsRepository private constructor(private val appContext: Context) {

    private object Keys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val LOCATION_NAME = stringPreferencesKey("location_name")
        val USING_DEFAULT_LOCATION = booleanPreferencesKey("using_default_location")
        val LAST_DISMISSED_SESSION_KEY = stringPreferencesKey("last_dismissed_session_key")
        val AUTO_DND_ENABLED = booleanPreferencesKey("auto_dnd_enabled")
        val PRE_BLOCK_REMINDER_ENABLED = booleanPreferencesKey("pre_block_reminder_enabled")
        val PRE_BLOCK_REMINDER_MINUTES = intPreferencesKey("pre_block_reminder_minutes")
        val ALLOW_CALL_ALARM_BYPASS = booleanPreferencesKey("allow_call_alarm_bypass")
        val JUMAT_MODE_ENABLED = booleanPreferencesKey("jumat_mode_enabled")
        val JUMAT_PRE_ADHAN_MINUTES = intPreferencesKey("jumat_pre_adhan_minutes")
        val JUMAT_BLOCK_DURATION_MINUTES = intPreferencesKey("jumat_block_duration_minutes")

        fun enabledKey(type: PrayerType) = booleanPreferencesKey("prayer_${type.key}_enabled")
        fun preAdhanKey(type: PrayerType) = intPreferencesKey("prayer_${type.key}_pre_adhan")
        fun durationKey(type: PrayerType) = intPreferencesKey("prayer_${type.key}_duration")
    }

    val settingsFlow: Flow<UserSettings> = appContext.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferencesToSettings(prefs) }

    suspend fun getSettingsSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setProtectionEnabled(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.PROTECTION_ENABLED] = enabled
        }
    }

    suspend fun updatePrayerConfig(type: PrayerType, config: PrayerBlockConfig) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.enabledKey(type)] = config.enabled
            prefs[Keys.preAdhanKey(type)] = config.preAdhanMinutes.coerceIn(0, 30)
            prefs[Keys.durationKey(type)] = config.blockDurationMinutes.coerceIn(1, 90)
        }
    }

    suspend fun updateLocation(
        latitude: Double,
        longitude: Double,
        locationName: String,
        isUsingDefault: Boolean = false,
    ) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
            prefs[Keys.LOCATION_NAME] = locationName
            prefs[Keys.USING_DEFAULT_LOCATION] = isUsingDefault
        }
    }

    suspend fun resetToDefaultLocation() {
        updateLocation(
            latitude = UserSettings.DEFAULT_LATITUDE,
            longitude = UserSettings.DEFAULT_LONGITUDE,
            locationName = UserSettings.DEFAULT_LOCATION_NAME,
            isUsingDefault = true,
        )
    }

    suspend fun setLastDismissedSessionKey(sessionKey: String) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.LAST_DISMISSED_SESSION_KEY] = sessionKey
        }
    }

    suspend fun setAutoDndEnabled(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.AUTO_DND_ENABLED] = enabled
        }
    }

    suspend fun updatePreBlockReminder(enabled: Boolean, minutes: Int) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.PRE_BLOCK_REMINDER_ENABLED] = enabled
            prefs[Keys.PRE_BLOCK_REMINDER_MINUTES] = minutes.coerceIn(1, 15)
        }
    }

    suspend fun setAllowCallAndAlarmBypass(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.ALLOW_CALL_ALARM_BYPASS] = enabled
        }
    }

    suspend fun updateJumatConfig(
        enabled: Boolean,
        preAdhanMinutes: Int,
        blockDurationMinutes: Int,
    ) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.JUMAT_MODE_ENABLED] = enabled
            prefs[Keys.JUMAT_PRE_ADHAN_MINUTES] = preAdhanMinutes.coerceIn(0, 30)
            prefs[Keys.JUMAT_BLOCK_DURATION_MINUTES] = blockDurationMinutes.coerceIn(15, 90)
        }
    }

    private fun mapPreferencesToSettings(prefs: Preferences): UserSettings {
        val prayerConfigs = PrayerType.entries.associateWith { type ->
            PrayerBlockConfig(
                enabled = prefs[Keys.enabledKey(type)] ?: true,
                preAdhanMinutes = prefs[Keys.preAdhanKey(type)] ?: 1,
                blockDurationMinutes = prefs[Keys.durationKey(type)] ?: 15,
            )
        }

        return UserSettings(
            isProtectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: true,
            latitude = prefs[Keys.LATITUDE] ?: UserSettings.DEFAULT_LATITUDE,
            longitude = prefs[Keys.LONGITUDE] ?: UserSettings.DEFAULT_LONGITUDE,
            locationName = prefs[Keys.LOCATION_NAME] ?: UserSettings.DEFAULT_LOCATION_NAME,
            isUsingDefaultLocation = prefs[Keys.USING_DEFAULT_LOCATION] ?: true,
            prayerConfigs = prayerConfigs,
            lastDismissedSessionKey = prefs[Keys.LAST_DISMISSED_SESSION_KEY] ?: "",
            autoDndEnabled = prefs[Keys.AUTO_DND_ENABLED] ?: true,
            preBlockReminderEnabled = prefs[Keys.PRE_BLOCK_REMINDER_ENABLED] ?: true,
            preBlockReminderMinutes = (prefs[Keys.PRE_BLOCK_REMINDER_MINUTES] ?: 5).coerceIn(1, 15),
            allowCallAndAlarmBypass = prefs[Keys.ALLOW_CALL_ALARM_BYPASS] ?: true,
            jumatModeEnabled = prefs[Keys.JUMAT_MODE_ENABLED] ?: true,
            jumatPreAdhanMinutes = (prefs[Keys.JUMAT_PRE_ADHAN_MINUTES] ?: 10).coerceIn(0, 30),
            jumatBlockDurationMinutes = (prefs[Keys.JUMAT_BLOCK_DURATION_MINUTES] ?: 45).coerceIn(15, 90),
        )
    }

    companion object {
        @Volatile
        private var instance: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
