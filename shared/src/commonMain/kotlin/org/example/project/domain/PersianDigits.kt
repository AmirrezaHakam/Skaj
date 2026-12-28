package org.example.project.domain

private const val PersianZero = '۰'
private const val ArabicZero = '٠'

fun Int.persianDigits(): String = toString().toPersianDigits()

fun String.toPersianDigits(): String = buildString(length) {
    for (ch in this@toPersianDigits) {
        append(
            when (ch) {
                in '0'..'9' -> PersianZero + (ch - '0')
                in ArabicZero..(ArabicZero + 9) -> PersianZero + (ch - ArabicZero)
                else -> ch
            },
        )
    }
}

fun String.normalizeDigits(): String = buildString(length) {
    for (ch in this@normalizeDigits) {
        append(
            when (ch) {
                in PersianZero..(PersianZero + 9) -> '0' + (ch - PersianZero)
                in ArabicZero..(ArabicZero + 9) -> '0' + (ch - ArabicZero)
                else -> ch
            },
        )
    }
}

/**
 * Normalizes Persian/Arabic letters (`ي`/`ی`, `ك`/`ک`, Alef/Teh variants), strips diacritics and
 * Tatweel, converts ZWNJ and punctuation/whitespace runs into single spaces, normalizes digits to
 * ASCII, and lowercases Latin characters for resilient free-text search matching.
 */
fun String.normalizePersianForSearch(): String = buildString(length) {
    var pendingSpace = false
    for (ch in this@normalizePersianForSearch) {
        when (ch) {
            // Strip Arabic diacritics / harakat and Tatweel.
            in '\u064B'..'\u065F', '\u0670', '\u0640' -> Unit
            // Treat ZWNJ, hyphens, and whitespace as a single word separator.
            '\u200C', '-', '–', '—' -> if (isNotEmpty()) pendingSpace = true
            else -> if (ch.isWhitespace()) {
                if (isNotEmpty()) pendingSpace = true
            } else {
                if (pendingSpace) {
                    append(' ')
                    pendingSpace = false
                }
                append(
                    when (ch) {
                        '\u064A', '\u0649', '\u0626' -> 'ی' // ي ى ئ -> ی
                        '\u0643' -> 'ک' // ك -> ک
                        '\u0629', '\u06C0' -> 'ه' // ة ۀ -> ه
                        '\u0623', '\u0625', '\u0622', '\u0671' -> 'ا' // أ إ آ ٱ -> ا
                        '\u0624' -> 'و' // ؤ -> و
                        in PersianZero..(PersianZero + 9) -> '0' + (ch - PersianZero)
                        in ArabicZero..(ArabicZero + 9) -> '0' + (ch - ArabicZero)
                        else -> ch.lowercaseChar()
                    },
                )
            }
        }
    }
}
