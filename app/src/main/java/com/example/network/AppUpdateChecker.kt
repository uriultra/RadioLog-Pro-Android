package com.example.network

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.util.FirebaseInitializer
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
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
        if (prefs.getBoolean(KEY_SIMULATE_UPDATE, false)) {
            return@withContext UpdateResult(
                isUpdateAvailable = true,
                availableVersionCode = BuildConfig.VERSION_CODE + 1,
                availableVersionName = "1.0.44",
                updateMessage = "A new version of RadioLog Pro is available. Please update the app to continue using it.",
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

        // 2. Check remote Firestore config if available
        val configPath = "app_config/version"
        try {
            val app = FirebaseInitializer.ensureInitialized(context)
            val firestore = FirebaseFirestore.getInstance(
                app,
                context.applicationContext.getString(R.string.firestore_database_id)
            )
            val doc = firestore.collection("app_config").document("version").get().await()
            if (doc != null && doc.exists()) {
                val latestCode = (doc.getLong("latest_version_code") ?: 0L).toInt()
                val minCode = (doc.getLong("min_required_version_code") ?: 0L).toInt()
                val latestName = doc.getString("latest_version_name")
                val message = doc.getString("update_message")

                if (latestCode > BuildConfig.VERSION_CODE || minCode > BuildConfig.VERSION_CODE) {
                    return@withContext UpdateResult(
                        isUpdateAvailable = true,
                        availableVersionCode = latestCode,
                        availableVersionName = latestName ?: "v$latestCode",
                        updateMessage = message ?: "A new version of RadioLog Pro is available on Google Play. Please update to continue.",
                        isMandatory = true
                    )
                }
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, configPath)
            Log.d(TAG, "Firestore update check skipped or failed: ${e.message}")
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
                    val isAvailable = availability == UpdateAvailability.UPDATE_AVAILABLE ||
                            availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    
                    val updateResult = UpdateResult(
                        isUpdateAvailable = isAvailable,
                        availableVersionCode = appUpdateInfo.availableVersionCode(),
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
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SIMULATE_UPDATE, simulate)
            .apply()
    }

    fun isSimulateUpdate(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SIMULATE_UPDATE, false)
    }
}
