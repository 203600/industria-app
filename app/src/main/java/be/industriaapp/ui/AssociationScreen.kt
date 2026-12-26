package be.industriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Recycling
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.AdminPanelSettings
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.AppState
import be.industriaapp.academicYear
import be.industriaapp.data.Album
import be.industriaapp.data.Albums
import be.industriaapp.data.IndustriaPage
import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.Findable
import be.industriaapp.data.Magazine
import be.industriaapp.data.Songs
import be.industriaapp.data.RecupList
import be.industriaapp.t

object Links {
    const val KU_LOKET = "https://www.kuleuven.be/kuloket"
    const val AUTHENTICATOR = "https://play.google.com/store/apps/details?id=be.kuleuven.icts.authenticator"
    const val RONDGEZANG = "https://codex.rondgezang.be"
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
    t("Study", "Studie", "Études") to listOf(
        Topic(t("Course books", "Cursussen", "Syllabus"), t("Prices, pick-up and opening hours", "Prijzen, afhalen en openingsuren", "Prix, retrait et heures d'ouverture"), Icons.Rounded.AutoStories, Blue, t("industrias-coursebook-service-en", "industrias-coursebook-service")),
        Topic(t("Second-hand books", "Tweedehands boeken", "Livres d'occasion"), t("Buy or sell used books", "Koop of verkoop gebruikte boeken", "Achète ou vends des livres d'occasion"), Icons.Rounded.Recycling, Teal, t("secondhand-book-sale", "tweedehandsboekenverkoop")),
        Topic(t("PAL sessions", "PAL-sessies", "Séances PAL"), t("Free help with first-year courses", "Gratis hulp bij vakken van het eerste jaar", "Aide gratuite pour les cours de première année"), Icons.Rounded.Lightbulb, Red, t("peer-assisted-learning", "peer-assisted-learning-2")),
        Topic(t("Education team", "Onderwijsteam", "Équipe enseignement"), t("Problems with a course or exam", "Problemen met een vak of examen", "Problèmes avec un cours ou un examen"), Icons.Rounded.School, Purple, t("education", "onderwijs")),
        Topic(t("Money help", "Financiële hulp", "Aide financière"), t("Allowances for students", "Toelagen voor studenten", "Allocations pour étudiants"), Icons.Rounded.Savings, Green, t("industria-supports-students-facing-financial-challenges", "industria-helpt-studenten-met-financiele-uitdagingen")),
        Topic("Jobs", t("Internships and jobs", "Stages en jobs", "Stages et emplois"), Icons.Rounded.Work, Navy, url = "https://br.industria.be/en/jobs-internships/"),
    ),
    t("Student life", "Studentenleven", "Vie étudiante") to listOf(
        Topic("Recup", t("Free shifts, prices and parties", "Vrije shiften, prijzen en feestjes", "Shifts libres, prix et soirées"), Icons.Rounded.LocalBar, Pink, RECUP),
        Topic(t("Ski trip", "Skireis", "Voyage au ski"), t("The yearly trip to the snow", "De jaarlijkse reis naar de sneeuw", "Le voyage annuel à la neige"), Icons.Rounded.DownhillSkiing, Blue, t("ski-en", "ski")),
        Topic("Sport", t("Teams and tournaments", "Ploegen en toernooien", "Équipes et tournois"), Icons.Rounded.SportsSoccer, Green, t("sport-en", "sport")),
        Topic(t("Recreation", "Ontspanning", "Détente"), t("Relaxed activities", "Rustige activiteiten", "Activités tranquilles"), Icons.Rounded.TheaterComedy, Purple, t("ontspanning-en", "ontspanning")),
        Topic(t("Photos", "Foto's", "Photos"), t("Albums and aftermovies", "Albums en aftermovies", "Albums et aftermovies"), Icons.Rounded.PhotoLibrary, Red, t("media-en", "media")),
        Topic(t("Songbook", "Liederboek", "Chansonnier"), t("Songs for a cantus, also offline", "Liederen voor een cantus, ook zonder internet", "Chansons pour un cantus, même hors ligne"), Icons.Rounded.MusicNote, Navy, SONGS),
        Topic("T-magazine", t("Read all the issues", "Lees alle edities", "Lis tous les numéros"), Icons.AutoMirrored.Rounded.MenuBook, Teal, MAGAZINE),
        Topic(t("First years", "Eerstejaars", "Première année"), t("Getting started at Groep T", "Je start bij Groep T", "Bien débuter à Groep T"), Icons.Rounded.WavingHand, Navy, t("first-year-working", "eerstejaarswerking")),
        Topic(t("International", "Internationaal", "International"), t("For international students", "Voor internationale studenten", "Pour les étudiants internationaux"), Icons.Rounded.Public, Pink, t("international-en", "international")),
    ),
    t("The team", "Het team", "L'équipe") to listOf(
        Topic("Praesidium", t("Who runs Industria", "Wie Industria leidt", "Qui dirige Industria"), Icons.Rounded.Diversity3, Navy, t("praesidium-en", "praesidium")),
        Topic(t("Join the team", "Word deel van het team", "Rejoins l'équipe"), t("Open functions and crew", "Open functies en medewerkers", "Postes ouverts et bénévoles"), Icons.Rounded.VolunteerActivism, Green, t("recruitment-en", "recruitment")),
        Topic(t("Elections", "Verkiezingen", "Élections"), t("How the next team is chosen", "Hoe het volgende team gekozen wordt", "Comment la prochaine équipe est choisie"), Icons.Rounded.HowToVote, Red, t("elections", "verkiezingen")),
        Topic(t("Questions", "Vragen", "Questions"), t("Answers you can search", "Antwoorden die je kunt doorzoeken", "Des réponses à parcourir"), Icons.AutoMirrored.Rounded.HelpOutline, Purple, t("faq-en", "faq")),
    ),
)

