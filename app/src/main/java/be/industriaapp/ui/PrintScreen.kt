package be.industriaapp.ui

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
import be.industriaapp.t

// From KU Leuven's "Web printing met PaperCut", August 2026. PrintView.swift has the same text.
private val steps get() = listOf(
    t("Connect to KU Leuven's Wi-Fi, Campusroam or eduroam. Printing only works on their network.", "Verbind met de wifi van KU Leuven, Campusroam of eduroam. Printen werkt alleen op hun netwerk."),
    t("Tap Print a document and log in with your student number.", "Tik op Document printen en log in met je studentennummer."),
    t("Tap Submit a Job (Opdracht aanbieden) under Web Print.", "Tik onder Web Print op Opdracht aanbieden (Submit a Job)."),
    t("Choose KULeuvenBlack or KULeuvenColor, single or double-sided, and the number of copies.", "Kies KULeuvenBlack of KULeuvenColor, enkel- of dubbelzijdig, en het aantal kopieën."),
    t("Upload your file from this phone and wait until the job is held in the queue.", "Laad je bestand op van deze telefoon en wacht tot de opdracht in de wachtrij staat."),
    t("Go to a Ricoh printer with a Print Anywhere sticker and hold your student card to it.", "Ga naar een Ricoh-printer met een sticker Print Anywhere en hou je studentenkaart ertegen."),
)

@Composable
fun PrintScreen(actions: UiActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle(t("Print", "Printen"), t("Send a document to a KU Leuven printer", "Stuur een document naar een printer van KU Leuven")) }
        item {
            Button({ actions.open(Links.PRINT) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Print, contentDescription = null, Modifier.padding(end = 8.dp))
                Text(t("Print a document", "Document printen"))
            }
        }
        item { SectionTitle(t("How it works", "Hoe het werkt")) }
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
        item { SectionTitle(t("Good to know", "Goed om te weten")) }
        item {
            InfoCard {
                Text(t("Files", "Bestanden"), style = MaterialTheme.typography.titleMedium)
                Text(t("PDF, Word and RTF work. Photos, Excel and PowerPoint don't, so save those as a PDF first.", "PDF, Word en RTF werken. Foto's, Excel en PowerPoint niet, dus sla die eerst op als PDF."))
                Text(t("Price", "Prijs"), style = MaterialTheme.typography.titleMedium)
                Text(t("KULeuvenBlack costs €0.05 per page. The printer shows the price of colour pages before you print.", "KULeuvenBlack kost €0,05 per pagina. De printer toont de prijs van kleurenpagina's voor je print."))
                Text(t("Credit", "Krediet"), style = MaterialTheme.typography.titleMedium)
                Text(t("Check your balance under Summary, and add €2, €5, €10 or €25 under Print Credit Top-Up. Both are in the menu after you log in.", "Bekijk je saldo bij Overzicht en voeg €2, €5, €10 of €25 toe bij Print Credit Top-Up. Beide staan in het menu nadat je bent ingelogd."))
            }
        }
        item { OutlinedButton({ actions.open(Links.PRINT_HELP) }) { Text(t("KU Leuven's printing help", "Printhulp van KU Leuven")) } }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) =
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp)) { content() }
    }
