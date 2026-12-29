package be.industriaapp.ui

import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HighlightAlt
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import be.industriaapp.data.NoteContent
import be.industriaapp.data.NotePage
import be.industriaapp.data.PAGE_WIDTH
import be.industriaapp.data.Paper
import be.industriaapp.data.Picture
import be.industriaapp.data.Words
import be.industriaapp.t
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/** What is on the pages now, with the earlier versions for undo. */
class NoteState(val start: NoteContent) {
    var content by mutableStateOf(start)
        private set
    private val before = mutableStateListOf<NoteContent>()
    private val after = mutableStateListOf<NoteContent>()
    val canUndo get() = before.isNotEmpty()
    val canRedo get() = after.isNotEmpty()

    fun change(next: NoteContent) {
        if (next === content) return
        before += content
        if (before.size > 200) before.removeAt(0)
        after.clear()
        content = next
    }

    fun undo() {
        after += content
        content = before.removeAt(before.lastIndex)
    }

    fun redo() {
        before += content
        content = after.removeAt(after.lastIndex)
    }
}

enum class NoteTool { PEN, FOUNTAIN, HIGHLIGHTER, ERASER, SELECT, TEXT }

/** The tools as the student last used them. */
class NoteTools(private val prefs: SharedPreferences?) {
    private var chosen by mutableStateOf(NoteTool.entries.getOrElse(prefs?.getInt("tool", 0) ?: 0) { NoteTool.PEN })
    var tool
        get() = chosen
        set(value) {
            chosen = value
            keep("tool", value.ordinal)
        }
    private val numbers = mutableStateMapOf<String, Int>()

    /** Each pen has its own colour and thickness. */
    var color
        get() = number("color $chosen", if (chosen == NoteTool.HIGHLIGHTER) markerColors[0] else penColors[0])
        set(value) {
            keep("color $chosen", value)
            if (value !in quickColors) keep("own $chosen", value)
        }
    /** The colour that the student chose from all colours. */
    val ownColor get() = number("own $chosen", 0)
    var sizeIndex
        get() = number("size $chosen", 1)
        set(value) = keep("size $chosen", value)
    val size get() = (if (chosen == NoteTool.HIGHLIGHTER) markerSizes else if (chosen == NoteTool.TEXT) textSizes else penSizes)[sizeIndex]
    var finger
        get() = number("finger", 0) == 1
        set(value) = keep("finger", if (value) 1 else 0)
    var wholeLines
        get() = number("whole", 1) == 1
        set(value) = keep("whole", if (value) 1 else 0)
    var onlyHighlighter
        get() = number("marker", 0) == 1
        set(value) = keep("marker", if (value) 1 else 0)
    val quickColors get() = if (chosen == NoteTool.HIGHLIGHTER) markerColors else penColors

    private fun number(name: String, default: Int) = numbers[name] ?: prefs?.getInt(name, default) ?: default
    private fun keep(name: String, value: Int) {
        numbers[name] = value
        prefs?.edit()?.putInt(name, value)?.apply()
    }
}

private val penColors = listOf(0xFF111111, 0xFF1D4ED8, 0xFFE11D2E, 0xFF15803D, 0xFF7C3AED).map { it.toInt() }
private val markerColors = listOf(0xFFFFE94A, 0xFF9BF29B, 0xFFFFA8D5, 0xFF9FDCFF, 0xFFD5B8FF).map { it.toInt() }
private val penSizes = listOf(1f, 1.8f, 3f, 5f, 9f)
private val markerSizes = listOf(10f, 16f, 24f, 34f, 48f)
private val textSizes = listOf(16f, 22f, 30f, 42f, 60f)

private fun colorName(index: Int, marker: Boolean) = when (index) {
    0 -> if (marker) t("Yellow", "Geel", "Jaune") else t("Black", "Zwart", "Noir")
    1 -> if (marker) t("Green", "Groen", "Vert") else t("Blue", "Blauw", "Bleu")
    2 -> if (marker) t("Pink", "Roze", "Rose") else t("Red", "Rood", "Rouge")
    3 -> if (marker) t("Light blue", "Lichtblauw", "Bleu clair") else t("Green", "Groen", "Vert")
    else -> if (marker) t("Lilac", "Lila", "Lilas") else t("Purple", "Paars", "Violet")
}

