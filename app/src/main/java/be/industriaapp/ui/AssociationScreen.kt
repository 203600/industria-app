package be.industriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.DownhillSkiing
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Recycling
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.academicYear
import be.industriaapp.data.IndustriaPage
import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.RecupList
import be.industriaapp.t

object Links {
    const val KU_LOKET = "https://www.kuleuven.be/kuloket"
    const val AUTHENTICATOR = "https://play.google.com/store/apps/details?id=be.kuleuven.icts.authenticator"
    const val MAIL = "https://outlook.office.com/mail/"
    const val PRINT = "https://print.kuleuven.be"
    const val PRINT_HELP = "https://www.kuleuven.be/print"
    const val ACCOUNT = "https://app.industria.be/user/"
    const val ACCOUNT_LOGIN = "https://app.industria.be/user/login/?next=/activities/me/"
    const val ACCOUNT_REGISTER = "https://app.industria.be/user/register/"
    const val MY_SIGN_UPS = "https://app.industria.be/activities/me/"
    const val MY_SHIFTS = "https://app.industria.be/shifts/me/"
    const val ALL_SHIFTS = "https://app.industria.be/shifts/"
    const val MY_REWARDS = "https://app.industria.be/shifts/rewards/"
    const val BOOKS = "https://kd.industria.be/modules/"
    const val MEMBERSHIP = "https://kd.industria.be/nl/winkelkarretje/?selected_modules%5B%5D=15"
}

/** A tile that opens [page] of industria.be inside the app, or [url] when there is no such page. */
private class Topic(
    val title: String,
    val text: String,
    val icon: ImageVector,
    val color: Color,
    val page: String? = null,
    val url: String? = null,
)

private val Blue = Color(0xFF2747A8)
private val Red = Color(0xFFB4233C)
private val Teal = Color(0xFF0F766E)
private val Purple = Color(0xFF7C3AED)
private val Pink = Color(0xFFBE185D)
private val Green = Color(0xFF15803D)

private val sections get() = listOf(
    t("Study", "Studie") to listOf(
        Topic(t("Course books", "Cursussen"), t("Prices, pick-up and opening hours", "Prijzen, afhalen en openingsuren"), Icons.Rounded.AutoStories, Blue, t("industrias-coursebook-service-en", "industrias-coursebook-service")),
        Topic(t("Second-hand books", "Tweedehands boeken"), t("Buy or sell used books", "Koop of verkoop gebruikte boeken"), Icons.Rounded.Recycling, Teal, t("secondhand-book-sale", "tweedehandsboekenverkoop")),
        Topic(t("PAL sessions", "PAL-sessies"), t("Free help with first-year courses", "Gratis hulp bij vakken van het eerste jaar"), Icons.Rounded.Lightbulb, Red, t("peer-assisted-learning", "peer-assisted-learning-2")),
        Topic(t("Education team", "Onderwijsteam"), t("Problems with a course or exam", "Problemen met een vak of examen"), Icons.Rounded.School, Purple, t("education", "onderwijs")),
        Topic(t("Money help", "Financiële hulp"), t("Allowances for students", "Toelagen voor studenten"), Icons.Rounded.Savings, Green, t("industria-supports-students-facing-financial-challenges", "industria-helpt-studenten-met-financiele-uitdagingen")),
        Topic("Jobs", t("Internships and jobs", "Stages en jobs"), Icons.Rounded.Work, Navy, url = "https://br.industria.be/en/jobs-internships/"),
    ),
    t("Student life", "Studentenleven") to listOf(
        Topic("Recup", t("Free shifts, prices and parties", "Vrije shiften, prijzen en feestjes"), Icons.Rounded.LocalBar, Pink, RECUP),
        Topic(t("Ski trip", "Skireis"), t("The yearly trip to the snow", "De jaarlijkse reis naar de sneeuw"), Icons.Rounded.DownhillSkiing, Blue, t("ski-en", "ski")),
        Topic("Sport", t("Teams and tournaments", "Ploegen en toernooien"), Icons.Rounded.SportsSoccer, Green, t("sport-en", "sport")),
        Topic(t("Recreation", "Ontspanning"), t("Relaxed activities", "Rustige activiteiten"), Icons.Rounded.TheaterComedy, Purple, t("ontspanning-en", "ontspanning")),
        Topic(t("Photos", "Foto's"), t("Albums and aftermovies", "Albums en aftermovies"), Icons.Rounded.PhotoLibrary, Red, t("media-en", "media")),
        Topic("T-magazine", t("The student magazine", "Het studentenblad"), Icons.AutoMirrored.Rounded.MenuBook, Teal, t("t-magazine-en", "t-magazine")),
        Topic(t("First years", "Eerstejaars"), t("Getting started at Groep T", "Je start bij Groep T"), Icons.Rounded.WavingHand, Navy, t("first-year-working", "eerstejaarswerking")),
        Topic(t("International", "Internationaal"), t("For international students", "Voor internationale studenten"), Icons.Rounded.Public, Pink, t("international-en", "international")),
    ),
    t("The team", "Het team") to listOf(
        Topic("Praesidium", t("Who runs Industria", "Wie Industria leidt"), Icons.Rounded.Diversity3, Navy, t("praesidium-en", "praesidium")),
        Topic(t("Join the team", "Word deel van het team"), t("Open functions and crew", "Open functies en medewerkers"), Icons.Rounded.VolunteerActivism, Green, t("recruitment-en", "recruitment")),
        Topic(t("Elections", "Verkiezingen"), t("How the next team is chosen", "Hoe het volgende team gekozen wordt"), Icons.Rounded.HowToVote, Red, t("elections", "verkiezingen")),
        Topic(t("Questions", "Vragen"), t("Answers you can search", "Antwoorden die je kunt doorzoeken"), Icons.AutoMirrored.Rounded.HelpOutline, Purple, t("faq-en", "faq")),
    ),
)

