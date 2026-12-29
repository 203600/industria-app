package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Announcement
import be.industriaapp.data.Archive
import be.industriaapp.data.Attachment
import be.industriaapp.data.ContentItem
import be.industriaapp.data.ContentKind
import be.industriaapp.data.Course
import be.industriaapp.data.Gallery
import be.industriaapp.data.Grade
import be.industriaapp.data.NotKept
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.SiteBusy
import be.industriaapp.data.Toledo
import be.industriaapp.t
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException

/** Where a course screen gets its data. Tests replace it with fixed answers. */
interface CourseSource {
    suspend fun contents(courseId: String, folder: String?): List<ContentItem>
    suspend fun attachments(courseId: String, contentId: String): List<Attachment>
    suspend fun recordings(courseId: String): List<ContentItem>
    suspend fun announcements(course: Course): List<Announcement>
    suspend fun grades(courseId: String): List<Grade>
}

/** Shows a spinner, then the result or what went wrong. */
@Composable
fun <T> Loaded(vararg keys: Any?, load: suspend () -> T, content: @Composable (T) -> Unit) {
    var attempt by remember(*keys) { mutableIntStateOf(0) }
    var result by remember(*keys) { mutableStateOf<Result<T>?>(null) }
    LaunchedEffect(*keys, attempt) {
        result = null
        result = try {
            Result.success(load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val current = result
    when {
        current == null -> Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator() }
        current.isSuccess -> content(current.getOrThrow())
        else -> Column(Modifier.padding(20.dp)) {
            EmptyNote(
                when (current.exceptionOrNull()) {
                    is NotSignedIn -> t("Your Toledo login has ended. Go back and log in again.", "Je bent uitgelogd bij Toledo. Ga terug en log opnieuw in.", "Ta session Toledo est terminée. Retourne en arrière et reconnecte-toi.")
                    is NotKept -> t("This wasn't saved on your phone.", "Dit is niet op je telefoon bewaard.", "Ceci n'a pas été enregistré sur ton téléphone.")
                    is SiteBusy -> t("The website is busy. Wait a minute and try again.", "De website is druk bezet. Wacht een minuut en probeer opnieuw.", "Le site est surchargé. Attends une minute et réessaie.")
                    else -> t("Couldn't load this. Check your connection and try again.", "Kon dit niet laden. Controleer je verbinding en probeer opnieuw.", "Chargement impossible. Vérifie ta connexion et réessaie.")
                },
            )
            OutlinedButton({ attempt++ }) { Text(t("Try again", "Opnieuw proberen", "Réessayer")) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseScreen(course: Course, source: CourseSource, actions: UiActions, keptAt: java.time.Instant? = null, saving: Pair<String, Int>? = null, old: Boolean = false, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Ids and names of the open folders, outermost first.
    var path by rememberSaveable { mutableStateOf(emptyList<List<String>>()) }
    var deleting by remember { mutableStateOf(false) }
    val back = { if (tab == 0 && path.isNotEmpty()) path = path.dropLast(1) else onBack() }
    BackHandler { back() }

    val color = LocalCourseColors.current[course.name] ?: NavyBright
    Column(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
        Row(
            Modifier.padding(12.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).background(color)
                .padding(start = 4.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
            Column {
                Text(
                    path.lastOrNull()?.get(1)?.takeIf { tab == 0 } ?: course.name,
                    style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (tab == 0 && path.isNotEmpty()) {
                    Text(course.name, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        }
        // The archive only has files.
        val archive = Archive.has(course.id)
        if (archive) Text(
            t("From Toledo's temporary archive. The files can be up to 4 weeks old.", "Uit het tijdelijke archief van Toledo. De bestanden kunnen tot 4 weken oud zijn.", "Des archives temporaires de Toledo. Les fichiers peuvent dater de 4 semaines."),
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        if (archive && path.isEmpty()) TextButton({ actions.saveCourse(course) }, Modifier.padding(horizontal = 8.dp), enabled = saving == null) {
            Text(
                if (saving?.first == course.id) t("Saving files: ${saving.second}", "Bestanden bewaren: ${saving.second}", "Fichiers enregistrés : ${saving.second}")
                else t("Save all files of this course", "Alle bestanden van dit vak bewaren", "Enregistrer tous les fichiers de ce cours"),
            )
        }
        if (old) {
            Text(
                t("This course is no longer on your Toledo. These are the files that were saved on your phone.", "Dit vak staat niet meer op je Toledo. Dit zijn de bestanden die op je telefoon bewaard zijn.", "Ce cours n'est plus sur ton Toledo. Voici les fichiers enregistrés sur ton téléphone."),
                Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            if (path.isEmpty()) TextButton({ deleting = true }, Modifier.padding(horizontal = 8.dp)) { Text(t("Delete this course from my phone", "Dit vak van mijn telefoon verwijderen", "Supprimer ce cours de mon téléphone")) }
            if (deleting) AlertDialog(
                { deleting = false }, title = { Text(t("Delete this course?", "Dit vak verwijderen?", "Supprimer ce cours ?")) },
                text = { Text(t("Its saved files, announcements and grades go. You can't download them again, because the course is no longer on your Toledo. Your notes stay.", "De bewaarde bestanden, aankondigingen en punten zijn dan weg. Je kunt ze niet opnieuw downloaden, want het vak staat niet meer op je Toledo. Je notities blijven.", "Les fichiers, annonces et résultats enregistrés disparaissent. Tu ne peux plus les télécharger, car le cours n'est plus sur ton Toledo. Tes notes restent.")) },
                confirmButton = { TextButton({ deleting = false; actions.deleteOldCourse(course); onBack() }) { Text(t("Delete", "Verwijderen", "Supprimer"), color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton({ deleting = false }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
            )
        }
        val tabs = buildList {
            add(0 to t("Content", "Inhoud", "Contenu"))
            if (!archive) add(1 to t("News", "Nieuws", "Annonces"))
            if (!archive) add(2 to t("Grades", "Punten", "Notes"))
            if (actions.notes != null) add(NOTES_TAB to NOTES_NAME)
        }
        if (tabs.size > 1) PrimaryTabRow(tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0), containerColor = MaterialTheme.colorScheme.background) {
            tabs.forEach { (i, label) -> Tab(tab == i, { tab = i }, text = { Text(label) }) }
        }
        if (keptAt != null && !archive && !old) Text(
            t("Kept on your phone on ${keptAt.day()}", "Op je telefoon bewaard op ${keptAt.day()}", "Gardé sur ton téléphone le ${keptAt.day()}"),
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        when (tab) {
            0 -> {
                val folder = path.lastOrNull()?.first()
                val recordings = folder == RECORDINGS
                if (recordings && !old) TextButton({ actions.open(Gallery.url(course.id)) }, Modifier.padding(horizontal = 8.dp)) {
                    Text(t("Open this list on Toledo", "Deze lijst op Toledo openen", "Ouvrir cette liste sur Toledo"))
                }
                Loaded(course.id, path, load = { if (recordings) source.recordings(course.id) else source.contents(course.id, folder) }) { items ->
                    val empty = if (recordings) t("No recordings found here.", "Geen opnames gevonden.", "Aucun enregistrement trouvé.") else t("This folder is empty.", "Deze map is leeg.", "Ce dossier est vide.")
                    CourseList(items, empty) { item ->
                        val recording = item.url?.let(Archive::recording)
                        if (recording != null) RecordingCard(item, recording) { actions.play(item.url, item.title) }
                        else ContentCard(course, item, folder, source, actions) {
                            path = path + listOf(listOf(if (item.kind == ContentKind.RECORDINGS) RECORDINGS else item.id, item.title))
                        }
                    }
                }
            }
            1 -> Loaded(course.id, load = { source.announcements(course) }) { news ->
                CourseList(news, t("No announcements in this course.", "Geen aankondigingen in dit vak.", "Aucune annonce dans ce cours.")) { AnnouncementCard(it, false, actions) }
            }
            NOTES_TAB -> actions.notes?.let { NoteList(it, course.name) }
            else -> Loaded(course.id, load = { source.grades(course.id) }) { grades ->
                CourseList(grades, t("No grades in this course yet.", "Nog geen punten in dit vak.", "Pas encore de notes dans ce cours.")) { GradeRow(it) }
            }
        }
    }
}

@Composable
private fun <T> CourseList(entries: List<T>, empty: String, row: @Composable (T) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (entries.isEmpty()) item { EmptyNote(empty) }
        items(entries) { row(it) }
    }
}

private const val NOTES_TAB = 3

/** Stands for the lesson recordings in the path, where folders have an id from Blackboard. */
private const val RECORDINGS = "recordings of the course"

@Composable
private fun RecordingCard(item: ContentItem, recording: String, onPlay: () -> Unit) {
    Card(onPlay, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Box(Modifier.width(136.dp).aspectRatio(16f / 9).clip(MaterialTheme.shapes.medium).background(NavyBright), Alignment.Center) {
                AsyncImage(Gallery.picture(recording), contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Icon(Icons.Rounded.PlayArrow, null, Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(6.dp).size(24.dp), tint = Color.White)
                item.length?.let {
                    Text(
                        it, Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(MaterialTheme.shapes.extraSmall).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 5.dp, vertical = 1.dp),
                        color = Color.White, style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (item.html.isNotBlank()) HtmlText(item.html, {})
            }
        }
    }
}

/** The child that holds the text of an Ultra page. */
private const val PAGE_BODY = "ultraDocumentBody"

@Composable
private fun ContentCard(course: Course, item: ContentItem, folder: String?, source: CourseSource, actions: UiActions, onFolder: () -> Unit) {
    val hasBody = item.html.isNotBlank()
    // The text of an Ultra page is stored inside the page.
    val isBody = item.title == PAGE_BODY
    val page = if (Archive.has(course.id)) Archive.url(course.id) else Toledo.pageUrl(course.id, folder?.takeIf { isBody } ?: item.id)
    val expands = item.kind == ContentKind.DOCUMENT || item.kind == ContentKind.FILE
    var open by rememberSaveable(item.id) { mutableStateOf(isBody) }
    val onClick = {
        when (item.kind) {
            ContentKind.FOLDER, ContentKind.RECORDINGS -> onFolder()
            ContentKind.LINK -> item.url?.let { actions.openCourseLink(course.name, it) } ?: actions.open(Toledo.courseUrl(course.id))
            ContentKind.DOCUMENT, ContentKind.FILE -> open = !open
            // Tests, assignments and discussions need Toledo itself.
            ContentKind.TASK, ContentKind.OTHER -> actions.open(Toledo.courseUrl(course.id))
        }
    }
    Card(onClick, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            if (!isBody) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(item.kind.icon, item.kind.label, tint = MaterialTheme.colorScheme.primary)
                    Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (hasBody && (open || !expands)) TeacherContent(item.html, { actions.openCourseLink(course.name, it) }, page, actions.play)
            if (open && expands) {
                Loaded(item.id, load = { source.attachments(course.id, item.id) }) { files ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        files.forEach { file ->
                            FileRow(file.name) { actions.openFile(course.id, item.id, file) }
                        }
                        if (isBody || files.isEmpty() && !hasBody) {
                            TextButton({ actions.open(page) }) { Text(t("Open this in Toledo", "Open dit in Toledo", "Ouvrir dans Toledo")) }
                        }
                    }
                }
            }
        }
    }
}

private val ContentKind.icon
    get() = when (this) {
        ContentKind.FOLDER -> Icons.Rounded.Folder
        ContentKind.DOCUMENT -> Icons.AutoMirrored.Rounded.Article
        ContentKind.FILE -> Icons.Rounded.AttachFile
        ContentKind.LINK -> Icons.Rounded.Link
        ContentKind.TASK -> Icons.AutoMirrored.Rounded.Assignment
        ContentKind.RECORDINGS -> Icons.Rounded.VideoLibrary
        ContentKind.OTHER -> Icons.Rounded.Extension
    }

private val ContentKind.label
    get() = when (this) {
        ContentKind.FOLDER -> t("Folder", "Map", "Dossier")
        ContentKind.DOCUMENT -> "Document"
        ContentKind.FILE -> t("File", "Bestand", "Fichier")
        ContentKind.LINK -> "Link"
        ContentKind.TASK -> t("Task", "Taak", "Tâche")
        ContentKind.RECORDINGS -> t("Lesson recordings", "Lesopnames", "Enregistrements des cours")
        ContentKind.OTHER -> t("Other", "Andere", "Autre")
    }

@Composable
private fun GradeRow(grade: Grade) {
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(grade.title, style = MaterialTheme.typography.titleMedium)
                grade.due?.let {
                    Text(t("Due ${it.day()}", "Indienen tegen ${it.day()}", "À remettre pour le ${it.day()}"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(
                grade.score ?: t("No grade yet", "Nog geen punt", "Pas encore de note"),
                color = if (grade.score == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                style = if (grade.score == null) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
            )
        }
    }
}
