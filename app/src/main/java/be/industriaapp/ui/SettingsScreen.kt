package be.industriaapp.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import be.industriaapp.ActivityWidget
import be.industriaapp.AlmaWidget
import be.industriaapp.AppState
import be.industriaapp.LibraryWidget
import be.industriaapp.MagazineWidget
import be.industriaapp.DeadlinesWidget
import be.industriaapp.PlanWidget
import be.industriaapp.RecupWidget
import be.industriaapp.ShortcutsWidget
import be.industriaapp.data.AppUpdate
import be.industriaapp.data.HomeSection
import be.industriaapp.data.PhoneCalendar
import be.industriaapp.data.PhoneCalendars
import be.industriaapp.data.PlanKind
import be.industriaapp.data.Settings
import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val HomeSection.label
    get() = when (this) {
        HomeSection.ACTIVITIES -> t("Activities", "Activiteiten", "Activités")
        HomeSection.SHORTCUTS -> t("Shortcuts", "Snelkoppelingen", "Raccourcis")
        HomeSection.EXAMS -> t("Exams", "Examens", "Examens")
        HomeSection.TODAY -> t("Today", "Vandaag", "Aujourd'hui")
        HomeSection.MAGAZINE -> "T-magazine"
        HomeSection.RECUP -> "Recup"
        HomeSection.ALMA -> t("Favourite dishes at Alma", "Favoriete gerechten bij Alma", "Plats favoris chez Alma")
        HomeSection.PHOTOS -> t("Photos", "Foto's", "Photos")
        HomeSection.LIBRARY -> t("Favourite library", "Favoriete bibliotheek", "Bibliothèque favorite")
    }

/** The kinds that can have reminders, with the times to choose from in minutes. */
private val reminderChoices = listOf(
    PlanKind.CLASS to listOf(10, 15, 30, 60),
    PlanKind.SHIFT to listOf(15, 30, 60, 120),
    PlanKind.DEADLINE to listOf(60, 180, 1440, 2880),
    PlanKind.ACTIVITY to listOf(30, 60, 120, 1440),
    PlanKind.PERSONAL to listOf(10, 15, 30, 60),
    PlanKind.EXAM to listOf(60, 120, 1440, 2880),
)

private fun reminderName(kind: PlanKind) = when (kind) {
    PlanKind.CLASS -> t("Classes", "Lessen", "Cours")
    PlanKind.SHIFT -> t("Your shifts", "Jouw shiften", "Tes shifts")
    PlanKind.DEADLINE -> t("Toledo deadlines", "Toledo-deadlines", "Échéances Toledo")
    PlanKind.ACTIVITY -> t("Saved and signed-up activities", "Bewaarde activiteiten en inschrijvingen", "Activités enregistrées et inscriptions")
    PlanKind.PERSONAL -> t("Your own items", "Je eigen items", "Tes propres éléments")
    PlanKind.EXAM -> t("Exams", "Examens", "Examens")
}

private fun before(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes < 1440 -> t("${minutes / 60} h", "${minutes / 60} u", "${minutes / 60} h")
    minutes == 1440 -> t("1 day", "1 dag", "1 jour")
    else -> t("${minutes / 1440} days", "${minutes / 1440} dagen", "${minutes / 1440} jours")
}

/** The languages to choose from, by code. Null follows the phone. */
fun languages() = listOf(null to t("Phone", "Telefoon", "Téléphone"), "en" to "English", "nl" to "Nederlands", "fr" to "Français")

