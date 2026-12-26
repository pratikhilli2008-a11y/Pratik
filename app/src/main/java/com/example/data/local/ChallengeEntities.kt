package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "challenge_meta")
data class ChallengeMetaEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val startDateEpochDay: Long,
    val bestStreakDays: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

/**
 * Each confirmed deposit stores a salted HMAC [slotToken] as the primary key
 * (guaranteeing uniqueness without exposing raw rupee amounts in SQLite)
 * and a UNIQUE [depositEpochDay] index (enforcing at most one deposit per day).
 */
@Entity(
    tableName = "saved_entries",
    indices = [Index(value = ["depositEpochDay"], unique = true)]
)
data class SavedEntryEntity(
    @PrimaryKey val slotToken: String,
    val depositEpochDay: Long,
    val dayNumber: Int,
    val encryptedPayload: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Tracks missed calendar days and escalating consecutive-day penalties
 * (1st missed day = ₹10, 2nd consecutive = ₹20, 3rd = ₹30, ...).
 */
@Entity(tableName = "missed_days")
data class MissedDayEntity(
    @PrimaryKey val epochDay: Long,
    val consecutiveIndex: Int,
    val penaltyAmount: Int,
    val isSettled: Boolean = false,
    val settledAtMillis: Long? = null
)
