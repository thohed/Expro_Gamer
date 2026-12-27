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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WalletRepository(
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

    fun observeWallet(userId: String): Flow<Wallet> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user wallet read." }
        val path = "wallets/$userId"
        emitAll(
            db.collection("wallets").document(userId).snapshots()
                .map { snap ->
                    snap.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: Wallet(userId = userId)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user transaction query." }
        val path = "transactions"
        emitAll(
            db.collection("transactions")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyDeposits(userId: String): Flow<List<DepositRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user deposits query." }
        val path = "deposits"
        emitAll(
            db.collection("deposits")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DepositRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyWithdrawals(userId: String): Flow<List<WithdrawalRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user withdrawals query." }
        val path = "withdrawals"
        emitAll(
            db.collection("withdrawals")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePaymentMethods(): Flow<List<PaymentMethod>> = flow {
        val uid = requireUserId()
        val path = "paymentMethods"
        emitAll(
            db.collection("paymentMethods").snapshots()
                .map { snap ->
                    snap.toObjects(PaymentMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitDeposit(
        username: String,
        invoiceNumber: String,
        amount: Double,
        method: PaymentMethod,
        senderNumber: String,
        trxId: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val cleanTrx = trxId.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (method.flowType == "SEND_MONEY" && (senderNumber.trim().length < 8 || cleanTrx.length < 4)) {
            return Result.failure(IllegalArgumentException("Enter valid sender mobile number and alphanumeric TrxID."))
        }
        val effectiveTrx = if (method.flowType == "GATEWAY" && cleanTrx.isBlank()) {
            "GW_${invoiceNumber.replace(Regex("[^A-Z0-9_-]"), "")}"
        } else {
            cleanTrx
        }
        val path = "deposits"
        return try {
            val depRef = db.collection("deposits").document()
            db.runTransaction { tx ->
                val trxIndexRef = db.collection("trxIndex").document(effectiveTrx)
                val existingTrx = tx.get(trxIndexRef)
                if (existingTrx.exists()) {
                    throw IllegalStateException("Duplicate TrxID! This transaction ID has already been submitted.")
                }
                val now = FieldValue.serverTimestamp()
                tx.set(
                    trxIndexRef,
                    mapOf(
                        "userId" to uid,
                        "depositId" to depRef.id,
                        "createdAt" to now,
                    )
                )
                val depPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "username" to username.ifBlank { "Player" },
                    "invoiceNumber" to invoiceNumber,
                    "amount" to amount,
                    "methodId" to method.id,
                    "methodName" to method.name,
                    "flowType" to method.flowType,
                    "trxId" to effectiveTrx,
                    "status" to "PENDING",
                    "createdAt" to now,
                    "updatedAt" to now,
                )
                if (senderNumber.isNotBlank()) depPayload["senderNumber"] = senderNumber.trim()
                tx.set(depRef, depPayload)
            }.await()
            Result.success(depRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestWithdrawal(
        username: String,
        methodName: String,
        mobileNumber: String,
        amount: Double,
        settings: AppSettings,
        todayUsedCount: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (todayUsedCount >= settings.dailyWithdrawLimitCount) {
            return Result.failure(IllegalStateException("Daily withdrawal limit reached."))
        }
        if (!amount.isFinite() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Enter a valid withdrawal amount."))
        }
        if (amount < settings.minWithdrawal) {
            return Result.failure(IllegalArgumentException("Minimum withdrawal is ৳${settings.minWithdrawal.toInt()}."))
        }
        if (mobileNumber.trim().length < 10) {
            return Result.failure(IllegalArgumentException("Enter a valid mobile banking number."))
        }
        val path = "withdrawals"
        return try {
            db.runTransaction { tx ->
                val walletRef = db.collection("wallets").document(uid)
                val walletSnap = tx.get(walletRef)
                val depBal = (walletSnap.getDouble("depositBalance") ?: 0.0).coerceAtLeast(0.0)
                val winBal = (walletSnap.getDouble("winningBalance") ?: 0.0).coerceAtLeast(0.0)
                if (winBal < amount) {
                    throw IllegalStateException("Insufficient Winning Balance (৳${winBal.toInt()} available).")
                }
                val newWin = (winBal - amount).coerceAtLeast(0.0)
                val now = FieldValue.serverTimestamp()
                val wdRef = db.collection("withdrawals").document()

                tx.update(
                    walletRef,
                    mapOf(
                        "depositBalance" to depBal,
                        "winningBalance" to newWin,
                        "updatedAt" to now,
                    )
                )
                tx.set(
                    wdRef,
                    mapOf(
                        "userId" to uid,
                        "username" to username.ifBlank { "Player" },
                        "amount" to amount,
                        "methodName" to methodName,
                        "mobileNumber" to mobileNumber.trim(),
                        "status" to "PENDING",
                        "createdAt" to now,
                        "updatedAt" to now,
                    )
                )
                tx.set(
                    db.collection("transactions").document(),
                    mapOf(
                        "userId" to uid,
                        "type" to "WITHDRAWAL",
                        "amount" to -amount,
                        "balanceAfter" to (depBal + newWin),
                        "referenceId" to wdRef.id,
                        "description" to "Withdrawal request via $methodName (${mobileNumber.trim()})",
                        "createdAt" to now,
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