/** With [agendaOnly], just the settings that the agenda uses. */
@Composable
fun SettingsScreen(state: AppState, actions: UiActions, agendaOnly: Boolean = false, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val settings = state.settings
    val context = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refused = !it }
    fun askToNotify() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
                ScreenTitle(if (agendaOnly) t("Agenda settings", "Instellingen agenda", "Réglages de l'agenda") else t("Settings", "Instellingen", "Réglages"))
            }
        }
        if (!agendaOnly) {
            item { SectionTitle(t("Language", "Taal", "Langue")) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages().forEach { (code, name) ->
                        FilterChip(settings.language == code, { actions.changeSettings(settings.copy(language = code)) }, { Text(name) })
                    }
                }
            }
            item { Text(t("Phone uses your phone's language, or English when the app doesn't have it.", "Telefoon gebruikt de taal van je telefoon, of Engels als de app die niet heeft.", "Téléphone utilise la langue de ton téléphone, ou l'anglais si l'appli ne l'a pas.")) }
            item { OutlinedButton({ actions.changeSettings(settings.copy(toured = false)) }) { Text(t("Show the walkthrough again", "Rondleiding opnieuw tonen", "Revoir la visite guidée")) } }
        }
        item { SectionTitle(t("Reminders", "Herinneringen", "Rappels")) }
        item { Text(t("A notification before something starts.", "Een melding voor iets begint.", "Une notification avant que quelque chose commence.")) }
        if (refused) item {
            Text(
                t(
                    "Notifications are blocked. Allow them for Industria in your phone's settings.",
                    "Meldingen zijn geblokkeerd. Sta ze voor Industria toe in de instellingen van je telefoon.",
                    "Les notifications sont bloquées. Autorise-les pour Industria dans les réglages de ton téléphone.",
                ),
                color = MaterialTheme.colorScheme.error,
            )
        }
        item {
            SettingsCard {
                reminderChoices.forEach { (kind, choices) ->
                    val chosen = settings.reminders[kind]
                    val name = reminderName(kind)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        Switch(
                            chosen != null,
                            { on ->
                                if (on) askToNotify()
                                val reminders = if (on) settings.reminders + (kind to choices[1]) else settings.reminders - kind
                                actions.changeSettings(settings.copy(reminders = reminders))
                            },
                            Modifier.semantics { contentDescription = name },
                        )
                    }
                    if (chosen != null) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                            choices.forEach {
                                FilterChip(chosen == it, { actions.changeSettings(settings.copy(reminders = settings.reminders + (kind to it))) }, { Text(before(it)) })
                            }
                        }
                    }
                }
            }
        }
        if (!agendaOnly) {
            item { SectionTitle(t("New on Toledo", "Nieuw op Toledo", "Nouveau sur Toledo")) }
            item {
                val name = t("Notifications for new updates", "Meldingen voor nieuwe updates", "Notifications des nouveautés")
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        Switch(settings.toledoNews, { on -> if (on) askToNotify(); actions.changeSettings(settings.copy(toledoNews = on)) }, Modifier.semantics { contentDescription = name })
                    }
                    Text(
                        t(
                            "For new files, grades, tests and messages. The app looks about once an hour, so a notification can come late. When KU Leuven logs you out, you get one asking you to log in again.",
                            "Voor nieuwe bestanden, punten, tests en berichten. De app kijkt ongeveer elk uur, dus een melding kan wat later komen. Als KU Leuven je uitlogt, vraagt een melding je om opnieuw in te loggen.",
                            "Pour les nouveaux fichiers, notes, tests et messages. L'appli regarde environ une fois par heure, donc une notification peut arriver en retard. Si KU Leuven te déconnecte, une notification te demande de te reconnecter.",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (!agendaOnly) {
            item { SectionTitle(t("Toledo without internet", "Toledo zonder internet", "Toledo sans internet")) }
            item { SpaceCard(settings, actions) }
        }
        item { SectionTitle(t("Your phone's calendar", "Je telefoonagenda", "L'agenda de ton téléphone")) }
        item { PhoneCalendarCard(settings, actions) }
        if (agendaOnly) return@LazyColumn
        item { SectionTitle(t("Your Home screen", "Jouw startscherm", "Ton écran d'accueil")) }
        item {
            SettingsCard {
                settings.home.forEachIndexed { i, section ->
                    val name = section.label
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        IconButton({ actions.changeSettings(settings.move(section, -1)) }, enabled = i > 0) {
                            Icon(Icons.Rounded.KeyboardArrowUp, t("Move $name up", "$name omhoog", "Monter $name"))
                        }
                        IconButton({ actions.changeSettings(settings.move(section, 1)) }, enabled = i < settings.home.lastIndex) {
                            Icon(Icons.Rounded.KeyboardArrowDown, t("Move $name down", "$name omlaag", "Descendre $name"))
                        }
                        Switch(
                            section !in settings.hidden,
                            { on -> actions.changeSettings(settings.copy(hidden = if (on) settings.hidden - section else settings.hidden + section)) },
                            Modifier.semantics { contentDescription = name },
                        )
                    }
                }
            }
        }
        item { SectionTitle("Widgets") }
        item {
            Text(
                t(
                    "Put these on your phone's home screen. You can also hold an empty spot there, tap Widgets and choose Industria.",
                    "Zet deze op het startscherm van je telefoon. Je kunt daar ook een lege plek ingedrukt houden, op Widgets tikken en Industria kiezen.",
                    "Mets-les sur l'écran d'accueil de ton téléphone. Tu peux aussi y maintenir un endroit vide, toucher Widgets et choisir Industria.",
                ),
            )
        }
        item {
            val manager = AppWidgetManager.getInstance(context)
            SettingsCard {
                widgets().forEach { (name, provider) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        if (manager.isRequestPinAppWidgetSupported) {
                            TextButton(
                                { manager.requestPinAppWidget(ComponentName(context, provider), null, null) },
                                Modifier.semantics { contentDescription = t("Add widget $name", "Widget $name toevoegen", "Ajouter le widget $name") },
                            ) { Text(t("Add", "Toevoegen", "Ajouter")) }
                        }
                    }
                }
            }
        }
        item { SectionTitle(t("Your data", "Je gegevens", "Tes données")) }
        item { DataCard(actions) }
        item {
            val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
            Text(t("You have version $version.", "Je hebt versie $version.", "Tu as la version $version."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.update?.let { update ->
                OutlinedButton({ actions.openLink(AppUpdate.DOWNLOAD) }) { Text(t("Download version ${update.version}", "Versie ${update.version} downloaden", "Télécharger la version ${update.version}")) }
            }
        }
    }
}

/** Saving all courses, and how much space that may take. */
@Composable
private fun SpaceCard(settings: Settings, actions: UiActions) {
    var used by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(settings.toledoSpace, settings.toledoSaveVideos) { used = actions.usedSpace() }
    @Composable
    fun choice(name: String, on: Boolean, enabled: Boolean = true, change: (Boolean) -> Settings) = Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f))
        Switch(on, { actions.changeSettings(change(it)) }, Modifier.semantics { contentDescription = name }, enabled = enabled)
    }
    SettingsCard {
        choice(t("Save all my courses", "Al mijn vakken bewaren", "Enregistrer tous mes cours"), settings.toledoSave) { settings.copy(toledoSave = it) }
        choice(t("Also on mobile data", "Ook met mobiele data", "Aussi avec les données mobiles"), settings.toledoSaveMobile, settings.toledoSave) { settings.copy(toledoSaveMobile = it) }
        choice(t("Save videos too", "Ook video's bewaren", "Enregistrer aussi les vidéos"), settings.toledoSaveVideos) { settings.copy(toledoSaveVideos = it) }
        Text(
            t(
                "The app saves the files of your courses once a day. Videos can take many GB, so they only download by themselves on Wi-Fi. While Toledo is down, you save a course yourself from the Toledo archive.",
                "De app bewaart een keer per dag de bestanden van je vakken. Video's kunnen veel GB innemen, dus die downloaden alleen vanzelf met wifi. Als Toledo plat ligt, bewaar je zelf een vak uit het Toledo-archief.",
                "L'appli enregistre une fois par jour les fichiers de tes cours. Les vidéos peuvent prendre beaucoup de Go, donc elles ne se téléchargent seules qu'en Wi-Fi. Quand Toledo est en panne, tu enregistres toi-même un cours depuis les archives de Toledo.",
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        Text(t("Space for Toledo files", "Ruimte voor Toledo-bestanden", "Espace pour les fichiers Toledo"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (size in listOf(2, 5, 10, 25, 50, 0)) {
                FilterChip(settings.toledoSpace == size, { actions.changeSettings(settings.copy(toledoSpace = size)) }, { Text(if (size == 0) t("No limit", "Geen limiet", "Sans limite") else "$size GB") })
            }
        }
        used?.let {
            val amount = android.text.format.Formatter.formatShortFileSize(LocalContext.current, it)
            Text(t("Now in use: $amount", "Nu in gebruik: $amount", "Utilisé : $amount"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DataCard(actions: UiActions) {
    var asking by remember { mutableStateOf(false) }
    SettingsCard {
        Text(t(
            "Logging out of Toledo doesn't remove your timetable, exams, print credit and own notes from this phone. This button does.",
            "Als je uitlogt bij Toledo, blijven je lessenrooster, examens, printkrediet en eigen notities op deze telefoon staan. Met deze knop wis je alles.",
            "Quand tu te déconnectes de Toledo, ton horaire, tes examens, ton crédit d'impression et tes notes de cours restent sur ce téléphone. Ce bouton efface tout.",
        ))
        OutlinedButton({ asking = true }) { Text(t("Erase all my data", "Wis al mijn gegevens", "Effacer toutes mes données"), color = MaterialTheme.colorScheme.error) }
        TextButton({ actions.openLink(AppUpdate.PRIVACY) }) { Text(t("How the app handles your data", "Hoe de app met je gegevens omgaat", "Comment l'appli traite tes données")) }
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(t("Erase everything?", "Alles wissen?", "Tout effacer ?")) },
        text = {
            Text(t(
                "This removes your logins, timetable, exams, own agenda items, notes, songs, scores and settings from this phone. You can't undo it. The app then closes. Nothing changes in Toledo or your Industria account.",
                "Dit verwijdert je logins, lessenrooster, examens, eigen agenda-items, notities, liederen, scores en instellingen van deze telefoon. Je kunt het niet ongedaan maken. De app sluit daarna. In Toledo en je Industria-account verandert er niets.",
                "Cela supprime tes connexions, ton horaire, tes examens, tes propres éléments, tes notes de cours, tes chansons, scores et réglages de ce téléphone. C'est irréversible. L'appli se ferme ensuite. Rien ne change dans Toledo ni dans ton compte Industria.",
            ))
        },
        confirmButton = {
            TextButton({ asking = false; actions.eraseEverything() }) { Text(t("Erase", "Wissen", "Effacer"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton({ asking = false }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    )
}

/** Lets the student choose which calendars on the phone the agenda also shows. */
@Composable
private fun PhoneCalendarCard(settings: Settings, actions: UiActions) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(PhoneCalendars.allowed(context)) }
    var refused by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; refused = !it }
    val calendars by produceState(emptyList<PhoneCalendar>(), allowed) {
        value = withContext(Dispatchers.IO) { runCatching { PhoneCalendars.list(context) }.getOrDefault(emptyList()) }
    }
    SettingsCard {
        Text(t(
            "Shows appointments from other calendars, such as Google Calendar, between your classes. They stay on your phone.",
            "Toont afspraken uit andere agenda's, zoals Google Agenda, tussen je lessen. Ze blijven op je telefoon.",
            "Montre les rendez-vous d'autres agendas, comme Google Agenda, entre tes cours. Ils restent sur ton téléphone.",
        ))
        if (!allowed) {
            Button({ permission.launch(PhoneCalendars.PERMISSION) }) { Text(t("Choose calendars", "Agenda's kiezen", "Choisir des agendas")) }
            if (refused) Text(
                t("Allow the calendar for Industria in your phone's settings.", "Sta de agenda voor Industria toe in de instellingen van je telefoon.", "Autorise l'agenda pour Industria dans les réglages de ton téléphone."),
                color = MaterialTheme.colorScheme.error,
            )
        } else if (calendars.isEmpty()) {
            Text(t("There are no calendars on this phone.", "Er staan geen agenda's op deze telefoon.", "Il n'y a pas d'agenda sur ce téléphone."))
        }
        calendars.forEach { calendar ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(calendar.name)
                    if (calendar.account != calendar.name) Text(calendar.account, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    calendar.id in settings.phoneCalendars,
                    { on -> actions.changeSettings(settings.copy(phoneCalendars = if (on) settings.phoneCalendars + calendar.id else settings.phoneCalendars - calendar.id)) },
                    Modifier.semantics { contentDescription = calendar.name },
                )
            }
        }
    }
}

private fun widgets() = listOf(
    t("Your agenda", "Je agenda", "Ton agenda") to PlanWidget::class.java,
    t("Deadlines", "Deadlines", "Échéances") to DeadlinesWidget::class.java,
    t("Alma menu", "Menu van Alma", "Menu d'Alma") to AlmaWidget::class.java,
    t("Next activity", "Volgende activiteit", "Prochaine activité") to ActivityWidget::class.java,
    t("Recup parties", "Feestjes in Recup", "Soirées au Recup") to RecupWidget::class.java,
    t("Libraries", "Bibliotheken", "Bibliothèques") to LibraryWidget::class.java,
    "T-magazine" to MagazineWidget::class.java,
    t("Shortcuts", "Snelkoppelingen", "Raccourcis") to ShortcutsWidget::class.java,
)

@Composable
private fun SettingsCard(content: @Composable () -> Unit) =
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp)) { content() }
    }
