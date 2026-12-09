package com.nvllz.stepsy.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nvllz.stepsy.R
import com.nvllz.stepsy.service.MotionService
import com.nvllz.stepsy.service.StepSnapshot
import com.nvllz.stepsy.service.StepUpdates
import com.nvllz.stepsy.ui.components.LocalToast
import com.nvllz.stepsy.ui.components.ToastHost
import com.nvllz.stepsy.ui.components.ToastKind
import com.nvllz.stepsy.ui.components.rememberToastState
import com.nvllz.stepsy.ui.onboarding.OnboardingFlow
import com.nvllz.stepsy.ui.theme.StepsyTheme
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.BackupScheduler
import com.nvllz.stepsy.util.Database
import com.nvllz.stepsy.util.WidgetManager
import com.nvllz.stepsy.util.resumeCounting
import com.nvllz.stepsy.util.TrackingAccess
import com.nvllz.stepsy.util.Util
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

internal class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        Util.applyTheme(AppPreferences.theme)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        lifecycleScope.launch(Dispatchers.IO) {
            BackupScheduler.ensureBackupScheduled(applicationContext)
        }

        setContent {
            val themeFlow = remember { AppPreferences.themeFlow() }
            val theme by themeFlow.collectAsState(remember { AppPreferences.theme })
            val systemDark = (LocalContext.current.applicationContext.resources.configuration.uiMode
                    and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val override = when (theme) {
                "light" -> Configuration.UI_MODE_NIGHT_NO
                "dark" -> Configuration.UI_MODE_NIGHT_YES
                else -> if (systemDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            StepsyTheme(uiModeOverride = override) {
                Root()
            }
        }
    }

    private data class DisplayPrefs(
        val firstDay: Int,
        val units: Util.UnitSystem,
        val height: Int,
        val stepLength: Float,
    )

    private fun readDisplayPrefs() = DisplayPrefs(
        Util.firstDayOfWeek,
        AppPreferences.unitSystem,
        AppPreferences.height,
        AppPreferences.stepLength,
    )

    @Composable
    private fun Root() {
        val ctx = LocalContext.current
        val lastDate = remember { Util.todayDateString() }
        val launchTheme = remember { AppPreferences.theme }
        var canTrack by remember { mutableStateOf(ctx.canTrackSteps()) }
        var onboarding by remember { mutableStateOf(!AppPreferences.onboardingCompleted) }
        var snapshotTick by remember { mutableIntStateOf(0) }
        val initial = remember(snapshotTick) { StepSnapshot(AppPreferences.steps, AppPreferences.isPaused) }
        var pending by remember { mutableStateOf<Boolean?>(null) }

        val askSteps = rememberStepsAsk { result ->
            canTrack = ctx.canTrackSteps()
            if (result == TrackingAccess.Ask.BLOCKED) TrackingAccess.open(ctx, TrackingAccess.appSettingsIntent(ctx))
        }
        val stepsBlocked = remember(canTrack) { !canTrack && TrackingAccess.stepPermissionMissing(ctx) }
        var launchPrefs by remember { mutableStateOf(readDisplayPrefs()) }
        LifecycleResumeEffect(Unit) {
            canTrack = ctx.canTrackSteps()
            if (Util.todayDateString() != lastDate || (!onboarding && readDisplayPrefs() != launchPrefs)) recreate()
            onPauseOrDispose {}
        }

        val flow = remember(canTrack, if (canTrack) null else initial) { if (canTrack) StepUpdates.flow(ctx) else flowOf(initial) }
        val live by flow.collectAsStateWithLifecycle(initial)
        LaunchedEffect(live) { pending = null }
        val paused = pending ?: live.paused

        val toast = rememberToastState()

        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalToast provides toast) {
                Crossfade(
                    targetState = onboarding,
                    animationSpec = tween(250),
                    label = "homeGate",
                ) { showOnboarding ->
                    if (showOnboarding) {
                        OnboardingFlow(
                            canTrack = canTrack,
                            onTrackingChanged = { canTrack = ctx.canTrackSteps() },
                            onDataRestored = { snapshotTick++ },
                            onFinished = {
                                AppPreferences.onboardingCompleted = true
                                launchPrefs = readDisplayPrefs()
                                snapshotTick++
                                onboarding = false
                            },
                        )
                    } else {
                        HomeScreen(
                            steps = live.steps,
                            paused = paused,
                            onResume = {
                                resumeCounting(ctx)
                                pending = false
                                toast.show(ctx.getString(R.string.step_counting_resumed), ToastKind.SUCCESS)
                            },
                            onUpdateSteps = { n ->
                                if (canTrack) {
                                    ContextCompat.startForegroundService(ctx, Intent(ctx, MotionService::class.java)
                                        .putExtra("MANUAL_STEP_COUNT_CHANGE", true).putExtra(MotionService.KEY_STEPS, n))
                                } else {
                                    // Without step access the service doesn't run and the screen shows a fixed
                                    // snapshot: save the edit here and take a fresh snapshot.
                                    val today = Util.todayDateString()
                                    Database.getInstance(ctx).addEntry(today, n)
                                    AppPreferences.date = today
                                    AppPreferences.steps = n
                                    WidgetManager.updateAllWidgets(ctx, n, immediate = true)
                                    snapshotTick++
                                }
                            },
                            onOpen = { cls, _ -> startActivity(Intent(ctx, cls)) },
                            stepsBlocked = stepsBlocked,
                            onFixSteps = askSteps,
                        )
                    }
                }
            }
            ToastHost(
                state = toast,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            )
        }
    }

    private fun Context.isGranted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun Context.canTrackSteps() =
            packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_STEP_COUNTER) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    isGranted(Manifest.permission.ACTIVITY_RECOGNITION))

    companion object {
        const val RECEIVER_TAG = "RECEIVER_TAG"
    }
}