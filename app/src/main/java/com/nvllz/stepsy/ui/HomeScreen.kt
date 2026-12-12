package com.nvllz.stepsy.ui

import com.nvllz.stepsy.ui.components.Eyebrow
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.datastore.preferences.core.edit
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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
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
    // One range type around one anchor day; switching range keeps the day, Home always opens at today.
    var selection by remember {
        val r = loadSavedRange(ctx)
        mutableStateOf(Selection(if (r in filters.ranges) r else StepRange.DAY, today))
    }
    val range = selection.range
    val anchor = selection.anchor
    val dayView = range == StepRange.DAY
    val effDay = anchor.takeIf { dayView && it != today }
    val isTodayView = dayView && anchor == today
    var editSteps by remember { mutableStateOf(false) }
    var confirmLower by remember { mutableStateOf<Int?>(null) }
    var showFilterPicker by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var pendingEditSteps by remember { mutableStateOf<Int?>(null) }
    val jumpKey = remember { mutableIntStateOf(0) }

    val goalFlow = remember { AppPreferences.dailyGoalTargetFlow() }
    val goal by goalFlow.collectAsStateWithLifecycle(remember { AppPreferences.dailyGoalTarget })
    var chartRevealed by remember { mutableStateOf(false) }

    val dayTotals = rememberRefreshed(version) { stepsByDay(ctx) }

    val goalMet = goal > 0 && steps >= goal
    val summaryBase = rememberRefreshed(selection, goalMet, version) { loadSummary(ctx, selection, steps) }
    val summary = if (isTodayView) summaryBase.copy(steps = steps) else summaryBase
    val dailyAvgMode = isLongRange(range)
    var weekdayChart by remember { mutableStateOf(loadWeekdayChart(ctx)) }
    // The chart for the selection, or [off] periods before it (negative: after it).
    fun loadChartPage(off: Int): ChartData = loadChartFor(ctx, selection, off, weekdayChart)
    fun withLiveToday(c: ChartData): ChartData {
        val i = if (c.kind == ChartKind.DAYS) c.dates.indexOf(today) else -1
        return if (i < 0) c else c.copy(values = c.values.toMutableList().also { it[i] = steps })
    }
    val chartBase = rememberRefreshed(selection, version, weekdayChart) { loadChartPage(0) }
    val chart = remember(chartBase, steps) { withLiveToday(chartBase) }
    val minDate = remember { firstEntryDate(ctx) }
    // The chart pages like the calendar. Where a swipe settles becomes the shown period: the anchor moves
    // by as many periods (never past today), so the hero and the calendar follow the chart.
    val chartPager = remember(chartBase.kind, chartBase.from, chartBase.until, range, minDate) {
        val (back, forward) = chartPaging(range, chartBase.from, chartBase.until, minDate, today)
        ChartPager(back, PagerState(currentPage = back) { back + forward + 1 }, chartBase.kind, selection)
    }
    LaunchedEffect(chartPager) {
        snapshotFlow { chartPager.state.settledPage }.collect { page ->
            val off = chartPager.back - page
            if (off == 0) return@collect
            val base = chartPager.selection
            val moved = Selection(base.range, minOf(shiftAnchor(base.range, base.anchor, off), today))
            if (moved != selection) selection = moved
        }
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
    val s = summary
    val ranges = StepRange.entries.filter { it in filters.ranges }.map { it to stringResource(it.label) }
    val rangesLive by rememberUpdatedState(ranges)

    val toast = LocalToast.current

    var showTheme by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    val storedTheme by remember { AppPreferences.themeFlow() }.collectAsStateWithLifecycle(remember { AppPreferences.theme })
    val pauseOptions = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringExtra(TileDialogActivity.EXTRA_TOAST_TEXT)?.let { message ->
                toast.show(message, ToastKind.INFO, ToastState.DURATION_LONG)
            }
        }
    }
    val menu = listOf(
        if (paused) MenuEntry(R.drawable.ic_play, R.string.pref_resume_counting, onResume)
        else MenuEntry(R.drawable.ic_pause, R.string.pause_step_counting) {
            pauseOptions.launch(Intent(ctx, TileDialogActivity::class.java).putExtra(TileDialogActivity.EXTRA_FROM_APP, true))
        },
        MenuEntry(R.drawable.ic_target, R.string.daily_goals) { showGoal = true },
        MenuEntry(R.drawable.ic_height, R.string.header_personal_data) { showDetails = true },
        MenuEntry(R.drawable.ic_theme, R.string.theme) { showTheme = true },
        MenuEntry(R.drawable.ic_settings, R.string.settings) { onOpen(SettingsActivity::class.java, null) },
        MenuEntry(R.drawable.ic_info, R.string.about_stepsy) { onOpen(AboutActivity::class.java, null) },
    )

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

    /** Show [sel]; a range hidden from the range bar falls back to the day. */
    fun open(sel: Selection) {
        selection = if (sel.range in filters.ranges) sel else Selection(StepRange.DAY, sel.anchor)
    }

    // A pill switches the range type around the same day; the pill already lit goes back to today.
    fun selectRange(r: StepRange) {
        selection = Selection(r, if (r == range) today else anchor)
        saveRange(ctx, r)
        jumpKey.intValue++
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(menu) {
                PillSelector(
                    options = ranges, selected = range,
                    onLongClick = { showFilterPicker = true },
                    onSelect = { selectRange(it) },
                    chipPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    alignment = Alignment.CenterStart,
                    fill = true,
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
                            // Another range slides by its place in the range bar, another day of the same range by time.
                            val from = rangesLive.indexOfFirst { it.first == initialState.range }
                            val to = rangesLive.indexOfFirst { it.first == targetState.range }
                            val dir = when {
                                from == to -> if (targetState.anchor < initialState.anchor) -1 else 1
                                to < from -> -1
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
                        if (live) headerShown = s.header

                        var ringLive by remember { mutableStateOf(dayView) }
                        if (live) ringLive = dayView

                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            // Day views only. The ring has a fixed size: counts above four digits may reach past it.
                            Box(Modifier.fillMaxWidth().then(if (ringLive) Modifier.height(RingSize) else Modifier), contentAlignment = Alignment.Center) {
                                if (ringLive) StepRing(s.steps, goal, 12.dp, Modifier.size(RingSize), pulse = live && isTodayView)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Eyebrow(headerShown, Modifier.padding(bottom = 4.dp))
                                    // Inside the ring a count wider than four digits shrinks just enough to stay clear of it,
                                    // sized by the final number so it doesn't jump while counting.
                                    val big = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                                    val measurer = rememberTextMeasurer()
                                    val maxWidth = with(LocalDensity.current) { RingTextWidth.toPx() }
                                    val countStyle = if (!ringLive) big else {
                                        val width = remember(s.steps, big) {
                                            measurer.measure(Util.formatSteps(s.steps), big.copy(fontFeatureSettings = "tnum")).size.width
                                        }
                                        if (width <= maxWidth) big else big.copy(fontSize = big.fontSize * (maxWidth / width))
                                    }
                                    CountText(
                                        s.steps,
                                        Util::formatSteps,
                                        countStyle,
                                        Modifier.clip(MaterialTheme.shapes.medium).clickable(enabled = dayView) { editSteps = true },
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
                    val shownOff = chartPager.back - chartPager.state.currentPage
                    val shown = if (shownOff == 0) chart else chartPager.pages[shownOff] ?: chart
                    Text(
                        text = shown.title,
                        style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                    )
                    // Long ranges: bars over time (weeks, months, years or days) or the weekday averages.
                    AnimatedVisibility(dailyAvgMode, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        var unitShown by remember { mutableStateOf(ChartKind.WEEKS) }
                        if (dailyAvgMode) unitShown = overTimeKind(range)
                        Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
                            PillSelector(
                                options = listOf(
                                    false to stringResource(when (unitShown) {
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
                        selectedIndex = if (dayView && anchor != today) c.dates.indexOf(anchor).takeIf { it >= 0 } else null,
                        boldIndex = if (dayView) c.dates.indexOf(anchor).takeIf { it >= 0 } else null,
                        revealInstant = chartRevealed,
                        onReveal = { chartRevealed = true },
                        onBarClick = { i ->
                            c.targets.getOrNull(i)?.let {
                                open(it)
                                scrollToTop(fast = true)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) } }
                }

                Panel(Modifier.padding(top = 16.dp)) {
                    MonthCalendar(
                        selected = anchor, minDate = minDate, maxDate = today, jumpKey = jumpKey.intValue,
                        firstDay = calToDow(Util.firstDayOfWeek), daySteps = calendarSteps, goal = goal,
                        onSelect = {
                            open(Selection(StepRange.DAY, it))
                            scrollToTop()
                        },
                        onMonthClick = { y, m ->
                            open(Selection(StepRange.MONTH, minOf(YearMonth.of(y, m).atEndOfMonth(), today)))
                            scrollToTop()
                        },
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(12.dp))
            }
        }
    }

    if (editSteps) {
        val dialogDate = if (anchor == today) {
            stringResource(R.string.label_today)
        } else {
            dayTitle(Date(Util.dateStringToCalendarMillis(anchor.toString())))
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

    if (showGoal) DailyGoalDialog(onDismiss = { showGoal = false })
    if (showDetails) PersonalDetailsDialog(onDismiss = { showDetails = false })

    if (showTheme) {
        // Applies on tap, so the screen behind shows the choice; Done just closes.
        StepsyDialog(
            title = stringResource(R.string.theme),
            onDismiss = { showTheme = false },
            confirmText = stringResource(R.string.done),
            onConfirm = { showTheme = false },
            dismissText = null,
        ) {
            SegmentedSelector(
                options = remember(ctx) { entriesZip(ctx, R.array.theme_entries, R.array.theme_values) },
                selected = storedTheme,
                onSelect = { chosen ->
                    scope.launch {
                        AppPreferences.dataStore.edit { it[AppPreferences.PreferenceKeys.THEME] = chosen }
                    }
                },
                iconOf = { value ->
                    when (value) {
                        "light" -> R.drawable.ic_theme_light
                        "dark" -> R.drawable.ic_theme_dark
                        else -> R.drawable.ic_theme
                    }
                },
                iconLabels = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showFilterPicker) {
        FilterPickerDialog(
            filters,
            onApply = { nf ->
                showFilterPicker = false
                if (nf != filters) {
                    filters = nf
                    saveFilterVisibility(ctx, nf)
                    if (range !in nf.ranges) {
                        selection = Selection(StepRange.DAY, anchor)
                        saveRange(ctx, StepRange.DAY)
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
    var rangesOn by remember { mutableStateOf(filters.ranges) }
    StepsyDialog(
        title = stringResource(R.string.filters_title),
        onDismiss = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { onApply(FilterVisibility(rangesOn)) },
    ) {
        FlowRow(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChipLabel(stringResource(R.string.label_day), on = true, onClick = null)
            StepRange.entries.filter { it != StepRange.DAY }.forEach { r ->
                FilterChipLabel(stringResource(r.label), on = r in rangesOn) {
                    rangesOn = if (r in rangesOn) rangesOn - r else rangesOn + r
                }
            }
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
    menu: List<MenuEntry>,
    content: @Composable RowScope.() -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 48.dp),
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
                    menu.forEach { entry ->
                        DropdownMenuItem(
                            text = { Text(stringResource(entry.label)) },
                            leadingIcon = {
                                Icon(
                                    painterResource(entry.icon),
                                    null,
                                    Modifier.size(24.dp),
                                )
                            },
                            onClick = {
                                open = false
                                entry.onClick()
                            },
                        )
                    }
                }
            }
        }
    }
}

private class MenuEntry(val icon: Int, val label: Int, val onClick: () -> Unit)

private val RingSize = 200.dp
/** The widest a count may be inside the ring: its inner width with some room to spare. */
private val RingTextWidth = 148.dp

/** The chart's pages: [back] periods before [selection]'s one (page [back]) and the rest up to today's. */
private class ChartPager(val back: Int, val state: PagerState, val kind: ChartKind, val selection: Selection) {
    /** The charts the pages have loaded, by periods back, for the title. */
    val pages = mutableStateMapOf<Int, ChartData>()
}
