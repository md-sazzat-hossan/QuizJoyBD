package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val monthNamesBn = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    fun currentMonthKey(date: Date = Date()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(date)

    fun currentDateKey(date: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    fun previousDateKey(date: Date = Date()): String {
        val cal = Calendar.getInstance().apply {
            time = date
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return currentDateKey(cal.time)
    }

    fun daysLeftInMonth(date: Date = Date()): Int {
        val cal = Calendar.getInstance().apply { time = date }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        return (maxDay - today).coerceAtLeast(0)
    }

    fun isLastDayOfMonth(date: Date = Date()): Boolean = daysLeftInMonth(date) == 0

    fun currentMonthLabelBn(date: Date = Date()): String {
        val cal = Calendar.getInstance().apply { time = date }
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val year = cal.get(Calendar.YEAR)
        return "${monthNamesBn[monthIdx]} ${year.toBengaliDigits()}"
    }

    fun Int.toBengaliDigits(): String = toString().toBengaliDigits()

    fun Long.toBengaliDigits(): String = toString().toBengaliDigits()

    fun String.toBengaliDigits(): String {
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder(length)
        for (ch in this) {
            if (ch in '0'..'9') sb.append(bn[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun generateReferralCode(uid: String): String {
        val clean = uid.uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }
        val suffix = (clean + "QUIZJOY").take(6)
        return "QJ$suffix"
    }

    fun generateClaimCode(monthKey: String, uid: String): String {
        val monthDigits = monthKey.replace("-", "")
        val clean = uid.uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
        return "QJ-$monthDigits-$clean"
    }
}
