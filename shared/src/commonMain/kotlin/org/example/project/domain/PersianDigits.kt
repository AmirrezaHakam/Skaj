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
