package com.example

import com.example.core.MatchReminderScheduler
import com.example.model.TournamentMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchReminderSchedulerTest {

    @Test
    fun onlyJoinedActiveMatchesReceiveAlerts() {
        val now = 1_700_000_000_000L
        val startAt = now + 30 * 60_000L // starts in 30m

        val joinedMatch = TournamentMatch(
            id = "m_joined",
            matchNumber = "#1001",
            title = "Free Fire Duo",
            scheduledAtMillis = startAt,
            roomUnlockAtMillis = startAt + 5 * 60_000L, // 5m after start
            status = "UPCOMING",
            roomReleased = false
        )
        val unjoinedMatch = TournamentMatch(
            id = "m_unjoined",
            matchNumber = "#1002",
            title = "PUBG Squad",
            scheduledAtMillis = startAt,
            roomUnlockAtMillis = startAt + 10 * 60_000L,
            status = "UPCOMING",
            roomReleased = false
        )
        val completedJoinedMatch = TournamentMatch(
            id = "m_done",
            matchNumber = "#1003",
            title = "Finished Match",
            scheduledAtMillis = startAt,
            roomUnlockAtMillis = startAt + 5 * 60_000L,
            status = "COMPLETED",
            roomReleased = true
        )

        val specs = MatchReminderScheduler.buildJoinedMatchAlertSpecs(
            matches = listOf(joinedMatch, unjoinedMatch, completedJoinedMatch),
            joinedMatchIds = setOf("m_joined", "m_done"),
            nowMillis = now
        )

        assertTrue(specs.all { it.matchId == "m_joined" })
        assertEquals(2, specs.size)
        val preStart = specs.first { it.type == "MATCH_STARTING" }
        val unlockWin = specs.first { it.type == "ROOM_RELEASED" }
        assertEquals(startAt - 10 * 60_000L, preStart.triggerAtMillis)
        assertEquals(startAt + 5 * 60_000L, unlockWin.triggerAtMillis)
    }

    @Test
    fun emptyJoinedSetProducesNoAlerts() {
        val now = 1_700_000_000_000L
        val matches = listOf(
            TournamentMatch(
                id = "m1",
                matchNumber = "#2001",
                title = "Room A",
                scheduledAtMillis = now + 20 * 60_000L,
                roomReleaseMinutesBefore = 5L,
                status = "UPCOMING"
            )
        )

        val specs = MatchReminderScheduler.buildJoinedMatchAlertSpecs(
            matches = matches,
            joinedMatchIds = emptySet(),
            nowMillis = now
        )
        assertTrue(specs.isEmpty())
    }
}
