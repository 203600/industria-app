package be.industriaapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Archive
import be.industriaapp.data.Gallery
import be.industriaapp.data.Toledo
import be.industriaapp.t
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.internal.StringUtil
import org.jsoup.nodes.Element

/** HTML as text. Pictures and embedded files become links. */
@Composable
fun HtmlText(html: String, onLink: (String) -> Unit, modifier: Modifier = Modifier) = Words(readableHtml(html), onLink, modifier)

@Composable
private fun Words(html: String, onLink: (String) -> Unit, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE) {
    val linkColor = MaterialTheme.colorScheme.primary
    val text = remember(html, linkColor) {
        AnnotatedString.fromHtml(
            html,
            TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
            { link -> (link as? LinkAnnotation.Url)?.let { onLink(it.url) } },
        ).trim() as AnnotatedString
    }
    Text(text, modifier, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** What a teacher wrote in Toledo, with a row for each file or video. [page] is its own page in Toledo. */
@Composable
fun TeacherContent(html: String, onLink: (String) -> Unit, page: String? = null, onPlay: (url: String, name: String) -> Unit = { url, _ -> onLink(url) }) {
    val blocks = remember(html, page) { teacherBlocks(html, page) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (block in blocks) when (block) {
            is TeacherBlock.File -> FileRow(block.name, block.video) { if (Archive.recording(block.url) != null) onPlay(block.url, block.name) else onLink(block.url) }
            is TeacherBlock.Words -> when (block.kind) {
                WordsKind.TEXT -> Words(block.html, onLink)
                WordsKind.HEADING -> Words(block.html, onLink, style = MaterialTheme.typography.titleMedium)
                WordsKind.NOTICE -> {
                    var open by rememberSaveable(block.html) { mutableStateOf(false) }
                    Column(Modifier.clickable { open = !open }) {
                        Words(block.html, onLink, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (open) Int.MAX_VALUE else 2)
                        if (!open) Text(t("Read more", "Meer lezen", "Lire plus"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun FileRow(name: String, video: Boolean = false, onClick: () -> Unit) {
    Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Row(Modifier.padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icon(if (video) Icons.Rounded.PlayCircle else if (name.endsWith(".pdf", true)) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description, contentDescription = null)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        }
    }
}

enum class WordsKind { TEXT, HEADING, NOTICE }

sealed class TeacherBlock {
    data class Words(val html: String, val kind: WordsKind) : TeacherBlock()
    data class File(val name: String, val url: String, val video: Boolean) : TeacherBlock()
}

private val headings = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val blockTags = headings + setOf("p", "div", "ul", "ol", "table", "blockquote", "section", "article")

/** The copyright notice that KU Leuven puts above course material. */
private val notice = Regex("auteursrecht|copyright|personal use only", RegexOption.IGNORE_CASE)

/** Cuts a teacher's text into paragraphs, and files that stand on their own. */
fun teacherBlocks(html: String, page: String? = null): List<TeacherBlock> {
    val blocks = mutableListOf<TeacherBlock>()

    fun paragraph(part: Element) {
        val files = part.select("a[$FILE]")
        val rest = part.clone().apply { select("a[$FILE]").remove() }
        if (files.isNotEmpty() && rest.text().isBlank()) {
            files.mapTo(blocks) { TeacherBlock.File(it.text(), it.attr("href"), it.attr(FILE) == "video") }
        } else if (part.text().isNotBlank()) {
            val kind = if (part.tagName() in headings) WordsKind.HEADING else if (notice.containsMatchIn(part.text()) && part.text().length < 700) WordsKind.NOTICE else WordsKind.TEXT
            blocks += TeacherBlock.Words(if (part.tagName() in setOf("ul", "ol", "table")) part.outerHtml() else part.html(), kind)
        }
    }

    fun walk(parent: Element) {
        var inline = Element("div")
        fun flush() {
            paragraph(inline)
            inline = Element("div")
        }
        for (node in parent.childNodes().toList()) {
            val tag = (node as? Element)?.tagName()
            when {
                tag in blockTags -> {
                    flush()
                    if (tag in setOf("ul", "ol", "table") || tag in headings) paragraph(node as Element) else walk(node as Element)
                }
                // A file on a line of its own.
                tag == "br" && parent.selectFirst("a[$FILE]") != null -> flush()
                else -> inline.appendChild(node.clone())
            }
        }
        flush()
    }
    walk(readable(html, page))
    return blocks
}

fun readableHtml(html: String): String = readable(html, null).apply { select("[$FILE]").removeAttr(FILE) }.html()

/** Marks a link to a file or video. */
private const val FILE = "data-file"

private fun readable(html: String, page: String?): Element {
    val body = Jsoup.parseBodyFragment(html, Toledo.SITE + "/").body()
    body.select("script, style").remove()
    // Recordings that play in the app.
    for (video in body.select("iframe[src], a[href], [data-bbtype=embedded-app]")) {
        val url = listOf("src", "href", "data-bbfile").firstNotNullOfOrNull { Gallery.player(video.attr(it)) } ?: continue
        val name = video.fileInfo("displayName", "linkName", "title") ?: video.text().ifBlank { video.attr("title") }.ifBlank { t("Lesson recording", "Lesopname", "Enregistrement de cours") }
        video.replaceWith(Element("a").attr("href", url).attr(FILE, "video").text(name))
    }
    // Another video such as a knowledge clip only plays on the page itself, because Toledo has to start its player.
    if (page != null) for (video in body.select("[data-bbtype=embedded-app]")) {
        val name = video.fileInfo("displayName", "linkName", "title") ?: video.text().ifBlank { null }
        val label = t("Watch the video", "Video bekijken", "Regarder la vidéo") + name?.let { ": $it" }.orEmpty()
        video.replaceWith(Element("a").attr("href", page).attr(FILE, "video").text(label))
    }
    for (link in body.select("a[href]:not([$FILE])")) {
        val address = link.attr("href").takeIf { it.isNotBlank() && it != "#" } ?: link.fileInfo("resourceUrl")
        link.attr("href", if (address == null) "" else StringUtil.resolve(Toledo.SITE + "/", address))
        if (link.text().isBlank() && link.selectFirst("img") == null) {
            link.text(link.fileInfo("linkName", "displayName") ?: t("Open file", "Bestand openen", "Ouvrir le fichier"))
        }
        if (link.selectFirst("img") == null && (link.hasAttr("data-bbfile") || isToledoFile(link.attr("href")))) link.attr(FILE, "file")
    }
    body.select("[data-bbfile]").removeAttr("data-bbfile")
    for (image in body.select("img[src]")) {
        val label = t("Picture", "Afbeelding", "Image") + image.attr("alt").let { if (it.isBlank()) "" else ": $it" }
        // An image that already is a link keeps that link.
        if (image.closest("a") != null) image.after(label) else image.after("<a href=\"${image.absUrl("src")}\"></a>")
        (image.nextElementSibling()?.takeIf { it.tagName() == "a" && it.text().isEmpty() })?.text(label)
        image.remove()
    }
    return body
}

/** The first of [keys] that Toledo filled in about an embedded file. */
private fun Element.fileInfo(vararg keys: String): String? {
    val info = runCatching { JSONObject(attr("data-bbfile")) }.getOrNull() ?: return null
    return keys.firstNotNullOfOrNull { info.optString(it).ifBlank { null } }
}

/** Files on Toledo need the login, so the app downloads them instead of opening a page. */
fun isToledoFile(url: String) =
    url.startsWith(Toledo.SITE) && ("/bbcswebdav/" in url || "/attachments/" in url) || Archive.isFile(url)
