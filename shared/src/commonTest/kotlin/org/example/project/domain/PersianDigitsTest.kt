package org.example.project.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class PersianDigitsTest {

    @Test
    fun convertsAsciiToPersianDigits() {
        assertEquals("۰۹۱۲۳۴۵۶۷۸۹", "09123456789".toPersianDigits())
        assertEquals("۱۲۳۴", 1234.persianDigits())
    }

    @Test
    fun normalizesPersianAndArabicDigitsToAscii() {
        assertEquals("09123456789", "۰۹۱۲۳۴۵۶۷۸۹".normalizeDigits())
        assertEquals("123456", "١٢٣٤٥٦".normalizeDigits())
        assertEquals("skaj1405", "skaj۱۴۰۵".normalizeDigits())
    }
}
