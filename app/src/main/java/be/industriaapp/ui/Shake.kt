package be.industriaapp.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.sqrt

/** Notices when the phone is shaken: two hard moves shortly after each other, so that a bump doesn't count. */
class ShakeDetector {
    private var hit = Long.MIN_VALUE / 2
    private var done = Long.MIN_VALUE / 2

    /** [force] is in m/s², where a phone that lies still measures 9.8. [time] is in milliseconds. */
    fun moved(force: Float, time: Long): Boolean {
        if (force < 17 || time - done < 1500) return false
        val since = time - hit
        // One move gives several measurements in a row.
        if (since < 80) return false
        hit = time
        if (since > 600) return false
        done = time
        return true
    }
}

@Composable
fun OnShake(action: () -> Unit) {
    val current by rememberUpdatedState(action)
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(context, lifecycle) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val detector = ShakeDetector()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                if (detector.moved(sqrt(x * x + y * y + z * z), event.timestamp / 1_000_000)) current()
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
            } else if (event == Lifecycle.Event.ON_PAUSE) sensors.unregisterListener(listener)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            sensors.unregisterListener(listener)
        }
    }
}
