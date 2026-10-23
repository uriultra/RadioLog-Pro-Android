package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QsoDao {
    @Query("SELECT * FROM qsos WHERE logProfileId = :logProfileId ORDER BY startDate DESC")
    fun getQsosForProfile(logProfileId: Int): Flow<List<Qso>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQso(qso: Qso)

    @Update
    suspend fun updateQso(qso: Qso)

    @Delete
    suspend fun deleteQso(qso: Qso)

    @Query("DELETE FROM qsos")
    suspend fun deleteAll()

    @Query("SELECT * FROM qsos WHERE logProfileId = :logProfileId ORDER BY startDate DESC")
    suspend fun getQsosForProfileSync(logProfileId: Int): List<Qso>

    @Query("DELETE FROM qsos WHERE logProfileId = :logProfileId")
    suspend fun deleteQsosForProfile(logProfileId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQsos(qsos: List<Qso>)
}
