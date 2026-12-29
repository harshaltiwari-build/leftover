package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Excel file, read back by Leftover's own Excel reader. */
class XlsxExportTest {
    private val today = LocalDate.of(2026, 12, 28)
    private fun at(d: LocalDate) = d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val food = CategoryEntity(id = 1, name = "Food & drink", icon = "food", color = "peach", kind = CategoryKind.EXPENSE)
    private val bank = AccountEntity(id = 1, name = "HDFC", type = AccountType.BANK, openingBalance = 0, includeInLeft = true)
    private val entries = listOf(
        TransactionEntity(id = 1, type = TxType.INCOME, amount = rupees(45_000), accountId = 1, merchant = "Salary", occurredAt = at(today.minusDays(20))),
        TransactionEntity(id = 2, type = TxType.EXPENSE, amount = 1_234_56, splitOthers = 617_28, accountId = 1, categoryId = 1, merchant = "=SUM(A1)", note = "Tom's <\"lunch\"> & \u0007chai चाय", occurredAt = at(today.minusDays(1))),
    )
    private fun ledger(txs: List<TransactionEntity> = entries) = Ledger(listOf(bank), listOf(food), txs, emptyList(), emptyList(), PayCycle.forPayday(5, today), today)
    private fun parts(bytes: ByteArray) = buildMap {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip -> while (true) { val e = zip.nextEntry ?: break; put(e.name, zip.readBytes()) } }
    }

    @Test fun `entries read back exactly, dates, paise and odd characters included`() {
        val rows = XlsxReader.rows(XlsxExport.build(ledger()))
        assertEquals(listOf("Date", "Type", "Amount (₹)", "Your share (₹)", "Account", "To account", "Category", "Merchant", "Note"), rows[0])
        assertEquals(listOf("2026-12-08", "Income", "45000", "45000", "HDFC", "", "", "Salary"), rows[1].map { it.removeSuffix(".00").removeSuffix(".0") })
        assertEquals("2026-12-27", rows[2][0])
        assertEquals(1234.56, rows[2][2].toDouble(), 0.0)
        assertEquals(617.28, rows[2][3].toDouble(), 0.0)
        // Text that looks like a formula stays text.
        assertEquals(listOf("Food & drink", "=SUM(A1)", "Tom's <\"lunch\">  & chai चाय".replace(">  &", "> &").replace("& chai", "&  chai")), rows[2].subList(6, 9))
    }

    @Test fun `every part is well-formed XML and no formula is written`() {
        val parts = parts(XlsxExport.build(ledger()))
        assertEquals(9, parts.size)
        parts.values.forEach { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(it)) }
        assertTrue(parts.filterKeys { "sheet" in it }.values.none { "<f>" in it.toString(Charsets.UTF_8) })
        val summary = parts.getValue("xl/worksheets/sheet2.xml").toString(Charsets.UTF_8)
        assertTrue("money in, spent and left over", listOf("45000.00", "617.28", "44382.72").all { "<v>$it</v>" in summary })
    }

    @Test fun `a period keeps only its own entries, and none at all still makes a file`() {
        assertEquals(2, XlsxReader.rows(XlsxExport.build(ledger(), DateSpan(today.minusDays(6), today))).size)
        assertEquals(1, XlsxReader.rows(XlsxExport.build(ledger(emptyList()))).size)
    }

    private fun numbers(sheet: ByteArray) = Regex("<v>([^<]*)</v>").findAll(sheet.toString(Charsets.UTF_8)).map { it.groupValues[1] }.toList()

    @Test fun `each account gets a statement with its running balance`() {
        val cash = AccountEntity(id = 2, name = "Cash: \"wallet\" & more, a name far longer than Excel allows", type = AccountType.CASH, openingBalance = rupees(100), includeInLeft = true)
        val idle = AccountEntity(id = 3, name = "Unused", type = AccountType.BANK, openingBalance = rupees(5), includeInLeft = true)
        val moved = entries + TransactionEntity(id = 3, type = TxType.TRANSFER, amount = rupees(500), accountId = 1, toAccountId = 2, occurredAt = at(today))
        val ledger = Ledger(listOf(bank, cash, idle), listOf(food), moved, emptyList(), emptyList(), PayCycle.forPayday(5, today), today)
        val parts = parts(XlsxExport.build(ledger, DateSpan(today.minusDays(6), today)))
        parts.values.forEach { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(it)) }

        val book = parts.getValue("xl/workbook.xml").toString(Charsets.UTF_8)
        val names = Regex("<sheet name=\"([^\"]*)\"").findAll(book).map { it.groupValues[1] }.toList()
        assertEquals(listOf("Summary", "Entries", "Categories", "HDFC", "Cash &quot;wallet&quot; &amp; more, a name fa"), names)
        assertEquals("every sheet is listed as a part", 5, Regex("worksheet\\+xml").findAll(parts.getValue("[Content_Types].xml").toString(Charsets.UTF_8)).count())

        val hdfc = numbers(parts.getValue("xl/worksheets/sheet4.xml"))
        assertEquals("the salary before the period is in the balance it starts from", "45000.00", hdfc[1])
        assertTrue(hdfc.containsAll(listOf("1234.56", "43765.44", "500.00", "43265.44")))
        val wallet = parts.getValue("xl/worksheets/sheet5.xml")
        assertEquals("600.00", numbers(wallet).last())
        assertTrue("Transfer from HDFC" in wallet.toString(Charsets.UTF_8))
        assertEquals(rupees(43_265) + 44, ledger.balance(1))
    }

    @Test fun `sheet names are ones Excel accepts`() {
        assertEquals(listOf("HDFC", "hdfc (2)", "Summary (2)", "A B", "Account"), XlsxExport.sheetNames(listOf("HDFC", "hdfc", "Summary", "A/B", "???")))
    }
}
