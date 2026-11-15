package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.util.Log
import com.example.BuildConfig
import java.security.MessageDigest

object AppIntegrityChecker {

    // Official release signing certificate SHA-256 fingerprint
    const val OFFICIAL_RELEASE_SHA256 = "879067EF2CD2BB2B5B79125A993FD84D180D890DC0A2091116F9C8A8A6DF4EC2"
    // Official debug keystore SHA-256 fingerprint
    const val OFFICIAL_DEBUG_SHA256 = "6FE1501185D040FF250B9A4985FA20FA43C24E93DFD1A7C6D9C8B659189657A2"

    @Volatile
    private var testTamperOverride: Boolean? = null

    fun setTamperedForTesting(tampered: Boolean?) {
        testTamperOverride = tampered
    }

    /**
     * Verifies that the APK has not been decompiled, re-signed with a pirate key,
     * or launched in a tampered debug environment in release mode.
     */
    fun isAppTampered(context: Context): Boolean {
        testTamperOverride?.let { return it }

        // In debug builds, allow normal development without production anti-tamper enforcement
        if (BuildConfig.DEBUG) return false

        try {
            // 1. Detect if release APK manifest was modified to be debuggable
            val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (isDebuggable) {
                Log.e("AppIntegrityChecker", "Integrity check failed: App is flagged debuggable in release mode")
                return true
            }

            // 2. Detect active debugger attachment (memory tampering / breakpointing licensing checks)
            if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
                Log.e("AppIntegrityChecker", "Integrity check failed: Active debugger attached")
                return true
            }

            // 3. Verify signing certificate against official developer key unless installed via Google Play
            // (Google Play App Signing re-signs AABs with Play's distribution certificate)
            if (!isInstalledFromGooglePlay(context)) {
                val signatureSha256 = getSignatureSha256(context)
                if (signatureSha256 != null) {
                    val matchesRelease = signatureSha256.equals(OFFICIAL_RELEASE_SHA256, ignoreCase = true)
                    val matchesDebug = signatureSha256.equals(OFFICIAL_DEBUG_SHA256, ignoreCase = true)
                    if (!matchesRelease && !matchesDebug) {
                        Log.e("AppIntegrityChecker", "Integrity check failed: APK signature $signatureSha256 does not match official release certificate")
                        return true
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("AppIntegrityChecker", "Error evaluating app integrity: ${e.message}")
        }

        return false
    }

    /**
     * Returns true if the package installer or initiating source is Google Play Store.
     */
    fun isInstalledFromGooglePlay(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            val packageName = context.packageName
            val googlePlayInstallers = setOf("com.android.vending", "com.google.android.feedback")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val installSource = pm.getInstallSourceInfo(packageName)
                installSource.installingPackageName in googlePlayInstallers ||
                    installSource.initiatingPackageName in googlePlayInstallers
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName) in googlePlayInstallers
            }
        } catch (_: Exception) {
            false
        }
    }

    fun getSignatureSha256(context: Context): String? {
        return try {
            val pm = context.packageManager
            val packageName = context.packageName
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                packageInfo.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                packageInfo.signatures
            }

            val firstSignature = signatures?.firstOrNull() ?: return null
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(firstSignature.toByteArray())
            digest.joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}
