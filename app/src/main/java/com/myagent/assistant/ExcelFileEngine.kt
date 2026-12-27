package com.myagent.assistant

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Small, dependency-free OOXML XLSX engine. Produces and reads genuine .xlsx ZIP packages. */
object ExcelFileEngine {
    data class WorkbookData(val sheets: List<Pair<String, List<List<String>>>>)

    fun createWorkbook(rows: List<List<String>>, sheetName: String = "Sheet1"): ByteArray {
        require(rows.isNotEmpty()) { "Excel-এ অন্তত একটি row প্রয়োজন।" }
        val columnCount = rows.maxOfOrNull { it.size } ?: 0
        require(ExcelInputPolicy.acceptsDimensions(rows.size, columnCount)) {
            "Excel workbook-এর row/column সীমা অতিক্রম করেছে।"
        }
        require(rows.all { row -> row.all(ExcelInputPolicy::acceptsCellText) }) {
            "Excel cell-এর লেখা ৩২,৭৬৭ অক্ষরের বেশি হতে পারবে না।"
        }
        val safeName = sheetName.replace(Regex("[\\\\/?*\\[\\]:]"), "_").take(31).ifBlank { "Sheet1" }
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rowIndex, row ->
                append("<row r=\"").append(rowIndex + 1).append("\">")
                row.forEachIndexed { colIndex, raw ->
                    val ref = columnName(colIndex + 1) + (rowIndex + 1)
                    val value = raw.trim()
                    val formula = value.startsWith("=") && value.length > 1
                    val numeric = !formula && value.isNotEmpty() && value.toDoubleOrNull() != null
                    if (formula) {
                        append("<c r=\"").append(ref).append("\"><f>")
                            .append(xmlEscape(value.drop(1))).append("</f></c>")
                    } else if (numeric) {
                        append("<c r=\"").append(ref).append("\"><v>").append(value).append("</v></c>")
                    } else {
                        append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                            .append(xmlEscape(value)).append("</t></is></c>")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }
        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="${xmlEscape(safeName)}" sheetId="1" r:id="rId1"/></sheets></workbook>"""
        val types = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>"""
        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
        val bookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            put(zip, "[Content_Types].xml", types)
            put(zip, "_rels/.rels", rootRels)
            put(zip, "xl/workbook.xml", workbook)
            put(zip, "xl/_rels/workbook.xml.rels", bookRels)
            put(zip, "xl/worksheets/sheet1.xml", sheetXml)
        }
        return out.toByteArray()
    }

