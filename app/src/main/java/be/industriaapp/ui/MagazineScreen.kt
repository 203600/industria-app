package be.industriaapp.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import be.industriaapp.data.IndustriaPage
import be.industriaapp.data.Issue
import be.industriaapp.data.Magazine
import be.industriaapp.t
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val INSTAGRAM = "https://www.instagram.com/tmagindustria/"

/** The covers of all issues of Industria's T-magazine, the newest one large. */
@Composable
fun MagazineScreen(actions: UiActions, load: suspend () -> IndustriaPage, onIssue: (Issue) -> Unit, onAbout: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ReaderBar("T-magazine", null, onBack)
        Loaded("magazine", load = load) { page ->
            val issues = remember(page) { Magazine.issues(page) }
            LazyVerticalGrid(
                GridCells.Fixed(2), contentPadding = screenPadding,
                verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t("Industria's student magazine, every two weeks.", "Het studentenblad van Industria, om de twee weken.", "Le magazine étudiant d'Industria, toutes les deux semaines."))
                        issues.firstOrNull()?.let {
                            Text(t("Newest issue", "Nieuwste editie", "Dernier numéro"), style = MaterialTheme.typography.titleMedium)
                            Cover(it, onIssue)
                        }
                    }
                }
                items(issues.drop(1), key = { it.pdf }) { Cover(it, onIssue) }
                item(span = { GridItemSpan(2) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ actions.open(INSTAGRAM) }) { Text("Instagram") }
                        OutlinedButton(onAbout) { Text(t("About the magazine", "Over het magazine", "À propos du magazine")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cover(issue: Issue, onIssue: (Issue) -> Unit) =
    Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { onIssue(issue) }) {
        AsyncImage(
            issue.cover, contentDescription = null,
            Modifier.fillMaxWidth().aspectRatio(PAGE_RATIO).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentScale = ContentScale.Crop,
        )
        Text(issue.title, Modifier.padding(8.dp), style = MaterialTheme.typography.titleMedium)
    }

private const val PAGE_RATIO = 0.705f

/** Draws the pages of a document. */
interface Pages {
    val count: Int
    suspend fun draw(page: Int, width: Int): Bitmap
    fun close()
}

class PdfPages(file: File) : Pages {
    private val renderer = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
    private val lock = Mutex()
    private var closed = false
    override val count = renderer.pageCount

    // The renderer can have only one page open at a time.
    override suspend fun draw(page: Int, width: Int): Bitmap = withContext(Dispatchers.IO) {
        lock.withLock {
            check(!closed)
            renderer.openPage(page).use {
                val bitmap = Bitmap.createBitmap(width, width * it.height / it.width, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }

    /** The height of each page, for a width of 1. */
    suspend fun ratios(): List<Float> = withContext(Dispatchers.IO) {
        lock.withLock { (0 until count).map { renderer.openPage(it).use { page -> page.height / page.width.toFloat() } } }
    }

    /** The [part] of a page that is [width] wide as a whole. */
    suspend fun draw(page: Int, width: Int, part: IntRect): Bitmap = withContext(Dispatchers.IO) {
        lock.withLock {
            check(!closed)
            renderer.openPage(page).use {
                val bitmap = Bitmap.createBitmap(part.width, part.height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                val scale = width / it.width.toFloat()
                it.render(bitmap, null, Matrix().apply { setScale(scale, scale); postTranslate(-part.left.toFloat(), -part.top.toFloat()) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }

    override fun close() {
        // When a page is being drawn, the file is closed once the garbage collector finds it.
        if (lock.tryLock()) {
            closed = true
            renderer.close()
            lock.unlock()
        }
    }
}

/** Reads one issue, a page at a time. Pinch or double-tap to zoom. */
@Composable
fun ReaderScreen(title: String, load: suspend () -> Pages, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Loaded(title, load = load) { pages ->
        DisposableEffect(pages) { onDispose { pages.close() } }
        val pager = rememberPagerState { pages.count }
        Column(Modifier.fillMaxSize()) {
            ReaderBar(title, "${pager.currentPage + 1} / ${pages.count}", onBack)
            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { Page(pages, it, visible = it == pager.currentPage) }
        }
    }
}

@Composable
private fun Page(pages: Pages, index: Int, visible: Boolean) = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), Alignment.Center) {
    // Sharper than the screen, for zooming in.
    val width = (constraints.maxWidth * 3 / 2).coerceAtMost(2000)
    val image by produceState<Bitmap?>(null, pages, index, width) { value = runCatching { pages.draw(index, width) }.getOrNull() }
    Zoomable(visible) { zoomed ->
        image?.let { Image(it.asImageBitmap(), t("Page ${index + 1}", "Pagina ${index + 1}", "Page ${index + 1}"), zoomed) } ?: CircularProgressIndicator()
    }
}

/** Pinch or double-tap to zoom. [content] gets the modifier that zooms it. */
@Composable
fun Zoomable(visible: Boolean, content: @Composable (Modifier) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), Alignment.Center) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val limit = Offset(constraints.maxWidth / 2f, constraints.maxHeight / 2f)
    fun move(to: Offset) {
        val room = limit * (scale - 1)
        offset = Offset(to.x.coerceIn(-room.x, room.x), to.y.coerceIn(-room.y, room.y))
    }
    val zoom = rememberTransformableState { factor, pan, _ ->
        scale = (scale * factor).coerceIn(1f, 4f)
        move(offset * factor + pan)
    }
    LaunchedEffect(visible) {
        if (!visible) {
            scale = 1f
            offset = Offset.Zero
        }
    }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    scale = if (scale > 1f) 1f else 2.5f
                    move(if (scale > 1f) (limit - it) * (scale - 1) else Offset.Zero)
                })
            }
            // A page that isn't zoomed leaves swipes to the pager.
            .transformable(zoom, canPan = { scale > 1f }),
        Alignment.Center,
    ) {
        content(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}

@Composable
fun ReaderBar(title: String, detail: String?, onBack: () -> Unit) =
    Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (detail != null) Text(detail, Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
