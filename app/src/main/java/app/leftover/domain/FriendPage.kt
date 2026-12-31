package app.leftover.domain

import app.leftover.data.db.GroupEntity
import app.leftover.data.db.SettleDirection
import java.time.LocalDate

/** The numbers on a friend's page. [youCovered] less [theyCovered] less [settled] is always the [balance]. */
data class FriendPage(
    /** Above zero they owe you, below zero you owe them. */
    val balance: Paise,
    /** Their shares of the bills you paid. */
    val youCovered: Paise,
    /** Your shares of the bills they paid. */
    val theyCovered: Paise,
    /** What they've paid you back, less what you've paid them back. */
    val settled: Paise,
    val bills: Int,
    /** The day of the first bill or payment between you, or null when there's none. */
    val since: LocalDate?,
    /** Groups you're both in, leaving out archived ones. */
    val groups: List<GroupEntity>,
) {
    companion object {
        fun of(book: SharedBook, personId: Long): FriendPage {
            val bills = book.expensesWith(personId)
            val payments = book.settlements.filter { it.personId == personId }
            val inGroups = book.members.filter { it.personId == personId }.map { it.groupId }.toSet()
            return FriendPage(
                balance = book.balanceWith(personId),
                youCovered = bills.filter { it.paidBy != personId }.sumOf { book.shareOf(it.id, personId) },
                theyCovered = bills.filter { it.paidBy == personId }.sumOf { book.shareOf(it.id, ME) },
                settled = payments.sumOf { if (it.direction == SettleDirection.THEY_PAID) it.amount else -it.amount },
                bills = bills.size,
                since = (bills.map { it.occurredAt } + payments.map { it.occurredAt }).minOrNull()?.toLocalDate(),
                groups = book.groups.filter { it.id in inGroups && !it.archived },
            )
        }
    }
}