/** Not a page of industria.be but the app's own screen, which links to that page. */
private const val RECUP = "@recup"

/** [path] holds the open pages of industria.be, the last one on top. */
@Composable
fun AssociationScreen(
    state: AppState,
    actions: UiActions,
    pages: suspend (String) -> IndustriaPage,
    path: List<String>,
    onPath: (List<String>) -> Unit,
    onEvent: (Int) -> Unit,
) {
    // Remembered here, so that going back returns to the same place in the list.
    val list = rememberLazyListState()
    val page = path.lastOrNull()
    if (page == null) {
        Overview(state, actions, list, onPage = { onPath(listOf(it)) }, onEvent)
    } else if (page == RECUP) {
        RecupScreen(state, actions, onAbout = { onPath(path + t("recup-en", "recup")) }, onBack = { onPath(path.dropLast(1)) }) { RecupList.load(state.now.minusHours(5).toLocalDate()) }
    } else {
        val topic = sections.flatMap { it.second }.find { it.page == page }
        key(path.size, page) {
            IndustriaPageScreen(
                page, topic?.title ?: page.removeSuffix("-en").replace('-', ' ').replaceFirstChar { it.uppercase() },
                topic?.color ?: NavyBright, state.member, pages,
                onLink = { url ->
                    val next = IndustriaPages.slug(url).takeIf { !url.endsWith(BROWSER) }
                    if (next != null) onPath(path + next) else actions.openLink(url.removeSuffix(BROWSER))
                },
                onBack = { onPath(path.dropLast(1)) },
            )
        }
    }
}

@Composable
private fun Overview(state: AppState, actions: UiActions, list: LazyListState, onPage: (String) -> Unit, onEvent: (Int) -> Unit) {
    val signUps = state.upcoming.filter { it.id in state.signUps.orEmpty() }
    LazyColumn(Modifier.fillMaxSize(), list, screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle("Industria", t("Student association of Engineering Technology at Campus Groep T", "Studentenvereniging van Industriële Ingenieurswetenschappen op Campus Groep T"), logo = true) }
        item { AccountCard(state, actions) }
        if (state.loggedIn) {
            item { SectionTitle(t("Your sign-ups", "Jouw inschrijvingen")) }
            if (signUps.isEmpty()) item { Text(t("You haven't signed up for any upcoming activity. Find one in Events.", "Je bent nog niet ingeschreven voor een komende activiteit. Zoek er een bij Events.")) }
            items(signUps, key = { it.id }) { EventCard(it, state, actions, onEvent) }
        }
        item { MembershipCard(state, actions) }
        sections.forEach { (title, topics) ->
            item { SectionTitle(title) }
            items(topics.chunked(2)) { pair ->
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    pair.forEach { topic ->
                        Tile(topic, Modifier.weight(1f).fillMaxHeight()) {
                            if (topic.page != null) onPage(topic.page) else topic.url?.let(actions.open)
                        }
                    }
                }
            }
        }
        item { SectionTitle("Contact") }
        item {
            Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    Text(t("Industria room, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven", "Industria-lokaal, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven"))
                    Buttons {
                        OutlinedButton({ actions.email("info@industria.be") }) { Text(t("Email", "E-mail")) }
                        OutlinedButton({ actions.dial("+3216301048") }) { Text(t("Call", "Bellen")) }
                        OutlinedButton({ actions.map("Andreas Vesaliusstraat 13, 3000 Leuven") }) { Text(t("Map", "Kaart")) }
                        OutlinedButton({ actions.open("https://instagram.com/industriavzw") }) { Text("Instagram") }
                        OutlinedButton({ actions.open("https://facebook.com/IndustriaLeuven") }) { Text("Facebook") }
                    }
                }
            }
        }
        item {
            EmptyNote(t("Test version. Not an official app of Industria or KU Leuven. Information comes from industria.be, which has the latest details.", "Testversie. Geen officiële app van Industria of KU Leuven. De informatie komt van industria.be, waar je de laatste details vindt."))
        }
    }
}