private val Paper.label
    get() = when (this) {
        Paper.LINED -> t("Lined", "Gelijnd", "Ligné")
        Paper.SQUARED -> t("Squared", "Geruit", "Quadrillé")
        Paper.DOTTED -> t("Dotted", "Met puntjes", "Pointillé")
        Paper.PLAIN -> t("Plain", "Blanco", "Uni")
    }

/** Pages to write on. The pen writes and the fingers scroll and zoom, so a hand on the screen does no harm. */
@Composable
fun NoteScreen(
    title: String, state: NoteState, tools: NoteTools, art: NoteArt, onBack: () -> Unit, onShare: () -> Unit, onSamsungNotes: (() -> Unit)?,
    onPicture: () -> Unit, picture: (String) -> Bitmap?, added: Picture? = null, onAdded: () -> Unit = {},
    onNewer: (() -> Unit)? = null, button: () -> Boolean = { false }, onRename: (String) -> Unit = {}, view: NoteView = remember { NoteView() },
) {
    val scope = rememberCoroutineScope()
    val writer = remember(view, state, tools) { NoteWriter(view, state, tools, scope) }
    BackHandler { if (writer.selection != null) writer.unselect() else onBack() }
    val content = state.content
    var allColors by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(false) }
    LaunchedEffect(content.pages) { view.show(content.pages) }
    LaunchedEffect(added) {
        if (added != null) {
            writer.add(added)
            onAdded()
        }
    }
    // Undo can take away what was selected.
    LaunchedEffect(content) { writer.selection?.let { selected -> if (selected.marks.any { mark -> content.marks[selected.page].orEmpty().none { it === mark } }) writer.unselect() } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val current by remember(view) { derivedStateOf { view.current } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
            Text(title, Modifier.weight(1f).clickable(onClickLabel = t("Rename", "Naam wijzigen", "Renommer")) { renaming = true }.padding(vertical = 8.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton({ overview = true }) { Text("${current + 1} / ${content.pages.size}") }
            IconButton(state::undo, enabled = state.canUndo) { Icon(Icons.AutoMirrored.Rounded.Undo, t("Undo", "Ongedaan maken", "Annuler")) }
            IconButton(state::redo, enabled = state.canRedo) { Icon(Icons.AutoMirrored.Rounded.Redo, t("Redo", "Opnieuw", "Rétablir")) }
            PageMenu(state, view)
            Box {
                var open by remember { mutableStateOf(false) }
                IconButton({ if (onSamsungNotes == null) onShare() else open = true }) { Icon(Icons.Rounded.Share, t("Share", "Delen", "Partager")) }
                DropdownMenu(open, { open = false }) {
                    if (onSamsungNotes != null) DropdownMenuItem({ Text(t("Send to Samsung Notes", "Naar Samsung Notes sturen", "Envoyer à Samsung Notes")) }, { open = false; onSamsungNotes() })
                    DropdownMenuItem({ Text(t("Share as PDF", "Delen als PDF", "Partager en PDF")) }, { open = false; onShare() })
                }
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun Tool(tool: NoteTool, icon: ImageVector, label: String) = Toggle(tools.tool == tool, icon, label) {
                writer.unselect()
                tools.tool = tool
            }
            Tool(NoteTool.PEN, Icons.Rounded.Create, t("Pen", "Pen", "Stylo"))
            Tool(NoteTool.FOUNTAIN, Icons.Rounded.HistoryEdu, t("Fountain pen", "Vulpen", "Stylo plume"))
            Tool(NoteTool.HIGHLIGHTER, Icons.Rounded.BorderColor, t("Highlighter", "Markeerstift", "Surligneur"))
            Tool(NoteTool.ERASER, eraserIcon, t("Eraser", "Gom", "Gomme"))
            Tool(NoteTool.SELECT, Icons.Rounded.HighlightAlt, t("Select", "Selecteren", "Sélectionner"))
            Tool(NoteTool.TEXT, Icons.Rounded.TextFields, t("Type text", "Tekst typen", "Taper du texte"))
            IconButton(onPicture) { Icon(Icons.Rounded.AddPhotoAlternate, t("Add a picture", "Foto toevoegen", "Ajouter une image")) }
            Toggle(tools.finger, Icons.Rounded.TouchApp, t("Write with your finger", "Schrijven met je vinger", "Écrire avec le doigt")) { tools.finger = !tools.finger }
            // On a narrow screen, these go below the tools together.
            Row(verticalAlignment = Alignment.CenterVertically) {
                VerticalDivider(Modifier.height(28.dp).padding(horizontal = 8.dp))
                val marker = tools.tool == NoteTool.HIGHLIGHTER
                when (tools.tool) {
                    NoteTool.ERASER -> {
                        Chip(tools.wholeLines, t("Whole lines", "Hele lijnen", "Lignes entières")) { tools.wholeLines = true }
                        Chip(!tools.wholeLines, t("Only what you touch", "Enkel wat je raakt", "Seulement ce que tu touches")) { tools.wholeLines = false }
                        Chip(tools.onlyHighlighter, t("Only highlighter", "Enkel markeerstift", "Surligneur seulement")) { tools.onlyHighlighter = !tools.onlyHighlighter }
                        val page = content.pages.getOrNull(current)
                        TextButton({ page?.let { state.change(content.on(it.id, emptyList())) } }, enabled = page != null && !content.marks[page.id].isNullOrEmpty()) { Text(t("Clear this page", "Pagina leegmaken", "Vider cette page")) }
                    }
                    NoteTool.SELECT -> {
                        if (writer.selection == null) Hint(t("Draw a line around something, or tap it.", "Teken een lijn rond iets, of tik erop.", "Trace une ligne autour de quelque chose, ou touche-le."))
                        else {
                            IconButton(writer::copy) { Icon(Icons.Rounded.ContentCopy, t("Copy", "Kopiëren", "Copier")) }
                            IconButton(writer::delete) { Icon(Icons.Rounded.Delete, t("Delete", "Verwijderen", "Supprimer")) }
                            penColors.forEachIndexed { i, color -> Dot(false, Color(color), 26, colorName(i, false)) { writer.color(color) } }
                            IconButton({ allColors = true }) { Icon(Icons.Rounded.Palette, t("All colours", "Alle kleuren", "Toutes les couleurs")) }
                        }
                        if (writer.copied.isNotEmpty()) IconButton(writer::paste) { Icon(Icons.Rounded.ContentPaste, t("Paste", "Plakken", "Coller")) }
                    }
                    else -> {
                        tools.quickColors.forEachIndexed { i, color -> Dot(tools.color == color, Color(color), 26, colorName(i, marker)) { tools.color = color } }
                        tools.ownColor.takeIf { it != 0 }?.let { own -> Dot(tools.color == own, Color(own), 26, t("Your own colour", "Je eigen kleur", "Ta propre couleur")) { tools.color = own } }
                        IconButton({ allColors = true }) { Icon(Icons.Rounded.Palette, t("All colours", "Alle kleuren", "Toutes les couleurs")) }
                        VerticalDivider(Modifier.height(28.dp).padding(horizontal = 8.dp))
                        repeat(5) { i -> Dot(i == tools.sizeIndex, MaterialTheme.colorScheme.onSurface, 5 + 5 * i, t("Size ${i + 1}", "Dikte ${i + 1}", "Taille ${i + 1}")) { tools.sizeIndex = i } }
                    }
                }
            }
        }
        if (onNewer != null) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t("The file on Toledo has changed. Your notes stay on their page.", "Het bestand op Toledo is veranderd. Je notities blijven op hun pagina staan.", "Le fichier sur Toledo a changé. Tes notes restent sur leur page."), Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
            TextButton(onNewer) { Text(t("Use the new file", "Nieuw bestand gebruiken", "Utiliser le nouveau fichier")) }
        }
        NotePages(content, view, writer, tools, art, scope, button, picture, Modifier.weight(1f))
        if (!state.canUndo && content.marks.isEmpty()) Hint(
            t(
                "Write with your pen, and scroll and zoom with your fingers. Hold the button on the pen to erase. Keep the pen still after a line or shape to make it neat.",
                "Schrijf met je pen, en scrol en zoom met je vingers. Houd de knop op de pen in om te gommen. Houd de pen stil na een lijn of vorm om die recht te maken.",
                "Écris avec ton stylet, défile et zoome avec les doigts. Maintiens le bouton du stylet pour gommer. Garde le stylet immobile après une ligne ou une forme pour la redresser.",
            ),
        )
    }

    if (allColors) ColorDialog({ allColors = false }) { color ->
        allColors = false
        if (writer.selection != null) writer.color(color) else tools.color = color
    }
    if (renaming) TextDialog(title, t("Name of this note", "Naam van deze notitie", "Nom de cette note"), 1, { renaming = false }) {
        renaming = false
        if (it.isNotBlank()) onRename(it.trim())
    }
    writer.typing?.let { at -> TextDialog(at.old?.text.orEmpty(), t("Type text", "Tekst typen", "Taper du texte"), 3, { writer.typing = null }) { text -> writer.type(at, words(at, text.trimEnd(), tools)) } }
    if (overview) Overview(content, view.current, art, picture, { overview = false }) {
        overview = false
        view.goTo(it)
    }
}

/** Typed text where the student tapped, as wide as it needs to be. */
private fun words(at: Typing, text: String, tools: NoteTools): Words? {
    if (text.isBlank()) return null
    val color = at.old?.color ?: tools.color
    val size = at.old?.size ?: tools.size
    val x = at.old?.x ?: at.at.x.coerceAtMost(PAGE_WIDTH - 120)
    val room = (PAGE_WIDTH - x - 10).coerceAtLeast(60f)
    val wide = textLayout(text, color, size, room)
    val width = (0 until wide.lineCount).maxOf { wide.getLineWidth(it) } + 2
    return Words(text, color, size, x, at.old?.y ?: at.at.y, width, textLayout(text, color, size, width).height.toFloat())
}

@Composable
private fun PageMenu(state: NoteState, view: NoteView) = Box {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }) { Icon(Icons.Rounded.PostAdd, t("Pages", "Pagina's", "Pages")) }
    DropdownMenu(open, { open = false }) {
        val at = view.current
        val page = state.content.pages.getOrNull(at)
        @Composable
        fun Heading(text: String) = Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Heading(t("Add an empty page", "Lege pagina toevoegen", "Ajouter une page vide"))
        Paper.entries.forEach { paper ->
            DropdownMenuItem({ Text(paper.label) }, {
                open = false
                state.change(state.content.addPage(at, paper))
                view.show(state.content.pages)
                view.goTo(at + 1)
            })
        }
        if (page != null && page.pdf == null) {
            HorizontalDivider()
            Heading(t("This page", "Deze pagina", "Cette page"))
            (Paper.entries - page.paper).forEach { paper ->
                DropdownMenuItem({ Text(paper.label) }, {
                    open = false
                    state.change(state.content.copy(pages = state.content.pages.map { if (it === page) it.copy(paper = paper) else it }))
                })
            }
            if (state.content.pages.size > 1) DropdownMenuItem({ Text(t("Delete", "Verwijderen", "Supprimer"), color = MaterialTheme.colorScheme.error) }, {
                open = false
                state.change(state.content.removePage(at))
            })
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun Chip(on: Boolean, label: String, onClick: () -> Unit) = FilterChip(on, onClick, { Text(label) }, Modifier.padding(end = 8.dp))

@Composable
private fun Toggle(on: Boolean, icon: ImageVector, label: String, onClick: () -> Unit) = IconToggleButton(
    on, { onClick() }, colors = IconButtonDefaults.iconToggleButtonColors(checkedContainerColor = MaterialTheme.colorScheme.primaryContainer, checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer),
) { Icon(icon, label) }

@Composable
private fun Dot(on: Boolean, color: Color, size: Int, label: String, onClick: () -> Unit) = Box(
    Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = label; selected = on }
        .then(if (on) Modifier.padding(3.dp).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
    Alignment.Center,
) { Box(Modifier.size(size.dp).clip(CircleShape).background(color).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)) }

private val eraserIcon = ImageVector.Builder("Eraser", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
        // The rubber, with a white end that rests on a line.
        moveTo(14.5f, 3.6f); lineTo(20.9f, 10f); lineTo(12.4f, 18.5f); lineTo(8.6f, 18.5f); lineTo(3.6f, 13.5f); close()
        moveTo(9f, 11.9f); lineTo(5.7f, 13.9f); lineTo(9.4f, 16.8f); lineTo(11.6f, 16.8f); lineTo(12.8f, 15.7f); close()
        moveTo(8f, 20f); lineTo(21f, 20f); lineTo(21f, 21.7f); lineTo(8f, 21.7f); close()
    }
}.build()

