package be.industriaapp

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.data.Whereabouts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class WhereaboutsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val phone = shadowOf(context.getSystemService(LocationManager::class.java))
    private val seen = mutableListOf<Float>()
    private val places = Whereabouts(context) { seen += it.accuracy }

    private fun place(accuracy: Float, seconds: Long = 0) = Location(LocationManager.GPS_PROVIDER).apply {
        latitude = 45.2208
        longitude = 6.21825
        this.accuracy = accuracy
        time = System.currentTimeMillis() + seconds * 1000
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() + seconds * 1_000_000_000
    }

    @Test fun `tells where the phone is until it is stopped`() {
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        phone.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        assertTrue(places.start())
        phone.simulateLocation(LocationManager.GPS_PROVIDER, place(8f, 5))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf(8f), seen)
        places.stop()
        phone.simulateLocation(LocationManager.GPS_PROVIDER, place(7f, 20))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, seen.size)
    }

    @Test fun `says so when location is off`() {
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER)) phone.setProviderEnabled(provider, false)
        assertFalse(places.start())
    }

    @Test fun `a rough place does not replace a precise one from a moment ago`() {
        assertFalse(Whereabouts.better(place(800f, 3), place(8f)))
        assertTrue(Whereabouts.better(place(800f, 15), place(8f)))
        assertTrue(Whereabouts.better(place(9f, 3), place(8f)))
        assertTrue(Whereabouts.better(place(800f), null))
    }
}
