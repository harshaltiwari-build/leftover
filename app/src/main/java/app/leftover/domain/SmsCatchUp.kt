package app.leftover.domain

import app.leftover.data.BackupData
import app.leftover.data.db.TxSource

/**
 * After a restore (often on a new phone or a reinstall), bank texts that arrived after the backup was made were never
 * read. A restore also clears the "already seen" marks of older texts, so the catch-up must start after the backup,
 * never before it, or texts already in the backup would be added twice.
 */
object SmsCatchUp {
    /** How far back a catch-up may reach, however old the backup. */
    const val MAX_DAYS = 90L

    /**
     * When a catch-up scan should start for this backup, or null when there's nothing to catch up on: the backup has no
     * entries from bank texts (tracking was never used), or it was made just now.
     */
    fun since(data: BackupData, now: Long): Long? {
        val fromTexts = data.transactions.filter { it.source == TxSource.SMS }
        if (fromTexts.isEmpty()) return null
        val start = maxOf(data.exportedAt, fromTexts.maxOf { it.occurredAt } + 1)
        if (start >= now) return null
        return start.coerceAtLeast(now - MAX_DAYS * 86_400_000L)
    }
}
