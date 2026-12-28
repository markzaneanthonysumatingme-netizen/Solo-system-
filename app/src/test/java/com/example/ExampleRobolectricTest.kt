package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.SavingsContributionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TaskEntity
import com.example.data.model.WalletEntity
import com.example.data.repository.System4Repository
import com.example.util.BackupManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: SoloSystemDatabase
    private lateinit var repo: System4Repository

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SoloSystemDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = System4Repository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun atomicCrossCurrencyTransfer_andBackupRoundTrip() = runBlocking {
        repo.ensureInitialized()
        val wUsd = repo.saveWallet(WalletEntity(name = "USD Cash", currencyCode = "USD", startingBalanceMinor = 10000L))
        val wPhp = repo.saveWallet(WalletEntity(name = "PHP Cash", currencyCode = "PHP", startingBalanceMinor = 50000L))

        val ok = repo.recordWalletTransfer(
            fromWalletId = wUsd,
            toWalletId = wPhp,
            sourceAmountMinor = 2000L, // $20.00
            destinationAmountMinor = 113000L, // ₱1,130.00
            dateEpochMs = System.currentTimeMillis(),
            description = "Exchange",
            exchangeRateText = "56.50"
        )
        assertTrue(ok)

        val txs = repo.walletTransactionsFlow.first()
        assertEquals(2, txs.size)
        assertTrue(txs.any { it.walletId == wUsd && it.type == "TRANSFER_OUT" && it.amountMinor == 2000L })
        assertTrue(txs.any { it.walletId == wPhp && it.type == "TRANSFER_IN" && it.amountMinor == 113000L })

        val goalId = repo.saveSavingsGoal(SavingsGoalEntity(name = "Trip", currencyCode = "USD", targetAmountMinor = 50000L))
        repo.recordSavingsEntry(goalId, "CONTRIBUTION", 15000L, System.currentTimeMillis(), "First deposit")
        repo.saveTask(TaskEntity(title = "Buy tickets"))

        val json = BackupManager.exportToJson(db)
        assertTrue(json.contains("Buy tickets"))
        assertTrue(json.contains("USD Cash"))

        val restored = BackupManager.importFromJson(db, json)
        assertTrue(restored)
        assertEquals(1, repo.savingsGoalsFlow.first().size)
        assertEquals(15000L, repo.savingsGoalsFlow.first().first().currentAmountMinor)
        assertEquals(1, repo.tasksFlow.first().size)
    }
}
