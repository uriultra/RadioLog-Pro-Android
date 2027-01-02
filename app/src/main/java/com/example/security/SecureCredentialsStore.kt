package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Stores sensitive external-service credentials (QRZ.com, eQSL.cc, LoTW)
 * encrypted with an Android KeyStore AES-256-GCM key in a dedicated SharedPreferences file
 * excluded from Android Auto Backup and device-to-device transfers.
 */
object SecureCredentialsStore {

    private const val TAG = "SecureCredentialsStore"
    private const val PREFS_NAME = "secure_qrz_credentials"
    private const val KEYSTORE_ALIAS = "RadioLogProQrzCredentialsKey_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_LENGTH = 12

    private const val KEY_QRZ_PASSWORD = "qrz_password_enc"
    private const val KEY_PROFILE_API_PREFIX = "profile_qrz_api_key_enc_"
    private const val KEY_EQSL_USERNAME = "eqsl_username_enc"
    private const val KEY_EQSL_PASSWORD = "eqsl_password_enc"
    private const val KEY_EQSL_QTH_NICKNAME = "eqsl_qth_nickname_enc"
    private const val KEY_LOTW_USERNAME = "lotw_username_enc"
    private const val KEY_LOTW_PASSWORD = "lotw_password_enc"
    private const val KEY_LOTW_LAST_QSL = "lotw_last_qsl_enc"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var robolectricTestKey: SecretKey? = null

