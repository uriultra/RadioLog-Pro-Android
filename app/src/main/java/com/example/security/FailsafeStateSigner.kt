package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import com.example.BuildConfig
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

object FailsafeStateSigner {

    private const val KEYSTORE_ALIAS = "RadioLogProFailsafeStateKey_v2"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HMAC_ALGORITHM = "HmacSHA256"
    const val KEY_STATE_SIGNATURE = "state_integrity_signature"
    const val KEY_DB_SETTINGS_SIGNATURE = "db_settings_integrity_signature"

    @Volatile
    private var robolectricTestKey: SecretKey? = null

    private val keystoreLock = Any()

    private fun isRobolectricTest(): Boolean {
        if (!BuildConfig.DEBUG) return false
        return try {
            Class.forName("org.robolectric.Robolectric") != null
        } catch (_: Throwable) {
            false
        }
    }

    fun getDeviceSalt(context: Context): String {
        return try {
            val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            androidId ?: context.packageName
        } catch (_: Exception) {
            context.packageName
        }
    }

    private fun getOrCreateHmacKey(): SecretKey? {
        if (isRobolectricTest()) {
            return robolectricTestKey ?: synchronized(this) {
                robolectricTestKey ?: run {
                    val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    SecretKeySpec(bytes, HMAC_ALGORITHM).also { robolectricTestKey = it }
                }
            }
        }

        return synchronized(keystoreLock) {
            try {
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
                (entry as? KeyStore.SecretKeyEntry)?.secretKey
            } catch (e: Exception) {
                Log.e("FailsafeStateSigner", "AndroidKeyStore HMAC key unavailable: ${e.message}")
                null
            }
        }
    }

    fun computeSignature(
        context: Context,
        hadPremium: Boolean,
        isPaused: Boolean,
        lastOnline: Long,
        lastCheck: Long,
        expirationMs: Long = -1L,
        willRenew: Boolean? = null,
        offlineStartElapsedMs: Long = -1L,
        accumulatedOfflineMs: Long = 0L,
        lastSeenWallClockMs: Long = 0L,
        lastSeenElapsedMs: Long = -1L,
        hasEverHadSub: Boolean = false
    ): String {
        val salt = getDeviceSalt(context)
        val willRenewToken = willRenew?.toString() ?: "null"
        val canonical = buildString {
            append("v=2")
            append("|hp=").append(hadPremium)
            append("|ip=").append(isPaused)
            append("|lo=").append(lastOnline)
            append("|lc=").append(lastCheck)
            append("|exp=").append(expirationMs)
            append("|wr=").append(willRenewToken)
            append("|ose=").append(offlineStartElapsedMs)
            append("|ao=").append(accumulatedOfflineMs)
            append("|lsw=").append(lastSeenWallClockMs)
            append("|lse=").append(lastSeenElapsedMs)
            append("|heh=").append(hasEverHadSub)
            append("|pkg=").append(context.packageName)
            append("|s=").append(salt)
        }
        return try {
            val secretKey = getOrCreateHmacKey() ?: return ""
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(secretKey)
            val hash = mac.doFinal(canonical.toByteArray(Charsets.UTF_8))
            hash.joinToString("") { "%02X".format(it) }
        } catch (e: Exception) {
            Log.w("FailsafeStateSigner", "Failed to compute state HMAC: ${e.message}")
            ""
        }
    }

    fun computeSignatureForPrefs(context: Context, prefs: SharedPreferences): String {
        val hadPremium = prefs.getBoolean("had_premium_before_pause", false)
        val isPaused = prefs.getBoolean("is_paused_by_failsafe", false)
        val lastOnline = prefs.getLong("last_online_timestamp", 0L)
        val lastCheck = prefs.getLong("last_subscription_check_timestamp", 0L)
        val expirationMs = prefs.getLong("subscription_expiration_ms", -1L)
        val willRenew = if (prefs.contains("subscription_will_renew")) {
            prefs.getBoolean("subscription_will_renew", true)
        } else {
            null
        }
        val offlineStartElapsedMs = prefs.getLong("offline_start_elapsed_ms", -1L)
        val accumulatedOfflineMs = prefs.getLong("accumulated_offline_ms", 0L)
        val lastSeenWallClockMs = prefs.getLong("last_seen_wall_clock_ms", 0L)
        val lastSeenElapsedMs = prefs.getLong("last_seen_elapsed_ms", -1L)
        val hasEverHadSub = prefs.getBoolean("has_ever_had_subscription", false)

        return computeSignature(
            context = context,
            hadPremium = hadPremium,
            isPaused = isPaused,
            lastOnline = lastOnline,
            lastCheck = lastCheck,
            expirationMs = expirationMs,
            willRenew = willRenew,
            offlineStartElapsedMs = offlineStartElapsedMs,
            accumulatedOfflineMs = accumulatedOfflineMs,
            lastSeenWallClockMs = lastSeenWallClockMs,
            lastSeenElapsedMs = lastSeenElapsedMs,
            hasEverHadSub = hasEverHadSub
        )
    }

