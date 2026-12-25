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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import be.industriaapp.PlanWidget
import be.industriaapp.RecupWidget
import be.industriaapp.ShortcutsWidget
import be.industriaapp.data.HomeSection
import be.industriaapp.data.PlanKind
import be.industriaapp.t

val HomeSection.label
    get() = when (this) {
        HomeSection.ACTIVITIES -> t("Activities", "Activiteiten", "Activités")
        HomeSection.SHORTCUTS -> t("Shortcuts", "Snelkoppelingen", "Raccourcis")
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
)

private fun reminderName(kind: PlanKind) = when (kind) {
    PlanKind.CLASS -> t("Classes", "Lessen", "Cours")
    PlanKind.SHIFT -> t("Your shifts", "Jouw shiften", "Tes shifts")
    PlanKind.DEADLINE -> t("Toledo deadlines", "Toledo-deadlines", "Échéances Toledo")
    PlanKind.ACTIVITY -> t("Saved and signed-up activities", "Bewaarde activiteiten en inschrijvingen", "Activités enregistrées et inscriptions")
    PlanKind.PERSONAL -> t("Your own items", "Je eigen items", "Tes propres éléments")
}

private fun before(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes < 1440 -> t("${minutes / 60} h", "${minutes / 60} u", "${minutes / 60} h")
    minutes == 1440 -> t("1 day", "1 dag", "1 jour")
    else -> t("${minutes / 1440} days", "${minutes / 1440} dagen", "${minutes / 1440} jours")
}

@Composable
fun SettingsScreen(state: AppState, actions: UiActions, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val settings = state.settings
    val context = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refused = !it }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
                ScreenTitle(t("Settings", "Instellingen", "Réglages"))
            }
        }
        item { SectionTitle(t("Language", "Taal", "Langue")) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to t("Phone", "Telefoon", "Téléphone"), "en" to "English", "nl" to "Nederlands", "fr" to "Français").forEach { (code, name) ->
                    FilterChip(settings.language == code, { actions.changeSettings(settings.copy(language = code)) }, { Text(name) })
                }
            }
        }
        item { Text(t("Phone uses your phone's language, or English when the app doesn't have it.", "Telefoon gebruikt de taal van je telefoon, of Engels als de app die niet heeft.", "Téléphone utilise la langue de ton téléphone, ou l'anglais si l'appli ne l'a pas.")) }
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
                                if (on && Build.VERSION.SDK_INT >= 33 &&
                                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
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
    }
}

private fun widgets() = listOf(
    t("Your agenda", "Je agenda", "Ton agenda") to PlanWidget::class.java,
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
