package app.leftover.data.db

/** Accounts you pay from day to day. Goal savings, investments and loans only take part in transfers. */
val AccountType.canSpend: Boolean get() = this == AccountType.BANK || this == AccountType.CASH || this == AccountType.CARD

/** Accounts that hold what you owe: their balance is negative while there's something to pay. */
val AccountType.owes: Boolean get() = this == AccountType.CARD || this == AccountType.LOAN
