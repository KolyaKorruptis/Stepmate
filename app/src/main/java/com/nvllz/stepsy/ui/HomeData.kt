package com.nvllz.stepsy.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.nvllz.stepsy.R
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.Database
import com.nvllz.stepsy.util.Util
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class StepRange(val key: String, @StringRes val label: Int, @StringRes val header: Int) {
    TODAY("TODAY", R.string.label_today, R.string.label_today),
    WEEK("WEEK", R.string.label_week, R.string.header_week),
    MONTH("MONTH", R.string.label_month, R.string.header_month),
    SEVEN("7 DAYS", R.string.label_7d, R.string.header_7d),
    THIRTY("30 DAYS", R.string.label_30d, R.string.header_30d),
    ALL("ALL TIME", R.string.label_all_time, R.string.header_all_time),
}

sealed interface Selection {
    data class Range(val range: StepRange) : Selection
    data class Year(val year: Int) : Selection
    data class Month(val year: Int, val month: Int) : Selection
}

fun monthTitle(year: Int, month: Int): String {
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, "yMMMM")
    val date = Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }.time
    return SimpleDateFormat(pattern, locale).format(date)
        .replaceFirstChar { it.titlecase(locale) }
}

/** Formats [date] with the phone's own date style for the fields in [skeleton] (e.g. "MMMd"). */
fun localDate(date: Date, skeleton: String): String {
    val locale = Locale.getDefault()
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(date)
}

/** A single day as the phone writes it, e.g. "Sat, 5 Dec"; the year only when it isn't this year. */
fun dayTitle(date: Date): String {
    val year = Calendar.getInstance().apply { time = date }.get(Calendar.YEAR)
    return localDate(date, if (year == Calendar.getInstance().get(Calendar.YEAR)) "EEEMMMd" else "yMMMEd")
}

data class Summary(val header: String, val steps: Int, val avg: Int?, val goalDays: Int = 0)
/** What one bar of the chart stands for. */
enum class ChartKind { DAYS, WEEKS, MONTHS, YEARS, WEEKDAYS }

/**
 * Bars for the chart. [dates] holds each bar's day (for weeks: its first day within the period);
 * [targets] the period a month or year bar opens when tapped.
 */
data class ChartData(
    val header: String, val range: String, val values: List<Int>, val labels: List<String>,
    val dates: List<LocalDate>, val past7: Boolean, val weekdayAverages: Boolean = false,
    val kind: ChartKind = if (weekdayAverages) ChartKind.WEEKDAYS else ChartKind.DAYS,
    val targets: List<Selection?> = emptyList(),
    /** First day of the period shown; null when the chart can't page back (all time). */
    val from: LocalDate? = dates.firstOrNull(),
    /** Last day of the period shown; null when the chart can't page (all time). */
    val until: LocalDate? = dates.lastOrNull(),
    /** How many periods back from the selection this chart is. */
    val shift: Int = 0,
)

/** The kind of bars [loadOverTime] uses for a long range. */
fun overTimeKind(sel: Selection): ChartKind = when (sel) {
    is Selection.Month -> ChartKind.WEEKS
    is Selection.Year -> ChartKind.MONTHS
    is Selection.Range -> when (sel.range) {
        StepRange.MONTH -> ChartKind.WEEKS
        StepRange.THIRTY -> ChartKind.DAYS
        else -> ChartKind.YEARS
    }
}

private const val KEY_WEEKDAY_CHART = "chart_weekdays"

fun loadWeekdayChart(ctx: Context) =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WEEKDAY_CHART, false)

fun saveWeekdayChart(ctx: Context, on: Boolean) =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_WEEKDAY_CHART, on) }

private const val PREFS = "RangePrefs"
private const val KEY_RANGE = "selected_range"

private fun rangeFromKey(key: String?) = Selection.Range(StepRange.entries.firstOrNull { it.key == key } ?: StepRange.TODAY)

fun loadSelection(ctx: Context): Selection {
    val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val monthOfYear = p.getInt("selected_month", -1)
    if (p.getBoolean("is_month_selected", false) && monthOfYear != -1)
        return Selection.Month(monthOfYear / 12, monthOfYear % 12 + 1)
    val year = p.getInt("selected_year", -1)
    if (p.getBoolean("is_year_selected", false) && year != -1) return Selection.Year(year)
    return rangeFromKey(p.getString(KEY_RANGE, null))
}

fun loadSavedRange(ctx: Context) = rangeFromKey(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_RANGE, null))

fun saveSelection(ctx: Context, s: Selection) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
    when (s) {
        is Selection.Range -> putString("selected_range", s.range.key)
        is Selection.Year -> putInt("selected_year", s.year)
        is Selection.Month -> putInt("selected_month", s.year * 12 + (s.month - 1))
    }
    putBoolean("is_month_selected", s is Selection.Month)
    putBoolean("is_year_selected", s is Selection.Year)
}

