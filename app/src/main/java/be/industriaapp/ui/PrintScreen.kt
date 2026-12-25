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

// From KU Leuven's "Web printing met PaperCut", August 2026. PrintView.swift has the same text.
private val steps = listOf(
    "Connect to KU Leuven's Wi-Fi, Campusroam or eduroam. Printing only works on their network.",
    "Tap Print a document and log in with your student number.",
    "Tap Submit a Job (Opdracht aanbieden) under Web Print.",
    "Choose KULeuvenBlack or KULeuvenColor, single or double-sided, and the number of copies.",
    "Upload your file from this phone and wait until the job is held in the queue.",
    "Go to a Ricoh printer with a Print Anywhere sticker and hold your student card to it.",
)

@Composable
fun PrintScreen(actions: UiActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle("Print", "Send a document to a KU Leuven printer") }
        item {
            Button({ actions.open(Links.PRINT) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Print, contentDescription = null, Modifier.padding(end = 8.dp))
                Text("Print a document")
            }
        }
        item { SectionTitle("How it works") }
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
        item { SectionTitle("Good to know") }
        item {
            InfoCard {
                Text("Files", style = MaterialTheme.typography.titleMedium)
                Text("PDF, Word and RTF work. Photos, Excel and PowerPoint don't, so save those as a PDF first.")
                Text("Price", style = MaterialTheme.typography.titleMedium)
                Text("KULeuvenBlack costs €0.05 per page. The printer shows the price of colour pages before you print.")
                Text("Credit", style = MaterialTheme.typography.titleMedium)
                Text("Check your balance under Summary, and add €2, €5, €10 or €25 under Print Credit Top-Up. Both are in the menu after you log in.")
            }
        }
        item { OutlinedButton({ actions.open(Links.PRINT_HELP) }) { Text("KU Leuven's printing help") } }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) =
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp)) { content() }
    }
