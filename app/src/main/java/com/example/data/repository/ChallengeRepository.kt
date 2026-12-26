package com.example.data.repository

import com.example.data.local.ChallengeDao
import com.example.data.local.ChallengeMetaEntity
import com.example.data.local.LocalDayClock
import com.example.data.local.MissedDayEntity
import com.example.data.local.SavedEntryEntity
import com.example.data.security.SecurityVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface DepositResult {
    data class Success(val amount: Int, val dayNumber: Int, val completedChallenge: Boolean) : DepositResult
    data object AlreadyDepositedToday : DepositResult
    data object DuplicateNumber : DepositResult
    data object ChallengeAlreadyComplete : DepositResult
    data object InvalidAmount : DepositResult
    data class Error(val message: String) : DepositResult
}

enum class MatrixCellStatus {
    SAVED_SEALED,
    MISSED,
    TODAY_OPEN,
    TODAY_SAVED,
    UPCOMING
}

data class MatrixCell(
    val index: Int,
    val status: MatrixCellStatus,
    val epochDay: Long
)

data class DepositHistoryItem(
    val dayNumber: Int,
    val amount: Int,
    val epochDay: Long,
    val timestampMillis: Long
)

data class ChallengeSnapshot(
    val isStarted: Boolean,
    val isComplete: Boolean,
    val startDateEpochDay: Long,
    val todayEpochDay: Long,
    val completedCount: Int,
    val remainingCount: Int,
    val currentDayNumber: Int,
    val hasDepositedToday: Boolean,
    val availableNumbers: List<Int>,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val missedDays: List<MissedDayEntity>,
    val pendingPenaltyAmount: Int,
    val settledPenaltyAmount: Int,
    val totalPenaltyAmount: Int,
    val nextMissedPenaltyAmount: Int,
    val matrixCells: List<MatrixCell>,
    val isHardwareKeystoreActive: Boolean,
    /**
     * Strictly null until [completedCount] == 365.
     */
    val unlockedTotalPrincipal: Int?,
    /**
     * Strictly empty until [completedCount] == 365.
     */
    val unlockedHistory: List<DepositHistoryItem>
)