data class FilterVisibility(val years: Boolean = true, val ranges: Set<StepRange> = StepRange.entries.toSet())

fun loadFilterVisibility(ctx: Context): FilterVisibility {
    val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("visible_filters", null)
        ?: return FilterVisibility()
    val keys = raw.split(",").filter { it.isNotEmpty() }.toSet()
    return FilterVisibility(
        years = "YEARS" in keys,
        ranges = StepRange.entries.filter { it.key in keys }.toSet(),
    )
}

fun saveFilterVisibility(ctx: Context, v: FilterVisibility) {
    val keys = v.ranges.map { it.key } + (if (v.years) listOf("YEARS") else emptyList())
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
        putString("visible_filters", keys.joinToString(","))
        remove("filter_order")
    }
}

fun firstEntryDate(ctx: Context): LocalDate =
    Database.getInstance(ctx).firstEntry?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: Util.logicalToday()

fun stepsByDay(ctx: Context): Map<LocalDate, Int> {
    val db = Database.getInstance(ctx)
    val first = db.firstEntry ?: return emptyMap()
    val last = db.lastEntry ?: return emptyMap()
    return db.getEntries(first, last).mapNotNull { e ->
        runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { it to e.steps }
    }.toMap()
}

private fun rangeDates(range: StepRange, db: Database): Pair<String, String> {
    val c = Util.calendar
    fun back(days: Int): Pair<String, String> {
        val end = Util.calendarToDateString(c)
        c.add(Calendar.DAY_OF_YEAR, -days)
        return Util.calendarToDateString(c) to end
    }
    return when (range) {
        StepRange.WEEK -> {
            c.set(Calendar.DAY_OF_WEEK, c.firstDayOfWeek)
            val s = Util.calendarToDateString(c); c.add(Calendar.DAY_OF_YEAR, 6); s to Util.calendarToDateString(c)
        }
        StepRange.MONTH -> {
            c.set(Calendar.DAY_OF_MONTH, 1)
            val s = Util.calendarToDateString(c)
            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH)); s to Util.calendarToDateString(c)
        }
        StepRange.SEVEN -> back(6)
        StepRange.THIRTY -> back(29)
        else -> { val t = Util.todayDateString(); (db.firstEntry ?: t) to (db.lastEntry ?: t) }
    }
}

private fun selectionDateRange(sel: Selection, db: Database): Pair<String, String> = when (sel) {
    is Selection.Month -> "%04d-%02d-01".format(sel.year, sel.month) to
            "%04d-%02d-%02d".format(sel.year, sel.month, YearMonth.of(sel.year, sel.month).lengthOfMonth())
    is Selection.Year -> "%04d-01-01".format(sel.year) to "%04d-12-31".format(sel.year)
    is Selection.Range -> if (sel.range == StepRange.TODAY) {
        val t = Util.todayDateString(); t to t
    } else rangeDates(sel.range, db)
}

fun loadSummary(ctx: Context, sel: Selection, picked: LocalDate?, live: Int): Summary {
    val db = Database.getInstance(ctx)
    if (picked != null) {
        val s = db.getSumSteps(picked.toString(), picked.toString())
        return Summary(dayTitle(Date(Util.dateStringToCalendarMillis(picked.toString()))), s, null)
    }
    if (sel == Selection.Range(StepRange.TODAY))
        return Summary(ctx.getString(R.string.label_today), live, null)

    val dates = selectionDateRange(sel, db)
    val header = when (sel) {
        is Selection.Month -> monthTitle(sel.year, sel.month)
        is Selection.Year -> ctx.getString(R.string.header_year, sel.year)
        is Selection.Range -> if (sel.range == StepRange.ALL)
            ctx.getString(R.string.since_date, localDate(Date(Util.dateStringToCalendarMillis(dates.first)), "yMMMd"))
        else ctx.getString(sel.range.header)
    }
    val total = db.getSumSteps(dates.first, dates.second)
    val gt = AppPreferences.dailyGoalTarget
    val todayStr = Util.todayDateString()
    val goalDays = if (gt > 0) db.getEntries(dates.first, dates.second)
        .count { (if (it.date == todayStr) live else it.steps) >= gt } else 0
    return Summary(header, total, db.avgSteps(dates.first, dates.second), goalDays)
}