    private val keystoreLock = Any()
    private val decryptedCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext ?: context
    }

    fun warmUp(context: Context) {
        init(context)
        val prefs = getPrefs(context) ?: return
        val knownKeys = setOf(
            KEY_QRZ_PASSWORD,
            KEY_EQSL_USERNAME,
            KEY_EQSL_PASSWORD,
            KEY_EQSL_QTH_NICKNAME,
            KEY_LOTW_USERNAME,
            KEY_LOTW_PASSWORD,
            KEY_LOTW_LAST_QSL
        )
        for ((key, value) in prefs.all) {
            if ((key in knownKeys || key.startsWith(KEY_PROFILE_API_PREFIX)) && value is String && value.isNotBlank()) {
                decrypt(value)
            }
        }
    }

    private fun isRobolectricTest(): Boolean {
        if (!BuildConfig.DEBUG) return false
        return try {
            Class.forName("org.robolectric.Robolectric") != null
        } catch (_: Throwable) {
            false
        }
    }

    private fun getPrefs(context: Context? = null): SharedPreferences? {
        val ctx = context?.applicationContext ?: context ?: appContext ?: return null
        if (appContext == null) {
            appContext = ctx
        }
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun getOrCreateAesKey(): SecretKey? {
        if (isRobolectricTest()) {
            return robolectricTestKey ?: synchronized(this) {
                robolectricTestKey ?: run {
                    val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    SecretKeySpec(bytes, KeyProperties.KEY_ALGORITHM_AES).also { robolectricTestKey = it }
                }
            }
        }

        return synchronized(keystoreLock) {
            try {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
                keyStore.load(null)
                if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
                    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                    keyGenerator.init(
                        KeyGenParameterSpec.Builder(
                            KEYSTORE_ALIAS,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                        )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(256)
                            .build()
                    )
                    keyGenerator.generateKey()
                }
                val entry = keyStore.getEntry(KEYSTORE_ALIAS, null)
                (entry as? KeyStore.SecretKeyEntry)?.secretKey
            } catch (e: Exception) {
                Log.e(TAG, "Unable to access AndroidKeyStore AES key: ${e.message}")
                null
            }
        }
    }

    private fun encrypt(plaintext: String): String? {
        if (plaintext.isEmpty()) return ""
        return try {
            val key = getOrCreateAesKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Encryption failed: ${e.message}")
            null
        }
    }

    private fun decrypt(encoded: String?): String {
        if (encoded.isNullOrBlank()) return ""
        decryptedCache[encoded]?.let { return it }
        return try {
            val key = getOrCreateAesKey() ?: return ""
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).also { plaintext ->
                decryptedCache[encoded] = plaintext
            }
        } catch (e: Exception) {
            Log.w(TAG, "Decryption failed (key reset or corrupted value): ${e.message}")
            ""
        }
    }

    fun getQrzPassword(context: Context? = null): String {
        val prefs = getPrefs(context) ?: return ""
        return decrypt(prefs.getString(KEY_QRZ_PASSWORD, null))
    }

    fun setQrzPassword(password: String, context: Context? = null) {
        val prefs = getPrefs(context) ?: return
        val editor = prefs.edit()
        if (password.isBlank()) {
            editor.remove(KEY_QRZ_PASSWORD)
        } else {
            val encrypted = encrypt(password) ?: return
            editor.putString(KEY_QRZ_PASSWORD, encrypted)
        }
        editor.apply()
        _version.value = _version.value + 1
    }

    fun getProfileApiKey(profileId: Int, context: Context? = null): String {
        if (profileId <= 0) return ""
        val prefs = getPrefs(context) ?: return ""
        return decrypt(prefs.getString("$KEY_PROFILE_API_PREFIX$profileId", null))
    }

    fun setProfileApiKey(profileId: Int, apiKey: String, context: Context? = null) {
        if (profileId <= 0) return
        val prefs = getPrefs(context) ?: return
        val key = "$KEY_PROFILE_API_PREFIX$profileId"
        val editor = prefs.edit()
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            editor.remove(key)
        } else {
            val encrypted = encrypt(clean) ?: return
            editor.putString(key, encrypted)
        }
        editor.apply()
        _version.value = _version.value + 1
    }

    fun removeProfileApiKey(profileId: Int, context: Context? = null) {
        if (profileId <= 0) return
        val prefs = getPrefs(context) ?: return
        prefs.edit().remove("$KEY_PROFILE_API_PREFIX$profileId").apply()
        _version.value = _version.value + 1
    }

    private fun getEncryptedValue(key: String, context: Context? = null): String {
        val prefs = getPrefs(context) ?: return ""
        return decrypt(prefs.getString(key, null))
    }

    private fun setEncryptedValue(key: String, value: String, context: Context? = null) {
        val prefs = getPrefs(context) ?: return
        val editor = prefs.edit()
        val clean = value.trim()
        if (clean.isEmpty()) {
            editor.remove(key)
        } else {
            val encrypted = encrypt(clean) ?: return
            editor.putString(key, encrypted)
        }
        editor.apply()
        _version.value = _version.value + 1
    }

    private fun setEncryptedSecret(key: String, value: String, context: Context? = null) {
        val prefs = getPrefs(context) ?: return
        val editor = prefs.edit()
        if (value.isBlank()) {
            editor.remove(key)
        } else {
            val encrypted = encrypt(value) ?: return
            editor.putString(key, encrypted)
        }
        editor.apply()
        _version.value = _version.value + 1
    }

    fun getEqslUsername(context: Context? = null): String = getEncryptedValue(KEY_EQSL_USERNAME, context)
    fun setEqslUsername(username: String, context: Context? = null) = setEncryptedValue(KEY_EQSL_USERNAME, username.uppercase(), context)

    fun getEqslPassword(context: Context? = null): String = getEncryptedValue(KEY_EQSL_PASSWORD, context)
    fun setEqslPassword(password: String, context: Context? = null) = setEncryptedSecret(KEY_EQSL_PASSWORD, password, context)

    fun getEqslQthNickname(context: Context? = null): String = getEncryptedValue(KEY_EQSL_QTH_NICKNAME, context)
    fun setEqslQthNickname(nickname: String, context: Context? = null) = setEncryptedValue(KEY_EQSL_QTH_NICKNAME, nickname, context)

    fun clearEqslCredentials(context: Context? = null) {
        val prefs = getPrefs(context) ?: return
        prefs.edit()
            .remove(KEY_EQSL_USERNAME)
            .remove(KEY_EQSL_PASSWORD)
            .remove(KEY_EQSL_QTH_NICKNAME)
            .apply()
        _version.value = _version.value + 1
    }

    fun getLotwUsername(context: Context? = null): String = getEncryptedValue(KEY_LOTW_USERNAME, context)
    fun setLotwUsername(username: String, context: Context? = null) = setEncryptedValue(KEY_LOTW_USERNAME, username, context)

    fun getLotwPassword(context: Context? = null): String = getEncryptedValue(KEY_LOTW_PASSWORD, context)
    fun setLotwPassword(password: String, context: Context? = null) = setEncryptedSecret(KEY_LOTW_PASSWORD, password, context)

    fun getLotwLastQsl(context: Context? = null): String = getEncryptedValue(KEY_LOTW_LAST_QSL, context)
    fun setLotwLastQsl(timestamp: String, context: Context? = null) = setEncryptedValue(KEY_LOTW_LAST_QSL, timestamp, context)

    fun clearLotwCredentials(context: Context? = null) {
        val prefs = getPrefs(context) ?: return
        prefs.edit()
            .remove(KEY_LOTW_USERNAME)
            .remove(KEY_LOTW_PASSWORD)
            .remove(KEY_LOTW_LAST_QSL)
            .apply()
        _version.value = _version.value + 1
    }

    fun clearAll(context: Context? = null) {
        decryptedCache.clear()
        val prefs = getPrefs(context) ?: return
        prefs.edit().clear().apply()
        _version.value = _version.value + 1
    }
}