/** Every tile, for the search. */
fun associationPages(open: (String) -> Unit, openUrl: (String) -> Unit) = sections.flatMap { it.second }.map { topic ->
    Findable(topic.title, topic.text) { if (topic.page != null) open(topic.page) else topic.url?.let(openUrl) }
}

/** Not a page of industria.be but the app's own screen, which links to that page. */
const val RECUP = "@recup"
const val MAGAZINE = "@magazine"
const val SONGS = "@songs"
const val SHIFTS = "@shifts"
const val REWARDS = "@rewards"
const val ADMIN = "@admin"

/** Before the title of a song. */
const val SONG = "@song "

/** Before the address of a photo album. */
const val ALBUM = "@album "

/** Before the address and title of an issue. */
private const val ISSUE = "@issue "

/** [path] holds the open pages of industria.be, the last one on top. */
@Composable
fun AssociationScreen(
    state: AppState,
    actions: UiActions,
    pages: suspend (String) -> IndustriaPage,
    crew: CrewSource,
    path: List<String>,
    onPath: (List<String>) -> Unit,
    onEvent: (Int) -> Unit,
    onRun: () -> Unit,
) {
    // Remembered here, so that going back returns to the same place in the list.
    val list = rememberLazyListState()
    val page = path.lastOrNull()
    if (page == null) {
        Overview(state, actions, list, onPage = { onPath(listOf(it)) }, onEvent, onRun)
    } else if (page == RECUP) {
        RecupScreen(state, actions, onAbout = { onPath(path + t("recup-en", "recup")) }, onBack = { onPath(path.dropLast(1)) }) { RecupList.load(state.now.minusHours(5).toLocalDate()) }
    } else if (page == SHIFTS) {
        OpenShiftsScreen(state, actions, crew) { onPath(path.dropLast(1)) }
    } else if (page == ADMIN) {
        AdminScreen(state, actions, crew) { onPath(path.dropLast(1)) }
    } else if (page == REWARDS) {
        RewardsScreen(state, actions, crew, onShifts = { onPath(path + SHIFTS) }) { onPath(path.dropLast(1)) }
    } else if (page == MAGAZINE) {
        val about = t("t-magazine-en", "t-magazine")
        MagazineScreen(
            actions, load = { pages(about) }, onIssue = { onPath(path + "$ISSUE${it.pdf} ${it.title}") },
            onAbout = { onPath(path + about) }, onBack = { onPath(path.dropLast(1)) },
        )
    } else if (page == SONGS || page.startsWith(SONG)) {
        val context = LocalContext.current
        val back = { onPath(path.dropLast(1)) }
        SongsScreen(
            remember { Songs.shipped(context) }, state.songs, page.takeIf { it != SONGS }?.removePrefix(SONG),
            onOpen = { if (it == null) back() else onPath((if (page == SONGS) path else path.dropLast(1)) + (SONG + it)) }, actions.setSongs, actions.open, back,
        )
    } else if (page.startsWith(ALBUM)) {
        val url = page.removePrefix(ALBUM)
        val album = remember(url) { Album(url) }
        AlbumScreen(album::next, onWebsite = { actions.open(url) }) { onPath(path.dropLast(1)) }
    } else if (page.startsWith(ISSUE)) {
        val (pdf, title) = page.removePrefix(ISSUE).split(" ", limit = 2)
        val cache = LocalContext.current.cacheDir
        ReaderScreen(title, load = { PdfPages(Magazine.file(pdf, cache)) }) { onPath(path.dropLast(1)) }
    } else {
        val topic = sections.flatMap { it.second }.find { it.page == page }
        key(path.size, page) {
            IndustriaPageScreen(
                page, topic?.title ?: page.removeSuffix("-en").replace('-', ' ').replaceFirstChar { it.uppercase() },
                topic?.color ?: NavyBright, state.member, pages,
                onLink = { url ->
                    val next = IndustriaPages.slug(url).takeIf { !url.endsWith(BROWSER) }
                    if (next != null) onPath(path + next) else if (Albums.isAlbum(url)) onPath(path + (ALBUM + url)) else actions.openLink(url.removeSuffix(BROWSER))
                },
                onBack = { onPath(path.dropLast(1)) },
            )
        }
    }
}

