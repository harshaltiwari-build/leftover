package app.leftover.domain

import app.leftover.data.db.GroupEntity
import app.leftover.data.db.GroupKind
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Bringing in a Splitwise group, a Money Manager export, and Excel files. */
class HistoryImportTest {
    private val splitwise = """
        Date,Description,Category,Cost,Currency,Asha,Priya,Rahul

        2026-10-01,Dinner,Dining out,900.00,INR,600.00,-300.00,-300.00
        2026-10-02,Cab,Taxi,100.00,INR,-33.34,66.67,-33.33
        2026-10-03,Hotel,Hotel,3000.00,INR,1000.00,-1000.00,0.00
        2026-10-04,Priya P. paid Asha A.,Payment,200.00,INR,-200.00,200.00,0.00
        2026-10-05,Rahul R. paid Priya P.,Payment,50.00,INR,0.00,-50.00,50.00
        2026-10-06,Coffee,Dining out,10.00,USD,5.00,-5.00,0.00
        2026-10-07,Broken,General,100.00,INR,90.00,-20.00,0.00

        2026-10-20,Total balance, , ,INR,1366.66,-1283.33,-83.33
    """.trimIndent()

    private fun file() = SplitwiseImport.read(CsvImport.parse(splitwise))!!

    @Test fun splitwiseLinesAreRead() {
        val f = file()
        assertEquals(listOf("Asha", "Priya", "Rahul"), f.members)
        assertEquals(5, f.rows.size)
        assertEquals(1, f.otherCurrency)
        assertEquals(1, f.unreadable)
    }

    @Test fun splitwiseBalancesComeOutTheSame() {
        val f = file()
        val plan = SplitwiseImport.plan(f, me = 0)
        assertEquals(SplitwiseBill(LocalDate.of(2026, 10, 1), "Dinner", "Dining out", rupees(900), 0, mapOf(1 to rupees(300), 2 to rupees(300), 0 to rupees(300))), plan.bills.first())
        assertEquals(listOf(SplitwisePayment(LocalDate.of(2026, 10, 4), 1, rupees(200), SettleDirection.THEY_PAID)), plan.payments)
        assertEquals(1, plan.betweenOthers)
        // Paid minus owed for each member, from what will be saved, against the file's own columns.
        val nets = LongArray(3)
        plan.bills.forEach { b -> nets[b.payer] += b.total; b.shares.forEach { (who, amount) -> nets[who] -= amount }; assertEquals(b.total, b.shares.values.sum()) }
        plan.payments.forEach { p -> val d = if (p.direction == SettleDirection.YOU_PAID) p.amount else -p.amount; nets[0] += d; nets[p.other] -= d }
        assertEquals((0..2).map { i -> f.rows.sumOf { it.nets[i] } }, nets.toList())
    }

    @Test fun aBillTwoPeoplePaidForBecomesTwo() {
        val row = SplitwiseRow(LocalDate.of(2026, 10, 1), "Trip", "", rupees(1000), listOf(rupees(300), rupees(200), rupees(-400), rupees(-100)), false)
        val bills = SplitwiseImport.plan(SplitwiseFile(listOf("a", "b", "c", "d"), listOf(row), 0, 0), 0).bills
        assertEquals(2, bills.size)
        assertEquals(rupees(1000), bills.sumOf { it.total })
        val nets = LongArray(4)
        bills.forEach { b -> nets[b.payer] += b.total; b.shares.forEach { (who, amount) -> nets[who] -= amount } }
        assertEquals(row.nets, nets.toList())
    }

