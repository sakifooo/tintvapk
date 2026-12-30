package com.example

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.android.gms.ads.ResponseInfo

object AdAnalyticsHelper {
    private const val TAG = "AdAnalyticsHelper"

    @Volatile
    private var cachedGmsAvailable: Boolean? = null

    internal fun isEmulator(): Boolean {
        val fingerprint = android.os.Build.FINGERPRINT.orEmpty().lowercase(java.util.Locale.US)
        val model = android.os.Build.MODEL.orEmpty().lowercase(java.util.Locale.US)
        val manufacturer = android.os.Build.MANUFACTURER.orEmpty().lowercase(java.util.Locale.US)
        val brand = android.os.Build.BRAND.orEmpty().lowercase(java.util.Locale.US)
        val device = android.os.Build.DEVICE.orEmpty().lowercase(java.util.Locale.US)
        val product = android.os.Build.PRODUCT.orEmpty().lowercase(java.util.Locale.US)
        val hardware = android.os.Build.HARDWARE.orEmpty().lowercase(java.util.Locale.US)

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

    internal fun isGooglePlayServicesAvailable(context: Context): Boolean {
        if (FireOsDetector.isFireOs(context)) {
            cachedGmsAvailable = false
            return false
        }
        cachedGmsAvailable?.let { return it }
        return try {
            val status = com.google.android.gms.common.GoogleApiAvailability
                .getInstance()
                .isGooglePlayServicesAvailable(context)
            val available = status == com.google.android.gms.common.ConnectionResult.SUCCESS
            cachedGmsAvailable = available
            available
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to check Google Play Services availability: ${t.message}")
            cachedGmsAvailable = false
            false
        }
    }

    private fun getDeviceType(context: Context): String {
        return when {
            RemoteAdsManager.isAndroidTv(context) -> "tv"
            RemoteAdsManager.isTablet(context) -> "tablet"
            else -> "phone"
        }
    }

    /**
     * Logs an AdMob ad lifecycle event to Firebase Analytics with standard parameters.
     */
    fun logAdEvent(
        context: Context,
        eventName: String,
        adType: String,
        adUnitId: String,
        errorCode: Int? = null,
        errorMessage: String? = null
    ) {
        if (FireOsDetector.isFireOs(context) || isEmulator() || !isGooglePlayServicesAvailable(context)) {
            Log.d(TAG, "Skipping Firebase Analytics event '$eventName': unavailable in this environment.")
            return
        }
        try {
            val deviceType = getDeviceType(context)
            val bundle = Bundle().apply {
                putString("device_type", deviceType)
                putString("ad_type", adType)
                putString("ad_unit_id", adUnitId)
                errorCode?.let { putInt("error_code", it) }
                errorMessage?.let { putString("error_message", it) }
            }
            FirebaseAnalytics.getInstance(context).logEvent(eventName, bundle)
            Log.d(TAG, "Logged Ad Event: $eventName with params: device_type=$deviceType, ad_type=$adType, ad_unit_id=$adUnitId, error_code=$errorCode, error_message=$errorMessage")
        } catch (t: Throwable) {
            Log.e(TAG, "Error logging ad event to Firebase Analytics: ${t.message}", t)
        }
    }

    /**
     * Logs detailed diagnostic information of an AdMob event to Logcat and reports to Firebase Crashlytics.
     */
    fun logAdDiagnostic(
        context: Context,
        eventName: String, // e.g. "Ad request started", "Ad loaded successfully", "Ad failed to load", "Ad shown", "Ad dismissed"
        adType: String,    // "app_open", "interstitial", or "sdk_init"
        adUnitId: String,
        errorCode: Int? = null,
        errorMessage: String? = null,
        responseInfo: ResponseInfo? = null,
        sdkInitStatus: String? = null,
        retryAttempt: Int? = null,
        stateTransition: String? = null,
        // Performance latency fields
        sdkInitStartTime: Long? = null,
        sdkInitEndTime: Long? = null,
        adRequestStartTime: Long? = null,
        adLoadedTime: Long? = null,
        adFailedTime: Long? = null,
        adShownTime: Long? = null,
        adDismissedTime: Long? = null
    ) {
        val calculatedDeviceType = RemoteAdsManager.getDeviceType(context)
        val adapterClass = responseInfo?.mediationAdapterClassName ?: "N/A"
        val resolvedSdkInitStatus = sdkInitStatus ?: MediationAdManager.sdkInitStatus.name

        val networkType = try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            if (cm != null) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    val activeNetwork = cm.activeNetwork
                    val capabilities = cm.getNetworkCapabilities(activeNetwork)
                    when {
                        capabilities == null -> "No Connection"
                        capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                        capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                        capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                        else -> "Other"
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val info = cm.activeNetworkInfo
                    @Suppress("DEPRECATION")
                    when {
                        info == null || !info.isConnected -> "No Connection"
                        info.type == android.net.ConnectivityManager.TYPE_WIFI ||
                            info.type == android.net.ConnectivityManager.TYPE_WIMAX -> "Wi-Fi"
                        info.type == android.net.ConnectivityManager.TYPE_MOBILE -> "Mobile Data"
                        info.type == android.net.ConnectivityManager.TYPE_ETHERNET -> "Ethernet"
                        else -> "Other"
                    }
                }
            } else "N/A"
        } catch (t: Throwable) {
            "Unknown"
        }

