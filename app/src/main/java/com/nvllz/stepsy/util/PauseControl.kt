package com.nvllz.stepsy.util

import android.content.Context
import android.content.Intent
import com.nvllz.stepsy.service.MotionService

/** Resumes step counting and drops any timed pause. The caller shows its own confirmation. */
fun resumeCounting(ctx: Context) {
    TimedPauseManager.clearPauseEndTime(ctx)
    ctx.startService(Intent(ctx, MotionService::class.java).apply {
        action = MotionService.ACTION_RESUME_COUNTING
        putExtra(MotionService.EXTRA_SUPPRESS_TOAST, true)
    })
}