fun loadChart(ctx: Context, past7: Boolean, selected: LocalDate, live: Int, weeksBack: Int = 0): ChartData {
    val start = Util.calendar.apply {
        if (past7) add(Calendar.DAY_OF_YEAR, -6 - 7 * weeksBack) else {
            timeInMillis = Util.dateStringToCalendarMillis(selected.toString())
            firstDayOfWeek = Util.firstDayOfWeek
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            add(Calendar.DAY_OF_YEAR, -7 * weeksBack)
        }
    }
    val days = (0 until 7).map { (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, it) } }
    val dates = days.map(Util::calendarToDateString)
    val byDate = Database.getInstance(ctx).getEntries(dates.first(), dates.last()).associate { it.date to it.steps }
    val today = Util.todayDateString()
    val range = ctx.getString(R.string.week_display_range, localDate(days.first().time, "MMMd"), localDate(days.last().time, "MMMd"))
    return ChartData(
        header = when {
            past7 && weeksBack > 0 -> range
            past7 -> ctx.getString(R.string.header_7d)
            else -> ctx.getString(R.string.week_display_format, start.get(Calendar.WEEK_OF_YEAR))
        },
        range = if (past7 && weeksBack > 0) "" else range,
        values = dates.map { if (it == today) live else byDate[it] ?: 0 },
        labels = days.map { it.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()).orEmpty() },
        dates = dates.map(LocalDate::parse),
        past7 = past7,
    )
}

fun loadWeekdayAverages(ctx: Context, sel: Selection, shift: Int = 0): ChartData {
    val db = Database.getInstance(ctx)
    val period = periodRange(sel, db, shift)
    val dates = period.first.toString() to period.second.toString()
    val header = ctx.getString(R.string.daily_average_title)
    val firstDow = Util.firstDayOfWeek
    val sums = LongArray(7)
    val counts = IntArray(7)
    db.getEntries(dates.first, dates.second).forEach { entry ->
        val date = LocalDate.parse(entry.date)
        val dowIso = date.dayOfWeek.value
        val offset = (dowIso - (firstDow - 1) + 7) % 7
        if (offset in 0..6) {
            sums[offset] += entry.steps
            counts[offset]++
        }
    }
    val values = (0 until 7).map { i ->
        if (counts[i] > 0) (sums[i] / counts[i]).toInt() else 0
    }
    val labels = Calendar.getInstance().let { c ->
        (0 until 7).map { i ->
            c.set(Calendar.DAY_OF_WEEK, ((firstDow - 1 + i) % 7) + 1)
            c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()).orEmpty()
        }
    }
    return ChartData(
        header = header,
        range = periodLabel(ctx, sel, period),
        values = values,
        labels = labels,
        dates = emptyList(),
        past7 = false,
        weekdayAverages = true,
        from = period.first.takeIf { pagesBack(sel) },
        until = period.second.takeIf { pagesBack(sel) },
    )
}

/**
 * A long range over time: the weeks of a month, the months of a year, the years of all time
 * (each bar the daily average of the days recorded in it), or the single days of the past 30 days.
 */
fun loadOverTime(ctx: Context, sel: Selection, shift: Int = 0): ChartData {
    val db = Database.getInstance(ctx)
    val (from, to) = periodRange(sel, db, shift)
    val today = Util.logicalToday()
    val byDate = db.getEntries(from.toString(), to.toString())
        .mapNotNull { e -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { it to e.steps } }.toMap()
    fun average(start: LocalDate, end: LocalDate): Int {
        val days = byDate.filterKeys { !it.isBefore(start) && !it.isAfter(end) }.values
        return if (days.isEmpty()) 0 else days.average().toInt()
    }
    fun date(d: LocalDate, skeleton: String) = localDate(Date(Util.dateStringToCalendarMillis(d.toString())), skeleton)
    val average = ctx.getString(R.string.daily_average_title)

    return when (overTimeKind(sel)) {
        ChartKind.DAYS -> {
            val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
            val range = ctx.getString(R.string.week_display_range, date(from, "MMMd"), date(to, "MMMd"))
            ChartData(
                header = if (shift > 0) range else ctx.getString(R.string.header_30d),
                range = if (shift > 0) "" else range,
                values = days.map { byDate[it] ?: 0 }, labels = days.map { it.dayOfMonth.toString() },
                dates = days, past7 = false, kind = ChartKind.DAYS,
            )
        }
        ChartKind.WEEKS -> {
            val firstDow = DayOfWeek.of((Util.firstDayOfWeek + 5) % 7 + 1)
            val starts = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
                .filter { it == from || it.dayOfWeek == firstDow }.toList()
            val ends = starts.drop(1).map { it.minusDays(1) } + to
            ChartData(
                header = average, range = monthTitle(from.year, from.monthValue),
                values = starts.indices.map { average(starts[it], ends[it]) },
                labels = starts.indices.map {
                    if (starts[it] == ends[it]) "${starts[it].dayOfMonth}" else "${starts[it].dayOfMonth}–${ends[it].dayOfMonth}"
                },
                dates = starts, past7 = false, kind = ChartKind.WEEKS, until = to,
            )
        }
        ChartKind.MONTHS -> {
            val months = (1..12).map { YearMonth.of(from.year, it) }
            ChartData(
                header = average, range = from.year.toString(),
                values = months.map { average(it.atDay(1), it.atEndOfMonth()) },
                labels = months.map { date(it.atDay(1), "MMM") },
                dates = months.map { it.atDay(1) }, past7 = false, kind = ChartKind.MONTHS, until = to,
                targets = months.map { m -> Selection.Month(m.year, m.monthValue).takeIf { !m.atDay(1).isAfter(today) } },
            )
        }
        else -> {
            val years = (from.year..maxOf(to.year, today.year)).toList()
            ChartData(
                header = average,
                range = if (years.size == 1) "${years[0]}" else ctx.getString(R.string.week_display_range, "${years.first()}", "${years.last()}"),
                values = years.map { average(LocalDate.of(it, 1, 1), LocalDate.of(it, 12, 31)) },
                labels = years.map { it.toString() },
                dates = years.map { LocalDate.of(it, 1, 1) }, past7 = false, kind = ChartKind.YEARS,
                targets = years.map { Selection.Year(it) }, from = null, until = null,
            )
        }
    }
}

