package com.example.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import com.example.model.TournamentMatch
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

object MatchReminderScheduler {
    private const val PREFS_NAME = "expo_joined_match_alarms"
    private const val KEY_ACTIVE_KEYS = "active_alarm_keys"
    private const val DELIM = "|"

    const val EXTRA_USER_ID = "extra_user_id"
    const val EXTRA_MATCH_ID = "extra_match_id"
    const val EXTRA_MATCH_NUMBER = "extra_match_number"
    const val EXTRA_ALERT_KEY = "extra_alert_key"
    const val EXTRA_TITLE_EN = "extra_title_en"
    const val EXTRA_TITLE_BN = "extra_title_bn"
    const val EXTRA_BODY_EN = "extra_body_en"
    const val EXTRA_BODY_BN = "extra_body_bn"
    const val EXTRA_TYPE = "extra_type"
    const val EXTRA_LANG = "extra_lang"

    fun computeEffectiveUnlockAtMillis(match: TournamentMatch): Long =
        if (match.roomUnlockAtMillis > 0L) {
            match.roomUnlockAtMillis
        } else {
            (match.scheduledAtMillis - (match.roomReleaseMinutesBefore * 60_000L)).coerceAtLeast(0L)
        }

    fun buildJoinedMatchAlertSpecs(
        matches: List<TournamentMatch>,
        joinedMatchIds: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledMatchAlertSpec> {
        if (joinedMatchIds.isEmpty()) return emptyList()
        val maxLookaheadMs = 7L * 24L * 60L * 60_000L
        return matches
            .asSequence()
            .filter { it.id in joinedMatchIds && it.status in listOf("UPCOMING", "LIVE") }
            .filter { it.scheduledAtMillis > 0L }
            .flatMap { m ->
                val specs = mutableListOf<ScheduledMatchAlertSpec>()
                val displayTitle = m.titleBn.ifBlank { m.title }
                val effectiveUnlock = computeEffectiveUnlockAtMillis(m)

                // 1) Pre-start 10-minute reminder (covers 5-10 minutes before match start)
                val preStartAt = m.scheduledAtMillis - 10 * 60_000L
                if (preStartAt > nowMillis + 5_000L && preStartAt - nowMillis <= maxLookaheadMs) {
                    val minsUntilStart = ((m.scheduledAtMillis - preStartAt) / 60_000L).coerceIn(1L, 15L)
                    val unlockHintEn = when {
                        effectiveUnlock > m.scheduledAtMillis -> {
                            val afterM = ((effectiveUnlock - m.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                            "Room ID & Password unlock ${afterM}m after start."
                        }
                        m.roomReleased -> "Room ID & Password are open. Tap to copy & join!"
                        else -> "Room ID & Password unlock 5m prior. Get ready!"
                    }
                    val unlockHintBn = when {
                        effectiveUnlock > m.scheduledAtMillis -> {
                            val afterM = ((effectiveUnlock - m.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                            "ম্যাচ শুরুর ${AppStrings.toBengaliDigits("$afterM")} মিনিট পর রুম আইডি আনলক হবে।"
                        }
                        m.roomReleased -> "রুম আইডি ও পাসওয়ার্ড দেওয়া হয়েছে, জয়েন করুন!"
                        else -> "ম্যাচ শুরুর ৫ মিনিট আগে রুম আইডি ও পাসওয়ার্ড পাবেন।"
                    }
                    specs += ScheduledMatchAlertSpec(
                        slotKey = "${m.id}${DELIM}prestart",
                        alertKey = "prestart_${m.id}_${m.scheduledAtMillis}",
                        matchId = m.id,
                        matchNumber = m.matchNumber,
                        triggerAtMillis = preStartAt,
                        titleEn = "Match Starting in ${minsUntilStart}m! (${m.matchNumber})",
                        titleBn = "${AppStrings.toBengaliDigits("$minsUntilStart")} মিনিট পর ম্যাচ শুরু! (${m.matchNumber})",
                        bodyEn = "${m.title} — $unlockHintEn",
                        bodyBn = "$displayTitle — $unlockHintBn",
                        type = "MATCH_STARTING"
                    )
                }

                // 2) Room unlock window reminder (5-10 min after match start or 5m prior)
                if (!m.roomReleased && effectiveUnlock > nowMillis + 5_000L && effectiveUnlock - nowMillis <= maxLookaheadMs) {
                    val isAfterStart = effectiveUnlock > m.scheduledAtMillis
                    specs += ScheduledMatchAlertSpec(
                        slotKey = "${m.id}${DELIM}unlock",
                        alertKey = "unlock_wait_${m.id}_$effectiveUnlock",
                        matchId = m.id,
                        matchNumber = m.matchNumber,
                        triggerAtMillis = effectiveUnlock,
                        titleEn = if (isAfterStart) "Room ID Unlocked Now! (${m.matchNumber})" else "Room Vault Ready! (${m.matchNumber})",
                        titleBn = if (isAfterStart) "রুম আইডি আনলক সময় হয়েছে! (${m.matchNumber})" else "রুম আইডি চেক করুন! (${m.matchNumber})",
                        bodyEn = "${m.title} — Tap to view Room ID & Password and join your slot!",
                        bodyBn = "$displayTitle — রুম আইডি ও পাসওয়ার্ড দেখে এখনই গেমে জয়েন করুন!",
                        type = "ROOM_RELEASED"
                    )
                }
                specs.asSequence()
            }
            .toList()
    }

    fun syncJoinedMatchAlarms(
        context: Context,
        userId: String,
        lang: AppLang,
        matches: List<TournamentMatch>,
        joinedMatchIds: Set<String>
    ) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousKeys = prefs.getStringSet(KEY_ACTIVE_KEYS, emptySet())?.toSet() ?: emptySet()

        if (userId.isBlank() || joinedMatchIds.isEmpty()) {
            previousKeys.forEach { oldKey ->
                cancelAlarmForSlot(appCtx, alarmManager, oldKey)
            }
            prefs.edit().remove(KEY_ACTIVE_KEYS).apply()
            return
        }

        val specs = buildJoinedMatchAlertSpecs(matches, joinedMatchIds)
        val nextSlots = specs.map { "${userId}$DELIM${it.slotKey}" }.toSet()

        // Cancel alarms for matches the user did NOT join, left, finished, or switched user
        previousKeys.filterNot { it in nextSlots }.forEach { staleKey ->
            cancelAlarmForSlot(appCtx, alarmManager, staleKey)
        }

        specs.forEach { spec ->
            val fullSlot = "${userId}$DELIM${spec.slotKey}"
            val reqCode = abs(fullSlot.hashCode())
            val intent = Intent(appCtx, MatchAlertReceiver::class.java).apply {
                action = "com.example.ACTION_MATCH_REMINDER"
                putExtra(EXTRA_USER_ID, userId)
                putExtra(EXTRA_MATCH_ID, spec.matchId)
                putExtra(EXTRA_MATCH_NUMBER, spec.matchNumber)
                putExtra(EXTRA_ALERT_KEY, spec.alertKey)
                putExtra(EXTRA_TITLE_EN, spec.titleEn)
                putExtra(EXTRA_TITLE_BN, spec.titleBn)
                putExtra(EXTRA_BODY_EN, spec.bodyEn)
                putExtra(EXTRA_BODY_BN, spec.bodyBn)
                putExtra(EXTRA_TYPE, spec.type)
                putExtra(EXTRA_LANG, lang.name)
            }
            val pi = PendingIntent.getBroadcast(
                appCtx,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, spec.triggerAtMillis, pi)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, spec.triggerAtMillis, pi)
                }
            }
        }

        prefs.edit().putStringSet(KEY_ACTIVE_KEYS, nextSlots).apply()
    }

    private fun cancelAlarmForSlot(
        context: Context,
        alarmManager: AlarmManager,
        fullSlot: String
    ) {
        val reqCode = abs(fullSlot.hashCode())
        val intent = Intent(context, MatchAlertReceiver::class.java).apply {
            action = "com.example.ACTION_MATCH_REMINDER"
        }
        val existing = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }
}

data class ScheduledMatchAlertSpec(
    val slotKey: String,
    val alertKey: String,
    val matchId: String,
    val matchNumber: String,
    val triggerAtMillis: Long,
    val titleEn: String,
    val titleBn: String,
    val bodyEn: String,
    val bodyBn: String,
    val type: String
)

class MatchAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val targetUid = intent.getStringExtra(MatchReminderScheduler.EXTRA_USER_ID).orEmpty()
        val matchId = intent.getStringExtra(MatchReminderScheduler.EXTRA_MATCH_ID).orEmpty()
        val alertKey = intent.getStringExtra(MatchReminderScheduler.EXTRA_ALERT_KEY).orEmpty()
        if (targetUid.isBlank() || matchId.isBlank() || alertKey.isBlank()) return