    @Test fun aNewerExportAddsOnlyWhatIsNew() {
        val plan = SplitwiseImport.plan(file(), 0)
        val dinner = SharedExpenseEntity(id = 1, title = "Dinner", total = rupees(900), paidBy = ME, groupId = 4, occurredAt = LocalDate.of(2026, 10, 1).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        val book = SharedBook(listOf(PersonEntity(1, "Priya")), listOf(GroupEntity(4, "Goa", GroupKind.TRIP)), emptyList(), listOf(dinner), listOf(SplitShareEntity(expenseId = 1, personId = ME, amount = rupees(900))), emptyList())
        val fresh = SplitwiseImport.fresh(plan, book, 4) { if (it == 0) ME else it.toLong() }
        assertEquals(plan.bills.size - 1, fresh.bills.size)
        assertFalse(fresh.bills.any { it.title == "Dinner" })
        assertEquals(plan, SplitwiseImport.fresh(plan, book, null) { null })
    }

    @Test fun aBankStatementIsNeither() {
        val bank = CsvImport.parse("Date,Narration,Debit,Credit\n01/10/2026,Swiggy,100,\n")
        assertFalse(SplitwiseImport.matches(bank)); assertFalse(MoneyManagerImport.matches(bank))
        assertNull(SplitwiseImport.read(bank)); assertNull(MoneyManagerImport.read(bank))
    }

    private val money = listOf(
        listOf("Date", "Account", "Category", "Subcategory", "Note", "INR", "Income/Expense", "Description", "Amount", "Currency", "Account"),
        listOf("10/14/2026 20:15:00", "HDFC", "🍜 Food", "Dinner", "Swiggy", "450", "Exp.", "late", "450", "INR", "HDFC"),
        listOf("10/12/2026 09:00:00", "HDFC", "💰 Salary", "", "", "42000", "Income", "", "42000", "INR", "HDFC"),
        listOf("10/11/2026 09:00:00", "HDFC", "Cash", "", "ATM", "2000", "Transfer-Out", "", "2000", "INR", "HDFC"),
        listOf("10/11/2026 09:00:00", "Cash", "HDFC", "", "ATM", "2000", "Transfer-In", "", "2000", "INR", "Cash"),
        listOf("10/10/2026 09:00:00", "Cash", "Food", "", "", "9", "Exp.", "", "9", "USD", "Cash"),
    )

    @Test fun moneyManagerKeepsAccountsCategoriesAndTransfers() {
        val f = MoneyManagerImport.read(money)!!
        assertEquals(listOf(HistoryKind.EXPENSE, HistoryKind.INCOME, HistoryKind.TRANSFER), f.rows.map { it.kind })
        assertEquals(HistoryRow(LocalDate.of(2026, 10, 14), HistoryKind.EXPENSE, rupees(450), "HDFC", null, "Food", "Swiggy", "late"), f.rows[0])
        assertEquals("Salary", f.rows[1].category)
        assertEquals("Cash", f.rows[2].toAccount)
        assertEquals(listOf("HDFC", "Cash"), f.accounts)
        assertEquals(1, f.otherCurrency)
        assertEquals(DateStyle.MONTH_DAY_YEAR, f.style)
    }

    @Test fun datesThatReadTwoWaysFollowTheOrderOfTheFile() {
        // Newest first only makes sense as 1 Oct, 2 Sep, 3 Aug.
        val rows = listOf(money[0]) + listOf("1/10/2026", "2/9/2026", "3/8/2026").map { listOf(it) + money[1].drop(1) }
        val f = MoneyManagerImport.read(rows)!!
        assertEquals(DateStyle.DAY_MONTH_YEAR, f.style)
        assertTrue(DateStyle.MONTH_DAY_YEAR in f.styles)
        assertEquals(LocalDate.of(2026, 1, 10), MoneyManagerImport.read(rows, DateStyle.MONTH_DAY_YEAR)!!.rows.first().date)
    }

    @Test fun rowsAlreadyInLeftoverAreFlaggedOnce() {
        val f = MoneyManagerImport.read(money + listOf(money[1]))!!
        val have = TransactionEntity(type = TxType.EXPENSE, amount = rupees(450), accountId = 1, occurredAt = LocalDate.of(2026, 10, 14).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        assertEquals(setOf(0), MoneyManagerImport.duplicates(f.rows, listOf(have)))
    }

    private fun xlsx(vararg parts: Pair<String, String>) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> parts.forEach { (name, xml) -> zip.putNextEntry(ZipEntry(name)); zip.write(xml.toByteArray()); zip.closeEntry() } }
    }.toByteArray()

    @Test fun excelFilesAreRead() {
        val bytes = xlsx(
            "xl/sharedStrings.xml" to "<sst><si><t>Date</t></si><si><r><t>Swi</t></r><r><t>ggy</t></r></si></sst>",
            "xl/styles.xml" to """<styleSheet><numFmts><numFmt numFmtId="170" formatCode="dd/mm/yyyy hh:mm"/></numFmts><cellStyleXfs><xf numFmtId="14"/></cellStyleXfs><cellXfs><xf numFmtId="0"/><xf numFmtId="170"/></cellXfs></styleSheet>""",
            "xl/worksheets/sheet1.xml" to """<worksheet><sheetData><row><c r="A1" t="s"><v>0</v></c><c r="C1" t="inlineStr"><is><t>Amount &amp; tax</t></is></c></row><row/>
                <row><c r="A3" s="1"><v>46309.84</v></c><c r="B3" t="s"><v>1</v></c><c r="C3"><v>33.330000000000005</v></c></row></sheetData></worksheet>""",
        )
        assertEquals(ImportFile.Table(listOf(listOf("Date", "", "Amount & tax"), listOf("2026-10-14", "Swiggy", "33.33"))), ImportFile.read(bytes))
    }

    @Test fun otherFilesAreToldApart() {
        assertEquals(ImportFile.OldExcel, ImportFile.read(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 1)))
        assertEquals(ImportFile.Unreadable, ImportFile.read(xlsx("hello.txt" to "hi")))
        assertEquals(ImportFile.Table(listOf(listOf("a", "b"))), ImportFile.read("a\tb".toByteArray(Charsets.UTF_16)))
    }
}
