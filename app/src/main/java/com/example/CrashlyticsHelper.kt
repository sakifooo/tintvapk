package com.example

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics

object CrashlyticsHelper {
    private const val TAG = "CrashlyticsHelper"

    fun init(context: Context) {
        try {
            val crashlytics = FirebaseCrashlytics.getInstance()
            
            // 1. Device type
            val deviceType = when {
                isAndroidTv(context) -> "Android TV"
                isTablet(context) -> "Tablet"
                else -> "Phone"
            }
            crashlytics.setCustomKey("device_type", deviceType)

            // 2. Android version
            crashlytics.setCustomKey("android_version", Build.VERSION.RELEASE)
            crashlytics.setCustomKey("sdk_int", Build.VERSION.SDK_INT)

            // 3. Device model
            val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
            crashlytics.setCustomKey("device_model", deviceModel)

            // 4. App version
            var appVersion = "unknown"
            try {
                val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                appVersion = packageInfo.versionName ?: "unknown"
            } catch (t: Throwable) {
                Log.e(TAG, "Error getting app version name", t)
            }
            crashlytics.setCustomKey("app_version", appVersion)

            Log.d(TAG, "Crashlytics initialized with keys: device_type=$deviceType, android_version=${Build.VERSION.RELEASE}, device_model=$deviceModel, app_version=$appVersion")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize custom keys for Crashlytics", t)
        }
    }

    fun recordNonFatal(throwable: Throwable) {
        try {
            FirebaseCrashlytics.getInstance().recordException(throwable)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to record non-fatal exception to Crashlytics", t)
        }
    }

    private fun isAndroidTv(context: Context): Boolean {
        val pm = context.packageManager
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
        val isTvMode = uiModeManager?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        return isTvMode ||
            pm.hasSystemFeature("android.software.leanback") ||
            pm.hasSystemFeature("amazon.hardware.fire_tv") ||
            pm.hasSystemFeature("android.hardware.type.television") ||
            pm.hasSystemFeature("com.google.android.tv")
    }

    private fun isTablet(context: Context): Boolean {
        val metrics = context.resources.displayMetrics
        val density = if (metrics.density > 0f) metrics.density else 1f
        val smallestWidthDp = minOf(metrics.widthPixels / density, metrics.heightPixels / density)
        val screenLayout = context.resources.configuration.screenLayout
        val isLargeScreen = (screenLayout and android.content.res.Configuration.SCREENLAYOUT_SIZE_MASK) >=
            android.content.res.Configuration.SCREENLAYOUT_SIZE_LARGE
        return smallestWidthDp >= 600 || isLargeScreen
    }
}
