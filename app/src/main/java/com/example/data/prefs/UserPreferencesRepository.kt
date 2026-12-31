package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

private val Context.gymPilotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gym_pilot_preferences"
)

@JsonClass(generateAdapter = true)
data class UserSettings(
    val defaultUnit: String = "kg",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val highContrastMode: Boolean = false,
    val plankStartEpochMillis: Long = 0L,
    val plankWeekOverride: Int = 0, // 0 = auto from start date, >=1 = manual week override
    val restDurationSeconds: Int = 120, // Superset round rest (default 120s)
    val betweenSetPlankSeconds: Int = 40, // Independent between-set plank card (default 40s)
    val languageCode: String = "en"
) {
    fun effectivePlankWeek(nowMillis: Long = System.currentTimeMillis()): Int {
        if (plankWeekOverride >= 1) return plankWeekOverride
        if (plankStartEpochMillis <= 0L) return 1
        val elapsedDays = TimeUnit.MILLISECONDS.toDays((nowMillis - plankStartEpochMillis).coerceAtLeast(0L))
        return (elapsedDays / 7L).toInt() + 1
    }

    /**
     * Progressive end-of-workout Plank formula:
     * Week 1 = 30s, progressing +10s every week.
     * Strictly independent from the 40s between-set plank timer.
     */
    fun effectivePlankTargetSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val week = effectivePlankWeek(nowMillis)
        return 30 + ((week - 1) * 10)
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_UNIT = stringPreferencesKey("default_unit")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast_mode")
        val PLANK_START_EPOCH = longPreferencesKey("plank_start_epoch")
        val PLANK_WEEK_OVERRIDE = intPreferencesKey("plank_week_override")
        val REST_DURATION = intPreferencesKey("rest_duration_seconds")
        val BETWEEN_SET_PLANK = intPreferencesKey("between_set_plank_seconds")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEFAULT_SETS_3_MIGRATED = booleanPreferencesKey("default_sets_3_migrated_v1")
        val HIP_ABDUCTOR_6_SETS_MIGRATED = booleanPreferencesKey("hip_abductor_6_sets_migrated_v1")
    }

    val settingsFlow: Flow<UserSettings> = context.gymPilotDataStore.data.map { prefs ->
        UserSettings(
            defaultUnit = prefs[Keys.DEFAULT_UNIT] ?: "kg",
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            highContrastMode = prefs[Keys.HIGH_CONTRAST] ?: false,
            plankStartEpochMillis = prefs[Keys.PLANK_START_EPOCH] ?: 0L,
            plankWeekOverride = prefs[Keys.PLANK_WEEK_OVERRIDE] ?: 0,
            restDurationSeconds = prefs[Keys.REST_DURATION] ?: 120,
            betweenSetPlankSeconds = prefs[Keys.BETWEEN_SET_PLANK] ?: 40,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en"
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun ensurePlankStartInitialized() {
        context.gymPilotDataStore.edit { prefs ->
            if ((prefs[Keys.PLANK_START_EPOCH] ?: 0L) == 0L) {
                prefs[Keys.PLANK_START_EPOCH] = System.currentTimeMillis()
            }
        }
    }

    suspend fun isDefaultSets3Migrated(): Boolean =
        context.gymPilotDataStore.data.first()[Keys.DEFAULT_SETS_3_MIGRATED] ?: false

    suspend fun setDefaultSets3Migrated(migrated: Boolean = true) {
        context.gymPilotDataStore.edit { it[Keys.DEFAULT_SETS_3_MIGRATED] = migrated }
    }

    suspend fun isHipAbductor6SetsMigrated(): Boolean =
        context.gymPilotDataStore.data.first()[Keys.HIP_ABDUCTOR_6_SETS_MIGRATED] ?: false

    suspend fun setHipAbductor6SetsMigrated(migrated: Boolean = true) {
        context.gymPilotDataStore.edit { it[Keys.HIP_ABDUCTOR_6_SETS_MIGRATED] = migrated }
    }

    suspend fun setDefaultUnit(unit: String) {
        context.gymPilotDataStore.edit { it[Keys.DEFAULT_UNIT] = unit }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.gymPilotDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.gymPilotDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.gymPilotDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setHighContrastMode(enabled: Boolean) {
        context.gymPilotDataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setPlankWeekOverride(week: Int) {
        context.gymPilotDataStore.edit { it[Keys.PLANK_WEEK_OVERRIDE] = week.coerceAtLeast(0) }
    }

    suspend fun setRestDurationSeconds(seconds: Int) {
        context.gymPilotDataStore.edit { it[Keys.REST_DURATION] = seconds.coerceIn(15, 300) }
    }

    suspend fun setBetweenSetPlankSeconds(seconds: Int) {
        context.gymPilotDataStore.edit { it[Keys.BETWEEN_SET_PLANK] = seconds.coerceIn(10, 180) }
    }

    suspend fun setLanguageCode(code: String) {
        context.gymPilotDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun restoreSettings(settings: UserSettings) {
        context.gymPilotDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_UNIT] = settings.defaultUnit
            prefs[Keys.SOUND_ENABLED] = settings.soundEnabled
            prefs[Keys.VIBRATION_ENABLED] = settings.vibrationEnabled
            prefs[Keys.NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
            prefs[Keys.HIGH_CONTRAST] = settings.highContrastMode
            prefs[Keys.PLANK_START_EPOCH] = settings.plankStartEpochMillis
            prefs[Keys.PLANK_WEEK_OVERRIDE] = settings.plankWeekOverride
            prefs[Keys.REST_DURATION] = settings.restDurationSeconds
            prefs[Keys.BETWEEN_SET_PLANK] = settings.betweenSetPlankSeconds
            prefs[Keys.LANGUAGE_CODE] = settings.languageCode
        }
    }
}
