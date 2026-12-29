package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.time.LocalDate

enum class HistoryKind { EXPENSE, INCOME, TRANSFER }

data class HistoryRow(
    val date: LocalDate, val kind: HistoryKind, val paise: Paise, val account: String,
    /** Where a transfer went. */
    val toAccount: String?,
    val category: String?, val title: String, val note: String,
)

data class HistoryFile(val rows: List<HistoryRow>, val style: DateStyle, val styles: List<DateStyle>, val otherCurrency: Int, val unreadable: Int) {
    val accounts: List<String> get() = rows.flatMap { listOfNotNull(it.account, it.toAccount) }.distinct()
}

/**
 * Reads Money Manager's Excel export. Unlike a bank statement it already says which account, which category, and whether a
 * line is spending, income or a transfer, so nothing has to be matched up by hand. Columns are found by name, in any order.
 */
object MoneyManagerImport {
    private class Columns(header: List<String>) {
        private val names = header.map { it.trim().lowercase() }
        private fun find(vararg wanted: String) = wanted.firstNotNullOfOrNull { w -> names.indexOf(w).takeIf { it >= 0 } }
        val date = find("date", "period")
        val account = find("account", "accounts")
        val category = find("category", "main category")
        val sub = find("subcategory", "sub category", "sub-category")
        val note = find("note", "contents")
        val kind = find("income/expense", "income / expense", "type")
        val amount = find("amount", "inr")
        val details = find("description", "details", "memo")
        val currency = find("currency")
        val complete get() = date != null && account != null && category != null && kind != null && amount != null
    }

    fun matches(table: List<List<String>>): Boolean {
        val columns = Columns(table.firstOrNull() ?: return false)
        return columns.complete && table.drop(1).any { kindOf(it.getOrNull(columns.kind!!).orEmpty()) != null }
    }

    private enum class Raw { EXPENSE, INCOME, OUT, IN }

    private fun kindOf(text: String): Raw? = text.trim().lowercase().let { t ->
        when {
            t.startsWith("transfer") -> if (t.endsWith("in")) Raw.IN else Raw.OUT
            t.startsWith("exp") -> Raw.EXPENSE
            t.startsWith("inc") -> Raw.INCOME
            else -> null
        }
    }

    fun read(table: List<List<String>>, style: DateStyle? = null): HistoryFile? {
        if (!matches(table)) return null
        val at = Columns(table.first())
        val body = table.drop(1)
        fun List<String>.cell(i: Int?) = i?.let(::getOrNull).orEmpty().trim()
        fun day(row: List<String>) = row.cell(at.date).substringBefore('T').replace(Regex("\\s+\\d{1,2}:\\d{2}.*$"), "")
        val days = body.map(::day).filter { it.isNotEmpty() }
        val styles = DateStyle.entries.filter { s -> days.all { s.parse(it) != null } }
        val chosen = style ?: styles.firstOrNull { inOrder(days.map { d -> it.parse(d)!! }) } ?: styles.firstOrNull() ?: DateStyle.YEAR_MONTH_DAY

        val rows = mutableListOf<HistoryRow>()
        val outs = HashMap<List<Any>, Int>()
        val ins = mutableListOf<HistoryRow>()
        var otherCurrency = 0
        var unreadable = 0
        for (raw in body) {
            val currency = raw.cell(at.currency)
            if (currency.isNotEmpty() && !currency.equals("INR", true) && currency != "₹") { otherCurrency++; continue }
            val date = chosen.parse(day(raw))
            val kind = kindOf(raw.cell(at.kind))
            val paise = CsvImport.amount(raw.cell(at.amount))?.let { kotlin.math.abs(it) }
            if (date == null || kind == null || paise == null || paise == 0L) { unreadable++; continue }
            val account = raw.cell(at.account)
            val category = name(raw.cell(at.category))
            val note = raw.cell(at.note)
            val title = note.ifBlank { name(raw.cell(at.sub)) }.take(60)
            val details = raw.cell(at.details).takeIf { it != note }.orEmpty().take(200)
            when (kind) {
                Raw.EXPENSE -> rows += HistoryRow(date, HistoryKind.EXPENSE, paise, account, null, category.ifBlank { null }, title, details)
                Raw.INCOME -> rows += HistoryRow(date, HistoryKind.INCOME, paise, account, null, category.ifBlank { null }, title, details)
                // A transfer names the other account where a category would be.
                Raw.OUT -> {
                    val other = raw.cell(at.category)
                    rows += HistoryRow(date, HistoryKind.TRANSFER, paise, account, other, null, title, details)
                    outs.merge(listOf(date, paise, account, other), 1, Int::plus)
                }
                Raw.IN -> ins += HistoryRow(date, HistoryKind.TRANSFER, paise, raw.cell(at.category), account, null, title, details)
            }
        }
        // Some exports list both sides of a transfer; the second side isn't another transfer.
        for (row in ins) {
            val key = listOf(row.date, row.paise, row.account, row.toAccount!!)
            val seen = outs[key] ?: 0
            if (seen > 0) outs[key] = seen - 1 else rows += row
        }
        return HistoryFile(rows, chosen, styles, otherCurrency, unreadable)
    }

    private fun inOrder(dates: List<LocalDate>): Boolean =
        dates.zipWithNext().let { pairs -> pairs.all { (a, b) -> a <= b } || pairs.all { (a, b) -> a >= b } }

    /** Category names there often start with an emoji. */
    private fun name(text: String): String = text.dropWhile { !it.isLetterOrDigit() }.trim().take(24)

    /** Rows that match something already stored: same day, amount and direction. Each stored entry excuses one row. */
    fun duplicates(rows: List<HistoryRow>, existing: List<TransactionEntity>): Set<Int> {
        val seen = existing.groupingBy { Triple(it.occurredAt.toLocalDate(), it.amount, it.type) }.eachCount().toMutableMap()
        return rows.indices.filterTo(mutableSetOf()) { i ->
            val row = rows[i]
            val type = when (row.kind) { HistoryKind.EXPENSE -> TxType.EXPENSE; HistoryKind.INCOME -> TxType.INCOME; HistoryKind.TRANSFER -> TxType.TRANSFER }
            val key = Triple(row.date, row.paise, type)
            val left = seen[key] ?: 0
            if (left > 0) seen[key] = left - 1
            left > 0
        }
    }
}
