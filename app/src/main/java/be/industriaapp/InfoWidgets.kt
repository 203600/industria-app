package be.industriaapp

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.PersistableBundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import be.industriaapp.data.Alma
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.Libraries
import be.industriaapp.data.Magazine
import be.industriaapp.data.Plan
import be.industriaapp.data.PlanKind
import be.industriaapp.data.RecupList
import be.industriaapp.data.Store
import be.industriaapp.data.snapshotEvents
import be.industriaapp.ui.clock
import be.industriaapp.ui.dateText
import be.industriaapp.ui.relative
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime

/** What a widget shows. It is kept on the phone, so the widget can be drawn again without a connection. */
data class WidgetInfo(
    val title: String,
    val rows: List<Row>,
    /** The screen that a tap opens, see [StartPage]. */
    val page: String,
    val at: LocalDateTime,
) {
    data class Row(val title: String, val detail: String?)

    fun write(): String = JSONObject().put("title", title).put("page", page).put("at", at.toString())
        .put("rows", JSONArray(rows.map { JSONObject().put("title", it.title).putOpt("detail", it.detail) })).toString()

    companion object {
        fun read(json: String): WidgetInfo? = runCatching {
            val o = JSONObject(json)
            val rows = o.getJSONArray("rows")
            WidgetInfo(
                o.getString("title"),
                List(rows.length()) { i -> rows.getJSONObject(i).let { Row(it.getString("title"), it.optString("detail").ifEmpty { null }) } },
                o.getString("page"), LocalDateTime.parse(o.getString("at")),
            )
        }.getOrNull()
    }
}

/** The screens that a widget can open. */
object StartPage {
    const val EXTRA = "page"
    const val ALMA = "alma"
    const val LIBRARIES = "libraries"
    const val TOLEDO = "toledo"
    const val AGENDA = "agenda"
    const val PRINT = "print"
    const val RECUP = "recup"
    const val MAGAZINE = "magazine"
    const val EVENTS = "events"

    /** Before the number of an activity. */
    const val EVENT = "event "