    fun isSignatureValid(
        context: Context,
        prefs: SharedPreferences
    ): Boolean {
        val hadPremium = prefs.getBoolean("had_premium_before_pause", false)
        if (!hadPremium) return true

        val savedSignature = prefs.getString(KEY_STATE_SIGNATURE, null)
        if (savedSignature.isNullOrBlank()) {
            Log.w("FailsafeStateSigner", "Integrity check failed: missing signature for active offline state")
            return false
        }

        val expected = computeSignatureForPrefs(context, prefs)
        if (expected.isBlank()) {
            Log.e("FailsafeStateSigner", "Integrity check failed: unable to compute expected HMAC")
            return false
        }

        val savedBytes = savedSignature.uppercase().toByteArray(Charsets.UTF_8)
        val expectedBytes = expected.uppercase().toByteArray(Charsets.UTF_8)
        val isValid = MessageDigest.isEqual(savedBytes, expectedBytes)
        if (!isValid) {
            Log.e("FailsafeStateSigner", "Integrity check failed: State signature mismatch! File was modified externally.")
        }
        return isValid
    }

    fun isStateSignatureTampered(context: Context, prefs: SharedPreferences): Boolean {
        val savedSignature = prefs.getString(KEY_STATE_SIGNATURE, null)
        val hasTrackedState =
            prefs.getBoolean("had_premium_before_pause", false) ||
                prefs.contains("subscription_expiration_ms") ||
                !savedSignature.isNullOrBlank()
        if (!hasTrackedState) return false
        if (savedSignature.isNullOrBlank()) return prefs.getBoolean("had_premium_before_pause", false)
        val expected = computeSignatureForPrefs(context, prefs)
        if (expected.isBlank()) return true
        val savedBytes = savedSignature.uppercase().toByteArray(Charsets.UTF_8)
        val expectedBytes = expected.uppercase().toByteArray(Charsets.UTF_8)
        return !MessageDigest.isEqual(savedBytes, expectedBytes)
    }

    fun computeDbSettingsSignature(
        context: Context,
        isPremium: Boolean,
        currentLogProfileId: Int,
        themeMode: Int,
        primaryColor: Long,
        liquidGlassEnabled: Boolean,
        qrzLogSyncEnabled: Boolean
    ): String {
        val salt = getDeviceSalt(context)
        val canonical = buildString {
            append("db_v1")
            append("|p=").append(isPremium)
            append("|pid=").append(currentLogProfileId)
            append("|tm=").append(themeMode)
            append("|pc=").append(primaryColor)
            append("|lg=").append(liquidGlassEnabled)
            append("|qs=").append(qrzLogSyncEnabled)
            append("|pkg=").append(context.packageName)
            append("|s=").append(salt)
        }
        return try {
            val secretKey = getOrCreateHmacKey() ?: return ""
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(secretKey)
            val hash = mac.doFinal(canonical.toByteArray(Charsets.UTF_8))
            hash.joinToString("") { "%02X".format(it) }
        } catch (e: Exception) {
            Log.w("FailsafeStateSigner", "Failed to compute DB settings HMAC: ${e.message}")
            ""
        }
    }

    fun isDbSettingsSignatureValid(
        context: Context,
        prefs: SharedPreferences,
        isPremium: Boolean,
        currentLogProfileId: Int,
        themeMode: Int,
        primaryColor: Long,
        liquidGlassEnabled: Boolean,
        qrzLogSyncEnabled: Boolean
    ): Boolean {
        val saved = prefs.getString(KEY_DB_SETTINGS_SIGNATURE, null)
        if (saved.isNullOrBlank()) return false
        val expected = computeDbSettingsSignature(
            context = context,
            isPremium = isPremium,
            currentLogProfileId = currentLogProfileId,
            themeMode = themeMode,
            primaryColor = primaryColor,
            liquidGlassEnabled = liquidGlassEnabled,
            qrzLogSyncEnabled = qrzLogSyncEnabled
        )
        if (expected.isBlank()) return false
        return MessageDigest.isEqual(
            saved.uppercase().toByteArray(Charsets.UTF_8),
            expected.uppercase().toByteArray(Charsets.UTF_8)
        )
    }
}
