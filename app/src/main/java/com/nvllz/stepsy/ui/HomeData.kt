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

/** The range types of the range bar. Which period they show depends on the anchor day of a [Selection]. */
enum class StepRange(val key: String, @StringRes val label: Int) {
    DAY("TODAY", R.string.label_day),
    WEEK("WEEK", R.string.label_week),
    MONTH("MONTH", R.string.label_month),
    YEAR("YEARS", R.string.label_year),
    SEVEN("7 DAYS", R.string.label_7d),
    THIRTY("30 DAYS", R.string.label_30d),
    ALL("ALL TIME", R.string.label_all_time),
}

/**
 * What Home shows: a range type around an anchor day. Calendar weeks, months and years contain the
 * anchor, 7 and 30 days end on it, all time ignores it. Switching range keeps the anchor.
 */
data class Selection(val range: StepRange, val anchor: LocalDate)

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
 * [targets] what tapping a bar opens.
 */
data class ChartData(
    val title: String, val values: List<Int>, val labels: List<String>,
    val dates: List<LocalDate>, val kind: ChartKind = ChartKind.DAYS,
    val targets: List<Selection?> = emptyList(),
    /** First day of the period shown; null when the chart can't page (all time). */
    val from: LocalDate? = dates.firstOrNull(),
    /** Last day of the period shown; null when the chart can't page (all time). */
    val until: LocalDate? = dates.lastOrNull(),
    /** How many periods back from the selection this chart is. */
    val shift: Int = 0,
)

/** The kind of bars [loadOverTime] uses for a long range. */
fun overTimeKind(range: StepRange): ChartKind = when (range) {
    StepRange.MONTH -> ChartKind.WEEKS
    StepRange.YEAR -> ChartKind.MONTHS
    StepRange.THIRTY -> ChartKind.DAYS
    else -> ChartKind.YEARS
}

/** Whether [range] shows bars over time (or weekday averages) instead of seven days. */
fun isLongRange(range: StepRange) = range == StepRange.MONTH || range == StepRange.YEAR ||
    range == StepRange.THIRTY || range == StepRange.ALL

private const val KEY_WEEKDAY_CHART = "chart_weekdays"

fun loadWeekdayChart(ctx: Context) =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WEEKDAY_CHART, false)

fun saveWeekdayChart(ctx: Context, on: Boolean) =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_WEEKDAY_CHART, on) }

private const val PREFS = "RangePrefs"
private const val KEY_RANGE = "selected_range"

private fun rangeFromKey(key: String?) = StepRange.entries.firstOrNull { it.key == key } ?: StepRange.DAY

/** The range type last chosen; the anchor isn't kept, so Home always opens at today. */
fun loadSavedRange(ctx: Context): StepRange {
    val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (p.getBoolean("is_year_selected", false)) return StepRange.YEAR
    return rangeFromKey(p.getString(KEY_RANGE, null))
}

fun saveRange(ctx: Context, r: StepRange) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
    putString(KEY_RANGE, r.key)
    remove("is_month_selected"); remove("is_year_selected"); remove("selected_month"); remove("selected_year")
}

/** The range types shown in the range bar; Day always is. */
data class FilterVisibility(val ranges: Set<StepRange> = StepRange.entries.toSet())

fun loadFilterVisibility(ctx: Context): FilterVisibility {
    val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("visible_filters", null)
        ?: return FilterVisibility()
    val keys = raw.split(",").filter { it.isNotEmpty() }.toSet()
    return FilterVisibility(StepRange.entries.filter { it.key in keys || it == StepRange.DAY }.toSet())
}

