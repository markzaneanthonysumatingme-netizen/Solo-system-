package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

data class CurrencyInfo(
    val code: String,
    val displayName: String,
    val symbol: String,
    val fractionDigits: Int,
    val isPinned: Boolean = false
)

/**
 * Full ISO 4217 currency catalog and exact integer minor-unit arithmetic.
 * Never uses Float/Double for money calculations.
 */
object CurrencyUtils {

    private val PINNED_CODES = listOf(
        "PHP", "USD", "EUR", "GBP", "JPY", "KRW", "CNY", "SGD", "MYR",
        "IDR", "THB", "INR", "AUD", "CAD", "CHF", "HKD", "SAR", "AED", "NZD"
    )

    private val KNOWN_SYMBOLS = mapOf(
        "PHP" to "₱",
        "USD" to "$",
        "EUR" to "€",
        "GBP" to "£",
        "JPY" to "¥",
        "KRW" to "₩",
        "CNY" to "¥",
        "SGD" to "S$",
        "MYR" to "RM",
        "IDR" to "Rp",
        "THB" to "฿",
        "INR" to "₹",
        "AUD" to "A$",
        "CAD" to "C$",
        "CHF" to "CHF",
        "HKD" to "HK$",
        "SAR" to "SAR",
        "AED" to "AED",
        "NZD" to "NZ$"
    )

    // Explicit overrides for currencies where some older Android ICU tables report wrong digits
    private val FRACTION_OVERRIDES = mapOf(
        "JPY" to 0,
        "KRW" to 0,
        "IDR" to 0,
        "VND" to 0,
        "CLP" to 0,
        "ISK" to 0,
        "PYG" to 0,
        "BHD" to 3,
        "KWD" to 3,
        "OMR" to 3,
        "JOD" to 3,
        "TND" to 3
    )

    private val EXCLUDED_NON_CIRCULATING = setOf(
        "XAG", "XAU", "XBA", "XBB", "XBC", "XBD", "XDR", "XPD", "XPT", "XSU", "XTS", "XUA", "XXX"
    )

    val allCurrencies: List<CurrencyInfo> by lazy {
        val available = runCatching {
            Currency.getAvailableCurrencies()
                .filter { it.currencyCode.length == 3 && it.currencyCode !in EXCLUDED_NON_CIRCULATING }
                .map { c ->
                    val code = c.currencyCode
                    val digits = FRACTION_OVERRIDES[code] ?: c.defaultFractionDigits.coerceIn(0, 3)
                    val sym = KNOWN_SYMBOLS[code] ?: runCatching { c.getSymbol(Locale.US) }.getOrDefault(code)
                    val name = runCatching { c.getDisplayName(Locale.US) }.getOrDefault(code)
                    CurrencyInfo(
                        code = code,
                        displayName = name,
                        symbol = sym,
                        fractionDigits = digits,
                        isPinned = code in PINNED_CODES
                    )
                }
        }.getOrDefault(emptyList())

        val map = available.associateBy { it.code }.toMutableMap()
        // Guarantee pinned currencies exist even in minimal JVM environments
        val fallbackNames = mapOf(
            "PHP" to "Philippine Peso", "USD" to "US Dollar", "EUR" to "Euro",
            "GBP" to "British Pound", "JPY" to "Japanese Yen", "KRW" to "South Korean Won",
            "CNY" to "Chinese Yuan", "SGD" to "Singapore Dollar", "MYR" to "Malaysian Ringgit",
            "IDR" to "Indonesian Rupiah", "THB" to "Thai Baht", "INR" to "Indian Rupee",
            "AUD" to "Australian Dollar", "CAD" to "Canadian Dollar", "CHF" to "Swiss Franc",
            "HKD" to "Hong Kong Dollar", "SAR" to "Saudi Riyal", "AED" to "UAE Dirham",
            "NZD" to "New Zealand Dollar"
        )
        PINNED_CODES.forEach { code ->
            if (!map.containsKey(code)) {
                map[code] = CurrencyInfo(
                    code = code,
                    displayName = fallbackNames[code] ?: code,
                    symbol = KNOWN_SYMBOLS[code] ?: code,
                    fractionDigits = FRACTION_OVERRIDES[code] ?: 2,
                    isPinned = true
                )
            }
        }

        val pinned = PINNED_CODES.mapNotNull { map[it] }
        val others = map.values.filterNot { it.code in PINNED_CODES }.sortedBy { it.code }
        pinned + others
    }

