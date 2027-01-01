package dev.attention

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

internal const val BUDGET_CHANNEL = "budget"
private const val JOB = 82
private const val ALERT = 83

internal fun Context.scheduleBudget(state: AttentionState) {
    val jobs = getSystemService(JobScheduler::class.java)
    if (state.usage && !state.apps[Group.BUDGET].isNullOrEmpty() && granted(Access.USAGE) &&
        granted(Access.NOTIFICATIONS)) {
        if (jobs.getPendingJob(JOB) == null) {
            jobs.schedule(JobInfo.Builder(JOB, ComponentName(this, BudgetJob::class.java))
                .setPeriodic(15 * 60_000L).build())
        }
    } else {
        jobs.cancel(JOB)
        getSystemService(NotificationManager::class.java).cancel(ALERT)
    }
}

internal fun Context.checkBudget() {
    val initial = change()
    if (!initial.usage || !granted(Access.USAGE) || !granted(Access.NOTIFICATIONS)) return
    val since = prefs.getLong("since", 0L)
    val minutes = report(1)
    change { state ->
        val at = now()
        val eligible = since == prefs.getLong("since", 0L) &&
            granted(Access.USAGE) && granted(Access.NOTIFICATIONS)
        val full = state.budgetDue(at, minutes[at.day], eligible)
        if (!full && !state.warningDue(at, minutes[at.day], eligible)) return@change state
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(BUDGET_CHANNEL,
            state.say("Daily budget", "Hạn mức hằng ngày"), NotificationManager.IMPORTANCE_DEFAULT))
        val text = if (full) state.say("Daily budget reached", "Đã dùng hết hạn mức hôm nay")
            else state.say("80% of daily budget used", "Đã dùng 80% hạn mức hôm nay")
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return@change state
        try {
            manager.notify(ALERT, Notification.Builder(this, BUDGET_CHANNEL)
                .setSmallIcon(R.drawable.attention).setContentTitle("Attention").setContentText(text)
                .setAutoCancel(true).setContentIntent(PendingIntent.getActivity(this, 0,
                    Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build())
        } catch (_: SecurityException) {
            return@change state
        }
        if (full) state.copy(alertedDay = at.day) else state.copy(warnedDay = at.day)
    }
}

class BudgetJob : JobService() {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = scope.launch {
            checkBudget()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