    fun readWorkbook(bytes: ByteArray): WorkbookData {
        require(ExcelInputPolicy.acceptsInputSize(bytes.size)) {
            "XLSX ফাইল খালি অথবা ১০ MB-এর বেশি।"
        }
        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            var entryCount = 0
            var expandedBytes = 0L
            while (entry != null) {
                entryCount += 1
                require(ExcelInputPolicy.acceptsEntryCount(entryCount)) {
                    "XLSX archive-এ অতিরিক্ত entry রয়েছে।"
                }
                if (!entry.isDirectory) {
                    val selected = entry.name == "xl/sharedStrings.xml" ||
                        entry.name.matches(Regex("xl/worksheets/sheet[0-9]+\\.xml"))
                    val output = if (selected) ByteArrayOutputStream() else null
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        expandedBytes += count
                        require(expandedBytes <= ExcelInputPolicy.MAX_EXPANDED_XML_BYTES.toLong()) {
                            "XLSX archive-এর expanded data ২০ MB-এর বেশি।"
                        }
                        output?.write(buffer, 0, count)
                    }
                    if (output != null) entries[entry.name] = output.toString(Charsets.UTF_8.name())
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        require(entries.keys.any { it.matches(Regex("xl/worksheets/sheet[0-9]+\\.xml")) }) {
            "XLSX workbook-এ কোনো worksheet পাওয়া যায়নি।"
        }
        val shared = entries["xl/sharedStrings.xml"]?.let { xml ->
            Regex("<si[^>]*>(.*?)</si>", setOf(RegexOption.DOT_MATCHES_ALL)).findAll(xml).map { si ->
                Regex("<t[^>]*>(.*?)</t>", setOf(RegexOption.DOT_MATCHES_ALL)).findAll(si.groupValues[1])
                    .joinToString("") { xmlUnescape(it.groupValues[1]) }
            }.toList()
        } ?: emptyList()
        val sheets = entries.filterKeys { it.startsWith("xl/worksheets/sheet") }.toSortedMap().entries.mapIndexed { index, entry ->
            val rows = Regex("<row[^>]*>(.*?)</row>", setOf(RegexOption.DOT_MATCHES_ALL)).findAll(entry.value).map { rowMatch ->
                val cells = linkedMapOf<Int, String>()
                Regex("<c([^>]*)>(.*?)</c>", setOf(RegexOption.DOT_MATCHES_ALL)).findAll(rowMatch.groupValues[1]).forEach { cell ->
                    val attrs = cell.groupValues[1]
                    val body = cell.groupValues[2]
                    val ref = Regex("r=\\\"([A-Z]+)[0-9]+\\\"").find(attrs)?.groupValues?.get(1) ?: return@forEach
                    val col = columnNumber(ref)
                    val type = Regex("t=\\\"([^\\\"]+)\\\"").find(attrs)?.groupValues?.get(1)
                    val formula = Regex("<f[^>]*>(.*?)</f>", setOf(RegexOption.DOT_MATCHES_ALL)).find(body)?.groupValues?.get(1)
                    val value = Regex("<v[^>]*>(.*?)</v>", setOf(RegexOption.DOT_MATCHES_ALL)).find(body)?.groupValues?.get(1)
                    val inline = Regex("<t[^>]*>(.*?)</t>", setOf(RegexOption.DOT_MATCHES_ALL)).find(body)?.groupValues?.get(1)
                    val text = when {
                        formula != null -> "=" + xmlUnescape(formula)
                        type == "s" -> shared.getOrNull(value?.toIntOrNull() ?: -1).orEmpty()
                        inline != null -> xmlUnescape(inline)
                        else -> value?.let(::xmlUnescape).orEmpty()
                    }
                    cells[col] = text
                }
                val max = cells.keys.maxOrNull() ?: 0
                (1..max).map { cells[it].orEmpty() }
            }.toList()
            val columnCount = rows.maxOfOrNull { it.size } ?: 0
            require(ExcelInputPolicy.acceptsDimensions(rows.size, columnCount)) {
                "XLSX worksheet-এর row/column সীমা অতিক্রম করেছে।"
            }
            require(rows.all { row -> row.all(ExcelInputPolicy::acceptsCellText) }) {
                "XLSX cell-এর লেখা ৩২,৭৬৭ অক্ষরের বেশি।"
            }
            ("Sheet${index + 1}" to rows)
        }
        return WorkbookData(sheets)
    }

    fun readText(bytes: ByteArray, maxChars: Int = 45000): String =
        readWorkbook(bytes).sheets.joinToString("\n\n") { (name, rows) ->
            "[$name]\n" + rows.joinToString("\n") { it.joinToString(" | ") }
        }.take(maxChars)

    private fun put(zip: ZipOutputStream, name: String, value: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
    private fun columnName(number: Int): String {
        var n = number
        val out = StringBuilder()
        while (n > 0) { val r = (n - 1) % 26; out.append(('A'.code + r).toChar()); n = (n - 1) / 26 }
        return out.reverse().toString()
    }
    private fun columnNumber(name: String): Int = name.fold(0) { acc, c -> acc * 26 + (c - 'A' + 1) }
    private fun xmlEscape(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
    private fun xmlUnescape(value: String) = value.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
}
