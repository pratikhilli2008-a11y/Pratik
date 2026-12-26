package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.DepositResult
import com.example.data.security.SecurityVault
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChallengeRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var securityVault: SecurityVault
    private lateinit var repository: ChallengeRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        securityVault = SecurityVault(context)
        securityVault.clearSaltForReset()
        repository = ChallengeRepository(database.challengeDao(), securityVault)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `enforces one deposit per day and never allows duplicate numbers`() = runTest {
        val day1 = 20_000L
        repository.startChallenge(day1)

        val first = repository.recordDeposit(amount = 50, todayEpochDay = day1)
        assertTrue(first is DepositResult.Success)

        // Second deposit on same calendar day is rejected
        val sameDay = repository.recordDeposit(amount = 60, todayEpochDay = day1)
        assertEquals(DepositResult.AlreadyDepositedToday, sameDay)

        // Re-picking ₹50 on a later day is rejected as duplicate
        val duplicate = repository.recordDeposit(amount = 50, todayEpochDay = day1 + 1)
        assertEquals(DepositResult.DuplicateNumber, duplicate)

        val snapshot = repository.observeSnapshot { day1 + 1 }.first()
        assertFalse(50 in snapshot.availableNumbers)
        assertEquals(364, snapshot.remainingCount)
        assertEquals(1, snapshot.completedCount)
        assertNull(snapshot.unlockedTotalPrincipal)
        assertTrue(snapshot.unlockedHistory.isEmpty())
    }

    @Test
    fun `tracks consecutive missed days with escalating penalties and allows continuing`() = runTest {
        val startDay = 20_000L
        repository.startChallenge(startDay)
        assertTrue(repository.recordDeposit(10, startDay) is DepositResult.Success)

        // Skip startDay + 1, +2, +3 (3 consecutive missed days) -> return on startDay + 4
        val returnDay = startDay + 4
        repository.syncMissedDays(returnDay)

        val snapshotBefore = repository.observeSnapshot { returnDay }.first()
        assertEquals(3, snapshotBefore.missedDays.size)
        // Penalties: ₹10 + ₹20 + ₹30 = ₹60
        assertEquals(60, snapshotBefore.pendingPenaltyAmount)
        assertEquals(40, snapshotBefore.nextMissedPenaltyAmount)

        // User can still continue saving after missing days
        val continued = repository.recordDeposit(25, returnDay)
        assertTrue(continued is DepositResult.Success)

        val snapshotAfter = repository.observeSnapshot { returnDay }.first()
        assertEquals(2, snapshotAfter.completedCount)
        assertTrue(snapshotAfter.hasDepositedToday)
        assertEquals(1, snapshotAfter.currentStreakDays)

        // Settling penalties marks them settled cleanly
        repository.settlePendingPenalties()
        val snapshotSettled = repository.observeSnapshot { returnDay }.first()
        assertEquals(0, snapshotSettled.pendingPenaltyAmount)
        assertEquals(60, snapshotSettled.settledPenaltyAmount)
    }

    @Test
    fun `hides totals and history until all 365 days complete then unlocks exact sum`() = runTest {
        val startDay = 20_000L
        repository.startChallenge(startDay)

        for (n in 1..364) {
            val result = repository.recordDeposit(amount = n, todayEpochDay = startDay + (n - 1))
            assertTrue("Expected success for day $n", result is DepositResult.Success)
        }

        val almostDone = repository.observeSnapshot { startDay + 364 }.first()
        assertFalse(almostDone.isComplete)
        assertNull(almostDone.unlockedTotalPrincipal)
        assertTrue(almostDone.unlockedHistory.isEmpty())
        assertEquals(listOf(365), almostDone.availableNumbers)

        val finalResult = repository.recordDeposit(amount = 365, todayEpochDay = startDay + 364)
        assertTrue(finalResult is DepositResult.Success && finalResult.completedChallenge)

        val completed = repository.observeSnapshot { startDay + 364 }.first()
        assertTrue(completed.isComplete)
        assertNotNull(completed.unlockedTotalPrincipal)
        assertEquals(66_795, completed.unlockedTotalPrincipal)
        assertEquals(365, completed.unlockedHistory.size)
        assertEquals(0, completed.remainingCount)
        assertTrue(completed.availableNumbers.isEmpty())
    }
}
