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
    @Query("SELECT * FROM qsos WHERE logProfileId = :logProfileId ORDER BY startDate DESC, id DESC")
    fun getQsosForProfile(logProfileId: Int): Flow<List<Qso>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQso(qso: Qso): Long

    @Update
    suspend fun updateQso(qso: Qso)

    @Delete
    suspend fun deleteQso(qso: Qso)

    @Query("DELETE FROM qsos")
    suspend fun deleteAll()

    @Query("SELECT * FROM qsos WHERE logProfileId = :logProfileId ORDER BY startDate DESC, id DESC")
    suspend fun getQsosForProfileSync(logProfileId: Int): List<Qso>

    @Query("DELETE FROM qsos WHERE logProfileId = :logProfileId")
    suspend fun deleteQsosForProfile(logProfileId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQsos(qsos: List<Qso>)

    @Query("UPDATE qsos SET qrzSyncPending = 0 WHERE id = :id")
    suspend fun markQrzSynced(id: Int)

    @Query("SELECT * FROM qsos WHERE logProfileId = :logProfileId AND qrzSyncPending = 1 ORDER BY startDate ASC, id ASC")
    suspend fun getPendingQrzSyncQsos(logProfileId: Int): List<Qso>

    @Query("SELECT COUNT(*) FROM qsos WHERE logProfileId = :logProfileId AND qrzSyncPending = 1")
    fun getPendingQrzSyncCount(logProfileId: Int): Flow<Int>

    @Query("SELECT * FROM qsos ORDER BY startDate DESC, id DESC")
    suspend fun getAllQsosSync(): List<Qso>

    @Query("DELETE FROM qsos WHERE id IN (:ids)")
    suspend fun deleteQsosByIds(ids: List<Int>)

    @Query("UPDATE qsos SET logProfileId = :targetProfileId WHERE id IN (:ids)")
    suspend fun moveQsosToProfile(ids: List<Int>, targetProfileId: Int)
}
