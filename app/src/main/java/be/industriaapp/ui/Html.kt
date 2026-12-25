package be.industriaapp.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import be.industriaapp.data.Toledo
import be.industriaapp.t
import org.json.JSONObject
import org.jsoup.Jsoup

/** Text that a teacher wrote in Toledo. Pictures and embedded files become links. */
@Composable
fun HtmlText(html: String, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val text = remember(html, color) {
        AnnotatedString.fromHtml(
            readableHtml(html),
            TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline)),
            { link -> (link as? LinkAnnotation.Url)?.let { onLink(it.url) } },
        )
    }
    Text(text, modifier)
}

fun readableHtml(html: String): String {
    val body = Jsoup.parseBodyFragment(html, Toledo.SITE + "/").body()
    body.select("script, style").remove()
    for (link in body.select("a[href]")) {
        link.attr("href", link.absUrl("href"))
        if (link.text().isBlank() && link.selectFirst("img") == null) {
            val file = runCatching { JSONObject(link.attr("data-bbfile")) }.getOrNull()
            link.text(file?.optString("linkName")?.ifBlank { null } ?: t("Open file", "Bestand openen", "Ouvrir le fichier"))
        }
    }
    body.select("[data-bbfile]").removeAttr("data-bbfile")
    for (image in body.select("img[src]")) {
        val label = t("Picture", "Afbeelding", "Image") + image.attr("alt").let { if (it.isBlank()) "" else ": $it" }
        // An image that already is a link keeps that link.
        if (image.closest("a") != null) image.after(label) else image.after("<a href=\"${image.absUrl("src")}\"></a>")
        (image.nextElementSibling()?.takeIf { it.tagName() == "a" && it.text().isEmpty() })?.text(label)
        image.remove()
    }
    return body.html()
}

/** Files on Toledo need the login, so the app downloads them instead of opening a page. */
fun isToledoFile(url: String) =
    url.startsWith(Toledo.SITE) && ("/bbcswebdav/" in url || "/attachments/" in url)