        // Strictly verify the currently signed-in player is the exact player who joined this room
        val activeUid = Firebase.auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || activeUid != targetUid) return

        val titleEn = intent.getStringExtra(MatchReminderScheduler.EXTRA_TITLE_EN).orEmpty()
        val titleBn = intent.getStringExtra(MatchReminderScheduler.EXTRA_TITLE_BN).orEmpty()
        val bodyEn = intent.getStringExtra(MatchReminderScheduler.EXTRA_BODY_EN).orEmpty()
        val bodyBn = intent.getStringExtra(MatchReminderScheduler.EXTRA_BODY_BN).orEmpty()
        val type = intent.getStringExtra(MatchReminderScheduler.EXTRA_TYPE) ?: "MATCH_STARTING"
        val langName = intent.getStringExtra(MatchReminderScheduler.EXTRA_LANG) ?: AppLang.BN.name
        val lang = enumValues<AppLang>().firstOrNull { it.name == langName } ?: AppLang.BN

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Double-check membership against Firestore participant record (or cached snapshot)
                val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                val participantSnap = runCatching {
                    db.collection("matches").document(matchId)
                        .collection("participants").document(targetUid)
                        .get().await()
                }.getOrNull()

                if (participantSnap != null && !participantSnap.exists()) {
                    // User is NOT a participant in this room -> never notify
                    return@launch
                }

                val matchSnap = runCatching {
                    db.collection("matches").document(matchId).get().await()
                }.getOrNull()
                val status = matchSnap?.getString("status")
                if (status != null && status !in listOf("UPCOMING", "LIVE")) {
                    return@launch
                }

                val now = System.currentTimeMillis()
                val prefsStore = PreferencesStore(appCtx)
                val recorded = prefsStore.recordMatchNotificationIfNew(
                    userId = targetUid,
                    alertKey = alertKey,
                    item = LocalMatchNotification(
                        id = alertKey,
                        matchId = matchId,
                        titleEn = titleEn,
                        titleBn = titleBn,
                        bodyEn = bodyEn,
                        bodyBn = bodyBn,
                        type = type,
                        createdAtMillis = now
                    )
                )
                if (recorded) {
                    NotificationHelper.postMatchNotification(
                        context = appCtx,
                        notificationId = alertKey.hashCode(),
                        title = if (lang == AppLang.BN) titleBn else titleEn,
                        body = if (lang == AppLang.BN) bodyBn else bodyEn,
                        matchId = matchId
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
