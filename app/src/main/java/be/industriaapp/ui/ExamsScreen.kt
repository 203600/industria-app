package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.Exam
import be.industriaapp.data.ExamPeriod
import be.industriaapp.data.KuLoket
import be.industriaapp.data.Place
import be.industriaapp.t
import java.time.LocalDate
import java.time.temporal.ChronoUnit

val ExamColor = Color(0xFF9F1239)

fun Exam.countdown(today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(today, day).toInt()) {
    0 -> t("today", "vandaag", "aujourd'hui")
    1 -> t("tomorrow", "morgen", "demain")
    else -> t("in $days days", "over $days dagen", "dans $days jours")
}

private fun Exam.whenText() = if (allDay) day.long() else "${day.long()}, ${start.clock()}" + end?.let { " – ${it.clock()}" }.orEmpty()

@Composable
fun ExamsScreen(state: AppState, actions: UiActions, onPersonal: (Long) -> Unit, onAdd: () -> Unit, onBack: () -> Unit) = Column(Modifier.fillMaxSize()) {
    BackHandler(onBack = onBack)
    ReaderBar(t("Exams", "Examens", "Examens"), null, onBack)
    val missing = state.exams.any { !it.placed }
    LaunchedEffect(missing) { if (missing) actions.findExams() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.exams.isEmpty()) item {
            EmptyNote(t(
                "No exams yet. KU Loket only gives them once your exam schedule is published. Until then you can add them yourself.",
                "Nog geen examens. KU Loket geeft ze pas door als je examenrooster gepubliceerd is. Tot dan kun je ze zelf toevoegen.",
                "Pas encore d'examens. KU Loket ne les donne qu'une fois ton horaire publié. D'ici là, tu peux les ajouter toi-même.",
            ))
        }
        state.exams.groupBy { ExamPeriod.of(it.day) }.forEach { (period, exams) ->
            item { SectionTitle(period.first.label(period.second)) }
            items(exams) { ExamCard(it, state.today, actions, onPersonal) }
        }
        if (missing) item {
            EmptyNote(if (state.examImport) t("Looking up the full places in KU Loket…", "De volledige plaatsen worden opgezocht in KU Loket…", "Recherche des lieux complets dans KU Loket…") else t(
                "Some places are incomplete. Get them again from KU Loket, where you may have to log in.",
                "Sommige plaatsen zijn onvolledig. Haal ze opnieuw op uit KU Loket, waar je misschien moet inloggen.",
                "Certains lieux sont incomplets. Récupère-les à nouveau depuis KU Loket, où tu devras peut-être te connecter.",
            ))
        }
        item { Button({ actions.open(KuLoket.EXAMS) }, Modifier.fillMaxWidth()) { Text(t("Get them from KU Loket", "Ophalen uit KU Loket", "Récupérer depuis KU Loket")) } }
        item { OutlinedButton(onAdd, Modifier.fillMaxWidth()) { Text(t("Add an exam", "Examen toevoegen", "Ajouter un examen")) } }
    }
}

@Composable
private fun ExamCard(exam: Exam, today: LocalDate, actions: UiActions, onPersonal: (Long) -> Unit) {
    Card(
        { exam.personalId?.let(onPersonal) }, Modifier.fillMaxWidth(), enabled = exam.personalId != null,
        colors = tint(ExamColor).let { CardDefaults.cardColors(it, MaterialTheme.colorScheme.onSurface, it, MaterialTheme.colorScheme.onSurface) },
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(exam.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(exam.countdown(today), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(exam.whenText())
            exam.places.forEach { PlaceRow(it, actions) }
            exam.note?.let { Text(it, Modifier.padding(top = 4.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** A room with its building's address, and the ways to find it. */
@Composable
private fun PlaceRow(place: Place, actions: UiActions) = Column(Modifier.padding(top = 4.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.LocationOn, t("Place", "Plaats", "Lieu"), Modifier.size(20.dp))
        Column {
            Text(place.text, fontWeight = FontWeight.Bold)
            place.building?.let { Text("${it.name}, ${it.address}") }
        }
    }
    place.building?.let { building ->
        Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ actions.map("${building.name}, ${building.address}") }) { Text(t("Map", "Kaart", "Carte")) }
            place.page?.let { OutlinedButton({ actions.open(it) }) { Text(t("Room in the campus guide", "Lokaal in de campusgids", "Salle dans le guide")) } }
        }
    }
}

/** The next exam in large, for Home. */
@Composable
fun NextExam(state: AppState, onClick: () -> Unit) {
    val next = state.exams.firstOrNull() ?: return
    Card(onClick, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(ExamColor, Color.White)) {
        Column(Modifier.padding(16.dp)) {
            Text(t("Next exam", "Volgend examen", "Prochain examen"))
            Text(next.countdown(state.today).replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(next.title, style = MaterialTheme.typography.titleMedium)
            Text(next.whenText())
            next.location?.let { Text(it) }
            // Only this exam period, because the next one is months away.
            val period = ExamPeriod.of(next.day)
            val more = state.exams.count { ExamPeriod.of(it.day) == period } - 1
            if (more > 0) Text(if (more == 1) t("And 1 more in this exam period", "Daarna nog 1 in deze examenperiode", "Et encore 1 dans cette session") else t("And $more more in this exam period", "Daarna nog $more in deze examenperiode", "Et encore $more dans cette session"))
        }
    }
}