/** Twelve hues from light to dark, and the grays. */
private val everyColor = listOf(0.25f to 1f, 0.5f to 1f, 0.8f to 0.95f, 1f to 0.75f, 1f to 0.45f).flatMapIndexed { row, (strong, bright) ->
    (0 until 12).map { Color.hsv(it * 30f, strong, bright) } + Color.hsv(0f, 0f, 1f - row / 4f)
}

@Composable
private fun ColorDialog(onDismiss: () -> Unit, onColor: (Int) -> Unit) = AlertDialog(
    onDismiss, confirmButton = { TextButton(onDismiss) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    title = { Text(t("Choose a colour", "Kies een kleur", "Choisis une couleur")) },
    text = {
        Column {
            everyColor.chunked(13).forEachIndexed { row, colors ->
                Row {
                    colors.forEachIndexed { i, color ->
                        val name = t("Colour ${row * 13 + i + 1}", "Kleur ${row * 13 + i + 1}", "Couleur ${row * 13 + i + 1}")
                        Box(Modifier.weight(1f).aspectRatio(0.8f).padding(1.dp).clip(MaterialTheme.shapes.extraSmall).background(color).clickable { onColor(color.toArgb()) }.semantics { contentDescription = name })
                    }
                }
            }
        }
    },
)

@Composable
fun TextDialog(start: String, title: String, lines: Int, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(start) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismiss, confirmButton = { TextButton({ onDone(text) }) { Text(t("Done", "Klaar", "Terminé")) } },
        dismissButton = { TextButton(onDismiss) { Text(t("Cancel", "Annuleren", "Annuler")) } },
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().focusRequester(focus), minLines = lines, singleLine = lines == 1) },
    )
}

