package be.industriaapp

import be.industriaapp.data.AppUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AppUpdateTest {
    private val json = """{"android": {"build": 33, "version": "0.24.0"}, "iphone": {"build": 40, "version": "0.30.0"}}"""

    @Test fun `only tells about newer versions`() {
        assertEquals(AppUpdate(33, "0.24.0"), AppUpdate.parse(json, 32))
        assertNull(AppUpdate.parse(json, 33))
        assertNull(AppUpdate.parse(json, 34))
    }

    @Test fun `reads the file in the repository`() {
        assertEquals(true, AppUpdate.parse(File("../versions.json").readText(), 0)!!.build >= 33)
    }
}
