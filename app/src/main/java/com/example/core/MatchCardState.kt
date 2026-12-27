package com.example.core

import com.example.model.TournamentMatch

enum class MatchCardPhase {
    NOT_JOINED_UPCOMING,
    JOINED_UPCOMING,
    RUNNING,
    FINISHED,
    CANCELLED
}

data class MatchCardUiModel(
    val phase: MatchCardPhase,
    val isRoomFull: Boolean,
    val canJoin: Boolean,
    val canOpenRoomDetails: Boolean,
    val canUploadScreenshot: Boolean,
    val showViewResult: Boolean,
    val showJoinedDisabledBadge: Boolean,
    val countdownTargetMillis: Long
)

/**
 * Computes the exact 4-state behavior for tournament match cards from server time,
 * admin match status, join status, and persisted screenshot upload status.
 */
object MatchCardStateResolver {
    fun resolve(
        match: TournamentMatch,
        serverNowMillis: Long,
        isJoined: Boolean,
        hasUploadedScreenshot: Boolean
    ): MatchCardUiModel {
        val isRoomFull = match.maxPlayers > 0L && match.joinedCount >= match.maxPlayers
        val isCancelled = match.status == "CANCELLED"
        val isFinished = match.status == "COMPLETED" || match.eventBannerMode == "ENDED"
        val isPastStartTime = match.scheduledAtMillis > 0L && serverNowMillis >= match.scheduledAtMillis
        val isRunning = !isFinished && !isCancelled && (match.status == "LIVE" || match.eventBannerMode == "LIVE" || isPastStartTime)

        return when {
            isCancelled -> MatchCardUiModel(
                phase = MatchCardPhase.CANCELLED,
                isRoomFull = isRoomFull,
                canJoin = false,
                canOpenRoomDetails = false,
                canUploadScreenshot = false,
                showViewResult = false,
                showJoinedDisabledBadge = false,
                countdownTargetMillis = 0L
            )
            isFinished -> MatchCardUiModel(
                phase = MatchCardPhase.FINISHED,
                isRoomFull = isRoomFull,
                canJoin = false,
                canOpenRoomDetails = false,
                canUploadScreenshot = isJoined && !hasUploadedScreenshot,
                showViewResult = !isJoined || hasUploadedScreenshot,
                showJoinedDisabledBadge = isJoined,
                countdownTargetMillis = 0L
            )
            isRunning -> MatchCardUiModel(
                phase = MatchCardPhase.RUNNING,
                isRoomFull = isRoomFull,
                canJoin = false,
                canOpenRoomDetails = isJoined,
                canUploadScreenshot = false,
                showViewResult = false,
                showJoinedDisabledBadge = isJoined,
                countdownTargetMillis = 0L
            )
            isJoined -> MatchCardUiModel(
                phase = MatchCardPhase.JOINED_UPCOMING,
                isRoomFull = isRoomFull,
                canJoin = false,
                canOpenRoomDetails = true,
                canUploadScreenshot = false,
                showViewResult = false,
                showJoinedDisabledBadge = true,
                countdownTargetMillis = match.scheduledAtMillis
            )
            else -> MatchCardUiModel(
                phase = MatchCardPhase.NOT_JOINED_UPCOMING,
                isRoomFull = isRoomFull,
                canJoin = !isRoomFull,
                canOpenRoomDetails = false,
                canUploadScreenshot = false,
                showViewResult = false,
                showJoinedDisabledBadge = false,
                countdownTargetMillis = match.scheduledAtMillis
            )
        }
    }
}
