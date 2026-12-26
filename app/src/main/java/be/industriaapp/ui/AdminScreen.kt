package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.t

private const val SITE = "https://app.industria.be/admin/"

/**
 * For people who run Industria's site. The app shows how full the shifts are. Changing something happens on the
 * site's own pages, opened in the app, so the site keeps deciding who may do what.
 */
@Composable
fun AdminScreen(state: AppState, actions: UiActions, source: CrewSource, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Admin", "Beheer", "Administration"), null, onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(PaddingValues(20.dp, 4.dp, 20.dp, 24.dp)), Arrangement.spacedBy(10.dp)) {
            SectionTitle(t("Manage", "Beheren", "Gérer"))
            AdminLink(t("Activities", "Activiteiten", "Activités"), t("Activities, forms, templates and places", "Activiteiten, formulieren, templates en locaties", "Activités, formulaires, modèles et lieux"), Icons.Rounded.Celebration) { actions.open(SITE + "activities/") }
            AdminLink(t("Shifts and rewards", "Shiften en beloningen", "Shifts et récompenses"), t("Shifts, who does them, and claimed rewards", "Shiften, deelnemers en aangevraagde beloningen", "Shifts, participants et récompenses demandées"), Icons.Rounded.Work) { actions.open(SITE + "shifts/") }
            AdminLink(t("Message of the day", "Bericht van de dag", "Message du jour"), null, Icons.Rounded.Campaign) { actions.open(SITE + "user_management/messageoftheday/") }
            AdminLink(t("Students", "Studenten", "Étudiants"), null, Icons.Rounded.School) { actions.open(SITE + "user_management/student/") }
            AdminLink(t("Accounts", "Gebruikers", "Comptes"), null, Icons.Rounded.ManageAccounts) { actions.open(SITE + "auth/user/") }
            AdminLink(t("Everything", "Alles", "Tout"), t("The site's whole admin page", "De volledige beheerpagina van de site", "Toute la page d'administration du site"), Icons.Rounded.AdminPanelSettings) { actions.open(SITE) }
            SectionTitle(t("How full are the shifts?", "Hoe vol zitten de shiften?", "Les shifts sont-ils complets ?"))
            Loaded(load = source.shifts) { all ->
                val coming = all.filter { it.shift.start > state.now }.sortedBy { it.shift.start }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (coming.isEmpty()) EmptyNote(t("There are no coming shifts.", "Er zijn geen komende shiften.", "Il n'y a pas de shift à venir."))
                    coming.groupBy { it.activityId }.values.forEach { shifts ->
                        val taken = shifts.sumOf { it.taken }
                        val places = shifts.sumOf { it.places }
                        Card({ actions.open(shifts.first().url) }, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp)) {
                                Text(shifts.first().activity, style = MaterialTheme.typography.titleMedium)
                                Text(shifts.first().shift.start.toLocalDate().relative(state.today), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (places > 0) LinearProgressIndicator({ taken.toFloat() / places }, Modifier.fillMaxWidth())
                                Text(t("$taken of $places places taken", "$taken van $places plaatsen bezet", "$taken places prises sur $places"), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLink(title: String, text: String?, icon: ImageVector, onClick: () -> Unit) =
    Card(onClick, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                text?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
