package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.zip.ZipInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ExcelFileEngineTest {
    @Test fun generatedWorkbookCanBeReadBack() {
        val original = listOf(
            listOf("Name", "Amount"),
            listOf("Muntasir", "125.50"),
            listOf("বাংলা", "শেষ")
        )
        val decoded = ExcelFileEngine.readWorkbook(ExcelFileEngine.createWorkbook(original))
        assertEquals(original, decoded.sheets.single().second)
    }

    @Test fun generatedWorkbookEscapesXmlContent() {
        val original = listOf(listOf("A & B", "<tag>", "\"quoted\""))
        val decoded = ExcelFileEngine.readWorkbook(ExcelFileEngine.createWorkbook(original))
        assertEquals(original, decoded.sheets.single().second)
    }

    @Test fun rejectsOversizedGeneratedWorksheets() {
        assertThrows(IllegalArgumentException::class.java) {
            ExcelFileEngine.createWorkbook(List(ExcelInputPolicy.MAX_ROWS + 1) { listOf("x") })
        }
        assertThrows(IllegalArgumentException::class.java) {
            ExcelFileEngine.createWorkbook(listOf(List(ExcelInputPolicy.MAX_COLUMNS + 1) { "x" }))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ExcelFileEngine.createWorkbook(listOf(listOf("x".repeat(ExcelInputPolicy.MAX_CELL_CHARS + 1))))
        }
    }

    @Test fun rejectsEmptyOversizedAndMalformedInput() {
        assertThrows(IllegalArgumentException::class.java) { ExcelFileEngine.readWorkbook(byteArrayOf()) }
        assertThrows(IllegalArgumentException::class.java) {
            ExcelFileEngine.readWorkbook(ByteArray(ExcelInputPolicy.MAX_INPUT_BYTES + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ExcelFileEngine.readWorkbook(ByteArray(32) { 1 })
        }
    }

    @Test fun rejectsArchiveWithoutWorksheet() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("README.txt"))
                zip.write("not a workbook".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        assertThrows(IllegalArgumentException::class.java) {
            ExcelFileEngine.readWorkbook(bytes)
        }
    }

    @Test fun formulaLikeUserTextIsStoredAsLiteralText() {
        val formulaLike = "=HYPERLINK(\"https://example.invalid\",\"click\")"
        val bytes = ExcelFileEngine.createWorkbook(listOf(listOf(formulaLike)))
        val worksheet = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            var xml = ""
            while (entry != null) {
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    xml = zip.readBytes().toString(Charsets.UTF_8)
                    break
                }
                entry = zip.nextEntry
            }
            xml
        }
        assertFalse(worksheet.contains("<f>"))
        assertEquals(formulaLike, ExcelFileEngine.readWorkbook(bytes).sheets.single().second.single().single())
    }
}
