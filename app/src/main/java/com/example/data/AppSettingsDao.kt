package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun getSettings(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsSync(): AppSettings?

    @Query("SELECT isPremium FROM app_settings WHERE id = 1")
    suspend fun getIsPremiumSync(): Boolean?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: AppSettings)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSettingsIgnore(settings: AppSettings): Long
    
    @Update
    suspend fun updateSettings(settings: AppSettings)

    @Query("UPDATE app_settings SET isPremium = :isPremium WHERE id = 1")
    suspend fun updateIsPremium(isPremium: Boolean): Int

    @Query("UPDATE app_settings SET themeMode = :themeMode WHERE id = 1")
    suspend fun updateThemeMode(themeMode: Int): Int

    @Query("UPDATE app_settings SET liquidGlassEnabled = 0, primaryColor = :defaultColor, themeMode = 1 WHERE id = 1")
    suspend fun resetPremiumThemeAndDesign(defaultColor: Long = DEFAULT_PRIMARY_COLOR): Int

    @Query("UPDATE app_settings SET hasAcceptedPrivacyPolicy = :accepted WHERE id = 1")
    suspend fun updateHasAcceptedPrivacyPolicy(accepted: Boolean): Int

    @Query("UPDATE app_settings SET currentLogProfileId = :profileId WHERE id = 1")
    suspend fun updateCurrentLogProfileId(profileId: Int): Int

    @Query("UPDATE app_settings SET currentLogProfileId = :profileId, hasAcceptedPrivacyPolicy = 1 WHERE id = 1")
    suspend fun recoverSetupState(profileId: Int): Int

    @Query("DELETE FROM app_settings")
    suspend fun deleteAll()
}
