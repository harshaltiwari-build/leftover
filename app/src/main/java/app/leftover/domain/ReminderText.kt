package app.leftover.domain

import app.leftover.data.db.SharedExpenseEntity

/** The message that asks a friend for what they owe. Leftover only writes it: you read it, change it and send it yourself. */
object ReminderText {
    /** The bills behind what [personId] owes you now, newest first: enough of them to cover [owed]. Older ones are already paid back. */
    fun openBills(book: SharedBook, personId: Long, owed: Paise, groupId: Long? = null): List<SharedExpenseEntity> {
        var left = owed
        return book.expensesWith(personId).filter { it.paidBy == ME && (groupId == null || it.groupId == groupId) }.takeWhile { bill ->
            (left > 0).also { left -= book.shareOf(bill.id, personId) }
        }
    }

    fun of(friend: String, owed: Paise, bills: List<String>, upiId: String?): String = buildString {
        append("Hi ${friend.trim().substringBefore(' ')}, a small reminder about ${Money.format(owed, showPaise = true)}")
        describe(bills)?.let { append(" for $it") }
        append(".")
        if (!upiId.isNullOrBlank()) append(" You can pay me by UPI at ${upiId.trim()}.")
        append(" Thanks!")
    }

    /** "Dinner", "Dinner and Cab", "Dinner, Cab and 2 more". */
    private fun describe(bills: List<String>): String? {
        val names = bills.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return when {
            names.isEmpty() -> null
            names.size == 1 -> names[0]
            names.size == 2 -> "${names[0]} and ${names[1]}"
            else -> "${names[0]}, ${names[1]} and ${names.size - 2} more"
        }
    }
}
