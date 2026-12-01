package com.example.network

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

object AppUpdateChecker {
    private const val TAG = "AppUpdateChecker"
    private const val PREFS_NAME = "app_update_prefs"
    private const val KEY_SIMULATE_UPDATE = "simulate_update_available"

    data class UpdateResult(
        val isUpdateAvailable: Boolean,
        val availableVersionCode: Int = 0,
        val availableVersionName: String? = null,
        val updateMessage: String? = null,
        val isMandatory: Boolean = true
    )

    suspend fun checkForUpdate(context: Context): UpdateResult = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (BuildConfig.DEBUG && prefs.getBoolean(KEY_SIMULATE_UPDATE, false)) {
            val nextVersionCode = BuildConfig.VERSION_CODE + 1
            val parts = BuildConfig.VERSION_NAME.split(".")
            val nextVersionName = if (parts.size == 3) {
                "${parts[0]}.${parts[1]}.${(parts[2].toIntOrNull() ?: 0) + 1}"
            } else {
                "1.0.$nextVersionCode"
            }
            return@withContext UpdateResult(
                isUpdateAvailable = true,
                availableVersionCode = nextVersionCode,
                availableVersionName = nextVersionName,
                updateMessage = "A new version of RadioLog Pro ($nextVersionName) is available on Google Play. Please update now to continue using the app.",
                isMandatory = true
            )
        }

        // 1. Check Google Play In-App Updates
        try {
            val playUpdate = checkGooglePlayUpdate(context)
            if (playUpdate.isUpdateAvailable) {
                return@withContext playUpdate
            }
        } catch (e: Exception) {
            Log.d(TAG, "Play Core update check skipped or failed: ${e.message}")
        }

        return@withContext UpdateResult(isUpdateAvailable = false)
    }

    private suspend fun checkGooglePlayUpdate(context: Context): UpdateResult =
        suspendCancellableCoroutine { continuation ->
            try {
                val appUpdateManager = AppUpdateManagerFactory.create(context)
                val appUpdateInfoTask = appUpdateManager.appUpdateInfo
                appUpdateInfoTask.addOnSuccessListener { appUpdateInfo: AppUpdateInfo ->
                    val availability = appUpdateInfo.updateAvailability()
                    val availableCode = appUpdateInfo.availableVersionCode()
                    val isAvailable = (availability == UpdateAvailability.UPDATE_AVAILABLE && availableCode > BuildConfig.VERSION_CODE) ||
                            availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    
                    val updateResult = UpdateResult(
                        isUpdateAvailable = isAvailable,
                        availableVersionCode = availableCode,
                        updateMessage = "A new version of RadioLog Pro is available on Google Play. Please update now to continue using the app.",
                        isMandatory = true
                    )
                    continuation.resume(updateResult)
                }.addOnFailureListener { e ->
                    Log.d(TAG, "Play update check failure: ${e.message}")
                    continuation.resume(UpdateResult(isUpdateAvailable = false))
                }
            } catch (e: Exception) {
                Log.d(TAG, "Play update manager creation error: ${e.message}")
                continuation.resume(UpdateResult(isUpdateAvailable = false))
            }
        }

    fun openPlayStore(context: Context) {
        val packageName = context.packageName
        try {
            val marketUri = Uri.parse("market://details?id=$packageName")
            val intent = Intent(Intent.ACTION_VIEW, marketUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val webUri = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            val intent = Intent(Intent.ACTION_VIEW, webUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun setSimulateUpdate(context: Context, simulate: Boolean) {
        if (!BuildConfig.DEBUG) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SIMULATE_UPDATE, simulate)
            .apply()
    }

    fun isSimulateUpdate(context: Context): Boolean {
        if (!BuildConfig.DEBUG) return false
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SIMULATE_UPDATE, false)
    }
}
