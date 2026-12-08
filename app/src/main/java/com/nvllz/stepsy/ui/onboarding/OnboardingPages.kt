package com.nvllz.stepsy.ui.onboarding

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.stepsy.R
import com.nvllz.stepsy.ui.BodyHeightImperialDialog
import com.nvllz.stepsy.ui.bodyHeightText
import com.nvllz.stepsy.ui.components.NumberFieldDialog
import com.nvllz.stepsy.ui.components.PillSelector
import com.nvllz.stepsy.ui.components.PrimaryButton
import com.nvllz.stepsy.ui.components.SecondaryButton
import com.nvllz.stepsy.ui.components.SettingDivider
import com.nvllz.stepsy.ui.components.SettingGroup
import com.nvllz.stepsy.ui.components.SettingRow
import com.nvllz.stepsy.ui.components.StepsyDialog
import com.nvllz.stepsy.ui.components.fieldColors
import com.nvllz.stepsy.ui.theme.Chivo
import com.nvllz.stepsy.ui.theme.StepsyTheme
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.TrackingAccess.Ask
import com.nvllz.stepsy.util.Util
import com.nvllz.stepsy.util.Util.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
internal fun PageScaffold(
    body: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            content = body,
        )
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}

@Composable
internal fun PageText(label: String, title: String, body: String) {
    Text(
        label.uppercase(),
        fontSize = 12.sp, letterSpacing = 2.sp,
        fontWeight = FontWeight.SemiBold, color = StepsyTheme.colors.accent,
        modifier = Modifier.padding(top = 16.dp),
    )
    Text(
        title,
        fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp),
    )
    Text(
        body,
        fontSize = 15.sp, lineHeight = 21.sp,
        fontWeight = FontWeight.Light,
        modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
    )
}

@Composable
internal fun PageNote(text: String, center: Boolean = false) {
    Text(
        text,
        fontSize = 13.sp, lineHeight = 18.sp, color = StepsyTheme.colors.accent,
        textAlign = if (center) TextAlign.Center else null,
        style = TextStyle(
            lineBreak = LineBreak(
                strictness = LineBreak.Strictness.Default,
                wordBreak = LineBreak.WordBreak.Default,
                strategy = LineBreak.Strategy.Balanced,
            ),
        ),
        modifier = Modifier
            .then(if (center) Modifier.fillMaxWidth() else Modifier)
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
internal fun FoldSwap(state: Int, content: @Composable ColumnScope.(Int) -> Unit) {
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (fadeIn(tween(200)) + expandVertically(tween(280, easing = FastOutSlowInEasing)))
                .togetherWith(
                    fadeOut(tween(120)) + shrinkVertically(tween(280, easing = FastOutSlowInEasing)),
                )
        },
        label = "foldSwap",
    ) { s ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content(s)
        }
    }
}

@Composable
internal fun StatusMark(on: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    val description = stringResource(if (on) R.string.onboarding_status_on else R.string.onboarding_status_off)
    val fill by animateColorAsState(
        if (on) ink else ink.copy(alpha = 0.08f),
        tween(250),
        label = "statusFill",
    )
    val check by animateFloatAsState(if (on) 1f else 0f, tween(250), label = "statusCheck")
    Box(
        Modifier.size(28.dp).clip(CircleShape)
            .background(fill)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_check), null,
            tint = StepsyTheme.colors.background,
            modifier = Modifier.size(16.dp).graphicsLayer { alpha = check },
        )
    }
}

@Composable
private fun <T> prefsState(flow: () -> Flow<T>, initial: () -> T): State<T> {
    val remembered = remember { flow() }
    return remembered.collectAsStateWithLifecycle(initialValue = remember { initial() })
}

private const val RESTORE_BUSY = 4

