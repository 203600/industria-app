package be.industriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import be.industriaapp.data.PersonalItem
import be.industriaapp.t
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class Picking { DATE, FROM, TO }

private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** Adds an item on [day], or changes [item]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalItemSheet(item: PersonalItem?, day: LocalDate, actions: UiActions, onDismiss: () -> Unit, asExam: Boolean = false) {
    var title by rememberSaveable { mutableStateOf(item?.title.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(item?.location.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(item?.start?.toLocalDate() ?: day) }
    var from by rememberSaveable { mutableStateOf(item?.start?.toLocalTime() ?: LocalTime.of(18, 0)) }
    var to by rememberSaveable { mutableStateOf(item?.end?.toLocalTime() ?: LocalTime.of(19, 0)) }
    var allDay by rememberSaveable { mutableStateOf(item?.allDay ?: false) }
    var weekly by rememberSaveable { mutableStateOf(item?.weekly ?: false) }
    var exam by rememberSaveable { mutableStateOf(item?.exam ?: asExam) }
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }

    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            Text(if (item == null) t("New agenda item", "Nieuw in je agenda", "Nouvel élément d'agenda") else t("Change agenda item", "Agenda-item wijzigen", "Modifier l'élément d'agenda"), style = MaterialTheme.typography.headlineSmall)
            val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(t("What", "Wat", "Quoi")) }, singleLine = true, keyboardOptions = sentences)
            OutlinedTextField(place, { place = it }, Modifier.fillMaxWidth(), label = { Text(t("Where (optional)", "Waar (optioneel)", "Où (facultatif)")) }, singleLine = true, keyboardOptions = sentences)
            OutlinedButton({ picking = Picking.DATE }, Modifier.fillMaxWidth()) { Text(date.long()) }
            if (!allDay) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ picking = Picking.FROM }, Modifier.weight(1f)) { Text(t("From ${from.format(clock)}", "Van ${from.format(clock)}", "De ${from.format(clock)}")) }
                OutlinedButton({ picking = Picking.TO }, Modifier.weight(1f)) { Text(t("To ${to.format(clock)}", "Tot ${to.format(clock)}", "À ${to.format(clock)}")) }
            }
            if (!allDay && to < from) Text(t("Ends the next day", "Eindigt de volgende dag", "Se termine le lendemain"), style = MaterialTheme.typography.bodySmall)
            Toggle(t("All day", "Hele dag", "Toute la journée"), allDay) { allDay = it }
            Toggle(t("This is an exam", "Dit is een examen", "C'est un examen"), exam) { exam = it }
            if (!exam) Toggle(t("Repeat every week", "Elke week herhalen", "Répéter chaque semaine"), weekly) { weekly = it }
            Button(
                {
                    val start = if (allDay) date.atStartOfDay() else date.atTime(from)
                    val end = if (allDay) date.atTime(23, 59) else date.atTime(to).let { if (it < start) it.plusDays(1) else it }
                    actions.savePersonal(
                        PersonalItem(item?.id ?: System.currentTimeMillis(), title.trim(), start, end, place.trim().ifEmpty { null }, allDay, weekly && !exam, exam),
                    )
                    onDismiss()
                },
                Modifier.fillMaxWidth(), enabled = title.isNotBlank(),
            ) { Text(t("Save", "Bewaren", "Enregistrer")) }
            if (item != null) {
                TextButton({ actions.deletePersonal(item.id); onDismiss() }, Modifier.fillMaxWidth()) {
                    Text(if (item.weekly) t("Delete every week", "Elke week verwijderen", "Supprimer chaque semaine") else t("Delete", "Verwijderen", "Supprimer"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    when (val field = picking) {
        null -> Unit
        Picking.DATE -> {
            // The date picker counts in UTC days.
            val state = rememberDatePickerState(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            DatePickerDialog(
                { picking = null },
                confirmButton = {
                    TextButton({
                        state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                        picking = null
                    }) { Text("OK") }
                },
                dismissButton = { TextButton({ picking = null }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
            ) { DatePicker(state) }
        }
        else -> {
            val time = if (field == Picking.FROM) from else to
            val state = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
            AlertDialog(
                { picking = null },
                confirmButton = {
                    TextButton({
                        val chosen = LocalTime.of(state.hour, state.minute)
                        if (field == Picking.FROM) {
                            // Moving the start keeps the length.
                            to = chosen.plusSeconds((to.toSecondOfDay() - from.toSecondOfDay()).toLong())
                            from = chosen
                        } else {
                            to = chosen
                        }
                        picking = null
                    }) { Text("OK") }
                },
                dismissButton = { TextButton({ picking = null }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
                title = { Text(if (field == Picking.FROM) t("From", "Van", "De") else t("To", "Tot", "À")) },
                text = { TimePicker(state) },
            )
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, onCheckedChange = null)
    }
}
