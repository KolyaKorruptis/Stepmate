package com.nvllz.stepsy.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.nvllz.stepsy.util.Util.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Calendar
import com.nvllz.stepsy.BuildConfig
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

object AppPreferences {
    object PreferenceKeys {
        val STEPS                                = intPreferencesKey("STEPS")
        val DATE                                 = stringPreferencesKey("DATE")
        val THEME                                = stringPreferencesKey("theme")
        val HEIGHT                               = stringPreferencesKey("height")
        val STEP_LENGTH                          = floatPreferencesKey("step_length")
        val UNIT_SYSTEM                          = stringPreferencesKey("unit_system")
        val DATE_FORMAT                          = stringPreferencesKey("date_format")
        val FIRST_DAY_OF_WEEK                    = stringPreferencesKey("first_day_of_week")
        val APP_VERSION_CODE                     = intPreferencesKey("app_version_code")
        val VEHICLE_FILTER_ENABLED               = booleanPreferencesKey("vehicle_filter_enabled")
        val BACKUP_LOCATION_URI                  = stringPreferencesKey("backup_location_uri")
        val BACKUP_FREQUENCY                     = stringPreferencesKey("backup_frequency")
        val BACKUP_RETENTION_COUNT               = intPreferencesKey("backup_retention")
        val DAILY_GOAL_TARGET                    = intPreferencesKey("daily_goal_target")
        val LIVE_NOTIFICATION                    = booleanPreferencesKey("live_notification")
        val IS_PAUSED                            = booleanPreferencesKey("is_paused")
        val ONBOARDING_COMPLETED                 = booleanPreferencesKey("onboarding_completed")
        val SETUP_CARD_DISMISSED                 = stringSetPreferencesKey("setup_card_dismissed")
    }

    /** Every key StepMate reads. Anything else (e.g. from a Stepsy backup) is dropped. */
    val KNOWN_KEYS: Set<String> = with(PreferenceKeys) {
        listOf(
            STEPS, DATE, THEME, HEIGHT, STEP_LENGTH, UNIT_SYSTEM, DATE_FORMAT, FIRST_DAY_OF_WEEK,
            APP_VERSION_CODE,
            VEHICLE_FILTER_ENABLED, BACKUP_LOCATION_URI, BACKUP_FREQUENCY, BACKUP_RETENTION_COUNT,
            DAILY_GOAL_TARGET, LIVE_NOTIFICATION, IS_PAUSED, ONBOARDING_COMPLETED, SETUP_CARD_DISMISSED,
        ).map { it.name }.toSet()
    }

    val EXPORT_EXCLUDED_KEYS: Set<String> = setOf(
        "STEPS", "DATE", "is_paused", "app_version_code", "onboarding_completed",
        "setup_card_dismissed", "backup_location_uri", "backup_frequency", "backup_retention",
    )

    lateinit var dataStore: DataStore<Preferences>
        private set

    fun init(context: Context) {
        if (!::dataStore.isInitialized) {
            dataStore = context.appDataStore
        }
        runBlocking {
            settleOnboardingState(context)
            updateAppVersion()
            stepDataStoreMigration(context)
            dropUnknownKeys()
        }
    }

    private suspend fun dropUnknownKeys() {
        if (dataStore.data.first().asMap().keys.all { it.name in KNOWN_KEYS }) return
        dataStore.edit { prefs ->
            prefs.asMap().keys.filter { it.name !in KNOWN_KEYS }.forEach { prefs.remove(it) }
        }
    }

    private fun updateAppVersion() {
        val currentVersionCode = BuildConfig.VERSION_CODE
        runBlocking {
            if (dataStore.data.first()[PreferenceKeys.APP_VERSION_CODE] != currentVersionCode) {
                dataStore.edit { it[PreferenceKeys.APP_VERSION_CODE] = currentVersionCode }
            }
        }
    }

    private suspend fun settleOnboardingState(context: Context) {
        val prefs = dataStore.data.first()
        if (prefs[PreferenceKeys.ONBOARDING_COMPLETED] != null) return
        val upgrade = prefs[PreferenceKeys.APP_VERSION_CODE] != null ||
            prefs[PreferenceKeys.STEPS] != null ||
            legacyPreferences(context).contains("STEPS")
        dataStore.edit {
            it[PreferenceKeys.ONBOARDING_COMPLETED] = upgrade
            if (upgrade) it[PreferenceKeys.SETUP_CARD_DISMISSED] = setOf("battery", "notifications")
        }
    }

    fun stepsFlow(): Flow<Int> = dataStore.data.map { it[PreferenceKeys.STEPS] ?: 0 }