    fun intent(context: Context, page: String): PendingIntent = PendingIntent.getActivity(
        context, page.hashCode(),
        Intent(context, MainActivity::class.java).putExtra(EXTRA, page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** The widgets that show information from a website. [hours] is how long that information stays good. */
enum class InfoWidget(val provider: Class<out AppWidgetProvider>, val hours: Long) {
    ALMA(AlmaWidget::class.java, 6), ACTIVITY(ActivityWidget::class.java, 0), RECUP(RecupWidget::class.java, 6),
    LIBRARY(LibraryWidget::class.java, 0), MAGAZINE(MagazineWidget::class.java, 12),
    /** Made from what is on the phone, see [PlanSync]. */
    DEADLINES(DeadlinesWidget::class.java, 0);

    fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, provider))

    private fun picture(context: Context) = File(context.filesDir, "widget_$name.jpg")

    suspend fun load(context: Context, store: Store, now: LocalDateTime): WidgetInfo {
        val today = now.toLocalDate()
        return when (this) {
            ALMA -> {
                val restaurant = store.settings.almaRestaurant
                val name = Alma.restaurants.first { it.first == restaurant }.second
                val next = Alma.nextMenu(restaurant, today)
                WidgetInfo(
                    if (next == null) name else "$name, ${next.first.relative(today)}",
                    next?.second.orEmpty().sortedByDescending(store.settings::isFavourite).map {
                        WidgetInfo.Row((if (store.settings.isFavourite(it)) "♥ " else "") + it.name, listOfNotNull(it.category.ifEmpty { null }, it.prices.firstOrNull()).joinToString(" · "))
                    },
                    StartPage.ALMA, now,
                )
            }
            ACTIVITY -> {
                val event = (store.events() ?: snapshotEvents).filter { it.effectiveEnd > now }.minByOrNull { it.start }
                save(context, event?.imageUrl)
                WidgetInfo(
                    event?.title ?: "Industria", listOf(WidgetInfo.Row(event?.dateText() ?: t("No upcoming activities", "Geen komende activiteiten", "Aucune activité à venir"), null)),
                    event?.let { StartPage.EVENT + it.id } ?: StartPage.EVENTS, now,
                )
            }
            RECUP -> {
                val tonight = now.minusHours(5).toLocalDate()
                WidgetInfo(
                    "Recup",
                    RecupList.load(tonight).days.mapNotNull { day ->
                        day.party?.let { WidgetInfo.Row(it, if (day.date == tonight) t("Tonight", "Vanavond", "Ce soir") else day.date.relative(today)) }
                    }.take(8),
                    StartPage.RECUP, now,
                )
            }
            LIBRARY -> {
                val all = Libraries.load(today)
                val favourite = store.settings.favouriteLibrary
                WidgetInfo(
                    t("Libraries", "Bibliotheken", "Bibliothèques"),
                    all.sortedWith(compareBy({ it.id != favourite }, { !it.isOpen(now) })).map {
                        val seats = if (it.fill(now) == null) null else t("${it.people} of ${it.seats} seats taken", "${it.people} van ${it.seats} plaatsen bezet", "${it.people} places occupées sur ${it.seats}")
                        WidgetInfo.Row((if (it.id == favourite) "★ " else "") + it.name, listOfNotNull(seats, it.status(now)).joinToString(" · "))
                    },
                    StartPage.LIBRARIES, now,
                )
            }
            MAGAZINE -> {
                val issue = Magazine.issues(IndustriaPages(context.cacheDir).page(t("t-magazine-en", "t-magazine"))).first()
                save(context, issue.cover)
                WidgetInfo("T-magazine", listOf(WidgetInfo.Row(issue.title, null)), StartPage.MAGAZINE, now)
            }
            DEADLINES -> deadlines(store.deadlines, now)
        }
    }

    private suspend fun save(context: Context, url: String?) {
        val request = ImageRequest.Builder(context).data(url).allowHardware(false).size(700).build()
        val image = url?.let { context.imageLoader.execute(request).drawable?.toBitmap() }
        if (image == null) picture(context).delete() else picture(context).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    fun draw(context: Context, info: WidgetInfo?, dark: Boolean, options: Bundle, page: String = info?.page ?: StartPage.EVENTS): RemoteViews {
        val black = dark || this == RECUP
        val text = if (black) 0xFFEDEDED.toInt() else 0xFF141A2B.toInt()
        val quiet = if (black) 0xFFB8B8B8.toInt() else 0xFF4C556F.toInt()
        if (this == ACTIVITY || this == MAGAZINE) return RemoteViews(context.packageName, R.layout.widget_picture).apply {
            setOnClickPendingIntent(R.id.widget, StartPage.intent(context, page))
            setTextViewText(R.id.title, info?.title ?: "Industria")
            setTextViewText(R.id.place, info?.rows?.firstOrNull()?.title ?: loading())
            setImageViewBitmap(R.id.picture, picture(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) })
        }
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180).takeIf { it > 0 } ?: 180
        fun line(words: String, color: Int) = RemoteViews(context.packageName, R.layout.widget_day).apply {
            setTextViewText(R.id.day, words)
            setTextColor(R.id.day, color)
        }
        return RemoteViews(context.packageName, R.layout.widget_plan).apply {
            setInt(R.id.widget, "setBackgroundResource", if (black) R.drawable.widget_dark else R.drawable.widget_light)
            setOnClickPendingIntent(R.id.widget, StartPage.intent(context, page))
            removeAllViews(R.id.rows)
            if (info != null) addView(R.id.rows, line(info.title, if (this@InfoWidget == RECUP) YELLOW else text))
            info?.rows?.take(((height - 52) / 44).coerceIn(1, 8))?.forEach { row ->
                addView(
                    R.id.rows,
                    RemoteViews(context.packageName, R.layout.widget_item).apply {
                        setViewVisibility(R.id.time, View.GONE)
                        setInt(R.id.bar, "setBackgroundColor", when (this@InfoWidget) { RECUP -> YELLOW; DEADLINES -> PlanKind.DEADLINE.color; else -> BLUE })
                        setTextViewText(R.id.title, row.title)
                        setTextViewText(R.id.place, row.detail.orEmpty())
                        setTextColor(R.id.title, text)
                        setTextColor(R.id.place, quiet)
                    },
                )
            }
            if (info == null) addView(R.id.rows, line(loading(), quiet))
            if (info?.rows?.isEmpty() == true) addView(R.id.rows, line(when (this@InfoWidget) {
                ALMA -> t("No menu yet", "Nog geen menu", "Pas encore de menu")
                DEADLINES -> t("Nothing due in the coming weeks", "De komende weken niets in te dienen", "Rien à remettre dans les prochaines semaines")
                else -> t("Nothing in the list yet", "Nog niets in de lijst", "Rien dans la liste pour le moment")
            }, quiet))
        }
    }

    private fun loading() = t("Loading…", "Laden…", "Chargement…")