@Composable
internal fun WelcomePage(
    hasSensor: Boolean,
    restoreState: Int,
    restoredRows: Int,
    busy: Boolean,
    onRestore: () -> Unit,
    onNext: () -> Unit,
) {
    val ctx = LocalContext.current
    val compact = LocalConfiguration.current.screenHeightDp < 600
    val restoreCode = if (busy) RESTORE_BUSY else restoreState

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            WelcomeHeadline(compact)
            Spacer(Modifier.weight(1f))
            FeatureBullets(compact)
            Spacer(Modifier.weight(1f))
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!hasSensor) PageNote(stringResource(R.string.onboarding_no_sensor))

            FoldSwap(restoreCode) { s ->
                val summary = when (s) {
                    RESTORE_BUSY -> stringResource(R.string.onboarding_restore_busy)
                    RESTORE_DONE -> ctx.resources.getQuantityString(
                        R.plurals.onboarding_restore_result, restoredRows, restoredRows,
                    )
                    RESTORE_INVALID -> stringResource(R.string.import_invalid_file)
                    RESTORE_FAILED -> stringResource(R.string.cannot_open_file)
                    else -> stringResource(R.string.onboarding_restore_summary)
                }
                SettingGroup {
                    if (s == RESTORE_DONE) {
                        SettingRow(
                            title = stringResource(R.string.onboarding_restore_done_title),
                            summary = summary,
                            icon = R.drawable.ic_import,
                            trailing = { StatusMark(true) },
                        )
                    } else {
                        SettingRow(
                            title = stringResource(R.string.onboarding_restore_title),
                            summary = summary,
                            icon = R.drawable.ic_import,
                            enabled = s != RESTORE_BUSY,
                            onClick = onRestore,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                stringResource(R.string.onboarding_get_started), onNext,
                Modifier.fillMaxWidth(), enabled = !busy,
            )
        }
    }
}

