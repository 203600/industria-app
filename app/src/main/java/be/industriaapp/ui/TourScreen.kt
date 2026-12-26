package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.R
import be.industriaapp.data.Toledo
import be.industriaapp.t
import kotlinx.coroutines.launch

/** [icon] is null for Industria's logo. */
private class TourPage(val icon: ImageVector?, val color: Color, val title: String, val text: String)

private fun tourPages() = listOf(
    TourPage(
        null, NavyBright, t("Welcome to Industria", "Welkom bij Industria", "Bienvenue chez Industria"),
        t(
            "Your studies and Industria in one app. This short tour shows where everything is.",
            "Je studie en Industria in één app. Deze korte rondleiding toont waar alles staat.",
            "Tes études et Industria dans une seule appli. Cette courte visite te montre où tout se trouve.",
        ),
    ),
    TourPage(
        Icons.Rounded.School, NavyBright, t("Toledo", "Toledo", "Toledo"),
        t(
            "Your courses, files, grades and deadlines, plus Alma, the libraries and printing. You log in on KU Leuven's own page, so the app doesn't store your password.",
            "Je vakken, bestanden, punten en deadlines, en ook Alma, de bibliotheken en printen. Je logt in op de pagina van KU Leuven zelf, dus de app bewaart je wachtwoord niet.",
            "Tes cours, fichiers, notes et échéances, et aussi Alma, les bibliothèques et l'impression. Tu te connectes sur la page de la KU Leuven, donc l'appli n'enregistre pas ton mot de passe.",
        ),
    ),
    TourPage(
        Icons.Rounded.CalendarMonth, Color(0xFF15803D), t("Agenda", "Agenda", "Agenda"),
        t(
            "Your classes, exams, deadlines and shifts together. Tap Add for your own plans.",
            "Je lessen, examens, deadlines en shiften samen. Tik op Toevoegen voor je eigen plannen.",
            "Tes cours, examens, échéances et shifts réunis. Touche Ajouter pour tes propres projets.",
        ),
    ),
    TourPage(
        Icons.Rounded.Celebration, LogoRed, t("Events and Industria", "Events en Industria", "Events et Industria"),
        t(
            "Find activities and sign up. In the Industria tab you'll also find Recup, the T-magazine, the songbook and your crew points.",
            "Vind activiteiten en schrijf je in. In de tab Industria vind je ook Recup, het T-magazine, het liederboek en je crewpunten.",
            "Trouve des activités et inscris-toi. Dans l'onglet Industria, tu trouveras aussi Recup, le T-magazine, le chansonnier et tes points crew.",
        ),
    ),
    TourPage(
        Icons.Rounded.Casino, Color(0xFF7E22CE), t("Games", "Spelletjes", "Jeux"),
        t(
            "For Recup or your kot: a finger picker, Mexico, Undercover, a ticking bomb and score counters for card games.",
            "Voor in Recup of op kot: een vingerkiezer, Mexico, Undercover, een tikkende bom en scoretellers voor kaartspelen.",
            "Pour Recup ou ton kot : un choix au doigt, Mexico, Undercover, une bombe et des compteurs de points pour les jeux de cartes.",
        ),
    ),
    TourPage(
        Icons.Rounded.Settings, NavyBright, t("Make it yours", "Maak het van jou", "À ta façon"),
        t(
            "Tap the gear on Home for reminders, widgets, and what Home shows. You can open this tour again there too.",
            "Tik op het tandwiel op Home voor herinneringen, widgets en wat Home toont. Daar kun je ook deze rondleiding opnieuw openen.",
            "Touche l'engrenage sur Home pour les rappels, les widgets et le contenu de Home. Tu peux aussi y revoir cette visite.",
        ),
    ),
)

/** The page about Toledo, which offers to log in. */
private const val TOLEDO_PAGE = 1

/** The walkthrough that a new student sees before anything else. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourScreen(state: AppState, signedIn: Boolean, actions: UiActions) {
    val pages = tourPages()
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val done = { actions.changeSettings(state.settings.copy(toured = true)) }
    BackHandler(enabled = pager.currentPage > 0) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding().padding(bottom = 16.dp)) {
            TextButton(done, Modifier.align(Alignment.End).padding(8.dp)) { Text(t("Skip", "Overslaan", "Passer")) }
            HorizontalPager(pager, Modifier.weight(1f)) { index ->
                val page = pages[index]
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 32.dp),
                        Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally,
                    ) {
                        if (page.icon == null) {
                            Image(painterResource(R.drawable.industria_mark), contentDescription = null, Modifier.size(140.dp).clip(CircleShape).background(Color.White).padding(14.dp))
                        } else {
                            Box(Modifier.size(140.dp).clip(CircleShape).background(page.color), Alignment.Center) {
                                Icon(page.icon, contentDescription = null, Modifier.size(68.dp), tint = Color.White)
                            }
                        }
                        Text(page.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Text(page.text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        if (index == 0) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                                languages().forEach { (code, name) ->
                                    FilterChip(state.settings.language == code, { actions.changeSettings(state.settings.copy(language = code)) }, { Text(name) })
                                }
                            }
                        }
                        if (index == TOLEDO_PAGE) {
                            if (signedIn) Text(t("You're logged in.", "Je bent ingelogd.", "Tu es connecté."), color = MaterialTheme.colorScheme.primary)
                            else OutlinedButton({ actions.open(Toledo.LOGIN) }) { Text(t("Log in with KU Leuven", "Inloggen met KU Leuven", "Se connecter avec KU Leuven")) }
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 20.dp), Arrangement.spacedBy(8.dp)) {
                pages.indices.forEach {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (it == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                }
            }
            val last = pager.currentPage == pages.lastIndex
            Button({ if (last) done() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text(if (last) t("Get started", "Aan de slag", "C'est parti") else t("Next", "Volgende", "Suivant"))
            }
        }
    }
}