    companion object {
        private const val YELLOW = 0xFFE0DE4C.toInt()
        private const val BLUE = 0xFF4C74E6.toInt()

        /** All the deadlines that Toledo gave, not only those of the next two weeks as in the agenda widget. */
        fun deadlines(calendar: List<CalendarEntry>, now: LocalDateTime) = WidgetInfo(
            t("Deadlines", "Deadlines", "Échéances"),
            Plan.items(calendar, emptyList(), emptyList(), emptyList(), now, days = 16 * 7).map {
                val time = if (it.allDay) "" else " ${it.start.clock()}"
                WidgetInfo.Row(it.title, listOfNotNull(it.start.toLocalDate().relative(now.toLocalDate()) + time, it.location).joinToString(" · "))
            },
            StartPage.TOLEDO, now,
        )

        /** Draws the widgets with what is on the phone. Call off the main thread. */
        fun drawAll(context: Context) {
            val store = Store(context)
            Lang.use(store.settings.language)
            val manager = AppWidgetManager.getInstance(context)
            for (kind in entries) for (id in kind.ids(context)) {
                manager.updateAppWidget(id, kind.draw(context, store.widget(kind.name)?.let(WidgetInfo::read), store.darkMode, manager.getAppWidgetOptions(id)))
            }
            for (id in manager.getAppWidgetIds(ComponentName(context, ShortcutsWidget::class.java))) manager.updateAppWidget(id, shortcuts(context, store.darkMode))
        }

        /** Loads what is out of date, or everything with [all], and draws the widgets again. */
        suspend fun refresh(context: Context, all: Boolean) {
            val store = Store(context)
            Lang.use(store.settings.language)
            val now = LocalDateTime.now()
            for (kind in entries.filter { it.ids(context).isNotEmpty() }) {
                val last = store.widget(kind.name)?.let(WidgetInfo::read)?.at
                if (!all && last != null && last.toLocalDate() == now.toLocalDate() && last.plusHours(kind.hours) > now) continue
                try {
                    store.setWidget(kind.name, kind.load(context, store, now).write())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The last information stays.
                    Log.w("Industria", "Could not load the $kind widget", e)
                }
            }
            drawAll(context)
        }

        fun shortcuts(context: Context, dark: Boolean) = RemoteViews(context.packageName, R.layout.widget_shortcuts).apply {
            setInt(R.id.widget, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
            fun cell(cell: Int, icon: Int, label: Int, words: String, page: String) {
                setOnClickPendingIntent(cell, StartPage.intent(context, page))
                setTextViewText(label, words)
                setTextColor(label, if (dark) 0xFFEDEDED.toInt() else 0xFF141A2B.toInt())
                setInt(icon, "setColorFilter", if (dark) 0xFF9DB4FF.toInt() else 0xFF092059.toInt())
            }
            cell(R.id.toledo, R.id.toledo_icon, R.id.toledo_label, "Toledo", StartPage.TOLEDO)
            cell(R.id.agenda, R.id.agenda_icon, R.id.agenda_label, "Agenda", StartPage.AGENDA)
            cell(R.id.alma, R.id.alma_icon, R.id.alma_label, "Alma", StartPage.ALMA)
            cell(R.id.print, R.id.print_icon, R.id.print_label, t("Print", "Printen", "Imprimer"), StartPage.PRINT)
        }
    }
}

/** Draws at once with what is on the phone, then asks for what is new. */
abstract class InfoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetJob.schedule(context, all = false)
        inBackground { InfoWidget.drawAll(context.applicationContext) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        inBackground { InfoWidget.drawAll(context.applicationContext) }
}

class AlmaWidget : InfoWidgetProvider()
class ActivityWidget : InfoWidgetProvider()
class RecupWidget : InfoWidgetProvider()
class LibraryWidget : InfoWidgetProvider()
class MagazineWidget : InfoWidgetProvider()
class ShortcutsWidget : InfoWidgetProvider()

/** Reads the websites for the widgets, when there is a connection. */
class WidgetJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = CoroutineScope(Dispatchers.IO).launch {
            runCatching { InfoWidget.refresh(applicationContext, params.extras.getBoolean(ALL)) }
                .onFailure { Log.w("Industria", "Could not update the widgets", it) }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    companion object {
        private const val ID = 2
        private const val ALL = "all"

        fun schedule(context: Context, all: Boolean) {
            if (InfoWidget.entries.none { it.ids(context).isNotEmpty() }) return
            context.getSystemService(JobScheduler::class.java).schedule(
                JobInfo.Builder(ID, ComponentName(context, WidgetJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setExtras(PersistableBundle().apply { putBoolean(ALL, all) }).build(),
            )
        }
    }
}
