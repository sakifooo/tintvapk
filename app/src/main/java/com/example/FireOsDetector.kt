package com.example

import android.content.Context
import android.os.Build
import android.util.Log
import java.util.Locale

/**
 * Reliable detector for Amazon Fire OS / Fire TV devices.
 *
 * Used to completely bypass Google Mobile Ads (AdMob), mediation, remote ad config fetching,
 * and GMS-dependent analytics on Fire OS devices where Google Play Services are absent or
 * incompatible, while keeping them enabled normally on standard Android phones and Android TV.
 */
object FireOsDetector {
    private const val TAG = "FireOsDetector"

    private const val FEATURE_FIRE_TV = "amazon.hardware.fire_tv"
    private const val FEATURE_FIRE_TABLET = "amazon.hardware.fire_tablet"
    private const val FEATURE_FIRE_OS = "com.amazon.software.fireos"
    private const val FEATURE_AMAZON_TV_LAUNCHER = "com.amazon.tv.launcher"

    @Volatile
    private var cachedIsFireOs: Boolean? = null

    fun isFireOs(context: Context? = null): Boolean {
        cachedIsFireOs?.let { return it }

        val detected = evaluateIsFireOs(context)
        // Cache only once we had a Context to inspect PackageManager system features,
        // or immediately if Build properties already confirm Amazon Fire OS.
        if (detected || context != null) {
            cachedIsFireOs = detected
        }
        return detected
    }

    private fun evaluateIsFireOs(context: Context?): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.US)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.US)
        val model = Build.MODEL.orEmpty().uppercase(Locale.US)
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.US)
        val display = Build.DISPLAY.orEmpty().lowercase(Locale.US)

        if (manufacturer.contains("amazon") || brand.contains("amazon")) {
            return true
        }
        if (fingerprint.contains("amazon/") || fingerprint.contains("fireos") || display.contains("fireos")) {
            return true
        }
        if ((model.startsWith("AFT") || model.startsWith("KF")) &&
            (fingerprint.contains("amazon") || manufacturer.contains("lab126") || brand.contains("kindle"))
        ) {
            return true
        }

        if (context != null) {
            try {
                val pm = context.packageManager
                if (pm.hasSystemFeature(FEATURE_FIRE_TV) ||
                    pm.hasSystemFeature(FEATURE_FIRE_TABLET) ||
                    pm.hasSystemFeature(FEATURE_FIRE_OS) ||
                    pm.hasSystemFeature(FEATURE_AMAZON_TV_LAUNCHER)
                ) {
                    return true
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to inspect system features for Fire OS detection: ${t.message}")
            }
        }

        return false
    }

    internal fun resetCacheForTesting() {
        cachedIsFireOs = null
    }
}
