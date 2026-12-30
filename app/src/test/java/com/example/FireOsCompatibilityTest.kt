package com.example

import android.app.Application
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FireOsCompatibilityTest {

    @Test
    @Config(sdk = [Build.VERSION_CODES.P])
    fun `startup helpers do not crash on Fire OS 7 API 28`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        MyApplication.ensureWebViewDirectories(app)
        NetworkMonitor.init(app)
        assertNotNull(NetworkMonitor.status.value)

        val webViewDir = File(app.cacheDir, "WebView")
        assertTrue(webViewDir.exists())
        assertTrue(!File(webViewDir, ".keep").exists())

        AdAnalyticsHelper.logAdDiagnostic(
            context = app,
            eventName = "API 28 smoke test",
            adType = "banner",
            adUnitId = "test"
        )
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `startup helpers and banner math do not crash on Fire OS 8 API 30`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        MyApplication.ensureWebViewDirectories(app)
        NetworkMonitor.init(app)
        assertNotNull(NetworkMonitor.status.value)

        val adSize = BannerAdManager.calculateAdSize(app)
        assertTrue(adSize.width >= 320)

        AdAnalyticsHelper.logAdDiagnostic(
            context = app,
            eventName = "API 30 smoke test",
            adType = "banner",
            adUnitId = "test"
        )
    }
}