class ChallengeRepository(
    private val dao: ChallengeDao,
    private val securityVault: SecurityVault
) {

    fun observeSnapshot(todayEpochDayProvider: () -> Long): Flow<ChallengeSnapshot> {
        return combine(
            dao.observeMeta(),
            dao.observeSavedEntries(),
            dao.observeMissedDays()
        ) { meta, entries, missed ->
            val today = todayEpochDayProvider()
            buildSnapshot(meta, entries, missed, today)
        }.flowOn(Dispatchers.Default)
    }

    suspend fun startChallenge(todayEpochDay: Long = LocalDayClock.todayEpochDay()) =
        withContext(Dispatchers.IO) {
            if (dao.getMeta() == null) {
                dao.upsertMeta(
                    ChallengeMetaEntity(
                        startDateEpochDay = todayEpochDay,
                        bestStreakDays = 0,
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }

    /**
     * Scans all calendar days from [startDateEpochDay] up to yesterday inclusive
     * and records any missing deposit days with escalating consecutive penalties:
     * Day 1 missed = ₹10, Day 2 consecutive = ₹20, Day 3 consecutive = ₹30, etc.
     */
    suspend fun syncMissedDays(todayEpochDay: Long = LocalDayClock.todayEpochDay()) =
        withContext(Dispatchers.IO) {
            val meta = dao.getMeta() ?: return@withContext
            val entries = dao.getSavedEntries()
            if (entries.size >= CHALLENGE_TOTAL_DAYS) return@withContext

            val savedEpochDays = entries.mapTo(HashSet()) { it.depositEpochDay }
            val existingMissedByDay = dao.getMissedDays().associateBy { it.epochDay }

            val computedMissed = mutableListOf<MissedDayEntity>()
            var consecutiveMiss = 0
            val lastCheckDay = todayEpochDay - 1L

            if (lastCheckDay >= meta.startDateEpochDay) {
                var day = meta.startDateEpochDay
                while (day <= lastCheckDay) {
                    if (day in savedEpochDays) {
                        consecutiveMiss = 0
                    } else {
                        consecutiveMiss += 1
                        val existing = existingMissedByDay[day]
                        val penalty = consecutiveMiss * PENALTY_STEP_RUPEES
                        computedMissed.add(
                            MissedDayEntity(
                                epochDay = day,
                                consecutiveIndex = consecutiveMiss,
                                penaltyAmount = penalty,
                                isSettled = existing?.isSettled ?: false,
                                settledAtMillis = existing?.settledAtMillis
                            )
                        )
                    }
                    day += 1L
                }
            }

            // Avoid redundant DB writes when state is already synchronized
            val computedDaysSet = computedMissed.mapTo(HashSet()) { it.epochDay }
            val staleDays = existingMissedByDay.keys.filter { it !in computedDaysSet }
            if (staleDays.isNotEmpty()) {
                dao.deleteMissedDaysByEpochDay(staleDays)
            }

            val changedOrNew = computedMissed.filter { next ->
                val prev = existingMissedByDay[next.epochDay]
                prev == null ||
                    prev.consecutiveIndex != next.consecutiveIndex ||
                    prev.penaltyAmount != next.penaltyAmount
            }
            if (changedOrNew.isNotEmpty()) {
                dao.upsertMissedDays(changedOrNew)
            }
        }

    suspend fun recordDeposit(
        amount: Int,
        todayEpochDay: Long = LocalDayClock.todayEpochDay()
    ): DepositResult = withContext(Dispatchers.IO) {
        if (amount !in 1..CHALLENGE_TOTAL_DAYS) {
            return@withContext DepositResult.InvalidAmount
        }

        try {
            val meta = dao.getMeta() ?: ChallengeMetaEntity(
                startDateEpochDay = todayEpochDay,
                bestStreakDays = 0
            ).also { dao.upsertMeta(it) }

            // Ensure missed days before today are synced before logging today's deposit
            syncMissedDays(todayEpochDay)

            val entries = dao.getSavedEntries()
            if (entries.size >= CHALLENGE_TOTAL_DAYS) {
                return@withContext DepositResult.ChallengeAlreadyComplete
            }

            if (dao.countByEpochDay(todayEpochDay) > 0) {
                return@withContext DepositResult.AlreadyDepositedToday
            }

            val slotToken = securityVault.slotTokenFor(amount)
            if (dao.countBySlotToken(slotToken) > 0) {
                return@withContext DepositResult.DuplicateNumber
            }

            val now = System.currentTimeMillis()
            val newDayNumber = entries.size + 1
            val payloadJson = JSONObject().apply {
                put("amount", amount)
                put("dayNumber", newDayNumber)
                put("epochDay", todayEpochDay)
                put("timestampMillis", now)
            }.toString()

            val encryptedPayload = securityVault.encryptPayload(payloadJson)
            val newEntry = SavedEntryEntity(
                slotToken = slotToken,
                depositEpochDay = todayEpochDay,
                dayNumber = newDayNumber,
                encryptedPayload = encryptedPayload,
                createdAtMillis = now
            )

            val updatedSavedDays = entries.mapTo(HashSet()) { it.depositEpochDay }.apply {
                add(todayEpochDay)
            }
            val currentStreak = computeCurrentStreak(updatedSavedDays, todayEpochDay)
            val newBestStreak = maxOf(meta.bestStreakDays, currentStreak)

            dao.recordDepositAtomically(newEntry, newBestStreak)

            DepositResult.Success(
                amount = amount,
                dayNumber = newDayNumber,
                completedChallenge = newDayNumber >= CHALLENGE_TOTAL_DAYS
            )
        } catch (e: Exception) {
            DepositResult.Error(e.message ?: "Unable to lock in deposit.")
        }
    }

    suspend fun settlePendingPenalties() = withContext(Dispatchers.IO) {
        dao.markAllPendingPenaltiesSettled(System.currentTimeMillis())
    }

    suspend fun resetChallenge() = withContext(Dispatchers.IO) {
        dao.wipeAll()
        securityVault.clearSaltForReset()
    }

    private fun buildSnapshot(
        meta: ChallengeMetaEntity?,
        entries: List<SavedEntryEntity>,
        missedDays: List<MissedDayEntity>,
        todayEpochDay: Long
    ): ChallengeSnapshot {
        val keystoreActive = securityVault.isHardwareKeystoreAvailable()
        if (meta == null) {
            return ChallengeSnapshot(
                isStarted = false,
                isComplete = false,
                startDateEpochDay = todayEpochDay,
                todayEpochDay = todayEpochDay,
                completedCount = 0,
                remainingCount = CHALLENGE_TOTAL_DAYS,
                currentDayNumber = 1,
                hasDepositedToday = false,
                availableNumbers = (1..CHALLENGE_TOTAL_DAYS).toList(),
                currentStreakDays = 0,
                bestStreakDays = 0,
                missedDays = emptyList(),
                pendingPenaltyAmount = 0,
                settledPenaltyAmount = 0,
                totalPenaltyAmount = 0,
                nextMissedPenaltyAmount = PENALTY_STEP_RUPEES,
                matrixCells = emptyList(),
                isHardwareKeystoreActive = keystoreActive,
                unlockedTotalPrincipal = null,
                unlockedHistory = emptyList()
            )
        }

        val usedTokens = entries.mapTo(HashSet()) { it.slotToken }
        val availableNumbers = ArrayList<Int>(CHALLENGE_TOTAL_DAYS - entries.size)
        for (n in 1..CHALLENGE_TOTAL_DAYS) {
            val token = securityVault.slotTokenFor(n)
            if (token !in usedTokens) {
                availableNumbers.add(n)
            }
        }

        val savedEpochDays = entries.mapTo(HashSet()) { it.depositEpochDay }
        val hasDepositedToday = todayEpochDay in savedEpochDays
        val completedCount = entries.size
        val isComplete = completedCount >= CHALLENGE_TOTAL_DAYS
        val remainingCount = (CHALLENGE_TOTAL_DAYS - completedCount).coerceAtLeast(0)
        val currentDayNumber = if (isComplete) {
            CHALLENGE_TOTAL_DAYS
        } else {
            (completedCount + if (hasDepositedToday) 0 else 1).coerceIn(1, CHALLENGE_TOTAL_DAYS)
        }

        val currentStreak = computeCurrentStreak(savedEpochDays, todayEpochDay)
        val bestStreak = maxOf(meta.bestStreakDays, currentStreak)

        val pendingPenalty = missedDays.filter { !it.isSettled }.sumOf { it.penaltyAmount }
        val settledPenalty = missedDays.filter { it.isSettled }.sumOf { it.penaltyAmount }
        val totalPenalty = pendingPenalty + settledPenalty

        // Escalating penalty preview if today were also missed
        val latestConsecutiveMiss = missedDays
            .firstOrNull { it.epochDay == todayEpochDay - 1L }
            ?.consecutiveIndex ?: 0
        val nextPenalty = (latestConsecutiveMiss + 1) * PENALTY_STEP_RUPEES

        val missedEpochDays = missedDays.mapTo(HashSet()) { it.epochDay }
        val matrixCells = buildMatrixCells(
            startDateEpochDay = meta.startDateEpochDay,
            todayEpochDay = todayEpochDay,
            savedEpochDays = savedEpochDays,
            missedEpochDays = missedEpochDays
        )

        // Strictly hide total savings and history until ALL 365 days are completed!
        var unlockedTotal: Int? = null
        var unlockedHistory: List<DepositHistoryItem> = emptyList()
        if (isComplete) {
            val decrypted = entries.mapNotNull { entity ->
                runCatching {
                    val json = JSONObject(securityVault.decryptPayload(entity.encryptedPayload))
                    DepositHistoryItem(
                        dayNumber = json.getInt("dayNumber"),
                        amount = json.getInt("amount"),
                        epochDay = json.getLong("epochDay"),
                        timestampMillis = json.getLong("timestampMillis")
                    )
                }.getOrNull()
            }.sortedBy { it.dayNumber }
            unlockedHistory = decrypted
            unlockedTotal = decrypted.sumOf { it.amount }
        }

        return ChallengeSnapshot(
            isStarted = true,
            isComplete = isComplete,
            startDateEpochDay = meta.startDateEpochDay,
            todayEpochDay = todayEpochDay,
            completedCount = completedCount,
            remainingCount = remainingCount,
            currentDayNumber = currentDayNumber,
            hasDepositedToday = hasDepositedToday,
            availableNumbers = availableNumbers,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            missedDays = missedDays.sortedByDescending { it.epochDay },
            pendingPenaltyAmount = pendingPenalty,
            settledPenaltyAmount = settledPenalty,
            totalPenaltyAmount = totalPenalty,
            nextMissedPenaltyAmount = nextPenalty,
            matrixCells = matrixCells,
            isHardwareKeystoreActive = keystoreActive,
            unlockedTotalPrincipal = unlockedTotal,
            unlockedHistory = unlockedHistory
        )
    }

    private fun computeCurrentStreak(savedEpochDays: Set<Long>, todayEpochDay: Long): Int {
        if (savedEpochDays.isEmpty()) return 0
        var cursor = if (todayEpochDay in savedEpochDays) todayEpochDay else todayEpochDay - 1L
        var streak = 0
        while (cursor in savedEpochDays) {
            streak += 1
            cursor -= 1L
        }
        return streak
    }

    private fun buildMatrixCells(
        startDateEpochDay: Long,
        todayEpochDay: Long,
        savedEpochDays: Set<Long>,
        missedEpochDays: Set<Long>
    ): List<MatrixCell> {
        val elapsedSpan = ((todayEpochDay - startDateEpochDay).toInt() + 1).coerceAtLeast(1)
        val totalCells = maxOf(CHALLENGE_TOTAL_DAYS, elapsedSpan)
        val cells = ArrayList<MatrixCell>(totalCells)
        for (i in 0 until totalCells) {
            val day = startDateEpochDay + i
            val status = when {
                day == todayEpochDay -> {
                    if (day in savedEpochDays) MatrixCellStatus.TODAY_SAVED else MatrixCellStatus.TODAY_OPEN
                }
                day in savedEpochDays -> MatrixCellStatus.SAVED_SEALED
                day < todayEpochDay || day in missedEpochDays -> MatrixCellStatus.MISSED
                else -> MatrixCellStatus.UPCOMING
            }
            cells.add(MatrixCell(index = i + 1, status = status, epochDay = day))
        }
        return cells
    }

    companion object {
        const val CHALLENGE_TOTAL_DAYS = 365
        const val PENALTY_STEP_RUPEES = 10
    }
}
