package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.owes

/** The number at the top of Accounts, four ways of looking at the same balances. */
data class AccountTotals(
    /** Bank, cash, savings and investments, with nothing taken off. */
    val have: Paise,
    /** Only the accounts counted in Left to spend. */
    val toSpend: Paise,
    /** What you owe on cards and loans. An overpaid one doesn't lower the others. */
    val owe: Paise,
) {
    companion object {
        fun of(accounts: List<AccountEntity>, balance: (Long) -> Paise, toSpend: Paise): AccountTotals {
            val (owing, holding) = accounts.partition { it.type.owes }
            return AccountTotals(have = holding.sumOf { balance(it.id) }, toSpend = toSpend, owe = owing.sumOf { (-balance(it.id)).coerceAtLeast(0) })
        }

        /** The accounts sections, in the order they're listed. */
        val sections: List<Pair<String, Set<AccountType>>> = listOf(
            "Bank and cash" to setOf(AccountType.BANK, AccountType.CASH), "Credit cards" to setOf(AccountType.CARD),
            "Savings for goals" to setOf(AccountType.SAVINGS), "Investments" to setOf(AccountType.INVESTMENT), "Loans" to setOf(AccountType.LOAN),
        )
    }
}
