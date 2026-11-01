package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LogProfileDao {
    @Query("SELECT * FROM log_profiles")
    fun getAllLogProfiles(): Flow<List<LogProfile>>

    @Query("SELECT * FROM log_profiles")
    suspend fun getAllLogProfilesSync(): List<LogProfile>

    @Query("SELECT * FROM log_profiles WHERE id = :id")
    fun getLogProfile(id: Int): Flow<LogProfile?>

    @Query("SELECT * FROM log_profiles WHERE id = :id")
    suspend fun getLogProfileSync(id: Int): LogProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogProfile(logProfile: LogProfile): Long

    @Update
    suspend fun updateLogProfile(logProfile: LogProfile)

    @Delete
    suspend fun deleteLogProfile(logProfile: LogProfile)
    @Query("DELETE FROM log_profiles")
    suspend fun deleteAll()
}