/** Whether the chart for [sel] can page to earlier periods (everything but all time). */
private fun pagesBack(sel: Selection) = !(sel is Selection.Range && sel.range == StepRange.ALL)

/** The dates of [sel], moved [shift] periods back (months, years, 30 or 7 days, weeks). */
private fun periodRange(sel: Selection, db: Database, shift: Int): Pair<LocalDate, LocalDate> {
    val (a, b) = selectionDateRange(sel, db).let { LocalDate.parse(it.first) to LocalDate.parse(it.second) }
    if (shift == 0) return a to b
    fun month(m: YearMonth) = m.minusMonths(shift.toLong()).let { it.atDay(1) to it.atEndOfMonth() }
    return when (sel) {
        is Selection.Month -> month(YearMonth.of(sel.year, sel.month))
        is Selection.Year -> LocalDate.of(sel.year - shift, 1, 1) to LocalDate.of(sel.year - shift, 12, 31)
        is Selection.Range -> when (sel.range) {
            StepRange.MONTH -> month(YearMonth.from(a))
            StepRange.THIRTY -> a.minusDays(30L * shift) to b.minusDays(30L * shift)
            StepRange.SEVEN, StepRange.WEEK -> a.minusWeeks(shift.toLong()) to b.minusWeeks(shift.toLong())
            else -> a to b
        }
    }
}

/** How a chart title names the period: a month, a year, a date range or a span of years. */
private fun periodLabel(ctx: Context, sel: Selection, period: Pair<LocalDate, LocalDate>): String {
    val (a, b) = period
    fun date(d: LocalDate) = localDate(Date(Util.dateStringToCalendarMillis(d.toString())), "MMMd")
    return when {
        sel is Selection.Month || (sel is Selection.Range && sel.range == StepRange.MONTH) -> monthTitle(a.year, a.monthValue)
        sel is Selection.Year -> a.year.toString()
        sel is Selection.Range && sel.range == StepRange.ALL ->
            if (a.year == b.year) "${a.year}" else ctx.getString(R.string.week_display_range, "${a.year}", "${b.year}")
        else -> ctx.getString(R.string.week_display_range, date(a), date(b))
    }
}

/**
 * How many periods the chart showing [from]–[until] can page back (while they still reach past [minDate])
 * and forward (up to the one with [today]). Charts without a period (all time) don't page.
 */
fun chartPaging(sel: Selection, overTime: Boolean, from: LocalDate?, until: LocalDate?, minDate: LocalDate, today: LocalDate): Pair<Int, Int> {
    if (from == null || until == null) return 0 to 0
    fun periods(a: LocalDate, b: LocalDate, days: Int) =
        ChronoUnit.DAYS.between(a, b).let { if (it <= 0) 0 else ((it + days - 1) / days).toInt() }
    fun months(a: LocalDate, b: LocalDate) =
        ChronoUnit.MONTHS.between(YearMonth.from(a), YearMonth.from(b)).toInt().coerceAtLeast(0)
    return when {
        !overTime -> periods(minDate, from, 7) to periods(until, today, 7)
        sel is Selection.Year -> (from.year - minDate.year).coerceAtLeast(0) to (today.year - until.year).coerceAtLeast(0)
        sel is Selection.Month || (sel is Selection.Range && sel.range == StepRange.MONTH) -> months(minDate, from) to months(until, today)
        else -> periods(minDate, from, 30) to periods(until, today, 30)
    }
}
