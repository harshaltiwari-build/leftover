package app.leftover.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/** A picked file as rows of cells, whatever it was saved as. */
sealed interface ImportFile {
    data class Table(val rows: List<List<String>>) : ImportFile

    /** The Excel format from before 2007, which Leftover can't read. */
    data object OldExcel : ImportFile
    data object Unreadable : ImportFile

    companion object {
        fun read(bytes: ByteArray): ImportFile = runCatching {
            fun starts(vararg b: Int) = bytes.size >= b.size && b.indices.all { bytes[it].toInt() and 0xFF == b[it] }
            when {
                starts(0x50, 0x4B, 0x03, 0x04) -> Table(XlsxReader.rows(bytes))
                starts(0xD0, 0xCF, 0x11, 0xE0) -> OldExcel
                starts(0xFF, 0xFE) || starts(0xFE, 0xFF) -> Table(CsvImport.parse(bytes.toString(Charsets.UTF_16)))
                else -> Table(CsvImport.parse(bytes.toString(Charsets.UTF_8)))
            }
        }.getOrDefault(Unreadable)
    }
}

/** Reads the first sheet of an .xlsx file: text, numbers, and dates as 2026-12-31. Formulas give their last saved value. */
object XlsxReader {
    /** Unzipped size allowed for one part, so a small file can't unpack into something that fills the phone's memory. */
    private const val MAX_PART = 40_000_000

    fun rows(bytes: ByteArray): List<List<String>> {
        val parts = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.removePrefix("/")
                if (name == "xl/sharedStrings.xml" || name == "xl/styles.xml" || name.startsWith("xl/worksheets/sheet")) parts[name] = readCapped(zip)
            }
        }
        val sheet = parts.keys.filter { it.startsWith("xl/worksheets/sheet") }
            .minByOrNull { it.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE } ?: error("no sheet")
        val strings = parts["xl/sharedStrings.xml"]?.let(::strings).orEmpty()
        val dates = parts["xl/styles.xml"]?.let(::dateStyles).orEmpty()
        return cells(parts.getValue(sheet), strings, dates)
    }

    private fun readCapped(zip: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = zip.read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            check(out.size() <= MAX_PART) { "too large" }
        }
    }

    private abstract class Handler : DefaultHandler() {
        val text = StringBuilder()
        override fun startElement(uri: String?, local: String?, qName: String, a: Attributes) = open(qName.substringAfter(':'), a)
        override fun endElement(uri: String?, local: String?, qName: String) = close(qName.substringAfter(':'))
        override fun characters(ch: CharArray, start: Int, length: Int) { text.append(ch, start, length) }

        // Spreadsheets have no reason to point at anything outside themselves.
        override fun resolveEntity(publicId: String?, systemId: String?) = org.xml.sax.InputSource(java.io.StringReader(""))
        abstract fun open(tag: String, a: Attributes)
        abstract fun close(tag: String)
    }

    private fun parse(xml: ByteArray, handler: Handler) = SAXParserFactory.newInstance().newSAXParser().parse(ByteArrayInputStream(xml), handler)

    private fun strings(xml: ByteArray): List<String> {
        val out = mutableListOf<String>()
        val item = StringBuilder()
        var phonetic = false
        parse(xml, object : Handler() {
            override fun open(tag: String, a: Attributes) { when (tag) { "si" -> item.clear(); "rPh" -> phonetic = true; "t" -> text.clear() } }
            override fun close(tag: String) { when (tag) { "t" -> if (!phonetic) item.append(text); "rPh" -> phonetic = false; "si" -> out += item.toString() } }
        })
        return out
    }

    /** Which cell styles show a date: Excel stores a date as a plain day number and only the style says so. */
    private fun dateStyles(xml: ByteArray): Set<Int> {
        val custom = HashMap<Int, String>()
        val out = mutableSetOf<Int>()
        var inCells = false
        var index = 0
        parse(xml, object : Handler() {
            override fun open(tag: String, a: Attributes) {
                when (tag) {
                    "numFmt" -> custom[a.getValue("numFmtId").toInt()] = a.getValue("formatCode").orEmpty()
                    "cellXfs" -> inCells = true
                    "xf" -> if (inCells) {
                        val id = a.getValue("numFmtId")?.toIntOrNull() ?: 0
                        val code = custom[id]?.lowercase()?.replace(Regex("\"[^\"]*\"|\\[[^]]*]"), "")
                        if (id in 14..17 || id == 22 || (code != null && 'y' in code && 'm' in code)) out += index
                        index++
                    }
                }
            }
            override fun close(tag: String) { if (tag == "cellXfs") inCells = false }
        })
        return out
    }

    private fun cells(xml: ByteArray, strings: List<String>, dates: Set<Int>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        var column = 0
        var type = ""
        var style = -1
        var value = ""
        parse(xml, object : Handler() {
            override fun open(tag: String, a: Attributes) {
                when (tag) {
                    "row" -> row = mutableListOf()
                    "c" -> {
                        column = a.getValue("r")?.let(::columnOf) ?: row.size
                        type = a.getValue("t").orEmpty(); style = a.getValue("s")?.toIntOrNull() ?: -1; value = ""
                    }
                    "v", "t" -> text.clear()
                }
            }
            override fun close(tag: String) {
                when (tag) {
                    "v" -> value = text.toString()
                    "t" -> value += text
                    "c" -> if (column < 200) {
                        while (row.size < column) row += ""
                        row += when {
                            type == "s" -> strings.getOrElse(value.trim().toIntOrNull() ?: -1) { "" }
                            type.isEmpty() || type == "n" -> number(value, style in dates)
                            else -> value
                        }.trim()
                    }
                    "row" -> if (row.any { it.isNotEmpty() }) rows += row
                }
            }
        })
        return rows
    }

    private fun columnOf(ref: String): Int = ref.takeWhile { it.isLetter() }.fold(0) { n, ch -> n * 26 + (ch.uppercaseChar() - 'A' + 1) } - 1

    private fun number(raw: String, isDate: Boolean): String {
        val n = raw.toDoubleOrNull() ?: return raw
        if (isDate) return LocalDate.of(1899, 12, 30).plusDays(n.toLong()).toString()
        // 1.0E7 and 33.330000000000005 are how files store 10000000 and 33.33.
        return java.math.BigDecimal(raw).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}