    var steps: Int
        get() = runBlocking { stepsFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.STEPS] = value } }

    fun isPausedFlow(): Flow<Boolean> = dataStore.data.map { it[PreferenceKeys.IS_PAUSED] ?: false }

    var isPaused: Boolean
        get() = runBlocking { isPausedFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.IS_PAUSED] = value } }

    fun dateFlow(): Flow<String> = dataStore.data.map { prefs ->
        val raw = prefs.asMap()
            .entries
            .firstOrNull { it.key.name == PreferenceKeys.DATE.name }
            ?.value
        when (raw) {
            is String -> raw
            is Long   -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(raw))
            else      -> ""
        }
    }

    var date: String
        get() = runBlocking { dateFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.DATE] = value } }

    fun themeFlow(): Flow<String> = dataStore.data.map { it[PreferenceKeys.THEME] ?: "system" }

    var theme: String
        get() = runBlocking { themeFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.THEME] = value } }

    fun heightFlow(): Flow<Int> = dataStore.data.map { it[PreferenceKeys.HEIGHT]?.toIntOrNull() ?: 180 }

    var height: Int
        get() = runBlocking { heightFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.HEIGHT] = value.toString() } }

    fun stepLengthFlow(): Flow<Float> = dataStore.data.map {
        val height = it[PreferenceKeys.HEIGHT]?.toIntOrNull() ?: 180
        val estimatedStepLength = Util.estimatedStepLengthCm(height)
        it[PreferenceKeys.STEP_LENGTH] ?: estimatedStepLength
    }

    var stepLength: Float
        get() = runBlocking { stepLengthFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.STEP_LENGTH] = value } }

    fun unitSystemFlow(): Flow<UnitSystem> = dataStore.data.map {
        when (it[PreferenceKeys.UNIT_SYSTEM]) {
            "imperial" -> UnitSystem.IMPERIAL
            else       -> UnitSystem.METRIC
        }
    }

    var unitSystem: UnitSystem
        get() = runBlocking { unitSystemFlow().first() }
        set(value) = runBlocking {
            dataStore.edit {
                it[PreferenceKeys.UNIT_SYSTEM] = if (value == UnitSystem.IMPERIAL) "imperial" else "metric"
            }
        }

    fun dateFormatStringFlow(): Flow<String> =
        dataStore.data.map { it[PreferenceKeys.DATE_FORMAT] ?: "yyyy-MM-dd" }

    var dateFormatString: String
        get() = runBlocking { dateFormatStringFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.DATE_FORMAT] = value } }

    fun firstDayOfWeekFlow(): Flow<Int> = dataStore.data.map {
        it[PreferenceKeys.FIRST_DAY_OF_WEEK]?.toIntOrNull() ?: Calendar.MONDAY
    }

    var firstDayOfWeek: Int
        get() = runBlocking { firstDayOfWeekFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.FIRST_DAY_OF_WEEK] = value.toString() } }

    fun backupLocationUriFlow(): Flow<String?> = dataStore.data.map { it[PreferenceKeys.BACKUP_LOCATION_URI] }

    var backupLocationUri: String?
        get() = runBlocking { backupLocationUriFlow().first() }
        set(value) = runBlocking {
            dataStore.edit {
                if (value != null) it[PreferenceKeys.BACKUP_LOCATION_URI] = value
                else it.remove(PreferenceKeys.BACKUP_LOCATION_URI)
            }
        }

    fun backupFrequencyFlow(): Flow<Int> = dataStore.data.map {
        it[PreferenceKeys.BACKUP_FREQUENCY]?.toIntOrNull() ?: 0
    }

    var backupFrequency: Int
        get() = runBlocking { backupFrequencyFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.BACKUP_FREQUENCY] = value.toString() } }

    fun backupRetentionFlow(): Flow<Int> = dataStore.data.map {
        it[PreferenceKeys.BACKUP_RETENTION_COUNT] ?: 5
    }

    var backupRetention: Int
        get() = runBlocking { backupRetentionFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.BACKUP_RETENTION_COUNT] = value } }

    fun dailyGoalTargetFlow(): Flow<Int> = dataStore.data.map {
        it[PreferenceKeys.DAILY_GOAL_TARGET] ?: 5000
    }

    var dailyGoalTarget: Int
        get() = runBlocking { dailyGoalTargetFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.DAILY_GOAL_TARGET] = value } }

    fun liveNotificationFlow(): Flow<Boolean> = dataStore.data.map {
        it[PreferenceKeys.LIVE_NOTIFICATION] ?: false
    }

    var liveNotification: Boolean
        get() = runBlocking { liveNotificationFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.LIVE_NOTIFICATION] = value } }

    fun vehicleFilterEnabledFlow(): Flow<Boolean> = dataStore.data.map {
        it[PreferenceKeys.VEHICLE_FILTER_ENABLED] ?: true
    }

    var vehicleFilterEnabled: Boolean
        get() = runBlocking { vehicleFilterEnabledFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.VEHICLE_FILTER_ENABLED] = value } }

    fun onboardingCompletedFlow(): Flow<Boolean> =
        dataStore.data.map { it[PreferenceKeys.ONBOARDING_COMPLETED] ?: true }

    var onboardingCompleted: Boolean
        get() = runBlocking { onboardingCompletedFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.ONBOARDING_COMPLETED] = value } }

    fun setupCardDismissedFlow(): Flow<Set<String>> =
        dataStore.data.map { it[PreferenceKeys.SETUP_CARD_DISMISSED] ?: emptySet() }

    var setupCardDismissed: Set<String>
        get() = runBlocking { setupCardDismissedFlow().first() }
        set(value) = runBlocking { dataStore.edit { it[PreferenceKeys.SETUP_CARD_DISMISSED] = value } }

    private fun legacyPreferences(context: Context) =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    @OptIn(DelicateCoroutinesApi::class)
    private fun stepDataStoreMigration(context: Context) {
        val sharedPrefs = legacyPreferences(context)
        if (!sharedPrefs.contains("STEPS")) return

        GlobalScope.launch(Dispatchers.IO) {
            val sharedPrefs2 = legacyPreferences(context)
            val sharedPrefsSteps = sharedPrefs2.getInt("STEPS", 0)
            val sharedPrefsDate  = sharedPrefs2.getString("DATE", "")

            val currentDataStoreSteps = dataStore.data.map { it[PreferenceKeys.STEPS] ?: 0 }.first()

            if (sharedPrefsSteps > currentDataStoreSteps) {
                dataStore.edit { it[PreferenceKeys.STEPS] = sharedPrefsSteps }
                dataStore.edit { it[PreferenceKeys.DATE]  = sharedPrefsDate as String }
                sharedPrefs2.edit().clear().apply()
            }
        }
    }
}