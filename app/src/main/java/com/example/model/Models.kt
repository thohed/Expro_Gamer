package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "",
    val username: String = "",
    val email: String = "",
    val mobile: String = "",
    val avatarUrl: String = "",
    val inGameName: String = "",
    val inGameUid: String = "",
    val roleId: String = "player",
    val roleName: String = "Player",
    val banned: Boolean = false,
    val matchesPlayed: Long = 0L,
    val totalKills: Long = 0L,
    val totalWon: Double = 0.0,
    val referralCode: String = "",
    val referredBy: String = "",
    val termsAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Game(
    @DocumentId val id: String = "",
    val name: String = "",
    val nameBn: String = "",
    val slug: String = "",
    val bannerKey: String = "",
    val bannerUrl: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameMode(
    @DocumentId val id: String = "",
    val gameId: String = "",
    val name: String = "",
    val nameBn: String = "",
    val tag: String = "BR",
    val bannerKey: String = "",
    val bannerUrl: String = "",
    val defaultType: String = "Solo",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrizeTier(
    val rank: Long = 1L,
    val label: String = "",
    val amount: Double = 0.0,
)

@Keep
@IgnoreExtraProperties
data class TournamentMatch(
    @DocumentId val id: String = "",
    val matchNumber: String = "",
    val title: String = "",
    val titleBn: String = "",
    val gameId: String = "",
    val gameName: String = "",
    val modeId: String = "",
    val modeName: String = "",
    val modeTag: String = "BR",
    val mapName: String = "Bermuda",
    val platform: String = "Mobile",
    val matchType: String = "Solo",
    val scheduledAtMillis: Long = 0L,
    val durationMinutes: Long = 30L,
    val endAtMillis: Long = 0L,
    val entryFee: Double = 0.0,
    val perKillReward: Double = 0.0,
    val prizePool: Double = 0.0,
    val prizeBreakdown: List<PrizeTier> = emptyList(),
    val maxPlayers: Long = 48L,
    val joinedCount: Long = 0L,
    val rulesSummary: String = "",
    val rulesLink: String = "",
    val status: String = "UPCOMING",
    val roomReleaseMinutesBefore: Long = 5L,
    val roomUnlockAtMillis: Long = 0L,
    val roomReleased: Boolean = false,
    val eventBannerMode: String = "AUTO",
    val countdownStartAtMillis: Long = 0L,
    val bannerUrl: String = "",
    val eFootball: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomSecrets(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val roomPassword: String = "",
    val released: Boolean = false,
    val unlockAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MatchParticipant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val matchId: String = "",
    val username: String = "",
    val playerCode: String = "",
    val inGameName: String = "",
    val inGameUid: String = "",
    val partnerName: String = "",
    val partnerUid: String = "",
    val teamMembers: List<String> = emptyList(),
    val teamName: String = "",
    val kills: Long = 0L,
    val position: Long = 0L,
    val winningAmount: Double = 0.0,
    val paidEntryFee: Double = 0.0,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserMatchRef(
    @DocumentId val id: String = "",
    val userId: String = "",
    val matchId: String = "",
    val matchNumber: String = "",
    val title: String = "",
    val gameName: String = "",
    val modeName: String = "",
    val scheduledAtMillis: Long = 0L,
    val entryFee: Double = 0.0,
    val prizePool: Double = 0.0,
    val status: String = "UPCOMING",
    val inGameName: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EFootballSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val matchId: String = "",
    val username: String = "",
    val teamName: String = "",
    val roomCode: String = "",
    val claimedScore: String = "",
    val claimedKills: Long = 0L,
    val claimedRank: Long = 0L,
    val screenshotUri: String = "",
    val disputeReason: String = "",
    val adminReviewNote: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ResultPlayerEntry(
    val userId: String = "",
    val username: String = "",
    val inGameName: String = "",
    val rank: Long = 0L,
    val kills: Long = 0L,
    val winnings: Double = 0.0,
    @get:PropertyName("isWinner")
    @PropertyName("isWinner")
    val isWinner: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class MatchResult(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val matchNumber: String = "",
    val title: String = "",
    val gameId: String = "",
    val modeId: String = "",
    val modeName: String = "",
    val prizePool: Double = 0.0,
    val perKillReward: Double = 0.0,
    val entryFee: Double = 0.0,
    val platform: String = "Mobile",
    val matchType: String = "Solo",
    val mapName: String = "Bermuda",
    val totalPlayers: Long = 0L,
    val podium: List<ResultPlayerEntry> = emptyList(),
    val entries: List<ResultPlayerEntry> = emptyList(),
    val publishedBy: String = "",
    @ServerTimestamp val publishedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val depositBalance: Double = 0.0,
    val winningBalance: Double = 0.0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val totalBalance: Double get() = depositBalance + winningBalance
}

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "DEPOSIT",
    val amount: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val referenceId: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DepositRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val invoiceNumber: String = "",
    val amount: Double = 0.0,
    val methodId: String = "",
    val methodName: String = "",
    val flowType: String = "GATEWAY",
    val senderNumber: String = "",
    val trxId: String = "",
    val status: String = "PENDING",
    val note: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val amount: Double = 0.0,
    val methodName: String = "",
    val mobileNumber: String = "",
    val status: String = "PENDING",
    val adminNote: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentMethod(
    @DocumentId val id: String = "",
    val name: String = "",
    val flowType: String = "GATEWAY",
    val accountNumber: String = "",
    val instructions: String = "",
    val instructionsBn: String = "",
    val supportsDeposit: Boolean = true,
    val supportsWithdraw: Boolean = true,
    val active: Boolean = true,
    val brandHex: String = "#E2136E",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Banner(
    @DocumentId val id: String = "",
    val title: String = "",
    val titleBn: String = "",
    val imageKey: String = "banner_telegram",
    val imageUrl: String = "",
    val actionUrl: String = "",
    val buttonText: String = "",
    val buttonTextBn: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Notice(
    @DocumentId val id: String = "",
    val titleEn: String = "Notice",
    val titleBn: String = "জরুরি নোটিশ",
    val textEn: String = "",
    val textBn: String = "",
    val active: Boolean = true,
    val showPopup: Boolean = false,
    val priority: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRule(
    @DocumentId val id: String = "",
    val modeId: String = "",
    val modeName: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val contentEn: String = "",
    val contentBn: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TutorialVideo(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val youtubeUrl: String = "",
    val category: String = "GENERAL",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    val userId: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val kills: Long = 0L,
    val matches: Long = 0L,
    val wonAmount: Double = 0.0,
    val rank: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class Leaderboard(
    @DocumentId val id: String = "",
    val period: String = "DAILY",
    val entries: List<LeaderboardEntry> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "ALL",
    val matchId: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val bodyEn: String = "",
    val bodyBn: String = "",
    val type: String = "SYSTEM",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val subject: String = "",
    val message: String = "",
    val category: String = "General",
    val status: String = "OPEN",
    val assignedTo: String = "",
    val assignedName: String = "",
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "app_config",
    val appName: String = "Expo Gamer",
    val minDeposit: Double = 10.0,
    val maxDeposit: Double = 5000.0,
    val minWithdrawal: Double = 50.0,
    val dailyWithdrawLimitCount: Long = 1L,
    val commissionPercent: Double = 10.0,
    val maintenanceMode: Boolean = false,
    val forceUpdateVersion: String = "1.0.0",
    val latestAppVersion: String = "1.0.0",
    val latestVersionCode: Long = 1L,
    val minimumSupportedVersionCode: Long = 1L,
    val updateAvailable: Boolean = false,
    val forceUpdate: Boolean = false,
    val updatePublishedAt: Long = 0L,
    val appUpdateUrl: String = "",
    val updateMessage: String = "",
    val telegramUrl: String = "https://t.me/expogamerbd",
    val whatsappUrl: String = "https://wa.me/8801700000000",
    val messengerUrl: String = "https://m.me/expogamerbd",
    val supportPhone: String = "+8801700000000",
    val tutorialAddMoneyUrl: String = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    val tutorialRoomIdUrl: String = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    val tutorialJoinMatchUrl: String = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
