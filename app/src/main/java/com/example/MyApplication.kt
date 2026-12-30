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
        
        // Pre-create WebView cache directories to prevent Chromium opendir errors on startup.
        // We set wide permissions (read, write, execute for all) so that the isolated/sandboxed WebView renderer
        // processes can read and write to these cache folders without permission issues.
        ensureWebViewDirectories(this)
        
        // Safely initialize ad managers and lifecycle tracking
        try {
            MediationAdManager.init(this)
        } catch (t: Throwable) {
            android.util.Log.w("MyApplication", "MediationAdManager init failed: ${t.message}")
        }
        
        // Initialize Firebase Crashlytics custom keys
        try {
            CrashlyticsHelper.init(this)
        } catch (t: Throwable) {
            android.util.Log.w("MyApplication", "CrashlyticsHelper init failed: ${t.message}")
        }

        // Enable Firebase Analytics collection only on real devices with Google Play Services
        Thread {
            try {
                if (!AdAnalyticsHelper.isEmulator() &&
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

        // Initialize Network connectivity monitoring
        NetworkMonitor.init(this)
        
        // Initialize central Remote Configuration system (Config, Categories, Channels, Live Matches, Ads, Update, Menu, Messages, Settings)
        com.example.data.RemoteConfigManager.init(this)

        // Initialize remote update configuration system
        UpdateManager.init(this)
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
