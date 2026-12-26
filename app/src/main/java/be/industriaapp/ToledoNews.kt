package be.industriaapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.CookieManager
import androidx.core.app.NotificationCompat
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.data.ToledoUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/** Notifications for what is new on Toledo. Only when the student turned them on. */
object ToledoNews {
    private const val CHANNEL = "toledo"
    private const val JOB = 3
    private const val LOGIN = 4
    /** With more updates than this at once, there is one notification for all of them. */
    private const val MAX_SEPARATE = 3

    /** The updates that the student has not heard about. [known] holds the ones from last time, or null the first time. */
    fun fresh(updates: List<ToledoUpdate>, known: Set<String>?, now: Instant): List<ToledoUpdate> {
        if (known == null) return emptyList()
        // An old update can come back into the list when others disappear from it.
        val since = now.minus(Duration.ofDays(2))
        return updates.filter { it.id !in known && !it.read && it.posted != null && it.posted > since }
    }

    fun schedule(context: Context, on: Boolean) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!on) return jobs.cancel(JOB)
        if (jobs.getPendingJob(JOB) != null) return
        jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(context, ToledoJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(3600_000L).build(),
        )
    }

    suspend fun check(context: Context, toledo: Toledo, now: Instant = Instant.now()) {
        val store = Store(context)
        Lang.use(store.settings.language)
        if (!store.settings.toledoNews) return
        try {
            val updates = toledo.portal().updates
            show(context, fresh(updates, store.toledoKnown, now))
            store.toledoKnown = updates.map { it.id }.toSet()
            store.toledoLoginAsked = false
        } catch (_: NotSignedIn) {
            // Once, until the student has logged in again.
            if (store.toledoKnown != null && !store.toledoLoginAsked) {
                notify(context, LOGIN, t("Log in to Toledo again", "Log opnieuw in bij Toledo", "Reconnecte-toi à Toledo"), t("Then the app can tell you about new updates.", "Dan kan de app je nieuwe updates melden.", "L'appli pourra alors te signaler les nouveautés."))
                store.toledoLoginAsked = true
            }
        }
    }

    private fun show(context: Context, updates: List<ToledoUpdate>) {
        if (updates.size > MAX_SEPARATE) {
            notify(context, CHANNEL.hashCode(), t("${updates.size} new updates on Toledo", "${updates.size} nieuwe updates op Toledo", "${updates.size} nouveautés sur Toledo"), updates.map { it.course }.filter { it.isNotEmpty() }.distinct().joinToString(", "))
        } else {
            updates.forEach { notify(context, it.id.hashCode(), it.title, it.course) }
        }
    }

    private fun notify(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, t("New on Toledo", "Nieuw op Toledo", "Nouveau sur Toledo"), NotificationManager.IMPORTANCE_DEFAULT))
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder).setContentTitle(title).setContentText(text)
            // An update can be about a grade, so a locked phone doesn't show the text.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true).setContentIntent(StartPage.intent(context, StartPage.TOLEDO)).build()
        manager.notify(id, notification)
    }
}

class ToledoJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        // Fails when the phone is just updating its web browser part. Then the next time will do.
        val cookies = runCatching { CookieManager.getInstance() }.getOrNull() ?: return false
        work = CoroutineScope(Dispatchers.IO).launch {
            try {
                ToledoNews.check(applicationContext, Toledo({ cookies.getCookie(it) }))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No answer now. The job runs again in an hour.
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return false
    }
}
