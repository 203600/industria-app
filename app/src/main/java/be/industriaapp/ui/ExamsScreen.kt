package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.Exam
import be.industriaapp.data.KuLoket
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.exams.isEmpty()) item {
            EmptyNote(t(
                "No exams yet. KU Loket only gives them once your exam schedule is published. Until then you can add them yourself.",
                "Nog geen examens. KU Loket geeft ze pas door als je examenrooster gepubliceerd is. Tot dan kun je ze zelf toevoegen.",
                "Pas encore d'examens. KU Loket ne les donne qu'une fois ton horaire publié. D'ici là, tu peux les ajouter toi-même.",
            ))
        }
        items(state.exams) { exam ->
            Card(
                { exam.personalId?.let(onPersonal) }, Modifier.fillMaxWidth(), enabled = exam.personalId != null,
                colors = tint(ExamColor).let { CardDefaults.cardColors(it, MaterialTheme.colorScheme.onSurface, it, MaterialTheme.colorScheme.onSurface) },
            ) {
                Row(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(exam.title, style = MaterialTheme.typography.titleMedium)
                        Text(exam.whenText())
                        listOfNotNull(exam.note, exam.location).joinToString(" · ").ifEmpty { null }?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Text(exam.countdown(state.today), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Button({ actions.open(KuLoket.EXAMS) }, Modifier.fillMaxWidth()) { Text(t("Get them from KU Loket", "Ophalen uit KU Loket", "Récupérer depuis KU Loket")) } }
        item { OutlinedButton(onAdd, Modifier.fillMaxWidth()) { Text(t("Add an exam", "Examen toevoegen", "Ajouter un examen")) } }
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
            val more = state.exams.size - 1
            if (more > 0) Text(if (more == 1) t("And 1 more after that", "En daarna nog 1", "Et encore 1 après") else t("And $more more after that", "En daarna nog $more", "Et encore $more après"))
        }
    }
}
