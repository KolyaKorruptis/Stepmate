package com.nvllz.stepsy.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.nvllz.stepsy.R
import com.nvllz.stepsy.service.MotionService
import com.nvllz.stepsy.ui.components.PauseStepCountingDialog
import com.nvllz.stepsy.ui.theme.StepsyTheme
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.TimedPauseManager
import com.nvllz.stepsy.util.Util

class TileDialogActivity : AppCompatActivity() {

    private val fromApp: Boolean
        get() = intent?.getBooleanExtra(EXTRA_FROM_APP, false) == true

    override fun onCreate(savedInstanceState: Bundle?) {
        Util.applyTheme(AppPreferences.theme)
        super.onCreate(savedInstanceState)
        setContent {
            StepsyTheme(drawBackground = false) {
                PauseDialogHost(
                    onDismiss = { finish() },
                    onPauseForMinutes = { pauseForDuration(it) },
                    onPauseIndefinitely = { pauseIndefinitely() },
                )
            }
        }
    }

    @Composable
    private fun PauseDialogHost(
        onDismiss: () -> Unit,
        onPauseForMinutes: (Int) -> Unit,
        onPauseIndefinitely: () -> Unit,
    ) {
        PauseStepCountingDialog(
            onDismiss = onDismiss,
            onPauseForMinutes = onPauseForMinutes,
            onPauseIndefinitely = onPauseIndefinitely,
        )
    }

    private fun pauseForDuration(durationMinutes: Int) {
        val endTime = System.currentTimeMillis() + durationMinutes * 60_000L

        Intent(applicationContext, MotionService::class.java).also {
            it.action = MotionService.ACTION_PAUSE_COUNTING
            it.putExtra("TIMED_PAUSE", true)
            it.putExtra("END_TIME", endTime)
            it.putExtra("DURATION_MINUTES", durationMinutes)
            startService(it)
        }

        TimedPauseManager.setPauseEndTime(this, endTime, durationMinutes)
        AppPreferences.isPaused = true

        val formatted = android.text.format.DateFormat
            .getTimeFormat(this)
            .format(java.util.Date(endTime))
        val message = getString(R.string.step_counting_paused_until, formatted)

        sendBroadcast(Intent("com.nvllz.stepsy.STATE_UPDATE").setPackage(packageName))
        finishWithPauseToast(message, Toast.LENGTH_LONG)
    }

    private fun pauseIndefinitely() {
        Intent(applicationContext, MotionService::class.java).also {
            it.action = MotionService.ACTION_PAUSE_COUNTING
            it.putExtra("TIMED_PAUSE", false)
            if (fromApp) it.putExtra(MotionService.EXTRA_SUPPRESS_TOAST, true)
            startService(it)
        }

        AppPreferences.isPaused = true

        sendBroadcast(Intent("com.nvllz.stepsy.STATE_UPDATE").setPackage(packageName))
        finishWithPauseToast(getString(R.string.step_counting_paused), Toast.LENGTH_SHORT)
    }

    private fun finishWithPauseToast(message: String, systemDuration: Int) {
        if (fromApp) {
            setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_TOAST_TEXT, message))
        } else {
            Toast.makeText(this, message, systemDuration).show()
        }
        finish()
    }

    companion object {
        const val EXTRA_FROM_APP = "FROM_APP"
        const val EXTRA_TOAST_TEXT = "TOAST_TEXT"
    }
}
