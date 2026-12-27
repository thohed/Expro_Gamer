package com.example

import com.example.core.MatchCardPhase
import com.example.core.MatchCardStateResolver
import com.example.model.TournamentMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchCardStateTest {

    private val baseStart = 2_000_000_000_000L

    private fun sampleMatch(
        status: String = "UPCOMING",
        eventBannerMode: String = "COUNTDOWN",
        scheduledAtMillis: Long = baseStart,
        maxPlayers: Long = 2L,
        joinedCount: Long = 0L
    ) = TournamentMatch(
        id = "m1",
        status = status,
        eventBannerMode = eventBannerMode,
        scheduledAtMillis = scheduledAtMillis,
        maxPlayers = maxPlayers,
        joinedCount = joinedCount
    )

    @Test
    fun state1_notJoinedUpcoming_withOpenSeats_allowsJoinAndLocksRoom() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(joinedCount = 1L, maxPlayers = 2L),
            serverNowMillis = baseStart - 60_000L,
            isJoined = false,
            hasUploadedScreenshot = false
        )

        assertEquals(MatchCardPhase.NOT_JOINED_UPCOMING, model.phase)
        assertFalse(model.isRoomFull)
        assertTrue(model.canJoin)
        assertFalse(model.canOpenRoomDetails)
        assertFalse(model.canUploadScreenshot)
        assertFalse(model.showViewResult)
        assertFalse(model.showJoinedDisabledBadge)
        assertEquals(baseStart, model.countdownTargetMillis)
    }

    @Test
    fun state1_notJoinedUpcoming_roomFull_disablesJoin() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(joinedCount = 2L, maxPlayers = 2L),
            serverNowMillis = baseStart - 60_000L,
            isJoined = false,
            hasUploadedScreenshot = false
        )

        assertEquals(MatchCardPhase.NOT_JOINED_UPCOMING, model.phase)
        assertTrue(model.isRoomFull)
        assertFalse(model.canJoin)
        assertFalse(model.canOpenRoomDetails)
    }

    @Test
    fun state2_joinedUpcoming_showsDisabledJoinedAndUnlocksRoom() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(joinedCount = 2L, maxPlayers = 2L),
            serverNowMillis = baseStart - 60_000L,
            isJoined = true,
            hasUploadedScreenshot = false
        )

        assertEquals(MatchCardPhase.JOINED_UPCOMING, model.phase)
        assertFalse(model.canJoin)
        assertTrue(model.canOpenRoomDetails)
        assertTrue(model.showJoinedDisabledBadge)
        assertFalse(model.canUploadScreenshot)
        assertFalse(model.showViewResult)
        assertEquals(baseStart, model.countdownTargetMillis)
    }

    @Test
    fun state3_countdownFinished_running_blocksJoinForEveryone() {
        val notJoinedModel = MatchCardStateResolver.resolve(
            match = sampleMatch(joinedCount = 1L, maxPlayers = 2L),
            serverNowMillis = baseStart,
            isJoined = false,
            hasUploadedScreenshot = false
        )
        assertEquals(MatchCardPhase.RUNNING, notJoinedModel.phase)
        assertFalse(notJoinedModel.canJoin)
        assertFalse(notJoinedModel.canOpenRoomDetails)
        assertEquals(0L, notJoinedModel.countdownTargetMillis)

        val joinedModel = MatchCardStateResolver.resolve(
            match = sampleMatch(joinedCount = 1L, maxPlayers = 2L),
            serverNowMillis = baseStart + 10_000L,
            isJoined = true,
            hasUploadedScreenshot = false
        )
        assertEquals(MatchCardPhase.RUNNING, joinedModel.phase)
        assertFalse(joinedModel.canJoin)
        assertTrue(joinedModel.canOpenRoomDetails)
        assertTrue(joinedModel.showJoinedDisabledBadge)
    }

    @Test
    fun state4_finished_joinedBeforeUpload_showsUploadOnly() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(status = "COMPLETED", eventBannerMode = "ENDED"),
            serverNowMillis = baseStart + 1_000_000L,
            isJoined = true,
            hasUploadedScreenshot = false
        )

        assertEquals(MatchCardPhase.FINISHED, model.phase)
        assertFalse(model.canJoin)
        assertFalse(model.canOpenRoomDetails)
        assertTrue(model.canUploadScreenshot)
        assertFalse(model.showViewResult)
    }

    @Test
    fun state4_finished_joinedAfterUpload_showsViewResultOnly() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(status = "COMPLETED", eventBannerMode = "ENDED"),
            serverNowMillis = baseStart + 1_000_000L,
            isJoined = true,
            hasUploadedScreenshot = true
        )

        assertEquals(MatchCardPhase.FINISHED, model.phase)
        assertFalse(model.canUploadScreenshot)
        assertTrue(model.showViewResult)
        assertFalse(model.canOpenRoomDetails)
    }

    @Test
    fun state4_finished_notJoined_showsViewResultWithoutUploadOrRoom() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(status = "COMPLETED", eventBannerMode = "ENDED"),
            serverNowMillis = baseStart + 1_000_000L,
            isJoined = false,
            hasUploadedScreenshot = false
        )

        assertEquals(MatchCardPhase.FINISHED, model.phase)
        assertFalse(model.canUploadScreenshot)
        assertFalse(model.canOpenRoomDetails)
        assertTrue(model.showViewResult)
    }

    @Test
    fun cancelledMatch_disablesAllActions() {
        val model = MatchCardStateResolver.resolve(
            match = sampleMatch(status = "CANCELLED"),
            serverNowMillis = baseStart - 60_000L,
            isJoined = true,
            hasUploadedScreenshot = false
        )

        assertEquals(MatchCardPhase.CANCELLED, model.phase)
        assertFalse(model.canJoin)
        assertFalse(model.canOpenRoomDetails)
        assertFalse(model.canUploadScreenshot)
        assertFalse(model.showViewResult)
    }
}
