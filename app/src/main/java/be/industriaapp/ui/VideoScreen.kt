package be.industriaapp.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import be.industriaapp.data.VideoStream
import be.industriaapp.t
import kotlinx.coroutines.CancellationException

/** Plays a video from Toledo without downloading it first. [load] finds where it plays from. */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(name: String, load: suspend () -> VideoStream, onDownload: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var stream by remember { mutableStateOf<VideoStream?>(null) }
    var failed by remember { mutableStateOf(false) }
    // Turning the phone starts this screen again.
    var position by rememberSaveable { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        try {
            stream = load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        val source = stream
        if (failed) Column(Modifier.align(Alignment.Center).padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Text(t("This video doesn't play here.", "Deze video speelt hier niet af.", "Cette vidéo ne se lit pas ici."), color = Color.White)
            Button(onDownload) { Text(t("Download and open it", "Downloaden en openen", "Télécharger et ouvrir")) }
        } else if (source == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        } else {
            val player = remember(source) {
                val http = DefaultHttpDataSource.Factory().setReadTimeoutMs(60_000)
                source.cookie?.let { http.setDefaultRequestProperties(mapOf("Cookie" to it)) }
                ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))).setHandleAudioBecomingNoisy(true).build().apply {
                    addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            failed = true
                        }
                    })
                    setMediaItem(MediaItem.fromUri(source.url), position)
                    playWhenReady = true
                    prepare()
                }
            }
            DisposableEffect(player) {
                onDispose {
                    position = player.currentPosition
                    player.release()
                }
            }
            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
                position = player.currentPosition
                player.pause()
            }
            AndroidView({ PlayerView(it).apply { keepScreenOn = true; this.player = player; setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING) } }, Modifier.fillMaxSize())
        }
        IconButton(onClose, Modifier.align(Alignment.TopStart).padding(4.dp)) { Icon(Icons.Rounded.Close, t("Close", "Sluiten", "Fermer"), tint = Color.White) }
        if (source == null || failed) Text(name, Modifier.align(Alignment.TopCenter).padding(16.dp), color = Color.White, maxLines = 1)
    }
}