@Composable
private fun Tile(topic: Topic, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick, modifier, colors = CardDefaults.cardColors(topic.color, Color.White)) {
        Column(Modifier.padding(14.dp)) {
            Icon(topic.icon, contentDescription = null)
            Spacer(Modifier.height(10.dp))
            Text(topic.title, style = MaterialTheme.typography.titleMedium)
            Text(topic.text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AccountCard(state: AppState, actions: UiActions) {
    val colors = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(t("Your Industria account", "Je Industria-account"), style = MaterialTheme.typography.titleMedium)
            if (state.loggedIn) {
                Text(state.shifts?.points?.let { t("You're logged in and have $it points.", "Je bent ingelogd en hebt $it punten.") } ?: t("You're logged in.", "Je bent ingelogd."))
                Buttons {
                    OutlinedButton({ actions.open(Links.MY_SHIFTS) }) { Text(t("My shifts", "Mijn shiften")) }
                    OutlinedButton({ actions.open(Links.ALL_SHIFTS) }) { Text(t("Find a shift", "Shift zoeken")) }
                    OutlinedButton({ actions.open(Links.MY_REWARDS) }) { Text(t("My rewards", "Mijn beloningen")) }
                    OutlinedButton({ actions.open(Links.ACCOUNT) }) { Text(t("My account", "Mijn account")) }
                    OutlinedButton(actions.logOut) { Text(t("Log out", "Uitloggen")) }
                }
            } else {
                Text(t("Log in to sign up for activities and see your sign-ups here.", "Log in om je in te schrijven voor activiteiten en je inschrijvingen hier te zien."))
                Button({ actions.open(Links.ACCOUNT_LOGIN) }, Modifier.fillMaxWidth()) { Text(t("Log in", "Inloggen")) }
                Buttons { OutlinedButton({ actions.open(Links.ACCOUNT_REGISTER) }) { Text(t("Create account", "Account maken")) } }
            }
        }
    }
}

@Composable
private fun MembershipCard(state: AppState, actions: UiActions) {
    val container = if (state.member) banner else MaterialTheme.colorScheme.surfaceContainerLow
    Card(colors = CardDefaults.cardColors(container, if (state.member) Color.White else MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            val year = academicYear(state.today)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (state.member) Icons.Rounded.VerifiedUser else Icons.Rounded.CardMembership, contentDescription = null,
                    tint = if (state.member) LogoRed else MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (state.member) t("You're a member", "Je bent lid") else t("Membership $year-${year + 1}", "Lidmaatschap $year-${year + 1}"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (state.member) {
                Text(t("Academic year $year-${year + 1}\n10% off at the Kursusdienst and a discount on activities.", "Academiejaar $year-${year + 1}\n10% korting bij de Kursusdienst en korting op activiteiten."))
                Buttons {
                    Button({ actions.open(Links.BOOKS) }, colors = ButtonDefaults.buttonColors(LogoRed, Color.White)) {
                        Text(t("Order course books", "Cursussen bestellen"))
                    }
                    TextButton({ actions.setMember(false) }) { Text(t("I'm not a member", "Ik ben geen lid"), color = Color.White) }
                }
                Text(t("You set this yourself, so it isn't proof of membership.", "Je hebt dit zelf ingesteld, dus het is geen bewijs van lidmaatschap."), style = MaterialTheme.typography.bodySmall)
            } else {
                Text(t("€13.33 for the whole academic year. You get 10% off at the Kursusdienst and a discount on activities.", "€13,33 voor het hele academiejaar. Je krijgt 10% korting bij de Kursusdienst en korting op activiteiten."))
                Buttons {
                    Button({ actions.setMember(true) }) { Text(t("I'm already a member", "Ik ben al lid")) }
                    OutlinedButton({ actions.open(Links.MEMBERSHIP) }) { Text(t("Become a member", "Word lid")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Buttons(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
