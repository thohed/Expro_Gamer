package com.example.core

import com.example.model.AuditLog
import com.example.model.DepositRequest
import com.example.model.TournamentMatch
import com.example.model.WithdrawalRequest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ReportDateFilter(val labelEn: String, val labelBn: String) {
    ALL("All Dates", "সব তারিখ"),
    TODAY("Today", "আজ"),
    YESTERDAY("Yesterday", "গতকাল"),
    LAST_7_DAYS("7 Days", "৭ দিন"),
    THIS_MONTH("This Month", "এই মাস"),
    CUSTOM_DAY("Pick Date", "তারিখ বাছুন"),
}

enum class ReportSubTab(val labelEn: String, val labelBn: String) {
    HISAB("Total Hisab", "টোটাল হিসাব"),
    SEND_MONEY("Send Money", "সেন্ড মানি"),
    WITHDRAW("Withdraw", "উইথড্র"),
    MATCH_END("Match End", "ম্যাচ এন্ড"),
    ROOM_DELETE("Room Delete", "রুম ডিলিট"),
}

data class DateGroupedSection<T>(
    val dayKey: String,
    val displayDate: String,
    val items: List<T>,
    val totalAmount: Double = 0.0,
)

data class MethodHisabRow(
    val methodName: String,
    val depositApprovedTotal: Double,
    val depositCount: Int,
    val withdrawPaidTotal: Double,
    val withdrawCount: Int,
) {
    val net: Double get() = depositApprovedTotal - withdrawPaidTotal
}

data class DailyHisabRow(
    val dayKey: String,
    val displayDate: String,
    val depositApprovedTotal: Double,
    val depositApprovedCount: Int,
    val depositPendingCount: Int,
    val withdrawPaidTotal: Double,
    val withdrawPaidCount: Int,
    val withdrawPendingCount: Int,
    val matchEndCount: Int,
    val roomDeleteCount: Int,
) {
    val netHisab: Double get() = depositApprovedTotal - withdrawPaidTotal
}

data class HisabReport(
    val approvedDepositTotal: Double,
    val approvedDepositCount: Int,
    val pendingDepositTotal: Double,
    val pendingDepositCount: Int,
    val rejectedDepositCount: Int,
    val paidWithdrawTotal: Double,
    val paidWithdrawCount: Int,
    val pendingWithdrawTotal: Double,
    val pendingWithdrawCount: Int,
    val rejectedWithdrawCount: Int,
    val matchEndCount: Int,
    val roomDeleteCount: Int,
    val methodBreakdown: List<MethodHisabRow>,
    val dailyRows: List<DailyHisabRow>,
) {
    val netHisab: Double get() = approvedDepositTotal - paidWithdrawTotal
}

data class MatchEndRecord(
    val id: String,
    val matchId: String,
    val matchNumber: String,
    val title: String,
    val details: String,
    val timestampMillis: Long,
    val actorEmail: String,
    val actorRole: String,
    val joinedCount: Long = 0L,
    val prizePool: Double = 0.0,
    val statusLabel: String = "ENDED",
)

data class RoomDeleteRecord(
    val id: String,
    val matchId: String,
    val matchNumber: String,
    val roomTitle: String,
    val participantsText: String,
    val summary: String,
    val timestampMillis: Long,
    val actorEmail: String,
    val actorRole: String,
)

object AdminReportsHelper {
    private val deleteSummaryRegex = Regex("""Deleted room\s+(\S+)\s+\((.+?)\)(?:,\s*participants=(\d+))?""", RegexOption.IGNORE_CASE)
    private val endSummaryRegex = Regex("""Ended match\s+(\S+)""", RegexOption.IGNORE_CASE)

    fun dayKeyForMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        if (millis <= 0L) return "Unknown"
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun utcPickerMillisToDayKey(utcMillis: Long): String {
        return dayKeyForMillis(utcMillis, TimeZone.getTimeZone("UTC"))
    }

    fun formatDisplayDateFromDayKey(
        dayKey: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        if (dayKey == "Unknown" || dayKey.isBlank()) return "Unknown Date"
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        val parsed = runCatching { parser.parse(dayKey) }.getOrNull() ?: return dayKey
        val formatted = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { this.timeZone = timeZone }.format(parsed)
        val todayKey = dayKeyForMillis(nowMillis, timeZone)
        val yesterdayKey = dayKeyForMillis(nowMillis - 86_400_000L, timeZone)
        return when (dayKey) {
            todayKey -> "Today • $formatted"
            yesterdayKey -> "Yesterday • $formatted"
            else -> formatted
        }
    }

