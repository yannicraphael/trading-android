package ch.privat.chartcraft.alert

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.database.SQLException
import android.util.Log
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.data.market.MarketException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val JOB_ID = 1

/** Kürzer erlaubt es Android nicht. Liegt das Handy lange still, dauert es länger. */
private const val PERIOD_MS = 15 * 60_000L

/** Prüft die Kursalarme, auch wenn die App geschlossen ist. */
class AlertJob : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val container = (application as ChartCraftApplication).container
        running = CoroutineScope(Dispatchers.Default).launch {
            var hasOpen = true
            try {
                container.alerts.check().forEach { showAlert(applicationContext, it) }
                hasOpen = container.alerts.hasOpen()
            } catch (e: MarketException) {
                // Der nächste Durchgang holt alles seit der letzten geglückten Prüfung nach.
                Log.w("ChartCraft", "Alarme nicht geprüft", e)
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Alarme nicht gelesen", e)
            }
            jobFinished(params, false)
            if (!hasOpen) scheduleAlerts(applicationContext, isNeeded = false)
        }
        return true
    }

    /** Bricht zum Beispiel das Netz weg, versucht es Android später nochmals. */
    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }
}

/** Ohne wartenden Alarm läuft im Hintergrund nichts. */
fun scheduleAlerts(context: Context, isNeeded: Boolean) {
    val scheduler = context.getSystemService(JobScheduler::class.java)
    if (!isNeeded) return scheduler.cancel(JOB_ID)
    if (scheduler.getPendingJob(JOB_ID) != null) return
    val job = JobInfo.Builder(JOB_ID, ComponentName(context, AlertJob::class.java))
        .setPeriodic(PERIOD_MS)
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        .setPersisted(true)
        .build()
    scheduler.schedule(job)
}
