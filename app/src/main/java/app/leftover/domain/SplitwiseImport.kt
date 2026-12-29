package app.leftover.domain

import app.leftover.data.db.SettleDirection
import java.time.LocalDate

/** One line of a Splitwise export. [nets] has each member's paid-minus-owed, in the order of [SplitwiseFile.members]. */
data class SplitwiseRow(val date: LocalDate, val title: String, val category: String, val cost: Paise, val nets: List<Paise>, val isPayment: Boolean)

data class SplitwiseFile(val members: List<String>, val rows: List<SplitwiseRow>, val otherCurrency: Int, val unreadable: Int)

/** A bill to add. People are positions in [SplitwiseFile.members]. */
data class SplitwiseBill(val date: LocalDate, val title: String, val category: String, val total: Paise, val payer: Int, val shares: Map<Int, Paise>)

data class SplitwisePayment(val date: LocalDate, val other: Int, val amount: Paise, val direction: SettleDirection)

data class SplitwisePlan(
    val bills: List<SplitwiseBill>,
    val payments: List<SplitwisePayment>,
    /** Payments between two other members, kept as bills so who owes whom stays right. */
    val betweenOthers: Int,
    /** Lines where nobody owed anybody anything. */
    val nothingOwed: Int,
)

/**
 * Reads the spreadsheet Splitwise exports for a group: Date, Description, Category, Cost, Currency, then a column per member
 * holding what they paid minus what they owe. Balances come out the same as in Splitwise.
 */
object SplitwiseImport {
    private val columns = listOf("date", "description", "category", "cost", "currency")

    fun matches(table: List<List<String>>): Boolean =
        table.firstOrNull()?.let { h -> h.size >= columns.size + 2 && h.take(columns.size).map { it.trim().lowercase() } == columns } == true

    fun read(table: List<List<String>>): SplitwiseFile? {
        if (!matches(table)) return null
        val members = table.first().drop(columns.size).map { it.trim() }.dropLastWhile { it.isEmpty() }
        val rows = mutableListOf<SplitwiseRow>()
        var otherCurrency = 0
        var unreadable = 0
        for (raw in table.drop(1)) {
            val title = raw.getOrNull(1).orEmpty().trim()
            if (title.equals("Total balance", true) || raw.getOrNull(3).isNullOrBlank()) continue
            if (!raw.getOrNull(4).orEmpty().trim().equals("INR", true)) { otherCurrency++; continue }
            val date = raw[0].let { d -> listOf(DateStyle.YEAR_MONTH_DAY, DateStyle.DAY_MONTH_YEAR).firstNotNullOfOrNull { it.parse(d) } }
            val cost = CsvImport.amount(raw[3])
            val nets = members.indices.map { i -> raw.getOrNull(columns.size + i).orEmpty().ifBlank { "0" }.let(CsvImport::amount) }
            if (date == null || cost == null || cost <= 0 || nets.any { it == null }) { unreadable++; continue }
            val exact = nets.map { it!! }
            // Everyone's paid-minus-owed cancels out, give or take a paisa each from rounding.
            if (kotlin.math.abs(exact.sum()) > members.size || exact.filter { it < 0 }.sumOf { -it } > cost) { unreadable++; continue }
            val category = raw[2].trim()
            rows += SplitwiseRow(date, title.ifBlank { category.ifBlank { "Shared bill" } }.take(40), category, cost, exact, category.equals("Payment", true))
        }
        return SplitwiseFile(members, rows, otherCurrency, unreadable)
    }

    /** What to add, seen from [me]. */
    fun plan(file: SplitwiseFile, me: Int): SplitwisePlan {
        val bills = mutableListOf<SplitwiseBill>()
        val payments = mutableListOf<SplitwisePayment>()
        var betweenOthers = 0
        var nothingOwed = 0
        for (row in file.rows) {
            val made = bills(row)
            if (made.isEmpty()) { nothingOwed++; continue }
            val only = made.singleOrNull()?.takeIf { row.isPayment && it.shares.size == 1 }
            val payee = only?.shares?.keys?.first()
            when {
                only != null && only.payer == me -> payments += SplitwisePayment(row.date, payee!!, only.total, SettleDirection.YOU_PAID)
                only != null && payee == me -> payments += SplitwisePayment(row.date, only.payer, only.total, SettleDirection.THEY_PAID)
                else -> { if (row.isPayment) betweenOthers++; bills += made }
            }
        }
        return SplitwisePlan(bills, payments, betweenOthers, nothingOwed)
    }

    /**
     * One bill for each person who is owed on this line. Leftover's bills have a single payer, so a dinner two people paid
     * for becomes two bills that leave everyone owing exactly what they did.
     */
    private fun bills(row: SplitwiseRow): List<SplitwiseBill> {
        val debts = row.nets.withIndex().filter { it.value < 0 }.associateTo(LinkedHashMap()) { it.index to -it.value }
        val owed = row.nets.withIndex().filter { it.value > 0 }.sortedByDescending { it.value }
        if (owed.isEmpty() || debts.isEmpty()) return emptyList()
        // What nobody owes anybody for: the payer's own part of the bill.
        val ownPart = row.cost - debts.values.sum()
        return owed.mapIndexedNotNull { i, (payer, net) ->
            val shares = LinkedHashMap<Int, Paise>()
            // The last payer takes whatever is left, so rounding never leaves a paisa behind.
            var left = if (i == owed.lastIndex) debts.values.sum() else net
            for ((person, debt) in debts.toMap()) {
                val part = minOf(left, debt)
                if (part <= 0) continue
                shares[person] = part; debts[person] = debt - part; left -= part
            }
            if (i == 0 && ownPart > 0) shares[payer] = ownPart
            if (shares.isEmpty()) null else SplitwiseBill(row.date, row.title, row.category, shares.values.sum(), payer, shares)
        }
    }

    /** [plan] without what [groupId] already has, so bringing in a newer export of the same group adds only what's new. */
    fun fresh(plan: SplitwisePlan, book: SharedBook, groupId: Long?, personOf: (Int) -> Long?): SplitwisePlan {
        if (groupId == null) return plan
        val haveBills = book.expensesOf(groupId).groupingBy { Triple(it.occurredAt.toLocalDate(), it.title, it.total) to it.paidBy }.eachCount().toMutableMap()
        val havePayments = book.settlements.filter { it.groupId == groupId }.groupingBy { Triple(it.occurredAt.toLocalDate(), it.amount, it.direction) to it.personId }.eachCount().toMutableMap()
        fun <K> MutableMap<K, Int>.take(key: K): Boolean = (get(key) ?: 0).let { n -> if (n > 0) put(key, n - 1); n > 0 }
        return plan.copy(
            bills = plan.bills.filterNot { haveBills.take(Triple(it.date, it.title, it.total) to (personOf(it.payer) ?: -1L)) },
            payments = plan.payments.filterNot { havePayments.take(Triple(it.date, it.amount, it.direction) to (personOf(it.other) ?: -1L)) },
        )
    }
}
