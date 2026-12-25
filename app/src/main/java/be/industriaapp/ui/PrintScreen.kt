package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.t

// From KU Leuven's "Web printing met PaperCut", August 2026. PrintView.swift has the same text.
private val steps get() = listOf(
    t("Connect to KU Leuven's Wi-Fi, Campusroam or eduroam. Printing only works on their network.", "Verbind met de wifi van KU Leuven, Campusroam of eduroam. Printen werkt alleen op hun netwerk.", "Connecte-toi au Wi-Fi de KU Leuven, Campusroam ou eduroam. L'impression ne marche que sur leur réseau."),
    t("Tap Print a document and log in with your student number.", "Tik op Document printen en log in met je studentennummer.", "Touche Imprimer un document et connecte-toi avec ton numéro d'étudiant."),
    t("Tap Submit a Job (Opdracht aanbieden) under Web Print.", "Tik onder Web Print op Opdracht aanbieden (Submit a Job).", "Touche Submit a Job (Opdracht aanbieden) sous Web Print."),
    t("Choose KULeuvenBlack or KULeuvenColor, single or double-sided, and the number of copies.", "Kies KULeuvenBlack of KULeuvenColor, enkel- of dubbelzijdig, en het aantal kopieën.", "Choisis KULeuvenBlack ou KULeuvenColor, recto ou recto verso, et le nombre de copies."),
    t("Upload your file from this phone and wait until the job is held in the queue.", "Laad je bestand op van deze telefoon en wacht tot de opdracht in de wachtrij staat.", "Envoie ton fichier depuis ce téléphone et attends que l'impression soit en file d'attente."),
    t("Go to a Ricoh printer with a Print Anywhere sticker and hold your student card to it.", "Ga naar een Ricoh-printer met een sticker Print Anywhere en hou je studentenkaart ertegen.", "Va à une imprimante Ricoh avec un autocollant Print Anywhere et présente ta carte d'étudiant."),
)

@Composable
fun PrintScreen(state: AppState, actions: UiActions, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Print", "Printen", "Imprimer"), null, onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text(t("Send a document to a KU Leuven printer", "Stuur een document naar een printer van KU Leuven", "Envoie un document à une imprimante de KU Leuven")) }
            item {
                Button({ actions.open(Links.PRINT) }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Print, contentDescription = null, Modifier.padding(end = 8.dp))
                    Text(t("Print a document", "Document printen", "Imprimer un document"))
                }
            }
            item {
                InfoCard {
                    val credit = state.printCredit
                    Text(t("Print credit", "Printkrediet", "Crédit d'impression"), style = MaterialTheme.typography.titleMedium)
                    if (credit == null) {
                        Text(t("Your credit shows up here once you've logged in through Print a document.", "Je krediet verschijnt hier zodra je bent ingelogd via Document printen.", "Ton crédit apparaît ici une fois que tu t'es connecté via Imprimer un document."))
                    } else {
                        Text(credit.amount, style = MaterialTheme.typography.headlineMedium)
                        val day = credit.at.toLocalDate().relative(state.today)
                        Text(t("Last checked: $day, ${credit.at.clock()}", "Laatst bekeken: $day, ${credit.at.clock()}", "Dernière vérification : $day, ${credit.at.clock()}"))
                        Text(t("To update it, tap Print a document on KU Leuven's Wi-Fi.", "Tik op Document printen op de wifi van KU Leuven om het bij te werken.", "Pour l'actualiser, touche Imprimer un document sur le Wi-Fi de KU Leuven."))
                    }
                }
            }
            item { SectionTitle(t("How it works", "Hoe het werkt", "Comment ça marche")) }
            item {
                InfoCard {
                    steps.forEachIndexed { i, step ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(Modifier.size(28.dp), CircleShape, LogoRed, Color.White) {
                                Text("${i + 1}", Modifier.padding(top = 3.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(step, Modifier.weight(1f).align(Alignment.CenterVertically))
                        }
                    }
                }
            }
            item { SectionTitle(t("Good to know", "Goed om te weten", "Bon à savoir")) }
            item {
                InfoCard {
                    Text(t("Files", "Bestanden", "Fichiers"), style = MaterialTheme.typography.titleMedium)
                    Text(t("PDF, Word and RTF work. Photos, Excel and PowerPoint don't, so save those as a PDF first.", "PDF, Word en RTF werken. Foto's, Excel en PowerPoint niet, dus sla die eerst op als PDF.", "PDF, Word et RTF fonctionnent. Pas les photos, Excel ni PowerPoint : enregistre-les d'abord en PDF."))
                    Text(t("Price", "Prijs", "Prix"), style = MaterialTheme.typography.titleMedium)
                    Text(t("KULeuvenBlack costs €0.05 per page. The printer shows the price of colour pages before you print.", "KULeuvenBlack kost €0,05 per pagina. De printer toont de prijs van kleurenpagina's voor je print.", "KULeuvenBlack coûte 0,05 € par page. L'imprimante affiche le prix des pages en couleur avant d'imprimer."))
                    Text(t("Credit", "Krediet", "Crédit"), style = MaterialTheme.typography.titleMedium)
                    Text(t("Check your balance under Summary, and add €2, €5, €10 or €25 under Print Credit Top-Up. Both are in the menu after you log in.", "Bekijk je saldo bij Overzicht en voeg €2, €5, €10 of €25 toe bij Print Credit Top-Up. Beide staan in het menu nadat je bent ingelogd.", "Vérifie ton solde sous Summary et ajoute 2, 5, 10 ou 25 € sous Print Credit Top-Up. Les deux sont dans le menu une fois connecté."))
                }
            }
            item { OutlinedButton({ actions.open(Links.PRINT_HELP) }) { Text(t("KU Leuven's printing help", "Printhulp van KU Leuven", "Aide à l'impression de KU Leuven")) } }
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) =
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp)) { content() }
    }
