package be.industriaapp.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.webkit.MimeTypeMap
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import be.industriaapp.data.IndustriaEvent
import java.io.File
import java.time.ZoneId

/** Opens other apps. Each function returns false when the phone has nothing that can handle it. */
object Actions {
    /**
     * Opens a page in the student's own browser, inside this app's task. The browser keeps the
     * KU Leuven sign-in, and this app cannot see the page or what is typed on it.
     */
    fun web(context: Context, url: String) = attempt {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, url.toUri())
    }

    /** Shows a downloaded course file in an app that can read it. */
    fun file(context: Context, file: File): Boolean {
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        return start(context, Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    fun email(context: Context, address: String) =
        start(context, Intent(Intent.ACTION_SENDTO, "mailto:$address".toUri()))

    fun dial(context: Context, number: String) =
        start(context, Intent(Intent.ACTION_DIAL, "tel:$number".toUri()))

    fun map(context: Context, place: String) =
        start(context, Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(place)}".toUri()))

    fun shareVideo(context: Context, file: File): Boolean {
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "video/*"
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return start(context, Intent.createChooser(send, null))
    }

    const val SAMSUNG_NOTES = "com.samsung.android.app.notes"

    fun hasSamsungNotes(context: Context) = context.packageManager.resolveActivity(Intent(Intent.ACTION_SEND).setType("application/pdf").setPackage(SAMSUNG_NOTES), 0) != null

    fun shareZip(context: Context, file: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        return start(context, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }

    fun sharePdf(context: Context, file: File, app: String? = null): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setPackage(app)
        return start(context, if (app == null) Intent.createChooser(send, null) else send)
    }

    fun share(context: Context, event: IndustriaEvent) = start(
        context,
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "${event.title}\n${event.dateText()}\n${event.url}"),
            null,
        ),
    )

    fun addToCalendar(context: Context, event: IndustriaEvent): Boolean {
        val zone = ZoneId.of("Europe/Brussels")
        return start(
            context,
            Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start.atZone(zone).toInstant().toEpochMilli())
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.effectiveEnd.atZone(zone).toInstant().toEpochMilli())
                .putExtra(CalendarContract.Events.TITLE, event.title)
                .putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
                .putExtra(CalendarContract.Events.DESCRIPTION, event.url),
        )
    }

    private fun start(context: Context, intent: Intent) = attempt { context.startActivity(intent) }

    private inline fun attempt(block: () -> Unit) = try {
        block()
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
