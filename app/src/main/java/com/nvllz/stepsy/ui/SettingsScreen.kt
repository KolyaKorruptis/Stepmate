package com.nvllz.stepsy.ui

import com.nvllz.stepsy.util.TrackingAccess.Ask
import com.nvllz.stepsy.util.TrackingAccess
import com.nvllz.stepsy.util.NotificationChannels
import com.nvllz.stepsy.service.MotionService
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.mutableIntStateOf
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.nvllz.stepsy.BuildConfig
import com.nvllz.stepsy.R
import com.nvllz.stepsy.service.isPlayServicesAvailable
import com.nvllz.stepsy.ui.components.ChoiceDialog
import com.nvllz.stepsy.ui.components.SegmentedSelector
import com.nvllz.stepsy.ui.components.ScreenHeader
import com.nvllz.stepsy.ui.components.SectionLabel
import com.nvllz.stepsy.ui.components.SettingDivider
import com.nvllz.stepsy.ui.components.SettingGroup
import com.nvllz.stepsy.ui.components.SettingRow
import com.nvllz.stepsy.ui.components.StepsyDialog
import com.nvllz.stepsy.ui.components.SwitchSetting
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.DebugTools
import com.nvllz.stepsy.util.MockData
import com.nvllz.stepsy.util.MockEffort
import com.nvllz.stepsy.util.Util.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val storedUnitSystem by prefsState({ AppPreferences.unitSystemFlow() }, { AppPreferences.unitSystem })
    val storedVehicleFilter by prefsState({ AppPreferences.vehicleFilterEnabledFlow() }, { AppPreferences.vehicleFilterEnabled })

    val imperial = storedUnitSystem == UnitSystem.IMPERIAL
    val hasPlayServices = isPlayServicesAvailable(ctx)

    val unitValue = if (imperial) "imperial" else "metric"
    val unitSummary = labelFromEntries(ctx, R.array.unit_system_entries, R.array.unit_system_values, unitValue)

    val unitSystemOptions = remember(ctx) { entriesZip(ctx, R.array.unit_system_entries, R.array.unit_system_values) }

    var activeDialog by remember { mutableStateOf<SettingsDialogState?>(null) }

    var notificationTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        notificationTick++
        onPauseOrDispose { }
    }
    val stepNotificationOn = remember(notificationTick) {
        !NotificationChannels.isBlocked(ctx, MotionService.STEP_CHANNEL_ID)
    }
    val askNotifications = rememberNotificationAsk { result ->
        when (result) {
            Ask.GRANTED -> ctx.startService(Intent(ctx, MotionService::class.java).setAction("UPDATE_NOTIFICATION"))
            Ask.BLOCKED -> TrackingAccess.open(
                ctx,
                TrackingAccess.notificationSettingsIntent(ctx),
                TrackingAccess.appSettingsIntent(ctx),
            )
            else -> Unit
        }
        notificationTick++
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding(),
    ) {
        ScreenHeader(stringResource(R.string.settings), onBack)

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            SetupGapsCard()

            SectionLabel(stringResource(R.string.header_general))

            SettingGroup {
                SwitchSetting(
                    title = stringResource(R.string.step_notification_title),
                    summary = stringResource(R.string.step_notification_summary),
                    icon = R.drawable.ic_notifications_active,
                    checked = stepNotificationOn,
                    onCheckedChange = { on ->
                        // Android decides whether the notification shows: ask for the permission
                        // if it is missing, otherwise open the channel settings.
                        if (on && TrackingAccess.notificationPermissionMissing(ctx)) askNotifications()
                        else NotificationChannels.open(ctx, MotionService.STEP_CHANNEL_ID)
                    },
                )

                SettingDivider()

                SwitchSetting(
                    title = stringResource(R.string.pref_vehicle_filter_title),
                    summary = stringResource(
                        if (hasPlayServices) R.string.pref_vehicle_filter_summary
                        else R.string.vehicle_filter_unavailable,
                    ),
                    icon = R.drawable.ic_car,
                    enabled = hasPlayServices,
                    checked = hasPlayServices && storedVehicleFilter,
                    onCheckedChange = { on ->
                        scope.launch {
                            AppPreferences.dataStore.edit { prefs ->
                                prefs[AppPreferences.PreferenceKeys.VEHICLE_FILTER_ENABLED] = on
                            }
                        }
                    },
                )

                SettingDivider()

                SettingRow(
                    title = stringResource(R.string.unit_system),
                    summary = unitSummary,
                    icon = R.drawable.ic_unit,
                    onClick = { activeDialog = SettingsDialogState.UnitSystem },
                )
            }

            SectionLabel(stringResource(R.string.header_data))

            SettingGroup {
                SettingRow(
                    title = stringResource(R.string.header_data_backup),
                    summary = stringResource(R.string.pref_backup_summary),
                    icon = R.drawable.ic_backup,
                    onClick = { ctx.startActivity(Intent(ctx, BackupActivity::class.java)) },
                )
            }

            if (BuildConfig.DEBUG) {
                SectionLabel(stringResource(R.string.debug_section))

                SettingGroup {
                    SettingRow(
                        title = stringResource(R.string.mock_data_title),
                        icon = R.drawable.ic_import,
                        onClick = { activeDialog = SettingsDialogState.MockData },
                    )

                    SettingDivider()

                    SettingRow(
                        title = stringResource(R.string.clear_data_title),
                        icon = R.drawable.ic_x,
                        onClick = { activeDialog = SettingsDialogState.ClearData },
                    )
                }
            }

            Spacer(Modifier.navigationBarsPadding().height(24.dp))
        }
    }

    when (activeDialog) {
        SettingsDialogState.UnitSystem -> ChoiceDialog(
            title = stringResource(R.string.unit_system),
            options = unitSystemOptions,
            selected = unitValue,
            onSelect = { chosen ->
                activeDialog = null
                scope.launch {
                    AppPreferences.dataStore.edit { prefs ->
                        prefs[AppPreferences.PreferenceKeys.UNIT_SYSTEM] = chosen
                    }
                }
            },
            onDismiss = { activeDialog = null },
        )

        SettingsDialogState.MockData -> {
            var mockDays by remember { mutableStateOf(1096) }
            var mockEffort by remember { mutableStateOf(MockEffort.AVERAGE) }
            StepsyDialog(
                title = stringResource(R.string.mock_data_title),
                onDismiss = { activeDialog = null },
                confirmText = stringResource(R.string.mock_data_generate),
                onConfirm = {
                    activeDialog = null
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            MockData.generateAndStore(ctx, mockDays, mockEffort)
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.mock_data_message))
                SegmentedSelector(
                    options = listOf(
                        180 to stringResource(R.string.mock_data_6_mo),
                        365 to stringResource(R.string.mock_data_1_y),
                        1096 to stringResource(R.string.mock_data_3_y),
                    ),
                    selected = mockDays,
                    onSelect = { mockDays = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                )
                SegmentedSelector(
                    options = listOf(
                        MockEffort.BEGINNER to stringResource(R.string.mock_data_effort_beginner),
                        MockEffort.AVERAGE to stringResource(R.string.mock_data_effort_average),
                        MockEffort.HEAVY to stringResource(R.string.mock_data_effort_heavy),
                    ),
                    selected = mockEffort,
                    onSelect = { mockEffort = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
        }

        SettingsDialogState.ClearData -> ClearDataDialog(
            onDismiss = { activeDialog = null },
            onApply = { steps, settings ->
                activeDialog = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        if (steps) DebugTools.clearAllSteps(ctx)
                        if (settings) DebugTools.clearSettings(ctx)
                    }
                }
            },
        )

        null -> {}
    }
}

