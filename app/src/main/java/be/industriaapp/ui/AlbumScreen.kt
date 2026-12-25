package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import be.industriaapp.data.AlbumPart
import be.industriaapp.data.Photo
import be.industriaapp.t
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.CancellationException

/** The photos of one album. [next] gives some more of them, or none after the last one. */
@Composable
fun AlbumScreen(next: suspend () -> AlbumPart, onWebsite: () -> Unit, onBack: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf(emptyList<Photo>()) }
    var done by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    // Counts up to ask for more photos.
    var wanted by remember { mutableIntStateOf(1) }
    var open by remember { mutableStateOf<Int?>(null) }
    val grid = rememberLazyGridState()

    fun more(from: Int) {
        if (from == photos.size && !done && !failed) wanted = from + 1
    }
    LaunchedEffect(wanted, failed) {
        if (failed || done) return@LaunchedEffect
        try {
            val part = next()
            title = part.title
            // An album that changes while it is read can repeat a photo.
            photos = (photos + part.photos).distinct()
            done = part.photos.isEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    BackHandler { if (open == null) onBack() else open = null }
    open?.let { first ->
        val pager = rememberPagerState(first) { photos.size }
        LaunchedEffect(pager.currentPage, photos.size) {
            if (pager.currentPage >= photos.size - 3) more(photos.size)
            // Going back shows the grid at this photo.
            grid.scrollToItem(pager.currentPage)
        }
        Column(Modifier.fillMaxSize()) {
            ReaderBar(title, "${pager.currentPage + 1}") { open = null }
            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { index ->
                Zoomable(visible = index == pager.currentPage) { zoomed ->
                    SubcomposeAsyncImage(
                        photos[index].large, t("Photo ${index + 1}", "Foto ${index + 1}", "Photo ${index + 1}"), zoomed,
                        loading = { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() } },
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        ReaderBar(title, null, onBack)
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.fillMaxSize(), grid,
            verticalArrangement = Arrangement.spacedBy(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            itemsIndexed(photos, key = { _, photo -> photo.small }) { index, photo ->
                AsyncImage(
                    photo.small, t("Photo ${index + 1}", "Foto ${index + 1}", "Photo ${index + 1}"),
                    Modifier.aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { open = index },
                    contentScale = ContentScale.Crop,
                )
            }
            if (!done) item(span = { GridItemSpan(3) }) {
                if (failed) {
                    Column(Modifier.padding(20.dp)) {
                        EmptyNote(t("Couldn't load the photos. Check your connection and try again.", "Kon de foto's niet laden. Controleer je verbinding en probeer opnieuw.", "Impossible de charger les photos. Vérifie ta connexion et réessaie."))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ failed = false }) { Text(t("Try again", "Opnieuw proberen", "Réessayer")) }
                            OutlinedButton(onWebsite) { Text(t("Open the website", "Open de website", "Ouvrir le site")) }
                        }
                    }
                } else {
                    // On screen, so there is room for more photos.
                    LaunchedEffect(photos.size) { more(photos.size) }
                    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
                }
            }
        }
    }
}
