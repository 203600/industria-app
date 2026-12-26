package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.OpenShift
import be.industriaapp.data.Reward
import be.industriaapp.t

/** Where the screens for Industria's crew get their information. */
class CrewSource(val shifts: suspend () -> List<OpenShift>, val rewards: suspend () -> List<Reward>)

private val listPadding = PaddingValues(20.dp, 4.dp, 20.dp, 24.dp)

private fun points(count: Int) = if (count == 1) t("1 point", "1 punt", "1 point") else t("$count points", "$count punten", "$count points")

/** The shifts that still need people. */
@Composable
fun OpenShiftsScreen(state: AppState, actions: UiActions, source: CrewSource, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Free shifts", "Vrije shiften", "Shifts libres"), null, onBack)
        if (!state.loggedIn) return LoginNote(actions)
        // Loads again after the student signed up on Industria's page.
        Loaded(state.shifts, load = source.shifts) { all ->
            val free = all.filter { it.free > 0 && it.shift.start > state.now }.sortedBy { it.shift.start }
            LazyColumn(contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (free.isEmpty()) item { EmptyNote(t("No free shifts right now. New ones appear here when Industria adds them.", "Geen vrije shiften op dit moment. Nieuwe verschijnen hier zodra Industria ze toevoegt.", "Pas de shift libre pour le moment. Les nouveaux apparaîtront ici dès qu'Industria les ajoute.")) }
                free.groupBy { it.shift.start.toLocalDate() }.forEach { (day, shifts) ->
                    item { SectionTitle(day.relative(state.today)) }
                    items(shifts) { ShiftCard(it, actions) }
                }
                item { TextButton({ actions.open(Links.ALL_SHIFTS) }) { Text(t("All shifts on Industria's site", "Alle shiften op de site van Industria", "Tous les shifts sur le site d'Industria")) } }
            }
        }
    }
}

@Composable
private fun ShiftCard(open: OpenShift, actions: UiActions) =
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(4.dp)) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(open.shift.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                open.points?.let { Text(points(it), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            }
            if (open.activity.isNotEmpty()) Text(open.activity, color = quiet)
            Text(listOfNotNull(open.shift.start.clock(), open.shift.end?.clock()).joinToString(" – "))
            open.description?.let { Text(it, color = quiet, style = MaterialTheme.typography.bodySmall) }
            Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(
                    if (open.places == 1) t("1 place, still free", "1 plaats, nog vrij", "1 place, encore libre")
                    else t("${open.free} of ${open.places} places free", "${open.free} van ${open.places} plaatsen vrij", "${open.free} places libres sur ${open.places}"),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                )
                Button({ actions.open(open.url) }) { Text(t("Sign up", "Inschrijven", "S'inscrire")) }
            }
        }
    }

/** What the student can get for crew points. */
@Composable
fun RewardsScreen(state: AppState, actions: UiActions, source: CrewSource, onShifts: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Rewards", "Beloningen", "Récompenses"), null, onBack)
        if (!state.loggedIn) return LoginNote(actions)
        val mine = state.shifts?.points
        Loaded(load = source.rewards) { rewards ->
            LazyColumn(contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mine != null) item { Text(t("You have ${points(mine)}.", "Je hebt ${points(mine)}.", "Tu as ${points(mine)}."), style = MaterialTheme.typography.titleMedium) }
                if (rewards.isEmpty()) item { EmptyNote(t("No rewards right now.", "Geen beloningen op dit moment.", "Pas de récompense pour le moment.")) }
                items(rewards) { RewardCard(it, mine) }
                item { Text(t("You ask for a reward by email, on Industria's page. Someone from Industria then confirms it.", "Je vraagt een beloning aan per e-mail, op de pagina van Industria. Iemand van Industria bevestigt ze dan.", "Tu demandes une récompense par e-mail, sur la page d'Industria. Quelqu'un d'Industria la confirme ensuite."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item { Button({ actions.open(Links.MY_REWARDS) }, Modifier.fillMaxWidth()) { Text(t("Ask for a reward", "Beloning aanvragen", "Demander une récompense")) } }
                item { TextButton(onShifts) { Text(t("Earn more points with a shift", "Verdien meer punten met een shift", "Gagne plus de points avec un shift")) } }
            }
        }
    }
}

@Composable
private fun RewardCard(reward: Reward, mine: Int?) =
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(reward.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(points(reward.points), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            reward.description?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (mine != null) {
                val missing = reward.points - mine
                if (missing > 0) LinearProgressIndicator({ mine.toFloat() / reward.points }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                Text(
                    if (missing > 0) t("${points(missing)} to go", "Nog ${points(missing)}", "Encore ${points(missing)}") else t("You have enough points", "Je hebt genoeg punten", "Tu as assez de points"),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

@Composable
private fun LoginNote(actions: UiActions) = Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
    Text(t("Log in to Industria to see this.", "Log in bij Industria om dit te zien.", "Connecte-toi à Industria pour voir ceci."))
    Button({ actions.open(Links.ACCOUNT_LOGIN) }, Modifier.fillMaxWidth()) { Text(t("Log in", "Inloggen", "Se connecter")) }
}
