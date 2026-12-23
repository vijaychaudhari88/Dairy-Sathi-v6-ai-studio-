package com.example.ui.theme

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object DairyFormatters {
    private val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
    private val dateTimeFormatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ENGLISH)

    fun setAppLocale(languageCode: String) {
        val code = if (languageCode in setOf("en", "gu", "hi")) languageCode else "en"
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
    }

    fun formatInr(amount: Double, masked: Boolean = false, includeDecimals: Boolean = true): String {
        if (masked) return "₹ ****"
        val bd = BigDecimal.valueOf(amount).setScale(if (includeDecimals) 2 else 0, RoundingMode.HALF_UP)
        val negative = bd < BigDecimal.ZERO
        val absStr = bd.abs().toPlainString()
        val parts = absStr.split(".")
        val intPart = parts[0]
        val grouped = formatIndianInteger(intPart)
        val dec = if (includeDecimals && parts.size > 1) ".${parts[1]}" else ""
        return (if (negative) "-₹" else "₹") + grouped + dec
    }

    fun formatIndianInteger(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val sb = StringBuilder()
        var idx = remaining.length
        while (idx > 0) {
            val start = (idx - 2).coerceAtLeast(0)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, remaining.substring(start, idx))
            idx -= 2
        }
        return "$sb,$lastThree"
    }

    fun formatDate(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "Not recorded"
        return dateFormatter.format(Date(epochMs))
    }

    fun formatDateTime(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "Not recorded"
        return dateTimeFormatter.format(Date(epochMs))
    }

    fun maskNddbTag(rawTag: String): String {
        val clean = rawTag.uppercase(Locale.ENGLISH).replace(Regex("[^A-Z0-9-]"), "")
        val digitsOnly = clean.filter { it.isDigit() }
        if (digitsOnly.length == 12 && clean.length == 12) {
            return "${digitsOnly.substring(0, 4)}-${digitsOnly.substring(4, 8)}-${digitsOnly.substring(8, 12)}"
        }
        return clean
    }

    fun formatLiters(liters: Double): String {
        val bd = BigDecimal.valueOf(liters).setScale(1, RoundingMode.HALF_UP)
        return "${bd.toPlainString()} L"
    }

    fun amountInWordsIndian(amount: Long): String {
        if (amount <= 0L) return "Zero Rupees"
        if (amount > 99_99_999L) return "Exceeds ₹99,99,999 limit"
        val units = arrayOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
        )
        val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")
        fun twoDigits(n: Int): String = when {
            n == 0 -> ""
            n < 20 -> units[n]
            else -> "${tens[n / 10]}${if (n % 10 != 0) " " + units[n % 10] else ""}"
        }

        val sb = StringBuilder()
        val lakhs = (amount / 100_000L).toInt()
        val thousands = ((amount % 100_000L) / 1000L).toInt()
        val hundreds = ((amount % 1000L) / 100L).toInt()
        val rem = (amount % 100L).toInt()

        if (lakhs > 0) sb.append("${twoDigits(lakhs)} Lakh ")
        if (thousands > 0) sb.append("${twoDigits(thousands)} Thousand ")
        if (hundreds > 0) sb.append("${units[hundreds]} Hundred ")
        if (rem > 0) {
            if (sb.isNotEmpty()) sb.append("and ")
            sb.append("${twoDigits(rem)} ")
        }
        return "${sb.toString().trim()} Rupees"
    }

    fun relativeDaysLabel(daysDelta: Int): String = when {
        daysDelta < 0 -> "${abs(daysDelta)}d overdue"
        daysDelta == 0 -> "Today"
        else -> "In ${daysDelta}d"
    }
}
