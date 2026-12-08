package com.nvllz.stepsy.util

import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.edit
import com.nvllz.stepsy.service.MotionService
import com.nvllz.stepsy.service.MotionService.Companion.KEY_DATE
import com.nvllz.stepsy.service.MotionService.Companion.KEY_STEPS
import kotlinx.coroutines.runBlocking
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

internal enum class MockEffort {
    BEGINNER, AVERAGE, HEAVY,
}

internal object MockData {

    internal fun generateAndStore(ctx: Context, days: Int, effort: MockEffort): Int {
        val db = Database.getInstance(ctx)
        val today = Util.todayDateString()
        val todayCal = Calendar.getInstance()
        val cal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -days) }

        val history = mutableListOf<Pair<String, Int>>()
        var todaySteps = 0
        var factor = 1f

        while (cal.timeInMillis <= todayCal.timeInMillis) {
            val date = dateString(cal)
            val isToday = date == today
            val weekend = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                    cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            val total = (daySteps(effort, weekend) * factor).toInt()
            factor = (factor * (0.9f + Random.nextFloat() * 0.25f)).coerceIn(0.6f, 1.5f)

            history.add(date to total)
            if (isToday) todaySteps = total
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        db.clearAllAndInsert(history)

        runBlocking {
            AppPreferences.dataStore.edit { prefs ->
                prefs[AppPreferences.PreferenceKeys.STEPS] = todaySteps
                prefs[AppPreferences.PreferenceKeys.DATE] = today
            }
            ctx.startService(
                Intent(ctx, MotionService::class.java).apply {
                    putExtra("FORCE_UPDATE", true)
                    putExtra(KEY_STEPS, todaySteps)
                    putExtra(KEY_DATE, today)
                }
            )
        }
        return todaySteps
    }

    private fun daySteps(effort: MockEffort, weekend: Boolean): Int {
        val roll = Random.nextInt(100)
        return when (effort) {
            MockEffort.BEGINNER -> when {
                roll < if (weekend) 10 else 20 -> Random.nextInt(100, 901)
                roll < 93 -> Random.nextInt(2000, 6001)
                roll < 99 -> Random.nextInt(5000, 9001)
                else -> Random.nextInt(10000, 14001)
            }
            MockEffort.AVERAGE -> when {
                roll < if (weekend) 8 else 15 -> Random.nextInt(100, 901)
                roll < if (weekend) 55 else 90 -> Random.nextInt(3000, 9501)
                roll < if (weekend) 97 else 98 -> Random.nextInt(8000, 12001)
                else -> Random.nextInt(12000, 18001)
            }
            MockEffort.HEAVY -> when {
                roll < if (weekend) 6 else 10 -> Random.nextInt(100, 901)
                roll < if (weekend) 45 else 75 -> Random.nextInt(6000, 11001)
                roll < if (weekend) 95 else 98 -> Random.nextInt(10000, 16001)
                else -> Random.nextInt(16000, 28001)
            }
        }
    }

    private fun dateString(cal: Calendar): String =
        "%04d-%02d-%02d".format(
            Locale.ROOT,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
}

internal object DebugTools {

    private val CLEARABLE_SETTINGS = setOf(
        AppPreferences.PreferenceKeys.THEME,
        AppPreferences.PreferenceKeys.HEIGHT,
        AppPreferences.PreferenceKeys.WEIGHT,
        AppPreferences.PreferenceKeys.STEP_LENGTH,
        AppPreferences.PreferenceKeys.UNIT_SYSTEM,
        AppPreferences.PreferenceKeys.DATE_FORMAT,
        AppPreferences.PreferenceKeys.FIRST_DAY_OF_WEEK,
        AppPreferences.PreferenceKeys.VEHICLE_FILTER_ENABLED,
        AppPreferences.PreferenceKeys.BACKUP_LOCATION_URI,
        AppPreferences.PreferenceKeys.BACKUP_FREQUENCY,
        AppPreferences.PreferenceKeys.BACKUP_RETENTION_COUNT,
        AppPreferences.PreferenceKeys.DAILY_GOAL_TARGET,
        AppPreferences.PreferenceKeys.SETUP_CARD_DISMISSED,
    )

    internal fun clearAllSteps(ctx: Context) {
        val db = Database.getInstance(ctx)
        db.clearAllAndInsert(emptyList())
        val today = Util.todayDateString()
        runBlocking {
            AppPreferences.dataStore.edit { prefs ->
                prefs[AppPreferences.PreferenceKeys.STEPS] = 0
                prefs[AppPreferences.PreferenceKeys.DATE] = today
            }
            ctx.startService(
                Intent(ctx, MotionService::class.java).apply {
                    putExtra("FORCE_UPDATE", true)
                    putExtra(KEY_STEPS, 0)
                    putExtra(KEY_DATE, today)
                }
            )
        }
    }

    internal fun clearSettings(ctx: Context) {
        runBlocking {
            AppPreferences.dataStore.edit { prefs ->
                for (key in CLEARABLE_SETTINGS) prefs.remove(key)
            }
        }
        ctx.startService(
            Intent(ctx, MotionService::class.java).apply { action = "UPDATE_NOTIFICATION" }
        )
    }
}
