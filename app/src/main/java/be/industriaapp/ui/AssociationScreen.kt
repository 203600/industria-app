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

private val sections = listOf(
    "Study" to listOf(
        Topic("Course books", "Prices, pick-up and opening hours", Icons.Rounded.AutoStories, Blue, "industrias-coursebook-service-en"),
        Topic("Second-hand books", "Buy or sell used books", Icons.Rounded.Recycling, Teal, "secondhand-book-sale"),
        Topic("PAL sessions", "Free help with first-year courses", Icons.Rounded.Lightbulb, Red, "peer-assisted-learning"),
        Topic("Education team", "Problems with a course or exam", Icons.Rounded.School, Purple, "education"),
        Topic("Money help", "Allowances for students", Icons.Rounded.Savings, Green, "industria-supports-students-facing-financial-challenges"),
        Topic("Jobs", "Internships and jobs", Icons.Rounded.Work, Navy, url = "https://br.industria.be/en/jobs-internships/"),
    ),
    "Student life" to listOf(
        Topic("Recup", "The student bar", Icons.Rounded.LocalBar, Pink, "recup-en"),
        Topic("Ski trip", "The yearly trip to the snow", Icons.Rounded.DownhillSkiing, Blue, "ski-en"),
        Topic("Sport", "Teams and tournaments", Icons.Rounded.SportsSoccer, Green, "sport-en"),
        Topic("Recreation", "Relaxed activities", Icons.Rounded.TheaterComedy, Purple, "ontspanning-en"),
        Topic("Photos", "Albums and aftermovies", Icons.Rounded.PhotoLibrary, Red, "media-en"),
        Topic("T-magazine", "The student magazine", Icons.AutoMirrored.Rounded.MenuBook, Teal, "t-magazine-en"),
        Topic("First years", "Getting started at Groep T", Icons.Rounded.WavingHand, Navy, "first-year-working"),
        Topic("International", "For international students", Icons.Rounded.Public, Pink, "international-en"),
    ),
    "The team" to listOf(
        Topic("Praesidium", "Who runs Industria", Icons.Rounded.Diversity3, Navy, "praesidium-en"),
        Topic("Join the team", "Open functions and crew", Icons.Rounded.VolunteerActivism, Green, "recruitment-en"),
        Topic("Elections", "How the next team is chosen", Icons.Rounded.HowToVote, Red, "elections"),
        Topic("Questions", "Answers you can search", Icons.AutoMirrored.Rounded.HelpOutline, Purple, "faq-en"),
    ),
)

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
        item { ScreenTitle("Industria", "Student association of Engineering Technology at Campus Groep T", logo = true) }
        item { AccountCard(state, actions) }
        if (state.loggedIn) {
            item { SectionTitle("Your sign-ups") }
            if (signUps.isEmpty()) item { Text("You haven't signed up for any upcoming activity. Find one in Events.") }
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
                    Text("Industria room, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven")
                    Buttons {
                        OutlinedButton({ actions.email("info@industria.be") }) { Text("Email") }
                        OutlinedButton({ actions.dial("+3216301048") }) { Text("Call") }
                        OutlinedButton({ actions.map("Andreas Vesaliusstraat 13, 3000 Leuven") }) { Text("Map") }
                        OutlinedButton({ actions.open("https://instagram.com/industriavzw") }) { Text("Instagram") }
                        OutlinedButton({ actions.open("https://facebook.com/IndustriaLeuven") }) { Text("Facebook") }
                    }
                }
            }
        }
        item {
            EmptyNote("Test version. Not an official app of Industria or KU Leuven. Information comes from industria.be, which has the latest details.")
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
            Text("Your Industria account", style = MaterialTheme.typography.titleMedium)
            if (state.loggedIn) {
                Text(state.shifts?.points?.let { "You're logged in and have $it points." } ?: "You're logged in.")
                Buttons {
                    OutlinedButton({ actions.open(Links.MY_SHIFTS) }) { Text("My shifts") }
                    OutlinedButton({ actions.open(Links.ALL_SHIFTS) }) { Text("Find a shift") }
                    OutlinedButton({ actions.open(Links.MY_REWARDS) }) { Text("My rewards") }
                    OutlinedButton({ actions.open(Links.ACCOUNT) }) { Text("My account") }
                    OutlinedButton(actions.logOut) { Text("Log out") }
                }
            } else {
                Text("Log in to sign up for activities and see your sign-ups here.")
                Button({ actions.open(Links.ACCOUNT_LOGIN) }, Modifier.fillMaxWidth()) { Text("Log in") }
                Buttons { OutlinedButton({ actions.open(Links.ACCOUNT_REGISTER) }) { Text("Create account") } }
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
                    if (state.member) "You're a member" else "Membership $year-${year + 1}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (state.member) {
                Text("Academic year $year-${year + 1}\n10% off at the Kursusdienst and a discount on activities.")
                Buttons {
                    Button({ actions.open(Links.BOOKS) }, colors = ButtonDefaults.buttonColors(LogoRed, Color.White)) {
                        Text("Order course books")
                    }
                    TextButton({ actions.setMember(false) }) { Text("I'm not a member", color = Color.White) }
                }
                Text("You set this yourself, so it isn't proof of membership.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("€13.33 for the whole academic year. You get 10% off at the Kursusdienst and a discount on activities.")
                Buttons {
                    Button({ actions.setMember(true) }) { Text("I'm already a member") }
                    OutlinedButton({ actions.open(Links.MEMBERSHIP) }) { Text("Become a member") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