fun saveFilterVisibility(ctx: Context, v: FilterVisibility) {
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
        putString("visible_filters", v.ranges.joinToString(",") { it.key })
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

private fun day(d: LocalDate, skeleton: String) = localDate(Date(Util.dateStringToCalendarMillis(d.toString())), skeleton)

/** First day of the calendar week containing [d], by the user's first day of the week. */
fun weekStart(d: LocalDate): LocalDate {
    val first = DayOfWeek.of((Util.firstDayOfWeek + 5) % 7 + 1)
    return d.minusDays(((d.dayOfWeek.value - first.value + 7) % 7).toLong())
}

/** The days [sel] covers. All time runs from the first to the last recorded day. */
internal fun period(sel: Selection, db: Database): Pair<LocalDate, LocalDate> {
    val d = sel.anchor
    return when (sel.range) {
        StepRange.DAY -> d to d
        StepRange.WEEK -> weekStart(d).let { it to it.plusDays(6) }
        StepRange.MONTH -> YearMonth.from(d).let { it.atDay(1) to it.atEndOfMonth() }
        StepRange.YEAR -> LocalDate.of(d.year, 1, 1) to LocalDate.of(d.year, 12, 31)
        StepRange.SEVEN -> d.minusDays(6) to d
        StepRange.THIRTY -> d.minusDays(29) to d
        StepRange.ALL -> {
            val t = Util.logicalToday()
            (db.firstEntry?.let(LocalDate::parse) ?: t) to (db.lastEntry?.let(LocalDate::parse)?.let { maxOf(it, t) } ?: t)
        }
    }
}

/** The anchor [shift] periods earlier (negative: later), as the chart pages. */
fun shiftAnchor(range: StepRange, anchor: LocalDate, shift: Int): LocalDate = when (range) {
    StepRange.DAY, StepRange.WEEK, StepRange.SEVEN -> anchor.minusDays(7L * shift)
    StepRange.THIRTY -> anchor.minusDays(30L * shift)
    StepRange.MONTH -> anchor.minusMonths(shift.toLong())
    StepRange.YEAR -> anchor.minusYears(shift.toLong())
    StepRange.ALL -> anchor
}

/** "16 Oct – 14 Nov", with the year once the span isn't in this year. */
fun spanLabel(ctx: Context, a: LocalDate, b: LocalDate): String {
    val thisYear = Util.logicalToday().year
    return when {
        a.year == thisYear && b.year == thisYear -> ctx.getString(R.string.week_display_range, day(a, "MMMd"), day(b, "MMMd"))
        a.year == b.year -> ctx.getString(R.string.week_display_range, day(a, "MMMd"), day(b, "yMMMd"))
        else -> ctx.getString(R.string.week_display_range, day(a, "yMMMd"), day(b, "yMMMd"))
    }
}

/** How a title names the period of [range]: a day, a month, a year, a span of days or of years. */
private fun periodLabel(ctx: Context, range: StepRange, a: LocalDate, b: LocalDate): String = when (range) {
    StepRange.DAY -> dayTitle(Date(Util.dateStringToCalendarMillis(a.toString())))
    StepRange.MONTH -> monthTitle(a.year, a.monthValue)
    StepRange.YEAR -> a.year.toString()
    StepRange.ALL -> if (a.year == b.year) "${a.year}" else ctx.getString(R.string.week_display_range, "${a.year}", "${b.year}")
    else -> spanLabel(ctx, a, b)
}

/** The hero's heading: "Today", "This week", "Past 7 days" … for the current period, else the period itself. */
private fun summaryHeader(ctx: Context, sel: Selection, a: LocalDate, b: LocalDate, db: Database): String {
    val today = Util.logicalToday()
    val current = sel.anchor == today || (today in a..b && sel.range != StepRange.SEVEN && sel.range != StepRange.THIRTY)
    return when (sel.range) {
        StepRange.DAY -> if (current) ctx.getString(R.string.label_today) else periodLabel(ctx, sel.range, a, b)
        StepRange.WEEK -> if (current) ctx.getString(R.string.header_week) else periodLabel(ctx, sel.range, a, b)
        StepRange.MONTH -> if (current) ctx.getString(R.string.header_month) else periodLabel(ctx, sel.range, a, b)
        StepRange.YEAR -> ctx.getString(R.string.header_year, a.year)
        StepRange.SEVEN -> if (b == today) ctx.getString(R.string.header_7d) else periodLabel(ctx, sel.range, a, b)
        StepRange.THIRTY -> if (b == today) ctx.getString(R.string.header_30d) else periodLabel(ctx, sel.range, a, b)
        StepRange.ALL -> ctx.getString(R.string.since_date, day(db.firstEntry?.let(LocalDate::parse) ?: today, "yMMMd"))
    }
}

fun loadSummary(ctx: Context, sel: Selection, live: Int): Summary {
    val db = Database.getInstance(ctx)
    val (a, b) = period(sel, db)
    val header = summaryHeader(ctx, sel, a, b, db)
    val todayStr = Util.todayDateString()
    if (sel.range == StepRange.DAY) {
        val s = if (a.toString() == todayStr) live else db.getSumSteps(a.toString(), a.toString())
        return Summary(header, s, null)
    }
    val total = db.getSumSteps(a.toString(), b.toString())
    val gt = AppPreferences.dailyGoalTarget
    val goalDays = if (gt > 0) db.getEntries(a.toString(), b.toString())
        .count { (if (it.date == todayStr) live else it.steps) >= gt } else 0
    return Summary(header, total, db.avgSteps(a.toString(), b.toString()), goalDays)
}

/**
 * The chart for [sel] moved [shift] periods back: seven daily bars for Day, Week and 7 days (Day shows
 * the past seven days while it's on today, else the calendar week), over time or weekday averages otherwise.
 */
fun loadChartFor(ctx: Context, sel: Selection, shift: Int, weekdays: Boolean): ChartData {
    val anchor = shiftAnchor(sel.range, sel.anchor, shift)
    val shifted = Selection(sel.range, anchor)
    val today = Util.logicalToday()
    return when {
        isLongRange(sel.range) && weekdays -> loadWeekdayAverages(ctx, shifted)
        isLongRange(sel.range) -> loadOverTime(ctx, shifted)
        sel.range == StepRange.SEVEN || (sel.range == StepRange.DAY && sel.anchor == today) ->
            loadSevenDays(ctx, anchor.minusDays(6), rolling = true)
        else -> loadSevenDays(ctx, weekStart(anchor), rolling = false)
    }.copy(shift = shift)
}

/** Seven daily bars from [start]: a calendar week, or ([rolling]) the seven days up to its last. */
private fun loadSevenDays(ctx: Context, start: LocalDate, rolling: Boolean): ChartData {
    val dates = (0L until 7L).map { start.plusDays(it) }
    val byDate = Database.getInstance(ctx).getEntries(dates.first().toString(), dates.last().toString())
        .associate { it.date to it.steps }
    val today = Util.logicalToday()
    val span = spanLabel(ctx, dates.first(), dates.last())
    val week = Util.calendar.apply { timeInMillis = Util.dateStringToCalendarMillis(start.toString()); firstDayOfWeek = Util.firstDayOfWeek }
        .get(Calendar.WEEK_OF_YEAR)
    return ChartData(
        title = when {
            rolling && dates.last() == today -> ctx.getString(R.string.header_7d)
            rolling -> span
            else -> ctx.getString(R.string.week_display_format, week) + " · " + span
        },
        values = dates.map { byDate[it.toString()] ?: 0 },
        labels = dates.map { day(it, "EEE") },
        dates = dates,
        targets = dates.map { d -> Selection(StepRange.DAY, d).takeIf { !d.isAfter(today) } },
    )
}

fun loadWeekdayAverages(ctx: Context, sel: Selection): ChartData {
    val db = Database.getInstance(ctx)
    val (a, b) = period(sel, db)
    val firstDow = Util.firstDayOfWeek
    val sums = LongArray(7)
    val counts = IntArray(7)
    db.getEntries(a.toString(), b.toString()).forEach { entry ->
        val offset = (LocalDate.parse(entry.date).dayOfWeek.value - (firstDow - 1) + 7) % 7
        if (offset in 0..6) {
            sums[offset] += entry.steps
            counts[offset]++
        }
    }
    val labels = Calendar.getInstance().let { c ->
        (0 until 7).map { i ->
            c.set(Calendar.DAY_OF_WEEK, ((firstDow - 1 + i) % 7) + 1)
            c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()).orEmpty()
        }
    }
    val pages = sel.range != StepRange.ALL
    return ChartData(
        title = ctx.getString(R.string.daily_average_title) + " · " + periodLabel(ctx, sel.range, a, b),
        values = (0 until 7).map { i -> if (counts[i] > 0) (sums[i] / counts[i]).toInt() else 0 },
        labels = labels,
        dates = emptyList(),
        kind = ChartKind.WEEKDAYS,
        from = a.takeIf { pages },
        until = b.takeIf { pages },
    )
}