        val currentTimestamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date())

        val logMsg = buildString {
            append("========================= AdDiagnostics =========================\n")
            append("EVENT: [$eventName]\n")
            append("Timestamp: $currentTimestamp\n")
            append("Ad Type: $adType\n")
            append("Ad Unit ID: $adUnitId\n")
            append("Device Type: $calculatedDeviceType\n")
            append("Android Version: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\n")
            append("Network Type: $networkType\n")
            append("SDK Init Status: $resolvedSdkInitStatus\n")

            if (sdkInitStartTime != null) {
                append("SDK Init Start: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(sdkInitStartTime))}\n")
            }
            if (sdkInitEndTime != null) {
                append("SDK Init Completion: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(sdkInitEndTime))}\n")
            }
            if (sdkInitStartTime != null && sdkInitEndTime != null) {
                append("SDK Init Duration: ${sdkInitEndTime - sdkInitStartTime} ms\n")
            }

            if (adRequestStartTime != null) {
                append("Ad Request Start: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(adRequestStartTime))}\n")
            }
            if (adLoadedTime != null) {
                append("Ad Loaded Timestamp: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(adLoadedTime))}\n")
                if (adRequestStartTime != null) {
                    append("Total Load Duration: ${adLoadedTime - adRequestStartTime} ms\n")
                }
            }
            if (adFailedTime != null) {
                append("Ad Failed Timestamp: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(adFailedTime))}\n")
                if (adRequestStartTime != null) {
                    append("Total Load Attempt Duration: ${adFailedTime - adRequestStartTime} ms\n")
                }
            }
            if (adShownTime != null) {
                append("Ad Shown Timestamp: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(adShownTime))}\n")
            }
            if (adDismissedTime != null) {
                append("Ad Dismissed Timestamp: ${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(adDismissedTime))}\n")
            }

            if (retryAttempt != null) append("Retry Attempt Number: $retryAttempt\n")
            if (stateTransition != null) append("Ad State Transition: $stateTransition\n")
            if (errorCode != null) append("Error Code: $errorCode\n")
            if (errorMessage != null) append("Error Message: $errorMessage\n")
            append("Mediation Adapter Class: $adapterClass\n")
            append("Response Info: ${responseInfo?.toString() ?: "N/A"}\n")
            append("=================================================================")
        }

        Log.d("AdDiagnostics", logMsg)

        // 1. Log to Crashlytics custom logs
        try {
            FirebaseCrashlytics.getInstance().log(logMsg)
        } catch (t: Throwable) {
            Log.d("AdDiagnostics", "Error sending diagnostic to Crashlytics logs: ${t.message}")
        }

        // 2. Record as non-fatal exception only for non-standard errors (excluding standard No Fill code 3)
        if (errorCode != null && errorCode != 3) {
            try {
                val exceptionMessage = buildString {
                    append("Ad Diagnostic ($adType): $eventName")
                    append(" (Error: $errorCode - $errorMessage)")
                    if (sdkInitStartTime != null && sdkInitEndTime != null) append(" [Init: ${sdkInitEndTime - sdkInitStartTime}ms]")
                    if (adRequestStartTime != null && adLoadedTime != null) append(" [Load: ${adLoadedTime - adRequestStartTime}ms]")
                }
                FirebaseCrashlytics.getInstance().recordException(Exception(exceptionMessage))
            } catch (t: Throwable) {
                Log.d("AdDiagnostics", "Error recording diagnostic non-fatal exception: ${t.message}")
            }
        }
    }
}
