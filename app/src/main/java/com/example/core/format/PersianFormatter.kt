package com.example.core.format

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class CurrencyCode(
    val code: String,
    val labelFa: String,
    val symbolFa: String
) {
    AFN("AFN", "افغانی", "افغانی"),
    USD("USD", "دالر امریکایی", "$"),
    IRR("IRR", "تومان / ریال", "تومان"),
    EUR("EUR", "یورو", "€"),
    PKR("PKR", "کلدار پاکستانی", "کلدار")
}

object PersianFormatter {

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(persianDigits[ch - '0'])
                in '٠'..'٩' -> sb.append(persianDigits[ch - '٠'])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                '٫' -> sb.append('.')
                '٬', ',' -> {} // stripped when parsing
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Normalizes Persian/Arabic character variants (ي/ی, ك/ک, ة/ه) and digits for reliable search.
     */
    fun normalizeForSearch(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase(Locale.ROOT)) {
            when (ch) {
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة' -> sb.append('ه')
                'أ', 'إ', 'آ' -> sb.append('ا')
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                '\u200C' -> sb.append(' ') // ZWNJ friendly matching
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    fun containsNormalized(haystack: String, query: String): Boolean {
        val normQuery = normalizeForSearch(query)
        if (normQuery.isEmpty()) return true
        return normalizeForSearch(haystack).contains(normQuery)
    }

    /**
     * Parses user-entered amount string into exact minor units (1 unit = 100 minor units).
     * Never uses Double/Float to prevent monetary drift.
     */
    fun parseAmountToMinor(input: String): Long? {
        val cleaned = toEnglishDigits(input)
            .replace("٬", "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            bd.movePointRight(2).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun minorToDisplayNumber(
        amountMinor: Long,
        usePersianDigits: Boolean = true
    ): String {
        val bd = BigDecimal.valueOf(amountMinor).movePointLeft(2)
        val isWhole = bd.stripTrailingZeros().scale() <= 0
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = if (usePersianDigits) '٬' else ','
            decimalSeparator = if (usePersianDigits) '٫' else '.'
        }
        val df = if (isWhole) {
            DecimalFormat("#,##0", symbols)
        } else {
            DecimalFormat("#,##0.##", symbols)
        }
        val formatted = df.format(bd)
        return if (usePersianDigits) toPersianDigits(formatted) else formatted
    }

    fun formatMoney(
        amountMinor: Long,
        currencyCode: String = CurrencyCode.AFN.code,
        usePersianDigits: Boolean = true,
        hideAmounts: Boolean = false,
        showSign: Boolean = false
    ): String {
        if (hideAmounts) return "••••••"
        val currency = CurrencyCode.entries.find { it.code == currencyCode } ?: CurrencyCode.AFN
        val absNumber = minorToDisplayNumber(kotlin.math.abs(amountMinor), usePersianDigits)
        val sign = when {
            amountMinor < 0 -> "-"
            showSign && amountMinor > 0 -> "+"
            else -> ""
        }
        return "$sign$absNumber ${currency.symbolFa}"
    }

    fun minorToEditableString(amountMinor: Long): String {
        val bd = BigDecimal.valueOf(amountMinor).movePointLeft(2).stripTrailingZeros()
        return bd.toPlainString()
    }

    fun convertCrossCurrency(
        amountMinor: Long,
        exchangeRateStr: String
    ): Long? {
        return try {
            val rate = BigDecimal(toEnglishDigits(exchangeRateStr).trim())
            if (rate <= BigDecimal.ZERO) return null
            val sourceMajor = BigDecimal.valueOf(amountMinor).movePointLeft(2)
            val targetMinor = sourceMajor.multiply(rate).movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
            targetMinor.longValueExact()
        } catch (_: Exception) {
            null
        }
    }
}
