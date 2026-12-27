package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppStrings {
    fun tr(lang: AppLang, en: String, bn: String): String =
        if (lang == AppLang.BN) bn else en

    fun welcome(lang: AppLang, username: String): String =
        if (lang == AppLang.BN) "স্বাগতম, $username" else "Welcome, $username"

    fun needHelp(lang: AppLang): String =
        if (lang == AppLang.BN) "কোনো সাহায্য দরকার?" else "Need help?"

    fun support247(lang: AppLang): String =
        if (lang == AppLang.BN) "২৪/৭ কাস্টমার সাপোর্ট" else "24/7 Customer Support"

    fun contact(lang: AppLang): String =
        if (lang == AppLang.BN) "যোগাযোগ" else "Contact"

    fun matchesFound(lang: AppLang, count: Int): String =
        if (lang == AppLang.BN) "${toBengaliDigits(count.toString())}টি ম্যাচ পাওয়া গেছে" else "$count matches found"

    fun navPlay(lang: AppLang) = if (lang == AppLang.BN) "খেলুন" else "Play"
    fun navMyMatches(lang: AppLang) = if (lang == AppLang.BN) "আমার ম্যাচ" else "My Matches"
    fun navTopup(lang: AppLang) = if (lang == AppLang.BN) "টপআপ" else "Topup"
    fun navResults(lang: AppLang) = if (lang == AppLang.BN) "রেজাল্ট" else "Results"
    fun navProfile(lang: AppLang) = if (lang == AppLang.BN) "প্রোফাইল" else "Profile"

    fun toBengaliDigits(input: String): String {
        val enDigits = "0123456789"
        val bnDigits = "০১২৩৪৫৬৭৮৯"
        return input.map { ch ->
            val idx = enDigits.indexOf(ch)
            if (idx >= 0) bnDigits[idx] else ch
        }.joinToString("")
    }

    fun formatTk(amount: Double, lang: AppLang = AppLang.EN): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        }
        val formatted = formatter.format(amount)
        val text = "৳$formatted"
        return if (lang == AppLang.BN) toBengaliDigits(text) else text
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd 'at' hh:mm a", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long, lang: AppLang = AppLang.EN): String {
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return if (lang == AppLang.BN) "শুরু হচ্ছে" else "Starting"
        val totalSec = diff / 1000L
        val days = totalSec / 86400L
        val hrs = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        val raw = when {
            days > 0 -> "${days}d ${hrs}h ${mins}m ${secs}s"
            hrs > 0 -> "${hrs}h ${mins}m ${secs}s"
            else -> "${mins}m ${secs}s"
        }
        return if (lang == AppLang.BN) toBengaliDigits(raw) else raw
    }

    fun formatMatchBannerCountdown(targetMillis: Long, nowMillis: Long, lang: AppLang = AppLang.EN): String {
        val diff = (targetMillis - nowMillis).coerceAtLeast(0L)
        if (diff == 0L) return if (lang == AppLang.BN) "০০দিন:০০ঘ:০০মি:০০সে" else "00d:00h:00m:00s"
        val totalSec = diff / 1000L
        val days = totalSec / 86400L
        val hrs = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        val raw = if (lang == AppLang.BN) {
            toBengaliDigits(String.format(Locale.US, "%02dদিন:%02dঘ:%02dমি:%02dসে", days, hrs, mins, secs))
        } else {
            String.format(Locale.US, "%02dd:%02dh:%02dm:%02ds", days, hrs, mins, secs)
        }
        return raw
    }

    fun formatNotificationTimestamp(createdMillis: Long, nowMillis: Long, lang: AppLang = AppLang.EN): String {
        if (createdMillis <= 0L) return ""
        val diff = (nowMillis - createdMillis).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hrs = diff / 3600_000L
        val timeFmt = SimpleDateFormat("h:mm a", Locale.US).format(Date(createdMillis))
        val dateTimeFmt = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(createdMillis))
        val raw = when {
            mins < 1L -> if (lang == AppLang.BN) "এইমাত্র • $timeFmt" else "Just now • $timeFmt"
            mins < 60L -> if (lang == AppLang.BN) "${mins} মিনিট আগে • $timeFmt" else "${mins}m ago • $timeFmt"
            hrs < 24L -> if (lang == AppLang.BN) "${hrs} ঘন্টা আগে • $timeFmt" else "${hrs}h ago • $timeFmt"
            else -> dateTimeFmt
        }
        return if (lang == AppLang.BN) toBengaliDigits(raw) else raw
    }

    fun isValidBdMobile(mobile: String): Boolean =
        mobile.trim().matches(Regex("^01[3-9][0-9]{8}$"))

    fun isValidUsername(username: String): Boolean =
        username.trim().length in 3..20 && username.trim().matches(Regex("^[a-zA-Z0-9_.-]+$"))
}
