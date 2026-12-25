package be.industriaapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Bomb
import be.industriaapp.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

private enum class Fuse { READY, TICKING, EXPLODED }

/** The game stops when the student leaves the screen, so that the bomb never goes off elsewhere. */
@Composable
fun BombScreen(used: Set<String>, onUsed: (Set<String>) -> Unit, onBack: () -> Unit) {
    var fuse by remember { mutableStateOf(Fuse.READY) }
    var category by remember { mutableStateOf("") }
    val pulse = remember { Animatable(1f) }
    val burst = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current

    KeepScreenOn(fuse == Fuse.TICKING)
    LaunchedEffect(fuse) {
        when (fuse) {
            Fuse.READY -> Unit
            Fuse.TICKING -> {
                val length = Bomb.fuse()
                var passed = 0L
                while (passed < length) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val pause = Bomb.pause(passed).coerceAtMost(length - passed)
                    // Beside the delay, because a phone with animations turned off skips it.
                    launch {
                        pulse.snapTo(1.12f)
                        pulse.animateTo(1f, tween((pause * 2 / 3).toInt()))
                    }
                    delay(pause)
                    passed += pause
                }
                fuse = Fuse.EXPLODED
            }
            Fuse.EXPLODED -> {
                burst.snapTo(0f)
                repeat(4) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    burst.animateTo((it + 1) / 4f, tween(130))
                }
            }
        }
    }
    val exploded = fuse == Fuse.EXPLODED
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Ticking bomb", "Tikkende bom", "Bombe à retardement"), null, onBack)
        Column(
            Modifier.fillMaxSize().background(if (exploded) LogoRed else Color(0xFF18181B)).verticalScroll(rememberScrollState()).padding(24.dp),
            Arrangement.spacedBy(20.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            Text(
                when (fuse) {
                    Fuse.READY -> t("Name something from the category and pass the phone on. Whoever holds it when it goes off, loses.", "Noem iets uit de categorie en geef de gsm door. Wie hem vastheeft als de bom ontploft, verliest.", "Cite quelque chose de la catégorie et passe le téléphone. Celui qui le tient quand la bombe explose a perdu.")
                    Fuse.TICKING -> category
                    Fuse.EXPLODED -> t("BOOM!", "BOEM!", "BOUM !")
                },
                color = Color.White, textAlign = TextAlign.Center, fontWeight = if (fuse == Fuse.READY) FontWeight.Normal else FontWeight.Bold,
                style = when (fuse) {
                    Fuse.READY -> MaterialTheme.typography.titleMedium
                    Fuse.TICKING -> MaterialTheme.typography.headlineMedium
                    Fuse.EXPLODED -> MaterialTheme.typography.displayLarge
                },
            )
            Canvas(Modifier.size(240.dp).scale(pulse.value)) { if (exploded) explosion(burst.value) else bomb(fuse == Fuse.TICKING) }
            Text(
                when (fuse) {
                    Fuse.READY -> " "
                    Fuse.TICKING -> t("Name one and pass it on!", "Noem er een en geef door!", "Cites-en un et passe !")
                    Fuse.EXPLODED -> t("Whoever holds the phone loses.", "Wie de gsm vastheeft, verliest.", "Celui qui tient le téléphone a perdu.")
                },
                color = Color.White, textAlign = TextAlign.Center,
            )
            if (fuse != Fuse.TICKING) Button({
                category = Bomb.category(used)
                onUsed(used + category)
                fuse = Fuse.TICKING
            }, Modifier.fillMaxWidth(), colors = if (exploded) ButtonDefaults.buttonColors(Color.White, LogoRed) else ButtonDefaults.buttonColors(LogoRed, Color.White)) {
                Text(if (exploded) t("Play again", "Nog eens", "Rejouer") else t("Light the fuse", "Steek de lont aan", "Allumer la mèche"))
            }
        }
    }
}

private fun DrawScope.bomb(lit: Boolean) {
    val r = size.width * 0.33f
    val middle = Offset(size.width * 0.46f, size.height * 0.6f)
    val neck = middle + Offset(r * 0.72f, -r * 0.72f)
    val end = neck + Offset(r * 0.42f, -r * 0.5f)
    drawLine(Color(0xFFD6D3D1), neck, end, r * 0.12f, StrokeCap.Round)
    drawLine(Color(0xFF52525B), middle, middle + Offset(r * 0.8f, -r * 0.8f), r * 0.5f)
    drawCircle(Color(0xFF3F3F46), r, middle)
    drawCircle(Color.White.copy(alpha = 0.25f), r * 0.2f, middle + Offset(-r * 0.4f, -r * 0.4f))
    if (lit) rays(end, r * 0.5f, Color(0xFFFACC15), 8)
}

private fun DrawScope.explosion(progress: Float) {
    rays(center, size.width * 0.5f * progress, Color(0xFFFACC15), 14)
    drawCircle(Color(0xFFFACC15), size.width * 0.3f * progress)
    drawCircle(Color.White, size.width * 0.17f * progress)
}

private fun DrawScope.rays(at: Offset, length: Float, color: Color, count: Int) = repeat(count) {
    val angle = 2 * PI * it / count
    val way = Offset(cos(angle).toFloat(), sin(angle).toFloat())
    drawLine(color, at, at + way * (length * if (it % 2 == 0) 1f else 0.75f), length * 0.13f, StrokeCap.Round)
}
