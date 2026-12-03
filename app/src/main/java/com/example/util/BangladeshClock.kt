package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object BangladeshClock {
    val bstTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    data class BstDateTime(
        val timeText: String,
        val amPm: String,
        val dateTextEn: String,
        val dateTextBn: String,
        val dayNameEn: String,
        val dayNameBn: String,
        val monthYearEn: String,
        val monthYearBn: String,
        val isoDate: String,
        val monthKey: String,
        val dayOfMonth: Int,
        val monthIndexZeroBased: Int,
        val year: Int
    )

    fun now(): BstDateTime {
        val cal = Calendar.getInstance(bstTimeZone)
        val nowDate = cal.time
        val timeFmt = SimpleDateFormat("hh:mm:ss", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        val amPmFmt = SimpleDateFormat("a", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        val dateEnFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        val dayEnFmt = SimpleDateFormat("EEEE", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        val monthYearEnFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).apply { timeZone = bstTimeZone }

        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val year = cal.get(Calendar.YEAR)

        val dayBn = banglaDayName(dayOfWeek)
        val monthBn = banglaMonthName(month)
        val dateBn = "${toBanglaDigits(day.toString())} $monthBn ${toBanglaDigits(year.toString())}"

        return BstDateTime(
            timeText = timeFmt.format(nowDate),
            amPm = amPmFmt.format(nowDate),
            dateTextEn = dateEnFmt.format(nowDate),
            dateTextBn = dateBn,
            dayNameEn = dayEnFmt.format(nowDate),
            dayNameBn = dayBn,
            monthYearEn = monthYearEnFmt.format(nowDate),
            monthYearBn = "$monthBn ${toBanglaDigits(year.toString())}",
            isoDate = isoFmt.format(nowDate),
            monthKey = monthKeyFmt.format(nowDate),
            dayOfMonth = day,
            monthIndexZeroBased = month,
            year = year
        )
    }

    fun formatCurrency(amount: Double, symbol: String = "৳"): String {
        val fmt = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = 0
        }
        return "$symbol${fmt.format(amount.toLong())}"
    }

    fun toBanglaDigits(input: String): String {
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(input.length) {
            for (ch in input) {
                if (ch in '0'..'9') append(bnDigits[ch - '0']) else append(ch)
            }
        }
    }

    fun banglaDayName(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.SATURDAY -> "শনিবার"
        Calendar.SUNDAY -> "রবিবার"
        Calendar.MONDAY -> "সোমবার"
        Calendar.TUESDAY -> "মঙ্গলবার"
        Calendar.WEDNESDAY -> "বুধবার"
        Calendar.THURSDAY -> "বৃহস্পতিবার"
        Calendar.FRIDAY -> "শুক্রবার"
        else -> ""
    }

    fun banglaMonthName(monthZeroBased: Int): String = when (monthZeroBased) {
        0 -> "জানুয়ারি"
        1 -> "ফেব্রুয়ারি"
        2 -> "মার্চ"
        3 -> "এপ্রিল"
        4 -> "মে"
        5 -> "জুন"
        6 -> "জুলাই"
        7 -> "আগস্ট"
        8 -> "সেপ্টেম্বর"
        9 -> "অক্টোবর"
        10 -> "নভেম্বর"
        11 -> "ডিসেম্বর"
        else -> ""
    }

    fun formatTimestamp(date: Date?): String {
        if (date == null) return "-"
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).apply { timeZone = bstTimeZone }
        return fmt.format(date) + " BST"
    }
}
