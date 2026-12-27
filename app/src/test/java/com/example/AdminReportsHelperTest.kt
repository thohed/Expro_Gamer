package com.example

import com.example.core.AdminReportsHelper
import com.example.core.ReportDateFilter
import com.example.model.AuditLog
import com.example.model.DepositRequest
import com.example.model.TournamentMatch
import com.example.model.WithdrawalRequest
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.TimeZone

class AdminReportsHelperTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val day14Noon = 1797249600_000L // 2026-12-14 12:00:00 UTC
    private val day13Noon = day14Noon - 86_400_000L // 2026-12-13 12:00:00 UTC
    private val day05Noon = day14Noon - 9 * 86_400_000L // 2026-12-05 12:00:00 UTC

    private fun ts(millis: Long) = Timestamp(Date(millis))

    @Test
    fun dateFiltersMatchExpectedDaysInUtc() {
        assertTrue(AdminReportsHelper.matchesDateFilter(day14Noon, ReportDateFilter.TODAY, nowMillis = day14Noon, timeZone = utc))
        assertFalse(AdminReportsHelper.matchesDateFilter(day13Noon, ReportDateFilter.TODAY, nowMillis = day14Noon, timeZone = utc))

        assertTrue(AdminReportsHelper.matchesDateFilter(day13Noon, ReportDateFilter.YESTERDAY, nowMillis = day14Noon, timeZone = utc))
        assertFalse(AdminReportsHelper.matchesDateFilter(day14Noon, ReportDateFilter.YESTERDAY, nowMillis = day14Noon, timeZone = utc))

        assertTrue(AdminReportsHelper.matchesDateFilter(day13Noon, ReportDateFilter.LAST_7_DAYS, nowMillis = day14Noon, timeZone = utc))
        assertFalse(AdminReportsHelper.matchesDateFilter(day05Noon, ReportDateFilter.LAST_7_DAYS, nowMillis = day14Noon, timeZone = utc))

        assertTrue(AdminReportsHelper.matchesDateFilter(day05Noon, ReportDateFilter.THIS_MONTH, nowMillis = day14Noon, timeZone = utc))

        val pickedKey = AdminReportsHelper.utcPickerMillisToDayKey(day13Noon)
        assertTrue(AdminReportsHelper.matchesDateFilter(day13Noon, ReportDateFilter.CUSTOM_DAY, customDayKey = pickedKey, nowMillis = day14Noon, timeZone = utc))
        assertFalse(AdminReportsHelper.matchesDateFilter(day14Noon, ReportDateFilter.CUSTOM_DAY, customDayKey = pickedKey, nowMillis = day14Noon, timeZone = utc))
    }

    @Test
    fun computeHisabAggregatesSendMoneyWithdrawAndDailyRows() {
        val deposits = listOf(
            DepositRequest(id = "d1", username = "alpha", methodName = "bKash", amount = 500.0, status = "APPROVED", createdAt = ts(day14Noon)),
            DepositRequest(id = "d2", username = "bravo", methodName = "Nagad", amount = 300.0, status = "PENDING", createdAt = ts(day14Noon)),
            DepositRequest(id = "d3", username = "charlie", methodName = "bKash", amount = 200.0, status = "APPROVED", createdAt = ts(day13Noon)),
        )
        val withdrawals = listOf(
            WithdrawalRequest(id = "w1", username = "alpha", methodName = "bKash", amount = 250.0, status = "PAID", createdAt = ts(day14Noon)),
            WithdrawalRequest(id = "w2", username = "delta", methodName = "Upay", amount = 100.0, status = "PENDING", createdAt = ts(day13Noon)),
        )
        val logs = listOf(
            AuditLog(id = "a1", module = "matches", action = "END_MATCH", targetId = "m1", summary = "Ended match #780532", createdAt = ts(day14Noon)),
            AuditLog(id = "a2", module = "matches", action = "DELETE", targetId = "m2", summary = "Deleted room #780636 (CUSTOM TOURNAMENT MATCH), participants=0", createdAt = ts(day13Noon)),
        )
        val ends = AdminReportsHelper.buildMatchEndRecords(logs, emptyList())
        val deletes = AdminReportsHelper.buildRoomDeleteRecords(logs)

        val report = AdminReportsHelper.computeHisabReport(
            deposits = deposits,
            withdrawals = withdrawals,
            matchEnds = ends,
            roomDeletes = deletes,
            dateFilter = ReportDateFilter.ALL,
            nowMillis = day14Noon,
            timeZone = utc,
        )

        assertEquals(700.0, report.approvedDepositTotal, 0.001)
        assertEquals(2, report.approvedDepositCount)
        assertEquals(300.0, report.pendingDepositTotal, 0.001)
        assertEquals(250.0, report.paidWithdrawTotal, 0.001)
        assertEquals(1, report.paidWithdrawCount)
        assertEquals(100.0, report.pendingWithdrawTotal, 0.001)
        assertEquals(450.0, report.netHisab, 0.001)
        assertEquals(1, report.matchEndCount)
        assertEquals(1, report.roomDeleteCount)

        // Daily rows sorted newest day first (day14 then day13)
        assertEquals(2, report.dailyRows.size)
        assertEquals(250.0, report.dailyRows[0].netHisab, 0.001)
        assertEquals(1, report.dailyRows[0].matchEndCount)
        assertEquals(200.0, report.dailyRows[1].netHisab, 0.001)
        assertEquals(1, report.dailyRows[1].roomDeleteCount)
    }

    @Test
    fun matchEndDeduplicatesAuditAndCompletedMatchesAndParsesRoomDeletes() {
        val logs = listOf(
            AuditLog(id = "l1", module = "matches", action = "END_MATCH", targetId = "m1", summary = "Ended match #780532", actorEmail = "admin@expo.gg", actorRole = "Super Admin", createdAt = ts(day14Noon)),
            AuditLog(id = "l2", module = "matches", action = "DELETE", targetId = "m3", summary = "Deleted room #780636 (CUSTOM TOURNAMENT MATCH), participants=3", actorEmail = "admin@expo.gg", actorRole = "Super Admin", createdAt = ts(day13Noon)),
        )
        val matches = listOf(
            TournamentMatch(id = "m1", matchNumber = "#780532", title = "BR DUO", status = "COMPLETED", joinedCount = 24, prizePool = 400.0, endAtMillis = day14Noon),
            TournamentMatch(id = "m2", matchNumber = "#780531", title = "CS SOLO", status = "COMPLETED", joinedCount = 2, prizePool = 100.0, endAtMillis = day13Noon),
        )

        val ends = AdminReportsHelper.buildMatchEndRecords(logs, matches)
        assertEquals(2, ends.size)
        assertEquals("#780532", ends[0].matchNumber)
        assertEquals(24L, ends[0].joinedCount)
        assertEquals("#780531", ends[1].matchNumber)

        val deletes = AdminReportsHelper.buildRoomDeleteRecords(logs)
        assertEquals(1, deletes.size)
        assertEquals("#780636", deletes[0].matchNumber)
        assertEquals("CUSTOM TOURNAMENT MATCH", deletes[0].roomTitle)
        assertEquals("3", deletes[0].participantsText)

        val grouped = AdminReportsHelper.groupByDate(ends, { it.timestampMillis }, nowMillis = day14Noon, timeZone = utc)
        assertEquals(2, grouped.size)
        assertEquals(1, grouped[0].items.size)
    }
}
