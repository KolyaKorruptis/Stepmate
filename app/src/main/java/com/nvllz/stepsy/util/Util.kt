package com.nvllz.stepsy.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.nvllz.stepsy.R
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

object Util {
    enum class UnitSystem {
        METRIC, IMPERIAL
    }

    internal const val CM_PER_INCH = 2.54f
    internal const val MILES_PER_KM = 0.621371f

    private lateinit var appContext: Context

    internal fun label(ms: Long): String {
        val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
        return "%04d-%02d-%02d".format(Locale.ROOT, d.year, d.monthValue, d.dayOfMonth)
    }

    /** The next local midnight after [nowMs]: days always start at 00:00. */
    internal fun nextLabelChangeMs(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().plusDays(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    internal fun init(context: Context) {
        if (!::appContext.isInitialized) appContext = context.applicationContext
    }

    /**
     * The phone's first day of the week (Calendar.SUNDAY..SATURDAY): Android's own
     * "First day of week" regional preference if set, otherwise the region's default.
     */
    val firstDayOfWeek: Int
        get() {
            val locale = Locale.getDefault()
            val chosen = when (locale.getUnicodeLocaleType("fw")) {
                "sun" -> Calendar.SUNDAY
                "mon" -> Calendar.MONDAY
                "tue" -> Calendar.TUESDAY
                "wed" -> Calendar.WEDNESDAY
                "thu" -> Calendar.THURSDAY
                "fri" -> Calendar.FRIDAY
                "sat" -> Calendar.SATURDAY
                else -> null
            }
            return chosen ?: Calendar.getInstance(locale).firstDayOfWeek
        }

    internal val calendar: Calendar
        get() {
            val dt = LocalDate.now()
            val calendar = Calendar.getInstance()
            calendar.firstDayOfWeek = firstDayOfWeek
            calendar.set(Calendar.YEAR, dt.year)
            calendar.set(Calendar.MONTH, dt.monthValue - 1)
            calendar.set(Calendar.DAY_OF_MONTH, dt.dayOfMonth)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            return calendar
        }

    internal val GOAL_PRESETS = listOf(0, 5_000, 7_000, 10_000)

    internal fun formatSteps(steps: Int): String = if (steps >= 10_000) {
        NumberFormat.getIntegerInstance().format(steps)
    } else {
        steps.toString()
    }

    internal fun formatShortSteps(steps: Long, context: Context): String = when {
        steps >= 1_000_000L -> {
            val millions = steps / 1_000_000.0
            if (millions == millions.toInt().toDouble()) context.getString(R.string.milestone_short_millions, millions.toInt())
            else context.getString(R.string.milestone_short_millions_decimal, millions)
        }
        steps >= 1_000L -> context.getString(R.string.milestone_short_thousands, (steps / 1_000).toInt())
        else -> NumberFormat.getIntegerInstance().format(steps)
    }

    internal fun formatShortStepsDecimal(steps: Long, context: Context): String = when {
        steps >= 1_000_000L -> context.getString(R.string.milestone_short_millions_decimal, steps / 1_000_000.0)
        steps >= 1_000L -> {
            val fractional = NumberFormat.getNumberInstance().apply {
                minimumFractionDigits = 1
                maximumFractionDigits = 1
            }
            fractional.format(steps / 1_000.0) + "k"
        }
        else -> NumberFormat.getIntegerInstance().format(steps)
    }

    internal fun estimatedStepLengthCm(heightCm: Int): Float = heightCm * 0.415f

    internal fun milestoneBadge(milestoneSteps: Int): String = when {
        milestoneSteps >= 20_000_000 -> "♾️"
        milestoneSteps >= 17_500_000 -> "🛸"
        milestoneSteps >= 15_000_000 -> "👽"
        milestoneSteps >= 12_500_000L -> "👑"
        milestoneSteps >=  10_000_000L -> "🦄"
        milestoneSteps >=  9_000_000L -> "💀"
        milestoneSteps >=  8_000_000L -> "🐉"
        milestoneSteps >=  7_000_000L -> "💫"
        milestoneSteps >=  6_000_000 -> "🏆"
        milestoneSteps >=  5_000_000 -> "💎"
        milestoneSteps >=  4_000_000 -> "👻"
        milestoneSteps >=  3_000_000 -> "🚀"
        milestoneSteps >=  2_000_000 -> "🥇"
        milestoneSteps >=  1_500_000 -> "🧭"
        milestoneSteps >=  1_000_000 -> "🗿"
        milestoneSteps >=    750_000 -> "🍀"
        milestoneSteps >=    500_000 -> "🌟"
        milestoneSteps >=    100_000 -> "🔥"
        milestoneSteps >=     50_000 -> "💪"
        milestoneSteps >=     10_000 -> "🎯"
        else                         -> "🎯"
    }

    internal fun todayDateString(): String = label(System.currentTimeMillis())

    internal fun dateAndMinuteFor(millis: Long): Pair<String, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return calendarToDateString(cal) to cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private var timeLabelFormat: DateTimeFormatter? = null
    private var timeLabelIs24: Boolean? = null
    private val timeLabelLock = Any()

    internal fun timeLabel(context: Context, minuteOfDay: Int): String {
        val is24 = android.text.format.DateFormat.is24HourFormat(context)
        val minute = ((minuteOfDay % (24 * 60)) + 24 * 60) % (24 * 60)
        synchronized(timeLabelLock) {
            if (timeLabelFormat == null || timeLabelIs24 != is24) {
                timeLabelFormat = DateTimeFormatter.ofPattern(
                    if (is24) "HH:mm" else "h:mm a",
                    Locale.getDefault(),
                )
                timeLabelIs24 = is24
            }
            return timeLabelFormat!!.format(LocalTime.of(minute / 60, minute % 60))
        }
    }

    internal fun logicalToday(): LocalDate = LocalDate.parse(label(System.currentTimeMillis()))

    internal fun dateStringToCalendarMillis(date: String): Long {
        return try {
            val parts = date.split("-")
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, parts[0].toInt())
                set(Calendar.MONTH, parts[1].toInt() - 1)
                set(Calendar.DAY_OF_MONTH, parts[2].toInt())
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        } catch (_: Exception) {
            0L
        }
    }

    internal fun millisToDateString(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return "%04d-%02d-%02d".format(
            Locale.ROOT,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    internal fun calendarToDateString(cal: Calendar): String {
        return "%04d-%02d-%02d".format(
            Locale.ROOT,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    internal fun distanceUnit(): String =
        if (AppPreferences.unitSystem == UnitSystem.IMPERIAL) appContext.getString(R.string.unit_mi)
        else appContext.getString(R.string.unit_km)

    internal fun distanceFor(steps: Int, stepLengthCm: Float, system: UnitSystem): Float {
        val km = (steps * stepLengthCm) / 100000
        return when (system) {
            UnitSystem.METRIC   -> km
            UnitSystem.IMPERIAL -> km * MILES_PER_KM
        }
    }

    fun stepsToDistance(steps: Number): Float =
        distanceFor(steps.toInt(), AppPreferences.stepLength, AppPreferences.unitSystem)

    internal fun applyTheme(theme: String) {
        when (theme) {
            "system" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            "light"  -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            "dark"   -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
    }
}