@Composable
private fun Overview(state: AppState, actions: UiActions, list: LazyListState, onPage: (String) -> Unit, onEvent: (Int) -> Unit, onRun: () -> Unit) {
    val signUps = state.upcoming.filter { it.id in state.signUps.orEmpty() }
    LazyColumn(Modifier.fillMaxSize(), list, screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle("Industria", t("Student association of Engineering Technology at Campus Groep T", "Studentenvereniging van Industriële Ingenieurswetenschappen op Campus Groep T", "Association étudiante de technologie de l'ingénieur au Campus Groep T"), logo = true) }
        if (state.loggedIn && state.figure != null) item(key = "figure") { FigureCard(state.figure, onRun) }
        state.shifts?.points?.takeIf { state.loggedIn }?.let { item { CrewPoints(it, onPage) } }
        item { AccountCard(state, actions, onPage) }
        if (state.loggedIn && state.admin) item {
            Card({ onPage(ADMIN) }, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                Row(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(t("Admin", "Beheer", "Administration"), style = MaterialTheme.typography.titleMedium)
                        Text(t("Activities, shifts and members", "Activiteiten, shiften en leden", "Activités, shifts et membres"))
                    }
                }
            }
        }
        if (state.loggedIn) {
            item { SectionTitle(t("Your sign-ups", "Jouw inschrijvingen", "Tes inscriptions")) }
            if (signUps.isEmpty()) item { Text(t("You haven't signed up for any upcoming activity. Find one in Events.", "Je bent nog niet ingeschreven voor een komende activiteit. Zoek er een bij Events.", "Tu n'es inscrit à aucune activité à venir. Trouves-en une dans Events.")) }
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
                    Text(t("Industria room, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven", "Industria-lokaal, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven", "Local Industria, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven"))
                    Buttons {
                        OutlinedButton({ actions.email("info@industria.be") }) { Text(t("Email", "E-mail", "E-mail")) }
                        OutlinedButton({ actions.dial("+3216301048") }) { Text(t("Call", "Bellen", "Appeler")) }
                        OutlinedButton({ actions.map("Andreas Vesaliusstraat 13, 3000 Leuven") }) { Text(t("Map", "Kaart", "Carte")) }
                        OutlinedButton({ actions.open("https://instagram.com/industriavzw") }) { Text("Instagram") }
                        OutlinedButton({ actions.open("https://facebook.com/IndustriaLeuven") }) { Text("Facebook") }
                    }
                }
            }
        }
        item {
            EmptyNote(t("Test version. Not an official app of Industria or KU Leuven. Information comes from industria.be, which has the latest details.", "Testversie. Geen officiële app van Industria of KU Leuven. De informatie komt van industria.be, waar je de laatste details vindt.", "Version de test. Ce n'est pas une appli officielle d'Industria ou de KU Leuven. Les informations viennent d'industria.be, où tu trouveras les derniers détails."))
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

/** What the student earned with shifts for Industria. */
@Composable
private fun CrewPoints(points: Int, onPage: (String) -> Unit) =
    Card(colors = CardDefaults.cardColors(LogoRed, Color.White)) {
        Box {
            // A large star that runs off the card.
            Icon(
                Icons.Rounded.Star, contentDescription = null, Modifier.align(Alignment.TopEnd).size(150.dp).offset(30.dp, (-30).dp),
                tint = Color.White.copy(alpha = 0.18f),
            )
            Column(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(4.dp)) {
                Text(t("Your crew points", "Je crewpunten", "Tes points crew"), style = MaterialTheme.typography.titleMedium)
                Text("$points", fontSize = 64.sp, lineHeight = 68.sp, fontWeight = FontWeight.Black)
                Text(t("Earn more by working a shift, and swap them for rewards.", "Verdien er meer met een shift en ruil ze voor beloningen.", "Gagne-en plus en faisant un shift et échange-les contre des récompenses."))
                Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                    Button({ onPage(REWARDS) }, colors = ButtonDefaults.buttonColors(Color.White, LogoRed)) { Text(t("Rewards", "Beloningen", "Récompenses")) }
                    TextButton({ onPage(SHIFTS) }) { Text(t("Free shifts", "Vrije shiften", "Shifts libres"), color = Color.White) }
                }
            }
        }
    }

