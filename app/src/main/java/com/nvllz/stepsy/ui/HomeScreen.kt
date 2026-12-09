package com.nvllz.stepsy.ui

import com.nvllz.stepsy.ui.components.Eyebrow
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.stepsy.R
import com.nvllz.stepsy.ui.components.*
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.Database
import com.nvllz.stepsy.util.Util
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Date

private fun calToDow(cal: Int): DayOfWeek = DayOfWeek.of((cal + 5) % 7 + 1)

private fun monthIndex(s: Selection): Int? =
    (s as? Selection.Month)?.let { (y, m) -> y * 12 + m }

@Composable
private fun <T> rememberRefreshed(vararg keys: Any?, compute: () -> T): T {
    val latest by rememberUpdatedState(compute)
    val state = remember { mutableStateOf(compute()) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(*keys) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        state.value = withContext(Dispatchers.IO) { latest() }
    }
    return state.value
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeScreen(
    steps: Int,
    paused: Boolean,
    onResume: () -> Unit,
    onUpdateSteps: (Int) -> Unit,
    stepsBlocked: Boolean = false,
    onFixSteps: () -> Unit = {},
    onOpen: (Class<out Activity>, Int?) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val today = Util.logicalToday()

    var filters by remember { mutableStateOf(loadFilterVisibility(ctx)) }
    var selection by remember {
        val sel = loadSelection(ctx)
        val hidden = (sel is Selection.Range && sel.range !in filters.ranges) ||
            (sel is Selection.Year && !filters.years) ||
            sel is Selection.Month
        mutableStateOf(if (hidden) Selection.Range(StepRange.TODAY) else sel)
    }
    var selectedDate by remember { mutableStateOf(today) }
    var pickedDay by remember { mutableStateOf<LocalDate?>(null) }
    val effDay = pickedDay?.takeIf { it != today }
    val viewSel = if (pickedDay == today) Selection.Range(StepRange.TODAY) else selection
    val isTodayView = pickedDay == today ||
        (pickedDay == null && selection == Selection.Range(StepRange.TODAY))
    var editSteps by remember { mutableStateOf(false) }
    var confirmLower by remember { mutableStateOf<Int?>(null) }
    var showFilterPicker by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var pendingEditSteps by remember { mutableStateOf<Int?>(null) }
    val jumpKey = remember { mutableIntStateOf(0) }
    val editable = pickedDay != null || selection == Selection.Range(StepRange.TODAY)

    val goalFlow = remember { AppPreferences.dailyGoalTargetFlow() }
    val goal by goalFlow.collectAsStateWithLifecycle(remember { AppPreferences.dailyGoalTarget })
    var chartRevealed by remember { mutableStateOf(false) }

    val dayTotals = rememberRefreshed(version) { stepsByDay(ctx) }
    val years = remember(dayTotals) {
        dayTotals.filterValues { it > 0 }.keys.map { it.year }.distinct().sorted()
    }

    val goalMet = goal > 0 && steps >= goal
    val summaryBase = rememberRefreshed(selection, pickedDay, goalMet, version) {
        loadSummary(ctx, viewSel, effDay, steps)
    }
    val summary = if (isTodayView) summaryBase.copy(steps = steps) else summaryBase
    val dailyAvgMode = pickedDay == null &&
        selection != Selection.Range(StepRange.TODAY) &&
        selection != Selection.Range(StepRange.SEVEN) &&
        selection != Selection.Range(StepRange.WEEK)
    var weekdayChart by remember { mutableStateOf(loadWeekdayChart(ctx)) }
    // The chart for the selection, or [off] periods before it (negative: after it).
    fun loadChartPage(off: Int): ChartData = when {
        dailyAvgMode && weekdayChart -> loadWeekdayAverages(ctx, selection, off)
        dailyAvgMode -> loadOverTime(ctx, selection, off)
        pickedDay == null && selection == Selection.Range(StepRange.WEEK) -> loadChart(ctx, false, today, 0, off)
        else -> loadChart(ctx, effDay == null, selectedDate, 0, off)
    }.copy(shift = off)
    fun withLiveToday(c: ChartData): ChartData {
        val i = if (c.kind == ChartKind.DAYS) c.dates.indexOf(today) else -1
        return if (i < 0) c else c.copy(values = c.values.toMutableList().also { it[i] = steps })
    }
    val chartBase = rememberRefreshed(pickedDay, selectedDate, selection, version, weekdayChart) { loadChartPage(0) }
    val chart = remember(chartBase, steps) { withLiveToday(chartBase) }
    val minDate = remember { firstEntryDate(ctx) }
    // Swiping pages the chart alone through other periods, like the calendar; a new selection starts over,
    // while switching between bars over time and weekdays keeps the period in view.
    var chartShift by remember(selection, pickedDay) { mutableIntStateOf(0) }
    val chartPager = remember(chartBase.kind, chartBase.from, chartBase.until, dailyAvgMode, minDate) {
        val (back, forward) = chartPaging(selection, dailyAvgMode, chartBase.from, chartBase.until, minDate, today)
        val start = (back - chartShift).coerceIn(0, back + forward)
        ChartPager(back, PagerState(currentPage = start) { back + forward + 1 }, chartBase.kind)
    }
    LaunchedEffect(chartPager) {
        snapshotFlow { chartPager.state.settledPage }.collect { chartShift = chartPager.back - it }
    }
    val calendarSteps = remember(dayTotals, steps) { dayTotals + (today to steps) }

    LaunchedEffect(steps) {
        val target = pendingEditSteps
        if (target != null && target == steps) {
            pendingEditSteps = null
            version++
        }
    }
    var wasPaused by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (wasPaused) version++
        onPauseOrDispose { wasPaused = true }
    }
    LaunchedEffect(steps) {
        delay(5_000)
        version++
    }
    val dayView = pickedDay != null || selection == Selection.Range(StepRange.TODAY)
    val s = summary
    fun dayHeader(d: LocalDate): String = dayTitle(Date(Util.dateStringToCalendarMillis(d.toString())))
    val ranges = StepRange.entries.filter { it in filters.ranges }.map<StepRange, Pair<Selection?, String>> {
        Selection.Range(it) to stringResource(it.label)
    } + (if (filters.years) years.map { Selection.Year(it) to it.toString() } else emptyList())

    val rangesLive by rememberUpdatedState(ranges)

    val toast = LocalToast.current

    fun applyEdit(n: Int) {
        val day = effDay
        if (day == null) {
            onUpdateSteps(n)
            if (n != steps) {
                pendingEditSteps = n
                version++
            }
        } else scope.launch {
            withContext(Dispatchers.IO) {
                val db = Database.getInstance(ctx)
                db.addEntry(day.toString(), n)
            }
            version++
        }
        toast.show(ctx.getString(R.string.steps_updated), ToastKind.SUCCESS)
    }

    fun scrollToTop(fast: Boolean = false) {
        scope.launch {
            scroll.animateScrollTo(0, tween(if (fast) 250 else 850, easing = FastOutSlowInEasing))
        }
    }

    // A month opened from the calendar or a bar; the current one is simply the Month range.
    fun openMonth(y: Int, m: Int) {
        val current = YearMonth.from(today) == YearMonth.of(y, m) && StepRange.MONTH in filters.ranges
        selection = if (current) Selection.Range(StepRange.MONTH) else Selection.Month(y, m)
        pickedDay = null
        selectedDate = if (current) today else LocalDate.of(y, m, 1)
    }

    fun selectFilter(sel: Selection) {
        selection = sel
        pickedDay = null
        selectedDate = today
        saveSelection(ctx, sel)
        if (sel == Selection.Range(StepRange.TODAY)) jumpKey.intValue++
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(onOpen = onOpen) {
                PillSelector(
                    // Any month shows as the Month range; tapping that pill again returns to the current month.
                    options = ranges, selected = when {
                        pickedDay != null -> null
                        selection is Selection.Month -> Selection.Range(StepRange.MONTH)
                        else -> selection
                    },
                    onLongClick = { showFilterPicker = true },
                    onSelect = { sel -> if (sel != null) selectFilter(sel) },
                    chipPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    alignment = Alignment.CenterStart,
                )
            }

            AnimatedVisibility(
                visible = stepsBlocked,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) { StepsOffStrip(onFixSteps) }

            AnimatedVisibility(
                visible = paused && !stepsBlocked,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) { PausedStrip(onResume) }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 16.dp)
            ) {

                Column(
                    Modifier.fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = selection,
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                        transitionSpec = {
                            val from = rangesLive.indexOfFirst { it.first == initialState }
                            val to = rangesLive.indexOfFirst { it.first == targetState }
                            val mi = monthIndex(initialState); val mt = monthIndex(targetState)
                            val dir = when {
                                mi != null && mt != null -> if (mt < mi) -1 else 1
                                from >= 0 && to >= 0 && to < from -> -1
                                else -> 1
                            }
                            (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { dir * it } + fadeIn(tween(200)))
                                .togetherWith(
                                    slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -dir * it } + fadeOut(tween(180)),
                                ) using SizeTransform(clip = false)
                        },
                        label = "heroPage",
                    ) { sel ->
                        val showGoalDays = !dayView
                        val live = sel == selection
                        var goalDaysLive by remember { mutableStateOf(showGoalDays) }
                        if (live) goalDaysLive = showGoalDays
                        var goalDaysShown by remember { mutableStateOf(s.goalDays) }
                        if (goalDaysLive) goalDaysShown = s.goalDays
                        var headerShown by remember { mutableStateOf("") }
                        val day = pickedDay
                        if (live) headerShown = if (day != null) dayHeader(day) else s.header

                        var ringLive by remember { mutableStateOf(dayView) }
                        if (live) ringLive = dayView

                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            // Day views only. The ring has a fixed size: counts above four digits may reach past it.
                            Box(Modifier.fillMaxWidth().then(if (ringLive) Modifier.height(RingSize) else Modifier), contentAlignment = Alignment.Center) {
                                if (ringLive) StepRing(s.steps, goal, 12.dp, Modifier.size(RingSize))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Eyebrow(headerShown, Modifier.padding(bottom = 4.dp))
                                    CountText(
                                        s.steps,
                                        Util::formatSteps,
                                        MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                        Modifier.clip(MaterialTheme.shapes.medium).clickable(enabled = editable) { editSteps = true },
                                        duration = CountTextDefaultDuration,
                                    )
                                    Eyebrow(ctx.resources.getQuantityString(R.plurals.steps_word, s.steps))
                                }
                            }
                            if (goal > 0) {
                                Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                                    androidx.compose.animation.AnimatedVisibility(goalDaysLive, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                                        Text(ctx.resources.getQuantityString(R.plurals.goal_reached_times, goalDaysShown, goalDaysShown),
                                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                val panelHeight by animateDpAsState(if (dailyAvgMode) 292.dp else 260.dp, label = "chartPanel")
                Panel(Modifier.height(panelHeight)) {
                    var chartLabelShown by remember { mutableStateOf("") }
                    val shownOff = chartPager.back - chartPager.state.currentPage
                    val shown = if (shownOff == 0) chart else chartPager.pages[shownOff] ?: chart
                    if (shown.weekdayAverages || !shown.past7 || effDay == null) {
                        chartLabelShown = when {
                            shown.range.isEmpty() -> shown.header
                            shown.kind != ChartKind.DAYS || effDay != null || shown.shift != 0 -> "${shown.header} · ${shown.range}"
                            else -> shown.header
                        }
                    }
                    Text(
                        text = chartLabelShown,
                        style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                    )
                    // Long ranges: bars over time (weeks, months, years or days) or the weekday averages.
                    AnimatedVisibility(dailyAvgMode, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        var unitShown by remember { mutableStateOf(ChartKind.WEEKS) }
                        if (dailyAvgMode) unitShown = overTimeKind(selection)
                        Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
                            PillSelector(
                                options = listOf(
                                    false to stringResource(when (unitShown) {
                                        ChartKind.DAYS -> R.string.chart_by_days
                                        ChartKind.WEEKS -> R.string.chart_by_weeks
                                        ChartKind.MONTHS -> R.string.chart_by_months
                                        else -> R.string.chart_by_years
                                    }),
                                    true to stringResource(R.string.chart_by_weekdays),
                                ),
                                selected = weekdayChart,
                                onSelect = { weekdayChart = it; saveWeekdayChart(ctx, it) },
                                chipPadding = PaddingValues(horizontal = 12.dp, vertical = 3.dp),
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = chartPager,
                        // Another kind of bars fades in; a new period of the same kind just takes over.
                        contentKey = { it.kind },
                        transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(150))) },
                        label = "chartPager",
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) { cp -> HorizontalPager(cp.state, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                        val off = cp.back - page
                        val c = if (off == 0) chart else {
                            val loaded = rememberRefreshed(version) { loadChartPage(off) }
                            remember(loaded, steps) { withLiveToday(loaded) }
                        }
                        SideEffect { cp.pages[off] = c }
                        StepsBarChart(
                        values = c.values, labels = c.labels,
                        goal = if (goal > 0) goal else 0,
                        selectedIndex = pickedDay?.let { c.dates.indexOf(it) }?.takeIf { it >= 0 },
                        boldIndex = if (dayView) c.dates.indexOf(pickedDay ?: today).takeIf { it >= 0 } else null,
                        revealInstant = chartRevealed,
                        onReveal = { chartRevealed = true },
                        onBarClick = { i ->
                            val target = c.targets.getOrNull(i)
                            when {
                                target is Selection.Month -> {
                                    openMonth(target.year, target.month)
                                    scrollToTop(fast = true)
                                }
                                target is Selection.Year -> {
                                    selection = target
                                    pickedDay = null
                                    selectedDate = if (target.year == today.year) today else LocalDate.of(target.year, 12, 31)
                                    scrollToTop(fast = true)
                                }
                                else -> c.dates.getOrNull(i)?.let { d ->
                                    if (!d.isAfter(today)) {
                                        selectedDate = d; pickedDay = d
                                        scrollToTop(fast = true)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) } }
                }

                Panel(Modifier.padding(top = 16.dp)) {
                    MonthCalendar(
                        selected = selectedDate, minDate = minDate, maxDate = today,
                        firstDay = calToDow(Util.firstDayOfWeek), daySteps = calendarSteps, goal = goal,
                        onSelect = {
                            selectedDate = it
                            pickedDay = it
                        },
                        onMonthClick = { y, m ->
                            openMonth(y, m)
                            scrollToTop()
                        },
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(12.dp))
            }
        }
    }

    if (editSteps) {
        val dialogDate = if (selectedDate == today) {
            stringResource(R.string.label_today)
        } else {
            selectedDate.toString()
        }
        NumberInputDialog(
            stringResource(R.string.edit_step_count_for_date, stringResource(R.string.edit_step_count), dialogDate),
            s.steps.toString(),
            onConfirm = { input ->
                editSteps = false
                val n = input.toIntOrNull()
                when { n == null -> toast.show(ctx.getString(R.string.invalid_step_count), ToastKind.ERROR); n < s.steps -> confirmLower = n; else -> applyEdit(n) }
            }, onDismiss = { editSteps = false })
    }
    confirmLower?.let { n ->
        MessageDialog(
            stringResource(R.string.confirm_decrease_title),
            stringResource(R.string.confirm_decrease_message),
            onConfirm = { confirmLower = null; applyEdit(n) },
            onDismiss = { confirmLower = null },
        )
    }

    if (showFilterPicker) {
        FilterPickerDialog(
            filters,
            onApply = { nf ->
                showFilterPicker = false
                if (nf != filters) {
                    filters = nf
                    saveFilterVisibility(ctx, nf)
                    val sel = selection
                    val hidden = (sel is Selection.Year && !nf.years) ||
                        (sel is Selection.Range && sel.range !in nf.ranges)
                    if (hidden) {
                        selection = Selection.Range(StepRange.TODAY)
                        saveSelection(ctx, selection)
                    }
                }
            },
            onDismiss = { showFilterPicker = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterPickerDialog(
    filters: FilterVisibility,
    onApply: (FilterVisibility) -> Unit,
    onDismiss: () -> Unit,
) {
    var yearsOn by remember { mutableStateOf(filters.years) }
    var rangesOn by remember { mutableStateOf(filters.ranges) }
    StepsyDialog(
        title = stringResource(R.string.filters_title),
        onDismiss = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { onApply(FilterVisibility(yearsOn, rangesOn)) },
    ) {
        FlowRow(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChipLabel(stringResource(R.string.label_today), on = true, onClick = null)
            StepRange.entries.filter { it != StepRange.TODAY }.forEach { r ->
                FilterChipLabel(stringResource(r.label), on = r in rangesOn) {
                    rangesOn = if (r in rangesOn) rangesOn - r else rangesOn + r
                }
            }
            FilterChipLabel(stringResource(R.string.filters_years), on = yearsOn) { yearsOn = !yearsOn }
        }
    }
}

@Composable
internal fun FilterChipLabel(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    FilterChip(
        selected = on,
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        label = { Text(label, maxLines = 1) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    onOpen: (Class<out Activity>, Int?) -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { Row(content = content) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                IconButton(onClick = { open = true }) {
                    Icon(
                        painter = painterResource(androidx.appcompat.R.drawable.abc_ic_menu_overflow_material),
                        contentDescription = stringResource(R.string.settings),
                    )
                }

                DropdownMenu(
                    expanded = open,
                    onDismissRequest = { open = false },
                ) {
                    listOf(
                        R.drawable.ic_target to (R.string.daily_goals to DailyGoalsActivity::class.java),
                        R.drawable.ic_settings to (R.string.settings to SettingsActivity::class.java),
                        R.drawable.ic_info to (R.string.about_stepsy to AboutActivity::class.java),
                    ).forEach { (icon, item) ->
                        val (label, cls) = item

                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            leadingIcon = {
                                Icon(
                                    painterResource(icon),
                                    null,
                                    Modifier.size(24.dp),
                                )
                            },
                            onClick = {
                                open = false
                                onOpen(cls, null)
                            },
                        )
                    }
                }
            }
        }
    }
}

private val RingSize = 200.dp

/** The chart's pages: [back] periods before the selection's one (page [back]) and the rest up to today's. */
private class ChartPager(val back: Int, val state: PagerState, val kind: ChartKind) {
    /** The charts the pages have loaded, by periods back, for the title. */
    val pages = mutableStateMapOf<Int, ChartData>()
}
