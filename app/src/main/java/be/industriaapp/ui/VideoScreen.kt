package be.industriaapp.ui

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerView
import be.industriaapp.Watched
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.VideoStream
import be.industriaapp.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val SKIP = 10_000L

/**
 * Plays a video without downloading it first. [load] finds where it plays from: the first address that works.
 * In the [small] window over other apps there's only the picture, because Android adds its own buttons.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(
    name: String, load: suspend () -> List<VideoStream>, watched: Watched, key: String, small: Boolean,
    onPlaying: (playing: Boolean, width: Int, height: Int) -> Unit, onFullScreen: (Boolean) -> Unit, onClose: () -> Unit, onLogin: () -> Unit,
    onDownload: (() -> Unit)?, onWebsite: (() -> Unit)?, onSmall: (() -> Unit)?, onShare: () -> Unit,
) {
    val context = LocalContext.current
    var streams by remember { mutableStateOf<List<VideoStream>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(attempt) {
        try {
            streams = load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: NotSignedIn) {
            onLogin()
        } catch (_: Exception) {
            failed = true
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val source = streams?.firstOrNull()
        if (failed) Column(Modifier.align(Alignment.Center).padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Text(t("This video doesn't play here.", "Deze video speelt hier niet af.", "Cette vidéo ne se lit pas ici."), color = Color.White)
            Button({ streams = null; failed = false; attempt++ }) { Text(t("Try again", "Probeer opnieuw", "Réessayer")) }
            onDownload?.let { TextButton(it) { Text(t("Download and open it", "Downloaden en openen", "Télécharger et ouvrir")) } }
            onWebsite?.let { TextButton(it) { Text(t("Open it in the browser", "Openen in de browser", "Ouvrir dans le navigateur")) } }
        } else if (source == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        } else {
            val player = remember(source) {
                val http = DefaultHttpDataSource.Factory().setReadTimeoutMs(60_000).setAllowCrossProtocolRedirects(false)
                source.cookie?.let { http.setDefaultRequestProperties(mapOf("Cookie" to it)) }
                ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http)))
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
                    .setHandleAudioBecomingNoisy(true).setSeekBackIncrementMs(SKIP).setSeekForwardIncrementMs(SKIP).build().apply {
                        addListener(object : Player.Listener {
                            override fun onPlayerError(error: PlaybackException) {
                                watched.stopped(key, currentPosition, duration)
                                val others = streams.orEmpty().drop(1)
                                if (others.isEmpty()) failed = true else streams = others
                            }

                            override fun onPlaybackParametersChanged(parameters: PlaybackParameters) {
                                watched.speed = parameters.speed
                            }

                            override fun onIsPlayingChanged(isPlaying: Boolean) = onPlaying(isPlaying, videoSize.width, videoSize.height)

                            override fun onVideoSizeChanged(size: VideoSize) = onPlaying(isPlaying, size.width, size.height)
                        })
                        setPlaybackSpeed(watched.speed)
                        setMediaItem(MediaItem.fromUri(source.url), watched.position(key))
                        playWhenReady = true
                        prepare()
                    }
            }
            fun stopped() = watched.stopped(key, player.currentPosition, player.duration)
            DisposableEffect(player) {
                // For the buttons on headphones and on the small window.
                val session = MediaSession.Builder(context, player).build()
                onDispose {
                    stopped()
                    session.release()
                    player.release()
                }
            }
            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { stopped() }
            // The small window goes on after ON_PAUSE.
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                stopped()
                player.pause()
            }
            // How far the last double taps went in all, in milliseconds.
            var skipped by remember { mutableStateOf(0L) }
            LaunchedEffect(skipped) {
                delay(700)
                skipped = 0
            }
            AndroidView(
                {
                    PlayerView(it).apply {
                        keepScreenOn = true
                        this.player = player
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setShowPreviousButton(false)
                        setShowNextButton(false)
                        setShowSubtitleButton(true)
                        setFullscreenButtonClickListener(onFullScreen)
                        setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { shown -> controls = shown == View.VISIBLE })
                        onDoubleTap { right ->
                            if (right) player.seekForward() else player.seekBack()
                            skipped = if (right) maxOf(skipped, 0) + SKIP else minOf(skipped, 0) - SKIP
                        }
                    }
                },
                if (small) Modifier.fillMaxSize() else Modifier.fillMaxSize().safeDrawingPadding(),
            ) { it.useController = !small }
            if (skipped != 0L && !small) Text(
                "${if (skipped > 0) "+" else "−"}${kotlin.math.abs(skipped) / 1000} s",
                Modifier.align(BiasAlignment(if (skipped > 0) 0.6f else -0.6f, 0f)).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(20.dp),
                color = Color.White,
            )
        }
        if (!small && (controls || source == null || failed)) Row(Modifier.fillMaxWidth().safeDrawingPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TopButton(Icons.Rounded.Close, t("Close", "Sluiten", "Fermer"), onClose)
            Text(name, Modifier.weight(1f).padding(horizontal = 8.dp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (source != null && !failed) TopButton(Icons.Rounded.Share, t("Share as MP4", "Delen als MP4", "Partager en MP4"), onShare)
            // The site can show the teacher and the slides next to each other.
            if (!failed) onWebsite?.let { TopButton(Icons.AutoMirrored.Rounded.OpenInNew, t("Open it in the browser", "Openen in de browser", "Ouvrir dans le navigateur"), it) }
            if (source != null && !failed) onSmall?.let { TopButton(Icons.Rounded.PictureInPictureAlt, t("Small window", "Klein venster", "Petite fenêtre"), it) }
        }
    }
}

@Composable
private fun TopButton(icon: ImageVector, name: String, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = Color.White) }

/** One tap still shows or hides the buttons. TalkBack uses the buttons themselves. */
@SuppressLint("ClickableViewAccessibility")
@OptIn(UnstableApi::class)
private fun PlayerView.onDoubleTap(skip: (right: Boolean) -> Unit) {
    val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (isControllerFullyVisible) hideController() else showController()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            skip(e.x > width / 2)
            return true
        }
    })
    setOnTouchListener { _, event -> useController && taps.onTouchEvent(event) }
}