    fun formatTimeOnly(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        if (millis <= 0L) return "--:--"
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun formatFullDateTime(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        if (millis <= 0L) return "Date pending"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun startOfDayMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun matchesDateFilter(
        timestampMillis: Long,
        filter: ReportDateFilter,
        customDayKey: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (filter == ReportDateFilter.ALL) return true
        if (timestampMillis <= 0L) return false
        val itemDayKey = dayKeyForMillis(timestampMillis, timeZone)
        return when (filter) {
            ReportDateFilter.ALL -> true
            ReportDateFilter.TODAY -> itemDayKey == dayKeyForMillis(nowMillis, timeZone)
            ReportDateFilter.YESTERDAY -> {
                val yestCal = Calendar.getInstance(timeZone).apply {
                    timeInMillis = startOfDayMillis(nowMillis, timeZone)
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                itemDayKey == dayKeyForMillis(yestCal.timeInMillis, timeZone)
            }
            ReportDateFilter.LAST_7_DAYS -> {
                val cutoff = Calendar.getInstance(timeZone).apply {
                    timeInMillis = startOfDayMillis(nowMillis, timeZone)
                    add(Calendar.DAY_OF_YEAR, -6)
                }.timeInMillis
                timestampMillis >= cutoff
            }
            ReportDateFilter.THIS_MONTH -> {
                val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
                val itemCal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMillis }
                nowCal.get(Calendar.YEAR) == itemCal.get(Calendar.YEAR) &&
                    nowCal.get(Calendar.MONTH) == itemCal.get(Calendar.MONTH)
            }
            ReportDateFilter.CUSTOM_DAY -> {
                !customDayKey.isNullOrBlank() && itemDayKey == customDayKey
            }
        }
    }

    fun depositTimestampMillis(dep: DepositRequest): Long =
        dep.createdAt?.toDate()?.time ?: dep.updatedAt?.toDate()?.time ?: 0L

    fun withdrawalTimestampMillis(wd: WithdrawalRequest): Long =
        wd.createdAt?.toDate()?.time ?: wd.updatedAt?.toDate()?.time ?: 0L

    fun buildMatchEndRecords(
        auditLogs: List<AuditLog>,
        matches: List<TournamentMatch>,
    ): List<MatchEndRecord> {
        val matchById = matches.associateBy { it.id }
        val fromAudit = auditLogs
            .filter { it.module.equals("matches", ignoreCase = true) && it.action.equals("END_MATCH", ignoreCase = true) }
            .map { log ->
                val linked = matchById[log.targetId]
                val parsedNum = endSummaryRegex.find(log.summary)?.groupValues?.getOrNull(1)
                val matchNum = linked?.matchNumber?.takeIf { it.isNotBlank() } ?: parsedNum ?: log.targetId
                val title = linked?.title?.takeIf { it.isNotBlank() } ?: log.summary.ifBlank { "Ended Match" }
                val details = if (linked != null) {
                    "${linked.gameName} • ${linked.modeName} • ${linked.matchType} (${linked.durationMinutes}m)"
                } else {
                    log.summary.ifBlank { "Match ended" }
                }
                MatchEndRecord(
                    id = "audit_${log.id}",
                    matchId = log.targetId,
                    matchNumber = matchNum,
                    title = title,
                    details = details,
                    timestampMillis = log.createdAt?.toDate()?.time ?: linked?.endAtMillis ?: 0L,
                    actorEmail = log.actorEmail.ifBlank { "Admin" },
                    actorRole = log.actorRole.ifBlank { "Admin" },
                    joinedCount = linked?.joinedCount ?: 0L,
                    prizePool = linked?.prizePool ?: 0.0,
                    statusLabel = "ENDED",
                )
            }

        val loggedMatchIds = fromAudit.mapNotNull { it.matchId.takeIf(String::isNotBlank) }.toSet()
        val fromCompletedMatches = matches
            .filter { it.status.equals("COMPLETED", ignoreCase = true) && it.id !in loggedMatchIds }
            .map { match ->
                val endedMillis = when {
                    match.endAtMillis > 0L -> match.endAtMillis
                    match.updatedAt != null -> match.updatedAt.toDate().time
                    else -> match.scheduledAtMillis
                }
                MatchEndRecord(
                    id = "match_${match.id}",
                    matchId = match.id,
                    matchNumber = match.matchNumber.ifBlank { match.id },
                    title = match.title.ifBlank { "Completed Match" },
                    details = "${match.gameName} • ${match.modeName} • ${match.matchType} (${match.durationMinutes}m)",
                    timestampMillis = endedMillis,
                    actorEmail = "System / Results Published",
                    actorRole = "Completed",
                    joinedCount = match.joinedCount,
                    prizePool = match.prizePool,
                    statusLabel = "COMPLETED",
                )
            }

        return (fromAudit + fromCompletedMatches).sortedByDescending { it.timestampMillis }
    }

    fun buildRoomDeleteRecords(auditLogs: List<AuditLog>): List<RoomDeleteRecord> {
        return auditLogs
            .filter { it.module.equals("matches", ignoreCase = true) && it.action.equals("DELETE", ignoreCase = true) }
            .map { log ->
                val match = deleteSummaryRegex.find(log.summary)
                val matchNumber = match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: log.targetId
                val roomTitle = match?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() } ?: log.summary
                val participants = match?.groupValues?.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "-"
                RoomDeleteRecord(
                    id = log.id,
                    matchId = log.targetId,
                    matchNumber = matchNumber,
                    roomTitle = roomTitle,
                    participantsText = participants,
                    summary = log.summary,
                    timestampMillis = log.createdAt?.toDate()?.time ?: 0L,
                    actorEmail = log.actorEmail.ifBlank { "Admin" },
                    actorRole = log.actorRole.ifBlank { "Admin" },
                )
            }
            .sortedByDescending { it.timestampMillis }
    }

    fun <T> groupByDate(
        items: List<T>,
        timestampSelector: (T) -> Long,
        amountSelector: (T) -> Double = { 0.0 },
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<DateGroupedSection<T>> {
        if (items.isEmpty()) return emptyList()
        return items
            .sortedByDescending(timestampSelector)
            .groupBy { dayKeyForMillis(timestampSelector(it), timeZone) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayKey, groupItems) ->
                DateGroupedSection(
                    dayKey = dayKey,
                    displayDate = formatDisplayDateFromDayKey(dayKey, nowMillis, timeZone),
                    items = groupItems,
                    totalAmount = groupItems.sumOf(amountSelector),
                )
            }
    }

    fun isPaidWithdrawal(wd: WithdrawalRequest): Boolean =
        wd.status.equals("PAID", ignoreCase = true) || wd.status.equals("APPROVED", ignoreCase = true)

    fun computeHisabReport(
        deposits: List<DepositRequest>,
        withdrawals: List<WithdrawalRequest>,
        matchEnds: List<MatchEndRecord>,
        roomDeletes: List<RoomDeleteRecord>,
        dateFilter: ReportDateFilter,
        customDayKey: String? = null,
        searchQuery: String = "",
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): HisabReport {
        val q = searchQuery.trim().lowercase()
        val filteredDeposits = deposits.filter { dep ->
            matchesDateFilter(depositTimestampMillis(dep), dateFilter, customDayKey, nowMillis, timeZone) &&
                (q.isBlank() ||
                    dep.username.lowercase().contains(q) ||
                    dep.methodName.lowercase().contains(q) ||
                    dep.senderNumber.lowercase().contains(q) ||
                    dep.trxId.lowercase().contains(q) ||
                    dep.invoiceNumber.lowercase().contains(q))
        }
        val filteredWithdrawals = withdrawals.filter { wd ->
            matchesDateFilter(withdrawalTimestampMillis(wd), dateFilter, customDayKey, nowMillis, timeZone) &&
                (q.isBlank() ||
                    wd.username.lowercase().contains(q) ||
                    wd.methodName.lowercase().contains(q) ||
                    wd.mobileNumber.lowercase().contains(q))
        }
        val filteredEnds = matchEnds.filter { rec ->
            matchesDateFilter(rec.timestampMillis, dateFilter, customDayKey, nowMillis, timeZone) &&
                (q.isBlank() ||
                    rec.matchNumber.lowercase().contains(q) ||
                    rec.title.lowercase().contains(q) ||
                    rec.actorEmail.lowercase().contains(q))
        }
        val filteredDeletes = roomDeletes.filter { rec ->
            matchesDateFilter(rec.timestampMillis, dateFilter, customDayKey, nowMillis, timeZone) &&
                (q.isBlank() ||
                    rec.matchNumber.lowercase().contains(q) ||
                    rec.roomTitle.lowercase().contains(q) ||
                    rec.summary.lowercase().contains(q) ||
                    rec.actorEmail.lowercase().contains(q))
        }

        val approvedDeps = filteredDeposits.filter { it.status.equals("APPROVED", ignoreCase = true) }
        val pendingDeps = filteredDeposits.filter { it.status.equals("PENDING", ignoreCase = true) }
        val rejectedDeps = filteredDeposits.filter { it.status.equals("REJECTED", ignoreCase = true) }

        val paidWds = filteredWithdrawals.filter(::isPaidWithdrawal)
        val pendingWds = filteredWithdrawals.filter { it.status.equals("PENDING", ignoreCase = true) }
        val rejectedWds = filteredWithdrawals.filter { it.status.equals("REJECTED", ignoreCase = true) }

        val methodNames = (approvedDeps.map { it.methodName } + paidWds.map { it.methodName })
            .map { it.trim().ifBlank { "Other" } }
            .distinct()
            .sorted()

        val methodRows = methodNames.map { mName ->
            val mDeps = approvedDeps.filter { it.methodName.trim().ifBlank { "Other" }.equals(mName, ignoreCase = true) }
            val mWds = paidWds.filter { it.methodName.trim().ifBlank { "Other" }.equals(mName, ignoreCase = true) }
            MethodHisabRow(
                methodName = mName,
                depositApprovedTotal = mDeps.sumOf { it.amount },
                depositCount = mDeps.size,
                withdrawPaidTotal = mWds.sumOf { it.amount },
                withdrawCount = mWds.size,
            )
        }

        val depByDay = filteredDeposits.groupBy { dayKeyForMillis(depositTimestampMillis(it), timeZone) }
        val wdByDay = filteredWithdrawals.groupBy { dayKeyForMillis(withdrawalTimestampMillis(it), timeZone) }
        val endByDay = filteredEnds.groupBy { dayKeyForMillis(it.timestampMillis, timeZone) }
        val delByDay = filteredDeletes.groupBy { dayKeyForMillis(it.timestampMillis, timeZone) }

        val allDayKeys = (depByDay.keys + wdByDay.keys + endByDay.keys + delByDay.keys)
            .sortedDescending()

        val dailyRows = allDayKeys.map { dayKey ->
            val dList = depByDay[dayKey].orEmpty()
            val wList = wdByDay[dayKey].orEmpty()
            val dApproved = dList.filter { it.status.equals("APPROVED", ignoreCase = true) }
            val dPending = dList.count { it.status.equals("PENDING", ignoreCase = true) }
            val wPaid = wList.filter(::isPaidWithdrawal)
            val wPending = wList.count { it.status.equals("PENDING", ignoreCase = true) }
            DailyHisabRow(
                dayKey = dayKey,
                displayDate = formatDisplayDateFromDayKey(dayKey, nowMillis, timeZone),
                depositApprovedTotal = dApproved.sumOf { it.amount },
                depositApprovedCount = dApproved.size,
                depositPendingCount = dPending,
                withdrawPaidTotal = wPaid.sumOf { it.amount },
                withdrawPaidCount = wPaid.size,
                withdrawPendingCount = wPending,
                matchEndCount = endByDay[dayKey].orEmpty().size,
                roomDeleteCount = delByDay[dayKey].orEmpty().size,
            )
        }

        return HisabReport(
            approvedDepositTotal = approvedDeps.sumOf { it.amount },
            approvedDepositCount = approvedDeps.size,
            pendingDepositTotal = pendingDeps.sumOf { it.amount },
            pendingDepositCount = pendingDeps.size,
            rejectedDepositCount = rejectedDeps.size,
            paidWithdrawTotal = paidWds.sumOf { it.amount },
            paidWithdrawCount = paidWds.size,
            pendingWithdrawTotal = pendingWds.sumOf { it.amount },
            pendingWithdrawCount = pendingWds.size,
            rejectedWithdrawCount = rejectedWds.size,
            matchEndCount = filteredEnds.size,
            roomDeleteCount = filteredDeletes.size,
            methodBreakdown = methodRows,
            dailyRows = dailyRows,
        )
    }
}