@Composable
private fun AccountCard(state: AppState, actions: UiActions, onPage: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(t("Your Industria account", "Je Industria-account", "Ton compte Industria"), style = MaterialTheme.typography.titleMedium)
            if (state.loggedIn) {
                Text(t("You're logged in.", "Je bent ingelogd.", "Tu es connecté."))
                Buttons {
                    OutlinedButton({ actions.open(Links.MY_SHIFTS) }) { Text(t("My shifts", "Mijn shiften", "Mes shifts")) }
                    if (state.shifts?.points == null) {
                        OutlinedButton({ onPage(SHIFTS) }) { Text(t("Free shifts", "Vrije shiften", "Shifts libres")) }
                        OutlinedButton({ onPage(REWARDS) }) { Text(t("Rewards", "Beloningen", "Récompenses")) }
                    }
                    OutlinedButton({ actions.open(Links.ACCOUNT) }) { Text(t("My account", "Mijn account", "Mon compte")) }
                    OutlinedButton(actions.logOut) { Text(t("Log out", "Uitloggen", "Se déconnecter")) }
                }
            } else {
                Text(t("Log in to sign up for activities and see your sign-ups here.", "Log in om je in te schrijven voor activiteiten en je inschrijvingen hier te zien.", "Connecte-toi pour t'inscrire aux activités et voir tes inscriptions ici."))
                Button({ actions.open(Links.ACCOUNT_LOGIN) }, Modifier.fillMaxWidth()) { Text(t("Log in", "Inloggen", "Se connecter")) }
                Buttons { OutlinedButton({ actions.open(Links.ACCOUNT_REGISTER) }) { Text(t("Create account", "Account maken", "Créer un compte")) } }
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
                    if (state.member) t("You're a member", "Je bent lid", "Tu es membre") else t("Membership $year-${year + 1}", "Lidmaatschap $year-${year + 1}", "Affiliation $year-${year + 1}"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (state.member) {
                Text(t("Academic year $year-${year + 1}\n10% off at the Kursusdienst and a discount on activities.", "Academiejaar $year-${year + 1}\n10% korting bij de Kursusdienst en korting op activiteiten.", "Année académique $year-${year + 1}\n10 % de réduction au Kursusdienst et une réduction sur les activités."))
                Buttons {
                    Button({ actions.open(Links.BOOKS) }, colors = ButtonDefaults.buttonColors(LogoRed, Color.White)) {
                        Text(t("Order course books", "Cursussen bestellen", "Commander des syllabus"))
                    }
                    if (!state.memberConfirmed) TextButton({ actions.setMember(false) }) { Text(t("I'm not a member", "Ik ben geen lid", "Je ne suis pas membre"), color = Color.White) }
                }
                Text(
                    if (state.memberConfirmed) t("According to your Industria account.", "Volgens je Industria-account.", "Selon ton compte Industria.")
                    else t("You set this yourself, so it isn't proof of membership.", "Je hebt dit zelf ingesteld, dus het is geen bewijs van lidmaatschap.", "Tu l'as indiqué toi-même, ce n'est donc pas une preuve d'affiliation."),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(t("€13.33 for the whole academic year. You get 10% off at the Kursusdienst and a discount on activities.", "€13,33 voor het hele academiejaar. Je krijgt 10% korting bij de Kursusdienst en korting op activiteiten.", "13,33 € pour toute l'année académique. Tu as 10 % de réduction au Kursusdienst et une réduction sur les activités."))
                Buttons {
                    Button({ actions.setMember(true) }) { Text(t("I'm already a member", "Ik ben al lid", "Je suis déjà membre")) }
                    OutlinedButton({ actions.open(Links.MEMBERSHIP) }) { Text(t("Become a member", "Word lid", "Devenir membre")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
