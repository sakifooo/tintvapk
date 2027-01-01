package com.example

import android.app.Application
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FireOsCompatibilityTest {

    @Test
    @Config(sdk = [Build.VERSION_CODES.P])
    fun `startup helpers do not crash on Fire OS 7 API 28`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        MyApplication.ensureWebViewDirectories(app)
        NetworkMonitor.init(app)
        CrashlyticsHelper.init(app)
        assertNotNull(NetworkMonitor.status.value)

        val webViewDir = File(app.cacheDir, "WebView")
        assertTrue(webViewDir.exists())
        assertTrue(!File(webViewDir, ".keep").exists())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `startup helpers do not crash on Fire OS 8 API 30`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        MyApplication.ensureWebViewDirectories(app)
        NetworkMonitor.init(app)
        CrashlyticsHelper.init(app)
        assertNotNull(NetworkMonitor.status.value)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `Fire OS manufacturer and Fire TV system feature are detected accurately`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val originalManufacturer = Build.MANUFACTURER
        val originalBrand = Build.BRAND
        try {
            FireOsDetector.resetCacheForTesting()
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Amazon")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "Amazon")
            assertTrue(FireOsDetector.isFireOs(app))

            FireOsDetector.resetCacheForTesting()
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Google")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "google")
            assertFalse(FireOsDetector.isFireOs(app))

            FireOsDetector.resetCacheForTesting()
            Shadows.shadowOf(app.packageManager).setSystemFeature("amazon.hardware.fire_tv", true)
            assertTrue(FireOsDetector.isFireOs(app))
        } finally {
            Shadows.shadowOf(app.packageManager).setSystemFeature("amazon.hardware.fire_tv", false)
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", originalManufacturer)
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", originalBrand)
            FireOsDetector.resetCacheForTesting()
        }
    }
}
