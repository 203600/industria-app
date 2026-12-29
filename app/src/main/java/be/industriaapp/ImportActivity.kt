package be.industriaapp

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import be.industriaapp.data.Store
import kotlinx.coroutines.launch

/** Gets the PDFs that other apps share, such as Samsung Notes, and makes notes of them. It shows nothing itself. */
class ImportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.use(Store(this).settings.language)
        // Turning the tablet doesn't import them again.
        if (savedInstanceState != null) return finish()
        val files = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        lifecycleScope.launch {
            val notes = NotesActivity.import(applicationContext, files, null)
            notes.singleOrNull()?.let { startActivity(NotesActivity.intent(this@ImportActivity, it.id, it.title, null)) }
            if (notes.size != 1 || files.size != 1) Toast.makeText(applicationContext, message(notes.size, files.size), Toast.LENGTH_LONG).show()
            finish()
        }
    }

    companion object {
        fun message(done: Int, all: Int) = if (done == all && done > 0) t("Imported: $done. You find them under My notes.", "Geïmporteerd: $done. Je vindt ze onder Mijn notities.", "Importé : $done. Tu les trouves dans Mes notes de cours.")
        else t("Imported: $done of $all. Only PDF files without a password work.", "Geïmporteerd: $done van $all. Alleen pdf's zonder wachtwoord werken.", "Importé : $done sur $all. Seuls les PDF sans mot de passe fonctionnent.")

        /** Only shows the app in the share menu of a device that can write notes. */
        fun offer(context: Context) = context.packageManager.setComponentEnabledSetting(
            ComponentName(context, ImportActivity::class.java),
            if (NotesActivity.fits(context)) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP,
        )
    }
}
