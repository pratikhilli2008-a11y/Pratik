package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChallengeDao {

    @Query("SELECT * FROM challenge_meta WHERE id = 1")
    fun observeMeta(): Flow<ChallengeMetaEntity?>

    @Query("SELECT * FROM challenge_meta WHERE id = 1")
    suspend fun getMeta(): ChallengeMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: ChallengeMetaEntity)

    @Query("SELECT * FROM saved_entries ORDER BY depositEpochDay ASC")
    fun observeSavedEntries(): Flow<List<SavedEntryEntity>>

    @Query("SELECT * FROM saved_entries ORDER BY depositEpochDay ASC")
    suspend fun getSavedEntries(): List<SavedEntryEntity>

    @Query("SELECT COUNT(*) FROM saved_entries WHERE slotToken = :slotToken")
    suspend fun countBySlotToken(slotToken: String): Int

    @Query("SELECT COUNT(*) FROM saved_entries WHERE depositEpochDay = :epochDay")
    suspend fun countByEpochDay(epochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSavedEntry(entry: SavedEntryEntity)

    @Query("SELECT * FROM missed_days ORDER BY epochDay DESC")
    fun observeMissedDays(): Flow<List<MissedDayEntity>>

    @Query("SELECT * FROM missed_days ORDER BY epochDay ASC")
    suspend fun getMissedDays(): List<MissedDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissedDays(days: List<MissedDayEntity>)

    @Query("DELETE FROM missed_days WHERE epochDay IN (:epochDays)")
    suspend fun deleteMissedDaysByEpochDay(epochDays: List<Long>)

    @Query("UPDATE missed_days SET isSettled = 1, settledAtMillis = :settledAt WHERE isSettled = 0")
    suspend fun markAllPendingPenaltiesSettled(settledAt: Long)

    @Query("DELETE FROM challenge_meta")
    suspend fun deleteAllMeta()

    @Query("DELETE FROM saved_entries")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM missed_days")
    suspend fun deleteAllMissedDays()

    @Transaction
    suspend fun recordDepositAtomically(entry: SavedEntryEntity, newBestStreak: Int) {
        insertSavedEntry(entry)
        val meta = getMeta()
        if (meta != null && newBestStreak > meta.bestStreakDays) {
            upsertMeta(meta.copy(bestStreakDays = newBestStreak))
        }
    }

    @Transaction
    suspend fun wipeAll() {
        deleteAllEntries()
        deleteAllMissedDays()
        deleteAllMeta()
    }
}