/**
 * A long range over time: the weeks of a month, the months of a year, the years of all time
 * (each bar the daily average of the days recorded in it), or the single days of 30 days.
 */
fun loadOverTime(ctx: Context, sel: Selection): ChartData {
    val db = Database.getInstance(ctx)
    val (from, to) = period(sel, db)
    val today = Util.logicalToday()
    val byDate = db.getEntries(from.toString(), to.toString())
        .mapNotNull { e -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { it to e.steps } }.toMap()
    fun average(start: LocalDate, end: LocalDate): Int {
        val days = byDate.filterKeys { !it.isBefore(start) && !it.isAfter(end) }.values
        return if (days.isEmpty()) 0 else days.average().toInt()
    }
    val average = ctx.getString(R.string.daily_average_title) + " · " + periodLabel(ctx, sel.range, from, to)

    return when (overTimeKind(sel.range)) {
        ChartKind.DAYS -> {
            val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
            ChartData(
                title = if (to == today) ctx.getString(R.string.header_30d) else spanLabel(ctx, from, to),
                values = days.map { byDate[it] ?: 0 }, labels = days.map { it.dayOfMonth.toString() },
                dates = days, kind = ChartKind.DAYS,
                targets = days.map { d -> Selection(StepRange.DAY, d).takeIf { !d.isAfter(today) } },
            )
        }
        ChartKind.WEEKS -> {
            val firstDow = DayOfWeek.of((Util.firstDayOfWeek + 5) % 7 + 1)
            val starts = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
                .filter { it == from || it.dayOfWeek == firstDow }.toList()
            val ends = starts.drop(1).map { it.minusDays(1) } + to
            ChartData(
                title = average,
                values = starts.indices.map { average(starts[it], ends[it]) },
                labels = starts.indices.map {
                    if (starts[it] == ends[it]) "${starts[it].dayOfMonth}" else "${starts[it].dayOfMonth}–${ends[it].dayOfMonth}"
                },
                dates = starts, kind = ChartKind.WEEKS, until = to,
                targets = starts.map { d -> Selection(StepRange.WEEK, d).takeIf { !d.isAfter(today) } },
            )
        }
        ChartKind.MONTHS -> {
            val months = (1..12).map { YearMonth.of(from.year, it) }
            ChartData(
                title = average,
                values = months.map { average(it.atDay(1), it.atEndOfMonth()) },
                labels = months.map { day(it.atDay(1), "MMM") },
                dates = months.map { it.atDay(1) }, kind = ChartKind.MONTHS, until = to,
                targets = months.map { m -> Selection(StepRange.MONTH, minOf(m.atEndOfMonth(), today)).takeIf { !m.atDay(1).isAfter(today) } },
            )
        }
        else -> {
            val years = (from.year..maxOf(to.year, today.year)).toList()
            ChartData(
                title = average,
                values = years.map { average(LocalDate.of(it, 1, 1), LocalDate.of(it, 12, 31)) },
                labels = years.map { it.toString() },
                dates = years.map { LocalDate.of(it, 1, 1) }, kind = ChartKind.YEARS,
                targets = years.map { Selection(StepRange.YEAR, minOf(LocalDate.of(it, 12, 31), today)) }, from = null, until = null,
            )
        }
    }
}

