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

    // Official release upload signing certificate SHA-256 fingerprint (rotated Nov 2026)
    const val OFFICIAL_RELEASE_SHA256 = "E35FA8CFE88790CEE31B18C01D44BC9B6202A2B3A280D8A24BF53E085CF5569F"

    // Google Play App Signing distribution certificate SHA-256 fingerprint (from Play Console -> App integrity -> Play App Signing -> Settings).
    // Once populated, certificate pinning is strictly enforced for ALL installs including Google Play Store installs.
    const val OFFICIAL_PLAY_APP_SIGNING_SHA256 = ""

    @Volatile
    private var testTamperOverride: Boolean? = null

    fun setTamperedForTesting(tampered: Boolean?) {
        if (!BuildConfig.DEBUG) return
        testTamperOverride = tampered
    }

    /**
     * Verifies that the APK has not been decompiled, re-signed with an unauthorized key,
     * or launched in a tampered debug environment in release mode.
     * Fails closed on verification errors in release builds.
     */
    fun isAppTampered(context: Context): Boolean {
        if (BuildConfig.DEBUG) {
            testTamperOverride?.let { return it }
            return false
        }

        return try {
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

            // 3. Verify signing certificate against official release / Play App Signing keys
            val signatureSha256 = getSignatureSha256(context)
            if (signatureSha256.isNullOrBlank()) {
                Log.e("AppIntegrityChecker", "Integrity check failed: Could not read APK signing certificate")
                return true
            }

            val normalizedPlayCert = OFFICIAL_PLAY_APP_SIGNING_SHA256.replace(":", "").trim().uppercase()
            val allowedCerts = buildSet {
                add(OFFICIAL_RELEASE_SHA256.replace(":", "").trim().uppercase())
                if (normalizedPlayCert.isNotBlank()) {
                    add(normalizedPlayCert)
                }
            }

            val matchesOfficialCert = allowedCerts.any { it.equals(signatureSha256, ignoreCase = true) }
            if (!matchesOfficialCert) {
                val allowUnpinnedPlayStore = normalizedPlayCert.isBlank() && isInstalledFromGooglePlay(context)
                if (!allowUnpinnedPlayStore) {
                    Log.e("AppIntegrityChecker", "Integrity check failed: APK signature does not match official release certificate")
                    return true
                }
            }

            false
        } catch (e: Exception) {
            Log.e("AppIntegrityChecker", "Integrity check failed closed due to error: ${e.message}")
            true
        }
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
