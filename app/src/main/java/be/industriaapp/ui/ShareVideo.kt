package be.industriaapp.ui

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import be.industriaapp.data.NoRoom
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.VideoFile
import be.industriaapp.t
import kotlinx.coroutines.CancellationException
import java.io.File

/**
 * Downloads a video and hands it to the phone's share menu. [load] gives the versions to choose from. The dialog
 * isn't [visible] in the small window, but goes on there.
 */
@Composable
fun ShareVideo(
    visible: Boolean, load: suspend () -> List<VideoFile>, download: suspend (VideoFile, onProgress: (Long) -> Unit) -> File,
    onShare: (File) -> Unit, onClose: () -> Unit,
) {
    val context = LocalContext.current
    var versions by remember { mutableStateOf<List<VideoFile>?>(null) }
    var chosen by remember { mutableStateOf<VideoFile?>(null) }
    var bytes by remember { mutableStateOf(0L) }
    var file by remember { mutableStateOf<File?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(chosen) {
        try {
            when (val version = chosen) {
                null -> versions = load()
                else -> file = download(version) { bytes = it }.also(onShare)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoRoom) {
            problem = t("There isn't enough free space on your phone.", "Er is niet genoeg vrije ruimte op je telefoon.", "Il n'y a pas assez d'espace libre sur ton téléphone.")
        } catch (_: NotSignedIn) {
            problem = t("Log in to Toledo again, then share this video.", "Log opnieuw in bij Toledo en deel deze video dan.", "Reconnecte-toi à Toledo, puis partage cette vidéo.")
        } catch (_: Exception) {
            problem = t("Couldn't download this video.", "Kon deze video niet downloaden.", "Impossible de télécharger cette vidéo.")
        }
    }
    if (!visible) return
    AlertDialog(
        // A tap next to it shouldn't stop a long download.
        onDismissRequest = onClose, properties = DialogProperties(dismissOnClickOutside = chosen == null),
        title = { Text(t("Share this video", "Deze video delen", "Partager cette vidéo")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val total = chosen?.size
                when {
                    problem != null -> Text(problem.orEmpty())
                    file != null -> Text(t("The video is ready.", "De video is klaar.", "La vidéo est prête."))
                    total != null -> {
                        Text(t("Downloading: ${context.size(bytes)} of ${context.size(total)}", "Downloaden: ${context.size(bytes)} van ${context.size(total)}", "Téléchargement : ${context.size(bytes)} sur ${context.size(total)}"))
                        LinearProgressIndicator({ if (total > 0) bytes.toFloat() / total else 0f }, Modifier.fillMaxWidth())
                    }
                    else -> {
                        Text(t(
                            "The app downloads the video first. Lessons are meant for your own study, so only pass one on when the teacher agrees.",
                            "De app downloadt de video eerst. Lessen zijn bedoeld voor je eigen studie, dus geef er enkel een door als de docent akkoord is.",
                            "L'app télécharge d'abord la vidéo. Les cours sont destinés à ton étude personnelle : n'en transmets un qu'avec l'accord de l'enseignant.",
                        ))
                        val all = versions
                        if (all == null) CircularProgressIndicator()
                        else for (version in all) OutlinedButton({ chosen = version }, Modifier.fillMaxWidth()) {
                            val name = if (all.size == 1) version.type else if (version == all.first()) t("Sharp ${version.type}", "Scherpe ${version.type}", "${version.type} net") else t("Small ${version.type}", "Kleine ${version.type}", "Petit ${version.type}")
                            Text(name + if (version.size > 0) " · ${context.size(version.size)}" else "")
                        }
                    }
                }
            }
        },
        confirmButton = { file?.let { TextButton({ onShare(it) }) { Text(t("Share", "Delen", "Partager")) } } },
        dismissButton = {
            val busy = file == null && problem == null
            TextButton(onClose) { Text(if (busy) t("Cancel", "Annuleren", "Annuler") else t("Close", "Sluiten", "Fermer")) }
        },
    )
}

private fun Context.size(bytes: Long): String = Formatter.formatShortFileSize(this, bytes)