    private val byCode: Map<String, CurrencyInfo> by lazy { allCurrencies.associateBy { it.code } }

    fun info(currencyCode: String): CurrencyInfo {
        val normalized = currencyCode.trim().uppercase(Locale.US)
        return byCode[normalized] ?: CurrencyInfo(
            code = normalized.ifEmpty { "PHP" },
            displayName = normalized.ifEmpty { "Philippine Peso" },
            symbol = KNOWN_SYMBOLS[normalized] ?: normalized.ifEmpty { "₱" },
            fractionDigits = FRACTION_OVERRIDES[normalized] ?: 2
        )
    }

    fun fractionDigits(currencyCode: String): Int = info(currencyCode).fractionDigits

    fun symbol(currencyCode: String): String = info(currencyCode).symbol

    fun search(query: String): List<CurrencyInfo> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return allCurrencies
        return allCurrencies.filter {
            it.code.lowercase(Locale.US).contains(q) ||
                it.displayName.lowercase(Locale.US).contains(q) ||
                it.symbol.lowercase(Locale.US).contains(q)
        }
    }

    /** Parses a user-entered amount string into exact Long minor units, returning null if invalid. */
    fun parseToMinorUnits(rawInput: String, currencyCode: String): Long? {
        val cleaned = rawInput.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty() || cleaned == ".") return null
        val decimal = runCatching { BigDecimal(cleaned) }.getOrNull() ?: return null
        if (decimal < BigDecimal.ZERO) return null
        val digits = fractionDigits(currencyCode)
        val scaled = decimal.setScale(digits, RoundingMode.HALF_UP)
        val factor = BigDecimal.TEN.pow(digits)
        return runCatching { scaled.multiply(factor).longValueExact() }.getOrNull()
    }

    /** Converts minor units to a plain editable decimal string (no currency symbol or grouping commas). */
    fun minorUnitsToEditableString(minorUnits: Long, currencyCode: String): String {
        val digits = fractionDigits(currencyCode)
        val bd = BigDecimal.valueOf(minorUnits, digits)
        return bd.toPlainString()
    }

    /** Converts minor units using an explicit positive exchange rate string into destination minor units. */
    fun convertMinorUnits(
        sourceMinorUnits: Long,
        sourceCurrencyCode: String,
        targetCurrencyCode: String,
        exchangeRateText: String
    ): Long? {
        val rate = runCatching { BigDecimal(exchangeRateText.trim().replace(",", "")) }.getOrNull() ?: return null
        if (rate <= BigDecimal.ZERO) return null
        val srcDigits = fractionDigits(sourceCurrencyCode)
        val dstDigits = fractionDigits(targetCurrencyCode)
        val srcMajor = BigDecimal.valueOf(sourceMinorUnits, srcDigits)
        val dstMajor = srcMajor.multiply(rate).setScale(dstDigits, RoundingMode.HALF_UP)
        val factor = BigDecimal.TEN.pow(dstDigits)
        return runCatching { dstMajor.multiply(factor).longValueExact() }.getOrNull()
    }

    /** Formats minor units with currency symbol and exact currency-specific decimals. */
    fun format(minorUnits: Long, currencyCode: String, includeCode: Boolean = false): String {
        val cur = info(currencyCode)
        val isNegative = minorUnits < 0L
        val absMinor = if (minorUnits == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(minorUnits)
        val bd = BigDecimal.valueOf(absMinor, cur.fractionDigits)
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = cur.fractionDigits
            maximumFractionDigits = cur.fractionDigits
            isGroupingUsed = true
        }
        val numStr = nf.format(bd)
        val prefix = if (isNegative) "-" else ""
        val spacer = if (cur.symbol.length > 1 && cur.symbol.all { it.isLetter() }) " " else ""
        val formatted = "$prefix${cur.symbol}$spacer$numStr"
        return if (includeCode) "$formatted ${cur.code}" else formatted
    }

    fun formatCompact(minorUnits: Long, currencyCode: String): String =
        format(minorUnits, currencyCode, includeCode = false)
}
