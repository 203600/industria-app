package be.industriaapp

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import be.industriaapp.data.Archive
import be.industriaapp.data.Kept
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.data.VideoFile
import be.industriaapp.data.VideoStream
import be.industriaapp.ui.Actions
import be.industriaapp.ui.IndustriaTheme
import be.industriaapp.ui.ShareVideo
import be.industriaapp.ui.VideoScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference

/** The media player. It has a screen of its own, so that it can go on in a small window over other apps. */
class VideoActivity : ComponentActivity() {
    private var small by mutableStateOf(false)
    private var playing = false
    private var shape = Rational(16, 9)
    private val hasSmallWindow by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Another video can still be playing in the small window.
        open?.get()?.finish()
        open = WeakReference(this)
        Lang.use(Store(this).settings.language)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val url = intent.getStringExtra(URL) ?: return finish()
        val recording = Archive.recording(url) != null
        val name = intent.getStringExtra(NAME).orEmpty()
        setContent {
            var sharing by remember { mutableStateOf(false) }
            IndustriaTheme(true) {
                VideoScreen(
                    name = name, load = { streams(url) }, watched = Watched(this), key = url, small = small,
                    onPlaying = ::playing, onFullScreen = ::turn, onClose = ::finish, onLogin = { answer(LOGIN) },
                    onDownload = { answer(DOWNLOAD) }.takeIf { !recording },
                    onWebsite = { Actions.web(this, url); Unit }.takeIf { recording },
                    onSmall = { enterPictureInPictureMode(window(playing)); Unit }.takeIf { hasSmallWindow },
                    onShare = { sharing = true },
                )
                if (sharing) ShareVideo(!small, { versions(url, name) }, ::download, { Actions.shareVideo(this, it) }) { sharing = false }
            }
        }
    }

    /** Where a video plays from: the phone when it was kept, or else its site. */
    private suspend fun streams(url: String): List<VideoStream> {
        Archive.recording(url)?.let { return Archive.streams(it) }
        return listOf(keptVideo(url)?.let { VideoStream(Uri.fromFile(it).toString(), null) } ?: toledo(url).stream(url))
    }

    /** The site of the recordings gets no login cookies. */
    private fun toledo(url: String) =
        if (url.startsWith(Archive.RECORDINGS_SITE)) Toledo({ null }) else Toledo({ CookieManager.getInstance().getCookie(it) }, kept = ToledoSaver.kept(this))

    private suspend fun versions(url: String, name: String): List<VideoFile> {
        val recording = Archive.recording(url) ?: return listOf(VideoFile(url, name, keptVideo(url)?.length() ?: toledo(url).size(url)))
        var problem: IOException? = null
        // Not every recording has both.
        val found = Archive.files(recording, name.ifBlank { recording }).mapNotNull {
            try {
                it.copy(size = toledo(it.url).size(it.url))
            } catch (e: IOException) {
                problem = e
                null
            }
        }
        return found.distinctBy { it.size }.ifEmpty { throw problem ?: IOException("No file") }
    }

    private suspend fun keptVideo(url: String): File? = withContext(Dispatchers.IO) { ToledoSaver.kept(this@VideoActivity).file(url) }?.takeIf { Kept.isVideo(it.name) }

    private suspend fun download(video: VideoFile, onProgress: (Long) -> Unit): File {
        keptVideo(video.url)?.let { return it }
        // Apart per video, because two can have the same name.
        val folder = File(cacheDir, "downloads/share-${video.url.hashCode()}")
        val ready = File(folder, Toledo.safeName(video.name))
        if (withContext(Dispatchers.IO) { ready.exists() }) return ready
        return toledo(video.url).download(video.url, folder, video.name, room = cacheDir.usableSpace - SPARE, onProgress = onProgress)
    }

    /** Also for students who keep their phone from turning by itself. */
    private fun turn(wide: Boolean) {
        requestedOrientation = if (wide) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun playing(on: Boolean, width: Int, height: Int) {
        playing = on
        // Android refuses windows that are narrower or wider than this.
        if (width > 0 && height > 0) shape = Rational((width * 100 / height).coerceIn(42, 238), 100)
        if (hasSmallWindow) setPictureInPictureParams(window(on))
    }

    private fun window(playing: Boolean) = PictureInPictureParams.Builder().setAspectRatio(shape).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(playing)
    }.build()

    /** Newer versions of Android do this by themselves. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (hasSmallWindow && playing && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPictureInPictureMode(window(true))
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        small = isInPictureInPictureMode
        // The student closed the small window.
        if (!small && lifecycle.currentState == Lifecycle.State.CREATED) finish()
    }

    private fun answer(result: Int) {
        setResult(result, intent)
        finish()
    }

    companion object {
        const val URL = "url"
        const val NAME = "name"
        /** The student wants the file itself. */
        const val DOWNLOAD = RESULT_FIRST_USER
        const val LOGIN = RESULT_FIRST_USER + 1
        /** What has to stay free on the phone. */
        private const val SPARE = 500_000_000L
        private var open: WeakReference<VideoActivity>? = null

        fun intent(context: Context, url: String, name: String) = Intent(context, VideoActivity::class.java).putExtra(URL, url).putExtra(NAME, name)
    }
}

/** Where the student stopped in each video, and how fast they like to watch. */
class Watched(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("videos", 0)

    var speed: Float
        get() = prefs.getFloat("speed", 1f)
        set(value) = prefs.edit().putFloat("speed", value).apply()

    /** In milliseconds. */
    fun position(url: String): Long = prefs.getLong(url, 0)

    /** A video that was hardly started or almost finished starts from the beginning the next time. */
    fun stopped(url: String, position: Long, duration: Long) {
        if (duration <= 0) return
        val unfinished = position > EDGE && position < duration - maxOf(EDGE, duration / 50)
        prefs.edit().run { if (unfinished) putLong(url, position) else remove(url) }.apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val EDGE = 10_000L
    }
}