/** All pages, small, to go to one of them. */
@Composable
private fun Overview(content: NoteContent, current: Int, art: NoteArt, picture: (String) -> Bitmap?, onDismiss: () -> Unit, onPage: (Int) -> Unit) = AlertDialog(
    onDismiss, confirmButton = { TextButton(onDismiss) { Text(t("Close", "Sluiten", "Fermer")) } },
    title = { Text(t("Pages", "Pagina's", "Pages")) },
    text = {
        LazyVerticalGrid(GridCells.Adaptive(130.dp), Modifier.heightIn(max = 520.dp), rememberLazyGridState(current), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(content.pages, key = { _, page -> page.id }) { i, page ->
                Column(Modifier.clickable { onPage(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Small(page, content, art, picture, Modifier.border(if (i == current) 3.dp else 1.dp, if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    },
)

@Composable
private fun Small(page: NotePage, content: NoteContent, art: NoteArt, picture: (String) -> Bitmap?, modifier: Modifier) {
    val image by produceState<Bitmap?>(null, page, art) {
        val width = 400
        value = page.pdf?.let {
            try {
                art.draw(it, width, IntRect(0, 0, width, (width * page.ratio).roundToInt().coerceAtLeast(1)))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }
    Canvas(modifier.fillMaxWidth().aspectRatio(1 / page.ratio)) {
        drawRect(Color.White)
        image?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())) }
        onPage(Rect(Offset.Zero, size)) { drawPage(page, content.marks[page.id].orEmpty(), picture) }
    }
}
