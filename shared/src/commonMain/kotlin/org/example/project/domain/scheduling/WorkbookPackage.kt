package org.example.project.domain.scheduling

private const val office = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val excel = "application/vnd.openxmlformats-officedocument.spreadsheetml"
internal const val sheetNamespace = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"

private fun relationships(parts: List<Pair<String, String>>) = buildString {
    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
    parts.forEachIndexed { index, (type, target) ->
        append("""<Relationship Id="rId${index + 1}" Type="$office/$type" Target="$target"/>""")
    }
    append("</Relationships>")
}

internal fun workbookPackage(sheets: Map<String, String>, ranges: Map<String, String>): ByteArray {
    val parts = linkedMapOf<String, String>()
    val worksheets = sheets.values.mapIndexed { i, xml ->
        val path = "worksheets/sheet${i + 1}.xml"
        parts["xl/$path"] = xml
        "worksheet" to path
    }
    parts["_rels/.rels"] = relationships(listOf("officeDocument" to "xl/workbook.xml"))
    parts["xl/_rels/workbook.xml.rels"] = relationships(worksheets + ("styles" to "styles.xml"))
    parts["[Content_Types].xml"] = buildString {
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        fun part(path: String, kind: String) {
            append("""<Override PartName="/xl/$path" ContentType="$excel.$kind+xml"/>""")
        }
        part("workbook.xml", "sheet.main")
        part("styles.xml", "styles")
        worksheets.forEach { part(it.second, "worksheet") }
        append("</Types>")
    }
    parts["xl/workbook.xml"] = buildString {
        append("""<workbook xmlns="$sheetNamespace" xmlns:r="$office"><sheets>""")
        sheets.keys.forEachIndexed { index, name ->
            append("""<sheet name="$name" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets><definedNames>")
        ranges.forEach { (name, ref) -> append("""<definedName name="$name">$ref</definedName>""") }
        append("""</definedNames><calcPr calcMode="auto" fullCalcOnLoad="1"/></workbook>""")
    }
    parts["xl/styles.xml"] = styles()
    return storedZip(parts)
}

private fun styles() = buildString {
    append("""<styleSheet xmlns="$sheetNamespace"><fonts count="2">
        <font><sz val="11"/><name val="Tahoma"/></font>
        <font><b/><color rgb="FFFAF6EC"/><sz val="11"/><name val="Tahoma"/></font></fonts>
        <fills count="6"><fill><patternFill patternType="none"/></fill>
        <fill><patternFill patternType="gray125"/></fill>""")
    for (color in listOf("35422E", "F0E8D8", "E6EAD9", "F3E0D4")) {
        append("""<fill><patternFill patternType="solid"><fgColor rgb="FF$color"/><bgColor indexed="64"/></patternFill></fill>""")
    }
    append("""</fills><borders count="1"><border/></borders>
        <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
        <cellXfs count="6">""")
    // Normal, header, absent, locked, vacant and editable.
    listOf(0, 2, 3, 4, 5, 0).forEachIndexed { index, fill ->
        val font = if (index == 1) 1 else 0
        val locked = if (index >= 4) 0 else 1
        append("""<xf xfId="0" numFmtId="0" fontId="$font" fillId="$fill" borderId="0"
            applyAlignment="1" applyProtection="1" applyFont="1" applyFill="1">
            <alignment horizontal="center" vertical="center" wrapText="1" readingOrder="2"/>
            <protection locked="$locked"/></xf>""")
    }
    append("""</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>""")
}

// Small, fixed set of stored entries. A fixed DOS date and no platform extras keep files reproducible.
private class Part(val name: ByteArray, val bytes: ByteArray) {
    var offset = 0
    val crc = bytes.fold(-1) { crc, byte ->
        var value = crc xor (byte.toInt() and 255)
        repeat(8) { value = (value ushr 1) xor (if (value and 1 == 1) 0xedb88320.toInt() else 0) }
        value
    }.inv()
}

private fun storedZip(files: Map<String, String>): ByteArray {
    val parts = files.map { Part(it.key.encodeToByteArray(), it.value.encodeToByteArray()) }
    val buffer = ByteArray(22 + parts.sumOf { 30 + 46 + 2 * it.name.size + it.bytes.size })
    var pos = 0
    fun short(value: Int) {
        buffer[pos++] = value.toByte()
        buffer[pos++] = (value ushr 8).toByte()
    }
    fun int(value: Int) {
        short(value)
        short(value ushr 16)
    }
    fun write(data: ByteArray) {
        data.copyInto(buffer, pos)
        pos += data.size
    }
    fun header(part: Part) {
        short(20)
        short(0x800)
        short(0)
        short(0)
        short(33)
        int(part.crc)
        int(part.bytes.size)
        int(part.bytes.size)
        short(part.name.size)
        short(0)
    }
    for (part in parts) {
        part.offset = pos
        int(0x04034b50)
        header(part)
        write(part.name)
        write(part.bytes)
    }
    val directory = pos
    for (part in parts) {
        int(0x02014b50)
        short(20)
        header(part)
        short(0)
        short(0)
        short(0)
        int(0)
        int(part.offset)
        write(part.name)
    }
    val size = pos - directory
    int(0x06054b50)
    short(0)
    short(0)
    short(parts.size)
    short(parts.size)
    int(size)
    int(directory)
    short(0)
    check(pos == buffer.size)
    return buffer
}
