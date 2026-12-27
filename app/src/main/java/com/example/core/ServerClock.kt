package com.example.core

import android.os.SystemClock
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

/**
 * Provides a server-anchored clock so match countdowns cannot be manipulated
 * by changing the device's local date/time settings.
 */
object ServerClock {
    private val _synced = MutableStateFlow(false)
    val synced: StateFlow<Boolean> = _synced.asStateFlow()

    @Volatile
    private var serverEpochAnchorMs: Long = 0L

    @Volatile
    private var elapsedRealtimeAnchorMs: Long = 0L

    @Volatile
    private var clockOffsetMs: Long = 0L

    /** Current best estimate of server epoch milliseconds. */
    fun nowMillis(): Long {
        val elapsed = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        return if (_synced.value && elapsed > 0L && elapsedRealtimeAnchorMs > 0L) {
            serverEpochAnchorMs + (elapsed - elapsedRealtimeAnchorMs).coerceAtLeast(0L)
        } else {
            System.currentTimeMillis() + clockOffsetMs
        }
    }

    /** Anchors the clock from a verified server epoch timestamp. */
    fun anchorServerTime(serverMillis: Long) {
        if (serverMillis <= 0L) return
        val elapsed = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        serverEpochAnchorMs = serverMillis
        elapsedRealtimeAnchorMs = elapsed
        clockOffsetMs = serverMillis - System.currentTimeMillis()
        _synced.value = true
    }

    /**
     * Writes a serverTimestamp to /serverClock/{uid} and reads it back from Source.SERVER
     * to measure exact Firestore server time.
     */
    suspend fun syncWithFirestore(db: FirebaseFirestore, uid: String): Boolean {
        if (uid.isBlank()) return false
        return try {
            val ref = db.collection("serverClock").document(uid)
            val requestStartElapsed = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
            ref.set(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            val snap = ref.get(Source.SERVER).await()
            val requestEndElapsed = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
            val serverTs = snap.getTimestamp("updatedAt")?.toDate()?.time
            if (serverTs != null && serverTs > 0L) {
                val halfRtt = if (requestEndElapsed > requestStartElapsed) {
                    ((requestEndElapsed - requestStartElapsed) / 2L).coerceAtMost(3_000L)
                } else 0L
                val adjustedServerMs = serverTs + halfRtt
                anchorServerTime(adjustedServerMs)
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** Helper to check if local time drifts noticeably from synced server time. */
    fun absDriftMillis(): Long = if (_synced.value) abs(clockOffsetMs) else 0L
}
