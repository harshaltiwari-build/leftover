package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.TransactionEntity
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * An Excel (.xlsx) file of the entries in a period, made here without any library: a Summary sheet, every entry,
 * spending by category, and a statement for each account with its running balance. Amounts are real numbers and dates real dates, so sums, sorting and filters work straight away.
 */
object XlsxExport {
    const val MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private sealed interface Cell
    private data class Words(val text: String, val bold: Boolean = false) : Cell
    private data class Rupees(val paise: Paise) : Cell
    private data class Day(val date: LocalDate) : Cell
    private data class Count(val value: Int) : Cell
    private data class Percent(val share: Double) : Cell

    /** Everything, from the first entry to the last. */
    fun build(ledger: Ledger): ByteArray {
        val days = ledger.transactions.map { it.occurredAt.toLocalDate() }
        return build(ledger, DateSpan(days.minOrNull() ?: ledger.today, days.maxOrNull() ?: ledger.today))
    }

    fun build(ledger: Ledger, span: DateSpan): ByteArray {
        val report = RangeReport.build(ledger, span)
        val entries = ledger.transactions.filter { span.contains(it.occurredAt.toLocalDate()) }.sortedBy { it.occurredAt }
        val header = listOf("Date", "Type", "Amount (₹)", "Your share (₹)", "Account", "To account", "Category", "Merchant", "Note").map { Words(it, bold = true) }
        val rows = entries.map { tx ->
            listOf(
                Day(tx.occurredAt.toLocalDate()), Words(typeName(tx.type)), Rupees(tx.amount), Rupees(tx.amount - tx.splitOthers),
                Words(ledger.accountName(tx.accountId).orEmpty()), Words(ledger.accountName(tx.toAccountId).orEmpty()),
                Words(ledger.category(tx.categoryId)?.name.orEmpty()), Words(tx.merchant), Words(tx.note),
            )
        }
        val summary = listOf<List<Cell>>(
            listOf(Words("Leftover", bold = true), Words(span.label())),
            emptyList(),
            listOf(Words("Money in"), Rupees(report.income)),
            listOf(Words("Spent (your share)"), Rupees(report.spent)),
            listOf(Words("Left over", bold = true), Rupees(report.net)),
            listOf(Words("Entries"), Count(entries.size)),
        )
        val total = report.categories.sumOf { it.spent }.coerceAtLeast(1)
        val categories = listOf(listOf(Words("Category", bold = true), Words("Spent (₹)", bold = true), Words("Share", bold = true))) +
            report.categories.map { listOf(Words(it.category.name), Rupees(it.spent), Percent(it.spent.toDouble() / total)) }

        val statements = ledger.accounts.mapNotNull { account -> statement(ledger, account, entries, span)?.let { account.name to it } }
        val names = sheetNames(statements.map { it.first })
        val count = 3 + statements.size

        // Entries are the first sheet in the file, so anything that reads only one sheet, Leftover's import included, gets them.
        return zip(
            "[Content_Types].xml" to contentTypes(count),
            "_rels/.rels" to RELS,
            "xl/workbook.xml" to workbook(names),
            "xl/_rels/workbook.xml.rels" to workbookRels(count),
            "xl/styles.xml" to STYLES,
            "xl/worksheets/sheet1.xml" to sheet(listOf(header) + rows, listOf(12, 14, 14, 14, 20, 20, 20, 28, 36), table = true),
            "xl/worksheets/sheet2.xml" to sheet(summary, listOf(22, 24)),
            "xl/worksheets/sheet3.xml" to sheet(categories, listOf(24, 16, 10), table = true),
            *statements.mapIndexed { i, (_, rows) -> "xl/worksheets/sheet${4 + i}.xml" to sheet(rows, listOf(12, 30, 20, 14, 14, 16, 36), table = true) }.toTypedArray(),
        )
    }

    /** One account like its bank would show it: what came in, what went out and what was left after each. Null when nothing moved. */
    private fun statement(ledger: Ledger, account: AccountEntity, entries: List<TransactionEntity>, span: DateSpan): List<List<Cell>>? {
        val moved = entries.filter { Ledger.effect(it, account.id) != 0L }
        if (moved.isEmpty()) return null
        var balance = account.openingBalance + ledger.transactions.filter { it.occurredAt.toLocalDate() < span.start }.sumOf { Ledger.effect(it, account.id) }
        val header = listOf("Date", "What", "Category", "Money in (₹)", "Money out (₹)", "Balance (₹)", "Note").map { Words(it, bold = true) }
        val before = listOf(Day(span.start), Words("Balance before"), Words(""), Words(""), Words(""), Rupees(balance), Words(""))
        return listOf(header, before) + moved.map { tx ->
            val change = Ledger.effect(tx, account.id)
            balance += change
            val other = ledger.accountName(if (change < 0) tx.toAccountId else tx.accountId.takeIf { it != account.id })
            val what = tx.merchant.ifBlank { if (other != null) "${typeName(tx.type)} ${if (change < 0) "to" else "from"} $other" else ledger.category(tx.categoryId)?.name ?: typeName(tx.type) }
            listOf(
                Day(tx.occurredAt.toLocalDate()), Words(what), Words(ledger.category(tx.categoryId)?.name.orEmpty()),
                if (change > 0) Rupees(change) else Words(""), if (change < 0) Rupees(-change) else Words(""), Rupees(balance), Words(tx.note),
            )
        }
    }

