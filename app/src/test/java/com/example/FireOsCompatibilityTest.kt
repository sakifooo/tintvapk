package com.example

import android.app.Application
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `Fire OS disables AdMob, mediation, RemoteAdsManager, and banner creation completely`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val originalManufacturer = Build.MANUFACTURER
        val originalBrand = Build.BRAND
        try {
            FireOsDetector.resetCacheForTesting()
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Amazon")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "Amazon")

            assertTrue(FireOsDetector.isFireOs(app))

            MediationAdManager.init(app)
            assertTrue(MediationAdManager.isDisabledOnDevice)
            assertFalse(MediationAdManager.isSdkInitialized())

            RemoteAdsManager.init(app)
            assertFalse(RemoteAdsManager.isAdsEnabled())
            assertFalse(RemoteAdsManager.isBannerEnabled(app))
            assertFalse(RemoteAdsManager.isInterstitialEnabled(app))
            assertFalse(RemoteAdsManager.isAppOpenEnabled(app))

            assertFalse(BannerAdManager.isBannerEnabled(app))
            assertNull(BannerAdManager.createAndLoadBannerView(app))
            assertFalse(AdAnalyticsHelper.isGooglePlayServicesAvailable(app))
        } finally {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", originalManufacturer)
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", originalBrand)
            FireOsDetector.resetCacheForTesting()
        }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `Fire TV system feature is detected as Fire OS`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        try {
            FireOsDetector.resetCacheForTesting()
            Shadows.shadowOf(app.packageManager).setSystemFeature("amazon.hardware.fire_tv", true)
            assertTrue(FireOsDetector.isFireOs(app))
        } finally {
            Shadows.shadowOf(app.packageManager).setSystemFeature("amazon.hardware.fire_tv", false)
            FireOsDetector.resetCacheForTesting()
        }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `standard Android phone and Android TV keep AdMob IDs and ad flags enabled`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val originalManufacturer = Build.MANUFACTURER
        val originalBrand = Build.BRAND
        try {
            FireOsDetector.resetCacheForTesting()
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Google")
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", "google")
            ReflectionHelpers.setField(RemoteAdsManager, "disabledOnDevice", false)
            ReflectionHelpers.setField(RemoteAdsManager, "adsEnabled", true)
            ReflectionHelpers.setField(MediationAdManager, "isDisabledOnDevice", false)

            assertFalse(FireOsDetector.isFireOs(app))
            assertTrue(RemoteAdsManager.isAdsEnabled())
            assertTrue(RemoteAdsManager.isBannerEnabled(app))
            assertTrue(RemoteAdsManager.isInterstitialEnabled(app))
            assertTrue(RemoteAdsManager.isAppOpenEnabled(app))
            assertTrue(BannerAdManager.isBannerEnabled(app))
            assertEquals("ca-app-pub-4402921387999545~7695131497", RemoteAdsManager.getAppId())
            assertEquals("ca-app-pub-4402921387999545/8164635863", RemoteAdsManager.getBannerId())
            assertEquals("ca-app-pub-4402921387999545/5552449815", RemoteAdsManager.getInterstitialId())
            assertEquals("ca-app-pub-4402921387999545/5065218868", RemoteAdsManager.getAppOpenId())
        } finally {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", originalManufacturer)
            ReflectionHelpers.setStaticField(Build::class.java, "BRAND", originalBrand)
            FireOsDetector.resetCacheForTesting()
        }
    }
}