/**
 * How many periods the chart showing [from]–[until] can page back (while they still reach past [minDate])
 * and forward (up to today; spans of 7 or 30 days stop before they'd run past it). All time doesn't page.
 */
fun chartPaging(range: StepRange, from: LocalDate?, until: LocalDate?, minDate: LocalDate, today: LocalDate): Pair<Int, Int> {
    if (from == null || until == null || range == StepRange.ALL) return 0 to 0
    fun back(days: Int) = ChronoUnit.DAYS.between(minDate, from).let { if (it <= 0) 0 else ((it + days - 1) / days).toInt() }
    fun forward(days: Int, rolling: Boolean) = ChronoUnit.DAYS.between(until, today).let {
        if (it <= 0) 0 else if (rolling) (it / days).toInt() else ((it + days - 1) / days).toInt()
    }
    fun months(a: LocalDate, b: LocalDate) =
        ChronoUnit.MONTHS.between(YearMonth.from(a), YearMonth.from(b)).toInt().coerceAtLeast(0)
    val rolling = range == StepRange.SEVEN || range == StepRange.THIRTY || (range == StepRange.DAY && until == today)
    return when (range) {
        StepRange.YEAR -> (from.year - minDate.year).coerceAtLeast(0) to (today.year - until.year).coerceAtLeast(0)
        StepRange.MONTH -> months(minDate, from) to months(until, today)
        StepRange.THIRTY -> back(30) to forward(30, rolling)
        else -> back(7) to forward(7, rolling)
    }
}