@Composable
private fun <T> prefsState(flow: () -> Flow<T>, initial: () -> T): State<T> {
    val remembered = remember { flow() }
    return remembered.collectAsStateWithLifecycle(initialValue = remember { initial() })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearDataDialog(
    onDismiss: () -> Unit,
    onApply: (steps: Boolean, settings: Boolean) -> Unit,
) {
    var steps by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    StepsyDialog(
        title = stringResource(R.string.clear_data_title),
        onDismiss = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { onApply(steps, settings) },
    ) {
        FlowRow(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChipLabel(stringResource(R.string.clear_chip_steps), on = steps) { steps = !steps }
            FilterChipLabel(stringResource(R.string.settings), on = settings) { settings = !settings }
        }
    }
}

internal fun entriesZip(ctx: Context, entriesRes: Int, valuesRes: Int): List<Pair<String, String>> =
    ctx.resources.getStringArray(valuesRes)
        .zip(ctx.resources.getStringArray(entriesRes)) { value, label -> value to label }

private fun labelFromEntries(ctx: Context, entriesRes: Int, valuesRes: Int, currentValue: String): String {
    val entries = ctx.resources.getStringArray(entriesRes)
    val values = ctx.resources.getStringArray(valuesRes)
    val index = values.indexOf(currentValue)
    return if (index >= 0) entries[index] else currentValue
}

private enum class SettingsDialogState {
    UnitSystem,
    MockData, ClearData,
}
