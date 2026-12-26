package org.example.project.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class PersianDigitsTest {

    @Test
    fun convertsAsciiToPersianDigits() {
        assertEquals("۰۱۲۳۴۵۶۷۸۹۰", "01234567890".toPersianDigits())
        assertEquals("۱۲۳۴", 1234.persianDigits())
    }

    @Test
    fun normalizesPersianAndArabicDigitsToAscii() {
        assertEquals("01234567890", "۰۱۲۳۴۵۶۷۸۹۰".normalizeDigits())
        assertEquals("824695", "٨٢٤٦٩٥".normalizeDigits())
        assertEquals("sample7351", "sample۷۳۵۱".normalizeDigits())
    }
}
