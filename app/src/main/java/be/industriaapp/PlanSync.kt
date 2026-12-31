package be.industriaapp

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.CookieManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import be.industriaapp.data.CalendarParser
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.Plan
import be.industriaapp.data.PlanItem
import be.industriaapp.data.PlanKind
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.data.Web
import be.industriaapp.ui.clock
import be.industriaapp.ui.relative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Keeps the widget and the reminders in step with what is stored on the phone. Call off the main thread. */
object PlanSync {
    private const val CHANNEL = "reminders"
    private const val REFRESH_JOB = 1

    fun plan(store: Store, now: LocalDateTime): List<PlanItem> {
        val today = now.toLocalDate()
        val classes = store.feed(CalendarSource.TIMETABLE)
            ?.let { runCatching { CalendarParser.parse(it, CalendarSource.TIMETABLE, today, today.plusDays(15)) }.getOrNull() }.orEmpty()
        val mine = store.savedIds + store.signUps.orEmpty()
        return Plan.items(
            classes + store.deadlines, store.shifts?.shifts.orEmpty(), store.personal,
            store.events().orEmpty().filter { it.id in mine }, now, exams = store.exams,
        )
    }

    @Synchronized
    fun update(context: Context) {
        val store = Store(context)
        val now = LocalDateTime.now()
        Lang.use(store.settings.language)
        val items = plan(store, now)
        val minutes = store.settings.reminders

        // Reminders that became due since the last time, unless the item already started.
        val since = store.remindedUntil?.takeIf { it < now } ?: now
        Plan.reminders(items, minutes, since).filter { it.at <= now && it.item.start > now }.forEach { notify(context, it.item) }
        store.remindedUntil = now
        val alarms = context.getSystemService(AlarmManager::class.java)
        val next = Plan.reminders(items, minutes, now).firstOrNull()?.at
        val reminder = alarm(context, PlanReceiver.REMIND)
        if (next == null) {
            alarms.cancel(reminder)
        } else if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.millis(), reminder)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.millis(), reminder)
        }

        val widgets = AppWidgetManager.getInstance(context)
        val ids = widgets.getAppWidgetIds(ComponentName(context, PlanWidget::class.java))
        val redraw = alarm(context, PlanReceiver.REDRAW)
        val deadlineIds = InfoWidget.DEADLINES.ids(context)
        if (ids.isEmpty() && deadlineIds.isEmpty()) {
            alarms.cancel(redraw)
        } else {
            ids.forEach { widgets.updateAppWidget(it, widget(context, items, now, store.darkMode, widgets.getAppWidgetOptions(it))) }
            val deadlines = InfoWidget.deadlines(store.deadlines, now)
            store.setWidget(InfoWidget.DEADLINES.name, deadlines.write())
            deadlineIds.forEach { widgets.updateAppWidget(it, InfoWidget.DEADLINES.draw(context, deadlines, store.darkMode, widgets.getAppWidgetOptions(it))) }
            // The widgets change when something ends and at midnight. The first deadline is also in the agenda by then.
            val change = minOf(items.minOfOrNull { it.over } ?: LocalDateTime.MAX, now.toLocalDate().plusDays(1).atStartOfDay())
            alarms.set(AlarmManager.RTC, change.millis() + 1000, redraw)
        }
    }

    private fun LocalDateTime.millis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun alarm(context: Context, action: String) = PendingIntent.getBroadcast(
        context, 0, Intent(context, PlanReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openApp(context: Context) =
        PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    private fun notify(context: Context, item: PlanItem) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, t("Reminders", "Herinneringen", "Rappels"), NotificationManager.IMPORTANCE_HIGH))
        val day = item.start.toLocalDate().relative(LocalDateTime.now().toLocalDate())
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder).setContentTitle(item.title)
            .setContentText(listOfNotNull("${item.kind.label}, $day ${item.start.clock()}", item.location).joinToString(" · "))
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setAutoCancel(true).setContentIntent(openApp(context)).build()
        manager.notify("${item.title}|${item.start}".hashCode(), notification)
    }

    fun widget(context: Context, items: List<PlanItem>, now: LocalDateTime, dark: Boolean, options: Bundle): RemoteViews {
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180).takeIf { it > 0 } ?: 180
        val text = if (dark) 0xFFEDEDED.toInt() else 0xFF141A2B.toInt()
        val quiet = if (dark) 0xFFB8B8B8.toInt() else 0xFF4C556F.toInt()
        val views = RemoteViews(context.packageName, R.layout.widget_plan)
        views.setInt(R.id.widget, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
        views.setOnClickPendingIntent(R.id.widget, openApp(context))
        views.removeAllViews(R.id.rows)
        for (row in Plan.rows(items, now.toLocalDate(), ((height - 40) / 44).coerceIn(1, 8))) {
            views.addView(
                R.id.rows,
                when (row) {
                    is Plan.Row.Day -> RemoteViews(context.packageName, R.layout.widget_day).apply {
                        setTextViewText(R.id.day, row.day.relative(now.toLocalDate()))
                        setTextColor(R.id.day, text)
                    }
                    is Plan.Row.Item -> RemoteViews(context.packageName, R.layout.widget_item).apply {
                        val item = row.item
                        setTextViewText(R.id.time, if (item.allDay) t("All day", "Hele dag", "Toute la journée") else item.start.clock())
                        setTextViewText(R.id.title, item.title)
                        setTextViewText(R.id.place, listOfNotNull(item.kind.label, item.location).joinToString(" · "))
                        setTextColor(R.id.time, text)
                        setTextColor(R.id.title, text)
                        setTextColor(R.id.place, quiet)
                        setInt(R.id.bar, "setBackgroundColor", item.kind.color)
                    }
                },
            )
        }
        if (items.isEmpty()) {
            views.addView(
                R.id.rows,
                RemoteViews(context.packageName, R.layout.widget_day).apply {
                    setTextViewText(R.id.day, t("Nothing planned", "Niets gepland", "Rien de prévu"))
                    setTextColor(R.id.day, quiet)
                },
            )
        }
        return views
    }

    /** For work outside the app's screens, where a failure must not close the app. */
    fun updateQuietly(context: Context) {
        runCatching { update(context) }.onFailure { Log.w("Industria", "Could not update the widget and reminders", it) }
    }

    /** Reads the timetable twice a day, so that a moved class also moves its reminder. */
    fun scheduleRefresh(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (jobs.getPendingJob(REFRESH_JOB) != null) return
        jobs.schedule(
            JobInfo.Builder(REFRESH_JOB, ComponentName(context, RefreshJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(12 * 3600_000L).build(),
        )
    }
}

val PlanKind.label
    get() = when (this) {
        PlanKind.CLASS -> t("Class", "Les", "Cours")
        PlanKind.SHIFT -> t("Your shift", "Jouw shift", "Ton shift")
        PlanKind.DEADLINE -> t("Deadline", "Deadline", "Échéance")
        PlanKind.ACTIVITY -> "Industria"
        PlanKind.PERSONAL -> t("Personal", "Persoonlijk", "Personnel")
        PlanKind.EXAM -> t("Exam", "Examen", "Examen")
    }

val PlanKind.color
    get() = when (this) {
        PlanKind.CLASS -> 0xFF4C74E6
        PlanKind.SHIFT, PlanKind.ACTIVITY -> 0xFFD23850
        PlanKind.DEADLINE -> 0xFF0F8F85
        PlanKind.PERSONAL -> 0xFF9333EA
        PlanKind.EXAM -> 0xFF9F1239
    }.toInt()

fun BroadcastReceiver.inBackground(block: () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

/** Runs for a due reminder, a widget change, and after a restart, an update or a clock change. */
class PlanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = inBackground { PlanSync.updateQuietly(context.applicationContext) }

    companion object {
        const val REMIND = "be.industriaapp.REMIND"
        const val REDRAW = "be.industriaapp.REDRAW"
    }
}

open class PlanWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        inBackground { PlanSync.updateQuietly(context.applicationContext) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        inBackground { PlanSync.updateQuietly(context.applicationContext) }
}

class DeadlinesWidget : PlanWidget()

class RefreshJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = CoroutineScope(Dispatchers.IO).launch {
            val store = Store(applicationContext)
            // Without an answer the last timetable stays.
            runCatching { store.link(CalendarSource.TIMETABLE)?.let { store.setFeed(CalendarSource.TIMETABLE, Web().calendar(it)) } }
            // Only works while the login to Toledo is still good. Otherwise the last deadlines stay.
            runCatching { CookieManager.getInstance().let { cookies -> store.deadlines = Toledo({ cookies.getCookie(it) }).calendar(Instant.now().minus(1, ChronoUnit.DAYS)) } }
            PlanSync.updateQuietly(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }
}
