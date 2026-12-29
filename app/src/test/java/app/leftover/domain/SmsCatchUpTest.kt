package app.leftover.domain

import app.leftover.data.BackupData
import app.leftover.data.BackupSettings
import app.leftover.data.ThemeMode
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsCatchUpTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    private fun tx(at: Long, source: TxSource) = TransactionEntity(type = TxType.EXPENSE, amount = 100, accountId = 1, categoryId = null, occurredAt = at, source = source)
    private fun backup(exportedAt: Long, vararg txs: TransactionEntity) = BackupData(
        settings = BackupSettings("A", 1, "Salary", 0, hideBalances = false, themeMode = ThemeMode.SYSTEM, billReminders = false), accounts = emptyList(), categories = emptyList(), transactions = txs.toList(), goals = emptyList(), bills = emptyList(),
        wishes = emptyList(), people = emptyList(), groups = emptyList(), members = emptyList(), expenses = emptyList(), shares = emptyList(),
        settlements = emptyList(), exportedAt = exportedAt,
    )

    @Test fun `starts when the backup was made, never before it`() =
        assertEquals(now - 5 * day, SmsCatchUp.since(backup(now - 5 * day, tx(now - 6 * day, TxSource.SMS)), now))

    @Test fun `a text saved after the export time moves the start past it`() =
        assertEquals(now - 2 * day + 1, SmsCatchUp.since(backup(now - 5 * day, tx(now - 2 * day, TxSource.SMS)), now))

    @Test fun `an old backup reaches back at most 90 days`() =
        assertEquals(now - 90 * day, SmsCatchUp.since(backup(now - 400 * day, tx(now - 401 * day, TxSource.SMS)), now))

    @Test fun `nothing to catch up when tracking was never used`() =
        assertNull(SmsCatchUp.since(backup(now - 5 * day, tx(now - 6 * day, TxSource.MANUAL), tx(now - 6 * day, TxSource.NOTIFICATION)), now))

    @Test fun `nothing to catch up for a backup made just now`() =
        assertNull(SmsCatchUp.since(backup(now, tx(now - day, TxSource.SMS)), now))

    @Test fun `an older backup without an export time starts after its last text`() =
        assertEquals(now - 3 * day + 1, SmsCatchUp.since(backup(0, tx(now - 3 * day, TxSource.SMS)), now))
}
