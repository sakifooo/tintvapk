package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

class MyApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()

        val isFireOs = FireOsDetector.isFireOs(this)

        // Pre-create WebView cache directories and initialize optional telemetry/monitoring off the main thread
        // so Application.onCreate() stays fast and cannot trigger ActivityTaskManager launch timeouts.
        Thread {
            ensureWebViewDirectories(this@MyApplication)

            // Initialize Network connectivity monitoring safely in the background
            try {
                NetworkMonitor.init(this@MyApplication)
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "NetworkMonitor init failed: ${t.message}")
            }

            // Initialize Firebase Crashlytics custom keys safely (never crash if GMS/Firebase unavailable)
            try {
                CrashlyticsHelper.init(this@MyApplication)
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "CrashlyticsHelper init skipped: ${t.message}")
            }

            // Enable Firebase Analytics collection only on non-Fire OS real devices with Google Play Services
            try {
                if (!isFireOs && !isEmulator() && isGooglePlayServicesAvailable(this@MyApplication)) {
                    com.google.firebase.analytics.FirebaseAnalytics
                        .getInstance(this@MyApplication)
                        .setAnalyticsCollectionEnabled(true)
                }
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "FirebaseAnalytics init skipped: ${t.message}")
            }
        }.start()

        // Initialize central Remote Configuration system asynchronously
        try {
            com.example.data.RemoteConfigManager.init(this)
        } catch (t: Throwable) {
            android.util.Log.w("MyApplication", "RemoteConfigManager init failed: ${t.message}")
        }

        // Initialize remote update configuration system asynchronously
        try {
            UpdateManager.init(this)
        } catch (t: Throwable) {
            android.util.Log.w("MyApplication", "UpdateManager init failed: ${t.message}")
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100 * 1024 * 1024) // 100MB
                    .build()
            }
            .okHttpClient {
                OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    companion object {
        private fun isEmulator(): Boolean {
            val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.US)
            val model = Build.MODEL.orEmpty().lowercase(Locale.US)
            val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.US)
            val brand = Build.BRAND.orEmpty().lowercase(Locale.US)
            val device = Build.DEVICE.orEmpty().lowercase(Locale.US)
            val product = Build.PRODUCT.orEmpty().lowercase(Locale.US)
            val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.US)

            return fingerprint.startsWith("generic") ||
                fingerprint.startsWith("unknown") ||
                fingerprint.contains("emulator") ||
                model.contains("google_sdk") ||
                model.contains("emulator") ||
                model.contains("android sdk built for") ||
                manufacturer.contains("genymotion") ||
                (brand.startsWith("generic") && device.startsWith("generic")) ||
                product.contains("sdk_gphone") ||
                product.contains("sdk_google") ||
                product.contains("google_sdk") ||
                product.contains("emulator") ||
                product.contains("simulator") ||
                product.contains("vbox86") ||
                product.startsWith("cf_") ||
                device.contains("emu") ||
                hardware.contains("goldfish") ||
                hardware.contains("ranchu") ||
                hardware.contains("cutf_cvm")
        }

        private fun isGooglePlayServicesAvailable(context: Context): Boolean {
            if (FireOsDetector.isFireOs(context)) return false
            return try {
                val status = com.google.android.gms.common.GoogleApiAvailability
                    .getInstance()
                    .isGooglePlayServicesAvailable(context)
                status == com.google.android.gms.common.ConnectionResult.SUCCESS
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "Unable to check Google Play Services availability: ${t.message}")
                false
            }
        }

        fun ensureWebViewDirectories(context: Context) {
            try {
                val cache = context.cacheDir ?: return
                val basePaths = listOf(
                    "WebView",
                    "app_webview"
                )
                for (base in basePaths) {
                    val dir = java.io.File(cache, base)
                    if (!dir.exists()) {
                        dir.mkdirs()
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "ensureWebViewDirectories skipped: ${t.message}")
            }
        }
    }
}
