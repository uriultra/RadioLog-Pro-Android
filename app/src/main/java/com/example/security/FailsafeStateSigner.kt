package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.util.Log
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

object FailsafeStateSigner {

    private const val KEYSTORE_ALIAS = "RadioLogProFailsafeStateKey"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HMAC_ALGORITHM = "HmacSHA256"
    const val KEY_STATE_SIGNATURE = "state_integrity_signature"

    fun getDeviceSalt(context: Context): String {
        return try {
            val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            androidId ?: context.packageName
        } catch (_: Exception) {
            context.packageName
        }
    }

    private fun getSecretKeyBytes(context: Context): ByteArray {
        val deviceSalt = getDeviceSalt(context)
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
            keyStore.load(null)
            if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
                keyGen.init(
                    KeyGenParameterSpec.Builder(
                        KEYSTORE_ALIAS,
                        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                    ).build()
                )
                keyGen.generateKey()
            }
            val entry = keyStore.getEntry(KEYSTORE_ALIAS, null)
            if (entry is KeyStore.SecretKeyEntry) {
                entry.secretKey.encoded ?: deriveKeyFromSalt(deviceSalt, context.packageName)
            } else {
                deriveKeyFromSalt(deviceSalt, context.packageName)
            }
        } catch (_: Exception) {
            deriveKeyFromSalt(deviceSalt, context.packageName)
        }
    }

    private fun deriveKeyFromSalt(salt: String, pkg: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest("$salt:$pkg:RadioLogProSecretStateSeed_v1".toByteArray(Charsets.UTF_8))
    }

    fun computeSignature(
        context: Context,
        hadPremium: Boolean,
        isPaused: Boolean,
        lastOnline: Long,
        lastCheck: Long
    ): String {
        val salt = getDeviceSalt(context)
        val canonical = "hp=$hadPremium|ip=$isPaused|lo=$lastOnline|lc=$lastCheck|s=$salt"
        return try {
            val keyBytes = getSecretKeyBytes(context)
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(SecretKeySpec(keyBytes, HMAC_ALGORITHM))
            val hash = mac.doFinal(canonical.toByteArray(Charsets.UTF_8))
            hash.joinToString("") { "%02X".format(it) }
        } catch (e: Exception) {
            Log.w("FailsafeStateSigner", "Failed to compute state HMAC: ${e.message}")
            ""
        }
    }

    fun isSignatureValid(
        context: Context,
        prefs: SharedPreferences
    ): Boolean {
        val hadPremium = prefs.getBoolean("had_premium_before_pause", false)
        // If user never had premium, no valid signature is required yet
        if (!hadPremium) return true

        val savedSignature = prefs.getString(KEY_STATE_SIGNATURE, null)
        if (savedSignature.isNullOrBlank()) {
            Log.w("FailsafeStateSigner", "Integrity check failed: missing signature for active offline state")
            return false
        }

        val isPaused = prefs.getBoolean("is_paused_by_failsafe", false)
        val lastOnline = prefs.getLong("last_online_timestamp", 0L)
        val lastCheck = prefs.getLong("last_subscription_check_timestamp", 0L)

        val expected = computeSignature(
            context = context,
            hadPremium = hadPremium,
            isPaused = isPaused,
            lastOnline = lastOnline,
            lastCheck = lastCheck
        )

        val isValid = savedSignature.equals(expected, ignoreCase = true)
        if (!isValid) {
            Log.e("FailsafeStateSigner", "Integrity check failed: State signature mismatch! File was modified externally.")
        }
        return isValid
    }
}
