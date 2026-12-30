package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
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
                if (!isFireOs &&
                    !AdAnalyticsHelper.isEmulator() &&
                    AdAnalyticsHelper.isGooglePlayServicesAvailable(this@MyApplication)
                ) {
                    com.google.firebase.analytics.FirebaseAnalytics
                        .getInstance(this@MyApplication)
                        .setAnalyticsCollectionEnabled(true)
                }
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "FirebaseAnalytics init skipped: ${t.message}")
            }
        }.start()

        // Completely skip AdMob, mediation, and RemoteAdsManager on Amazon Fire OS / Fire TV devices.
        // Standard Android phones and standard Android TV devices continue initializing AdMob normally.
        if (isFireOs) {
            android.util.Log.i("MyApplication", "Fire OS detected: skipping AdMob, mediation, and RemoteAdsManager initialization.")
        } else {
            try {
                MediationAdManager.init(this)
            } catch (t: Throwable) {
                android.util.Log.w("MyApplication", "MediationAdManager init failed: ${t.message}")
            }
        }

        // Initialize central Remote Configuration system asynchronously (Config, Categories, Channels, Live Matches, Update, Menu, Messages, Settings)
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
        fun ensureWebViewDirectories(context: android.content.Context) {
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