    /** Excel allows 31 characters, some symbols not at all, and no two sheets with the same name. */
    internal fun sheetNames(accounts: List<String>): List<String> {
        val taken = mutableSetOf("summary", "entries", "categories", "history")
        return accounts.map { account ->
            val clean = account.map { if (it in "[]:*?/\\" || it < ' ') ' ' else it }.joinToString("").replace(Regex(" +"), " ").trim { it == ' ' || it == '\'' }.ifEmpty { "Account" }
            generateSequence(1) { it + 1 }.map { n -> if (n == 1) clean.take(31).trim() else clean.take(27).trim() + " ($n)" }.first { taken.add(it.lowercase()) }
        }
    }

    private fun typeName(type: app.leftover.data.db.TxType) = type.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)

    private fun sheet(rows: List<List<Cell>>, widths: List<Int>, table: Boolean = false) = buildString {
        append(XML).append("""<worksheet xmlns="$MAIN">""")
        // The heading row stays put while you scroll.
        if (table) append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("<cols>")
        widths.forEachIndexed { i, w -> append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }
        append("</cols><sheetData>")
        rows.forEachIndexed { r, cells ->
            append("""<row r="${r + 1}">""")
            cells.forEachIndexed { i, cell -> append(cell(cell, "${'A' + i}${r + 1}")) }
            append("</row>")
        }
        append("</sheetData>")
        if (table && rows.size > 1) append("""<autoFilter ref="A1:${'A' + (widths.size - 1)}${rows.size}"/>""")
        append("</worksheet>")
    }

    private fun cell(cell: Cell, at: String): String = when (cell) {
        // Written as text, never as a formula, whatever it starts with.
        is Words -> if (cell.text.isEmpty()) "" else """<c r="$at" t="inlineStr" s="${if (cell.bold) 1 else 0}"><is><t xml:space="preserve">${escape(cell.text)}</t></is></c>"""
        is Rupees -> """<c r="$at" s="2"><v>${decimal(cell.paise)}</v></c>"""
        is Day -> """<c r="$at" s="3"><v>${ChronoUnit.DAYS.between(DAY_ZERO, cell.date)}</v></c>"""
        is Count -> """<c r="$at"><v>${cell.value}</v></c>"""
        is Percent -> """<c r="$at" s="4"><v>${cell.share}</v></c>"""
    }

    /** Exact to the paisa, and always with a dot, whatever the phone's language. */
    private fun decimal(paise: Paise): String {
        val whole = kotlin.math.abs(paise)
        return (if (paise < 0) "-" else "") + whole / 100 + "." + (whole % 100).toString().padStart(2, '0')
    }

    private fun escape(text: String): String = buildString {
        // Excel allows 32,767 characters in a cell, and XML has no way to write control characters.
        text.take(32_000).forEach { ch ->
            when {
                ch == '&' -> append("&amp;")
                ch == '<' -> append("&lt;")
                ch == '>' -> append("&gt;")
                ch < ' ' && ch != '\n' && ch != '\t' -> append(' ')
                ch == '\uFFFE' || ch == '\uFFFF' -> append(' ')
                else -> append(ch)
            }
        }
    }

    private fun zip(vararg parts: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            parts.forEach { (name, xml) -> zip.putNextEntry(ZipEntry(name)); zip.write(xml.toByteArray(Charsets.UTF_8)); zip.closeEntry() }
        }
        return out.toByteArray()
    }

    /** Excel counts days from here. */
    private val DAY_ZERO = LocalDate.of(1899, 12, 30)

    private const val XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val OFFICE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006"
    private const val TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml"

    private fun contentTypes(sheets: Int) = """$XML<Types xmlns="$PACKAGE/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="$TYPE.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="$TYPE.styles+xml"/>""" +
        (1..sheets).joinToString("") { """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="$TYPE.worksheet+xml"/>""" } + "</Types>"
    private const val RELS = """$XML<Relationships xmlns="$PACKAGE/relationships"><Relationship Id="rId1" Type="$OFFICE/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
    private fun workbook(accounts: List<String>) = """$XML<workbook xmlns="$MAIN" xmlns:r="$OFFICE"><sheets><sheet name="Summary" sheetId="2" r:id="rId2"/><sheet name="Entries" sheetId="1" r:id="rId1"/><sheet name="Categories" sheetId="3" r:id="rId3"/>""" +
        accounts.mapIndexed { i, name -> """<sheet name="${escape(name).replace("\"", "&quot;")}" sheetId="${4 + i}" r:id="rId${4 + i}"/>""" }.joinToString("") + "</sheets></workbook>"
    private fun workbookRels(sheets: Int) = """$XML<Relationships xmlns="$PACKAGE/relationships">""" +
        (1..sheets).joinToString("") { """<Relationship Id="rId$it" Type="$OFFICE/worksheet" Target="worksheets/sheet$it.xml"/>""" } +
        """<Relationship Id="rId${sheets + 1}" Type="$OFFICE/styles" Target="styles.xml"/></Relationships>"""

    // 0 plain, 1 bold, 2 rupees grouped the Indian way, 3 date, 4 percent.
    private const val STYLES = """$XML<styleSheet xmlns="$MAIN"><numFmts count="2"><numFmt numFmtId="164" formatCode="[&gt;=10000000]##\,##\,##\,##0.00;[&gt;=100000]##\,##\,##0.00;#,##0.00"/><numFmt numFmtId="165" formatCode="dd mmm yyyy"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="9" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs></styleSheet>"""
}
