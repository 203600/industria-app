package be.industriaapp.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock

/**
 * Where this phone is, for the ski navigator. It uses the phone's own location, so it works without internet.
 * The place only goes to [tell] and is never kept or sent. The caller asks for the permission first.
 */
class Whereabouts(context: Context, private val tell: (Location) -> Unit) : LocationListener {
    private val manager = context.getSystemService(LocationManager::class.java)
    private var last: Location? = null

    /** False when location is turned off on this phone. */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        stop()
        val sources = listOfNotNull(LocationManager.FUSED_PROVIDER.takeIf { Build.VERSION.SDK_INT >= 31 }, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { it in manager.allProviders && manager.isProviderEnabled(it) }
        // With only the permission for an approximate place, some phones refuse the GPS.
        val works = sources.filter { runCatching { manager.requestLocationUpdates(it, 2000L, 3f, this) }.isSuccess }
        works.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }.filter { age(it) < 60_000 }.minByOrNull { it.accuracy }?.let(::onLocationChanged)
        return works.isNotEmpty()
    }

    fun stop() {
        manager.removeUpdates(this)
        last = null
    }

    override fun onLocationChanged(location: Location) {
        if (!better(location, last)) return
        last = location
        tell(location)
    }

    // Android 10 and older crash without these.
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit
    @Deprecated("Only for old phones")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    companion object {
        private fun age(place: Location) = (SystemClock.elapsedRealtimeNanos() - place.elapsedRealtimeNanos) / 1_000_000

        /** A rough place doesn't replace a precise one from a moment ago. */
        fun better(new: Location, old: Location?) =
            old == null || new.accuracy <= old.accuracy * 1.5f + 10 || new.elapsedRealtimeNanos - old.elapsedRealtimeNanos > 10_000_000_000
    }
}
