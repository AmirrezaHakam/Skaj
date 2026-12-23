package org.example.project.domain.scheduling

import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.*
import org.example.project.domain.*

class WorkbookTest {
    @Test fun portableZipHasThreeRtlSheetsWithEditableSeatsAndLiteralText() {
        val week = schedulingWeekStartingAt(DemoBranchFixture.liveWeekStart, 0)
        val staff = DemoBranchFixture.roster.mapIndexed { i, person ->
            if (i in 2..3) person.copy(displayName = "نمونه & <تکراری>") else person
        }
        val requests = DemoBranchFixture.submissions.associateBy { it.staffId!! }.toMutableMap()
        val person = staff[2].id
        requests[person] = requests.getValue(person).setNote(Weekday.Saturday, "=1+2 & <متن>")
        val schedule = BranchScheduleSolver.generate(week, staff, requests,
            lockedAssignments = mapOf(Weekday.Saturday to mapOf("OpenBar-1" to person)))
        val model = ScheduleWorkbook(schedule, staff, requests, mapOf(person to 2), 8, "منتشرشده")
        assertEquals("skaj-velenjak-1405-09-28-v8.xlsx", model.fileName)
        val bytes = model.bytes()
        assertContentEquals(bytes, model.bytes())
        val parts = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                assertEquals(0, entry.method)
                parts[entry.name] = zip.readBytes().decodeToString(throwOnInvalidSequence = true)
            }
        }
        val required = setOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/styles.xml",
            "xl/_rels/workbook.xml.rels", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml", "xl/worksheets/sheet3.xml")
        assertEquals(required, parts.keys)
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        parts.values.forEach { parser.parse(it.byteInputStream()) }
        val workbook = parts.getValue("xl/workbook.xml")
        listOf("برنامه هفتگی", "درخواست‌ها و هشدارها", "وضعیت پوشش و قدرت").forEach { assertContains(workbook, it) }
        fun sheet(i: Int) = parts.getValue("xl/worksheets/sheet$i.xml").also { assertContains(it, """rightToLeft="1"""") }
        val plan = sheet(1)
        assertContains(plan, "<formula1>Roster</formula1>")
        assertContains(plan, """r="D3" s="3"""")
        assertContains(plan, """r="H3" s="2"""")
        assertFalse("D3" in plan.substringAfter("sqref=\"").substringBefore('"').split(' '))
        assertContains(plan, week.rangeLabel)
        val details = sheet(2)
        assertContains(details, ">۳ · نمونه &amp; &lt;تکراری&gt;")
        assertContains(details, ">۴ · نمونه &amp; &lt;تکراری&gt;")
        assertContains(details, "=1+2 &amp; &lt;متن&gt;")
        assertFalse("<f>=1+2" in details)
        assertFalse(staff.any { it.id in details })
        assertContains(sheet(3), "SUMPRODUCT")
        assertContains(sheet(3), "COUNTBLANK")
        assertContains(sheet(3), "AND(E15=1,F15&gt;=3)")
        assertContains(sheet(3), "OR(E3&gt;=1,F3&gt;=2)")
        val file = File("build/verification/${model.fileName}")
        file.parentFile.mkdirs()
        file.writeBytes(bytes)
        ZipFile(file).use { assertEquals(required, it.entries().asSequence().map { entry -> entry.name }.toSet()) }
    }
}
