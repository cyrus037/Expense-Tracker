package com.example.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Formats and parses Indian Rupee amounts using integer paise (1 INR = 100 paise).
 * Never uses Double/Float for monetary storage or arithmetic.
 */
object CurrencyFormatter {
    private val indianLocale: Locale = Locale("en", "IN")

    /**
     * Formats integer paise to INR string with Indian numbering grouping, e.g. 12545050 -> "₹1,25,450.50".
     * Omits ".00" when [omitZeroPaise] is true and paise remainder is 0.
     */
    fun formatPaise(paise: Long, omitZeroPaise: Boolean = false): String {
        val isNegative = paise < 0
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100
        val remPaise = (absPaise % 100).toInt()

        val intFormatter = NumberFormat.getIntegerInstance(indianLocale)
        val groupedRupees = intFormatter.format(rupees)
        val sign = if (isNegative) "-" else ""

        return if (omitZeroPaise && remPaise == 0) {
            "${sign}₹$groupedRupees"
        } else {
            val paddedPaise = remPaise.toString().padStart(2, '0')
            "${sign}₹$groupedRupees.$paddedPaise"
        }
    }

    /**
     * Formats paise into a compact label for chart axes (e.g., "₹1.2L", "₹15k", "₹450").
     */
    fun formatCompact(paise: Long): String {
        val rupees = paise / 100L
        return when {
            rupees >= 10_000_000L -> {
                val cr = BigDecimal(rupees).divide(BigDecimal(10_000_000), 1, RoundingMode.HALF_UP)
                "₹${cr.stripTrailingZeros().toPlainString()}Cr"
            }
            rupees >= 100_000L -> {
                val lakh = BigDecimal(rupees).divide(BigDecimal(100_000), 1, RoundingMode.HALF_UP)
                "₹${lakh.stripTrailingZeros().toPlainString()}L"
            }
            rupees >= 1_000L -> {
                val k = BigDecimal(rupees).divide(BigDecimal(1_000), 1, RoundingMode.HALF_UP)
                "₹${k.stripTrailingZeros().toPlainString()}k"
            }
            else -> "₹$rupees"
        }
    }

    /**
     * Converts a user-entered rupee string (e.g. "245.50" or "1200") into positive integer paise
     * using exact BigDecimal decimal scaling. Returns null if invalid or <= 0.
     */
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "")
        if (cleaned.isEmpty()) return null
        return try {
            val decimal = BigDecimal(cleaned)
            if (decimal.scale() > 2) return null
            val paiseBig = decimal.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY)
            val paise = paiseBig.longValueExact()
            if (paise in 1L..100_000_000_000L) paise else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts stored paise back into an editable decimal string for text inputs (e.g. 24550 -> "245.50", 50000 -> "500").
     */
    fun paiseToEditableInput(paise: Long): String {
        if (paise <= 0L) return ""
        val rupees = paise / 100L
        val rem = (paise % 100L).toInt()
        return if (rem == 0) {
            rupees.toString()
        } else {
            "$rupees.${rem.toString().padStart(2, '0')}"
        }
    }
}