@Composable
private fun WelcomeHeadline(compact: Boolean) {
    val nameSize = if (compact) 32.sp else 40.sp
    val nameLine = if (compact) 38.sp else 46.sp
    val subSize = if (compact) 19.sp else 24.sp
    val subLine = if (compact) 24.sp else 30.sp
    Column(
        Modifier.fillMaxWidth().padding(top = if (compact) 12.dp else 20.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Text(
            stringResource(R.string.app_name),
            style = TextStyle(
                fontFamily = Chivo, fontWeight = FontWeight.Bold, fontSize = nameSize,
                lineHeight = nameLine,
                color = MaterialTheme.colorScheme.onSurface,
            ),
        )
        Text(
            stringResource(R.string.onboarding_welcome_headline_b),
            style = TextStyle(
                fontFamily = Chivo, fontWeight = FontWeight.SemiBold, fontSize = subSize,
                lineHeight = subLine,
                color = StepsyTheme.colors.accent,
            ),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun FeatureBullets(compact: Boolean) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        listOf(R.string.onboarding_welcome_point_offline, R.string.onboarding_welcome_point_battery).forEach {
            Text(
                stringResource(it),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontFamily = Chivo, fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 17.sp else 20.sp,
                    lineHeight = if (compact) 22.sp else 26.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
            )
        }
    }
}

@Composable
internal fun AccessPage(
    showSteps: Boolean,
    granted: Boolean,
    stepsAsk: Int,
    onAllowSteps: () -> Unit,
    onOpenAppSettings: () -> Unit,
    notificationsOn: Boolean,
    notificationsBlocked: Boolean,
    onAllowNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    batteryExempt: Boolean,
    batteryTried: Boolean,
    batteryRoute: Int,
    onAllowBattery: () -> Unit,
    onNext: () -> Unit,
) {
    val blocked = stepsAsk == Ask.BLOCKED.ordinal
    val denied = stepsAsk == Ask.DENIED.ordinal
    val showNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    PageScaffold(
        body = {
            PageText(
                stringResource(R.string.onboarding_access_label),
                stringResource(R.string.onboarding_access_title),
                stringResource(R.string.onboarding_access_body),
            )
            Spacer(Modifier.height(8.dp))
            SettingGroup {
                if (showSteps) {
                    SettingRow(
                        title = stringResource(R.string.onboarding_steps_label),
                        summary = stringResource(
                            when {
                                granted -> R.string.onboarding_steps_on
                                blocked -> R.string.onboarding_steps_blocked
                                denied -> R.string.onboarding_steps_denied
                                else -> R.string.onboarding_steps_idle
                            },
                        ),
                        icon = R.drawable.ic_activity,
                        onClick = when {
                            granted -> null
                            blocked -> onOpenAppSettings
                            else -> onAllowSteps
                        },
                        trailing = { StatusMark(granted) },
                    )
                    SettingDivider()
                }
                if (showNotifications) {
                    SettingRow(
                        title = stringResource(R.string.section_notifications),
                        summary = stringResource(
                            when {
                                notificationsOn -> R.string.onboarding_reminders_on
                                notificationsBlocked -> R.string.onboarding_reminders_blocked
                                else -> R.string.onboarding_reminders_summary
                            },
                        ),
                        icon = R.drawable.ic_notifications_active,
                        onClick = when {
                            notificationsOn -> null
                            notificationsBlocked -> onOpenNotificationSettings
                            else -> onAllowNotifications
                        },
                        trailing = { StatusMark(notificationsOn) },
                    )
                    SettingDivider()
                }
                SettingRow(
                    title = stringResource(R.string.onboarding_pocket_row),
                    summary = stringResource(
                        if (batteryExempt) R.string.onboarding_pocket_on else R.string.onboarding_pocket_off,
                    ),
                    icon = R.drawable.ic_battery,
                    onClick = if (batteryExempt) null else onAllowBattery,
                    trailing = { StatusMark(batteryExempt) },
                )
            }
            FoldSwap(
                when {
                    showSteps && blocked -> 1
                    showSteps && denied -> 2
                    !batteryExempt && batteryTried && batteryRoute < 0 -> 3
                    !batteryExempt && batteryTried && batteryRoute > 0 -> 4
                    else -> 0
                },
            ) { s ->
                when (s) {
                    1 -> PageNote(stringResource(R.string.onboarding_steps_note_blocked), center = true)
                    2 -> PageNote(stringResource(R.string.onboarding_steps_note_denied), center = true)
                    3 -> PageNote(stringResource(R.string.onboarding_pocket_note_none), center = true)
                    4 -> PageNote(stringResource(R.string.onboarding_pocket_note_manual), center = true)
                }
            }
            Spacer(Modifier.height(24.dp))
        },
        actions = {
            FoldSwap(if (granted || !showSteps || blocked) 0 else 1) { s ->
                if (s == 0) {
                    PrimaryButton(stringResource(R.string.onboarding_continue), onNext, Modifier.fillMaxWidth())
                } else {
                    PrimaryButton(stringResource(R.string.onboarding_allow), onAllowSteps, Modifier.fillMaxWidth())
                    SecondaryButton(stringResource(R.string.onboarding_not_now), onNext, Modifier.fillMaxWidth())
                }
            }
        },
    )
}

@Composable
internal fun YouPage(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val height by prefsState({ AppPreferences.heightFlow() }, { AppPreferences.height })
    val system by prefsState({ AppPreferences.unitSystemFlow() }, { AppPreferences.unitSystem })
    val goal by prefsState({ AppPreferences.dailyGoalTargetFlow() }, { AppPreferences.dailyGoalTarget })
    val imperial = system == UnitSystem.IMPERIAL
    var heightOpen by rememberSaveable { mutableStateOf(false) }
    var customGoalOpen by rememberSaveable { mutableStateOf(false) }

    val heightUnit = if (imperial) "${stringResource(R.string.unit_ft)}/${stringResource(R.string.unit_in)}"
    else stringResource(R.string.unit_cm)
    val unitOptions = remember(ctx) {
        ctx.resources.getStringArray(R.array.unit_system_values)
            .zip(ctx.resources.getStringArray(R.array.unit_system_entries)) { value, label -> value to label }
    }
    val goalOptions = Util.GOAL_PRESETS.zip(
        listOf(stringResource(R.string.goal_preset_off)) +
            Util.GOAL_PRESETS.drop(1).map { Util.formatShortSteps(it.toLong(), ctx) }
    ) + (-1 to stringResource(R.string.goal_preset_custom))

    fun writeHeight(cm: Int) {
        scope.launch {
            AppPreferences.dataStore.edit { it[AppPreferences.PreferenceKeys.HEIGHT] = cm.toString() }
        }
    }

    fun writeGoal(value: Int) {
        scope.launch {
            AppPreferences.dataStore.edit { it[AppPreferences.PreferenceKeys.DAILY_GOAL_TARGET] = value }
        }
    }

    PageScaffold(
        body = {
            PageText(
                stringResource(R.string.onboarding_body_label),
                stringResource(R.string.onboarding_you_title),
                stringResource(R.string.onboarding_you_body),
            )
            Spacer(Modifier.height(8.dp))
            PillSelector(
                options = unitOptions,
                selected = if (imperial) "imperial" else "metric",
                onSelect = { chosen ->
                    scope.launch {
                        AppPreferences.dataStore.edit { it[AppPreferences.PreferenceKeys.UNIT_SYSTEM] = chosen }
                    }
                },
                modifier = Modifier.padding(bottom = 12.dp),
            )
            SettingGroup {
                SettingRow(
                    title = stringResource(R.string.pref_height),
                    summary = bodyHeightText(height, imperial, heightUnit),
                    icon = R.drawable.ic_height,
                    onClick = { heightOpen = true },
                )
            }
            Text(
                stringResource(R.string.onboarding_goal_label).uppercase(),
                fontSize = 12.sp, letterSpacing = 2.sp,
                fontWeight = FontWeight.SemiBold, color = StepsyTheme.colors.accent,
                modifier = Modifier.padding(start = 4.dp, top = 28.dp),
            )
            Text(
                stringResource(R.string.onboarding_goal_hint),
                fontSize = 13.sp, lineHeight = 18.sp, color = StepsyTheme.colors.accent,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 12.dp),
            )
            PillSelector(
                options = goalOptions,
                selected = if (goalOptions.any { it.first == goal }) goal else -1,
                onSelect = { chosen -> if (chosen < 0) customGoalOpen = true else writeGoal(chosen) },
            )
            Spacer(Modifier.height(24.dp))
        },
        actions = {
            PrimaryButton(stringResource(R.string.onboarding_done), onDone, Modifier.fillMaxWidth())
        },
    )

    if (heightOpen) {
        if (imperial) {
            BodyHeightImperialDialog(
                initialCm = height,
                onConfirm = { cm ->
                    heightOpen = false
                    writeHeight(cm)
                },
                onDismiss = { heightOpen = false },
            )
        } else {
            NumberFieldDialog(
                title = stringResource(R.string.pref_height),
                initial = height.toString(),
                suffix = heightUnit,
                isValid = { (it.toIntOrNull() ?: 0) in 1..250 },
                onConfirm = { input ->
                    heightOpen = false
                    writeHeight(input.toInt())
                },
                onDismiss = { heightOpen = false },
            )
        }
    }

    if (customGoalOpen) {
        OnboardingGoalDialog(
            initial = goal,
            onSave = { value ->
                customGoalOpen = false
                writeGoal(value)
            },
            onDismiss = { customGoalOpen = false },
        )
    }
}

@Composable
private fun OnboardingGoalDialog(initial: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var value by remember {
        val start = if (initial > 0) initial.toString() else ""
        mutableStateOf(TextFieldValue(start, TextRange(start.length)))
    }
    val parsed = value.text.filter(Char::isDigit).take(6).toIntOrNull()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    StepsyDialog(
        title = stringResource(R.string.daily_goal_target),
        onDismiss = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { parsed?.let(onSave) },
        confirmEnabled = parsed != null,
    ) {
        TextField(
            value = value,
            onValueChange = { value = it },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors(),
            placeholder = { Text(stringResource(R.string.daily_goal_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}
