package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class UserAndAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    suspend fun ensureUserAndWalletInitialized(
        uid: String,
        email: String,
        displayName: String,
        avatarUrl: String,
        pendingUsername: String = "",
        pendingMobile: String = "",
    ): Result<UserProfile> {
        val userRef = db.collection("users").document(uid)
        val walletRef = db.collection("wallets").document(uid)
        return try {
            val snap = userRef.get().await()
            val isBootstrapAdmin = email.equals(SeedData.BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
            val cleanPendingUser = pendingUsername.trim().take(30)
            val cleanPendingMobile = pendingMobile.trim().take(20)
            if (!snap.exists()) {
                val now = FieldValue.serverTimestamp()
                val codeNum = 100000 + (abs(uid.hashCode()) % 899999)
                val safeEmail = email.trim().ifBlank { "player@expogamer.app" }.take(160)
                val rawName = cleanPendingUser.ifBlank { displayName }.ifBlank { safeEmail.substringBefore("@") }.trim().take(30)
                val cleanName = if (rawName.length < 2) "Player" else rawName
                val refCode = "EXPO${codeNum}"

                // Always create with roleId = "player" to respect self-creation security rule;
                // Bootstrap Super Admin gets elevated privileges via email verification + admins/{uid}
                val userPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "playerCode" to "#$codeNum",
                    "username" to cleanName,
                    "email" to safeEmail,
                    "roleId" to "player",
                    "roleName" to "Player",
                    "banned" to false,
                    "matchesPlayed" to 0L,
                    "totalKills" to 0L,
                    "totalWon" to 0.0,
                    "referralCode" to refCode,
                    "termsAccepted" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
                if (cleanPendingMobile.isNotBlank()) {
                    val mobileRef = db.collection("mobileIndex").document(cleanPendingMobile)
                    val mobileSnap = mobileRef.get().await()
                    if (!mobileSnap.exists()) {
                        mobileRef.set(mapOf("userId" to uid, "createdAt" to now)).await()
                        userPayload["mobile"] = cleanPendingMobile
                    } else if (mobileSnap.getString("userId") == uid) {
                        userPayload["mobile"] = cleanPendingMobile
                    }
                }
                val cleanAvatar = avatarUrl.trim()
                if (cleanAvatar.isNotBlank() && cleanAvatar.length <= 600) {
                    userPayload["avatarUrl"] = cleanAvatar
                }
                userRef.set(userPayload).await()

                val walletSnap = walletRef.get().await()
                if (!walletSnap.exists()) {
                    walletRef.set(
                        mapOf(
                            "userId" to uid,
                            "depositBalance" to 0.0,
                            "winningBalance" to 0.0,
                            "updatedAt" to now,
                        )
                    ).await()
                }
            } else if (!isBootstrapAdmin && (cleanPendingUser.length >= 2 || cleanPendingMobile.isNotBlank())) {
                val now = FieldValue.serverTimestamp()
                val updates = mutableMapOf<String, Any>("updatedAt" to now)
                if (cleanPendingUser.length >= 2) {
                    updates["username"] = cleanPendingUser
                }
                if (cleanPendingMobile.isNotBlank() && cleanPendingMobile != (snap.getString("mobile") ?: "")) {
                    val mobileRef = db.collection("mobileIndex").document(cleanPendingMobile)
                    val mobileSnap = mobileRef.get().await()
                    if (!mobileSnap.exists()) {
                        mobileRef.set(mapOf("userId" to uid, "createdAt" to now)).await()
                        updates["mobile"] = cleanPendingMobile
                    } else if (mobileSnap.getString("userId") == uid) {
                        updates["mobile"] = cleanPendingMobile
                    }
                }
                if (updates.size > 1) {
                    userRef.update(updates).await()
                }
            }

            if (isBootstrapAdmin) {
                SeedData.seedIfEmpty(db, force = false)
                val adminRef = db.collection("admins").document(uid)
                val adminSnap = adminRef.get().await()
                if (!adminSnap.exists()) {
                    val now = FieldValue.serverTimestamp()
                    adminRef.set(
                        mapOf(
                            "userId" to uid,
                            "email" to email,
                            "roleId" to "super_admin",
                            "roleName" to "Super Admin",
                            "assignedBy" to uid,
                            "createdAt" to now,
                            "updatedAt" to now,
                        )
                    ).await()
                }
            }

            val finalSnap = userRef.get().await()
            val profile = finalSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(userId = uid, email = email, username = cleanPendingUser.ifBlank { displayName })
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile stream." }
        emitAll(
            db.collection("users").document(userId).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$userId")
                    }
                    throw error
                }
        )
    }

    fun observeMyAdminAssignment(userId: String): Flow<AdminAssignment?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admins").document(userId).snapshots()
                .map { it.toObject(AdminAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "admins/$userId")
                    }
                    throw error
                }
        )
    }

    fun observeRoles(): Flow<List<Role>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("roles").snapshots()
                .map { it.toObjects(Role::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "roles")
                    }
                    throw error
                }
        )
    }

    fun observeSettings(): Flow<AppSettings> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("settings").document("app_config").snapshots()
                .map { it.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: AppSettings() }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "settings/app_config")
                    }
                    throw error
                }
        )
    }

    suspend fun fetchLatestSettingsFromServer(): AppSettings? = try {
        requireUserId()
        val snap = db.collection("settings").document("app_config").get(Source.SERVER).await()
        snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun observeMyNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user notifications stream." }
        val userNotifs = db.collection("notifications").whereEqualTo("userId", userId).snapshots()
            .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val globalNotifs = db.collection("notifications").whereEqualTo("userId", "ALL").snapshots()
            .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(userNotifs, globalNotifs) { a, b ->
                (a + b).distinctBy { it.id }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }.catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "notifications")
                }
                throw error
            }
        )
    }

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user tickets stream." }
        emitAll(
            db.collection("tickets").whereEqualTo("userId", userId).snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "tickets")
                    }
                    throw error
                }
        )
    }

    suspend fun updateMyProfile(
        username: String,
        mobile: String,
        inGameName: String,
        inGameUid: String,
        avatarUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val cleanName = username.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Username must be at least 2 characters."))
        }
        val cleanMobile = mobile.trim()
        val path = "users/$uid"
        return try {
            db.runTransaction { tx ->
                val userRef = db.collection("users").document(uid)
                val userSnap = tx.get(userRef)
                val existingMobile = userSnap.getString("mobile") ?: ""
                val now = FieldValue.serverTimestamp()

                val oldMobileRef = if (existingMobile.isNotBlank() && cleanMobile.isNotBlank() && cleanMobile != existingMobile) {
                    db.collection("mobileIndex").document(existingMobile)
                } else null
                val oldMobileSnap = oldMobileRef?.let { tx.get(it) }

                if (cleanMobile.isNotBlank() && cleanMobile != existingMobile) {
                    val mobileRef = db.collection("mobileIndex").document(cleanMobile)
                    val mobileSnap = tx.get(mobileRef)
                    if (mobileSnap.exists() && mobileSnap.getString("userId") != uid) {
                        throw IllegalStateException("This mobile number is already linked to another account.")
                    }
                    tx.set(mobileRef, mapOf("userId" to uid, "createdAt" to now))
                    if (oldMobileRef != null && oldMobileSnap != null && oldMobileSnap.exists() && oldMobileSnap.getString("userId") == uid) {
                        tx.delete(oldMobileRef)
                    }
                }

                val updates = mutableMapOf<String, Any>(
                    "username" to cleanName,
                    "inGameName" to inGameName.trim(),
                    "inGameUid" to inGameUid.trim(),
                    "updatedAt" to now,
                )
                if (cleanMobile.isNotBlank()) updates["mobile"] = cleanMobile
                if (!avatarUrl.isNullOrBlank()) updates["avatarUrl"] = avatarUrl.take(550)
                tx.update(userRef, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitTicket(
        username: String,
        subject: String,
        category: String,
        message: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (subject.trim().length < 2 || message.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Please enter both subject and message."))
        }
        return try {
            val now = FieldValue.serverTimestamp()
            db.collection("tickets").document().set(
                mapOf(
                    "userId" to uid,
                    "username" to username.ifBlank { "Player" },
                    "subject" to subject.trim().take(130),
                    "category" to category,
                    "message" to message.trim().take(1900),
                    "status" to "OPEN",
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "tickets")
            Result.failure(e)
        }
    }
}
