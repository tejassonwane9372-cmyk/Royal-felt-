package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users").snapshots()
            .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "users")
                throw error
            }

    fun observeAllKyc(): Flow<List<KycSubmission>> =
        db.collection("kyc_submissions").snapshots()
            .map { snap ->
                snap.toObjects(KycSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "kyc_submissions")
                throw error
            }

    fun observeAllDisputes(): Flow<List<DisputeTicket>> =
        db.collection("disputes").snapshots()
            .map { snap ->
                snap.toObjects(DisputeTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "disputes")
                throw error
            }

    fun observeAllFraudAlerts(): Flow<List<FraudAlert>> =
        db.collection("fraud_alerts").snapshots()
            .map { snap ->
                snap.toObjects(FraudAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "fraud_alerts")
                throw error
            }

    fun observeAllTransactions(): Flow<List<WalletTransaction>> =
        db.collection("wallet_transactions").snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "wallet_transactions")
                throw error
            }

    suspend fun reviewKyc(userId: String, approve: Boolean, note: String): Result<Unit> =
        try {
            val status = if (approve) KycStatus.VERIFIED.name else KycStatus.REJECTED.name
            val batch = db.batch()
            batch.update(
                db.collection("kyc_submissions").document(userId),
                mapOf(
                    "status" to status,
                    "reviewerNote" to note.trim().ifBlank { if (approve) "Identity approved." else "Please re-submit clear ID details." }.take(240),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("users").document(userId),
                mapOf(
                    "kycStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "kyc_submissions/$userId")
            Result.failure(e)
        }

    suspend fun updateAccountStatus(userId: String, newStatus: AccountStatus): Result<Unit> =
        try {
            db.collection("users").document(userId).update(
                mapOf(
                    "accountStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }

    suspend fun resolveDispute(
        dispute: DisputeTicket,
        refundApproved: Boolean,
        note: String,
        targetUser: UserProfile?
    ): Result<Unit> =
        try {
            val status = if (refundApproved) "RESOLVED_REFUND" else "REJECTED"
            val batch = db.batch()
            batch.update(
                db.collection("disputes").document(dispute.id),
                mapOf(
                    "status" to status,
                    "adminNote" to note.trim().ifBlank {
                        if (refundApproved) "Refund credited to wallet." else "Match log verified fair play."
                    }.take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (refundApproved && targetUser != null && dispute.requestedRefundCents > 0L) {
                batch.update(
                    db.collection("users").document(dispute.userId),
                    mapOf(
                        "balanceCents" to (targetUser.balanceCents + dispute.requestedRefundCents).coerceAtMost(100000000L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    db.collection("wallet_transactions").document(),
                    mapOf(
                        "userId" to dispute.userId,
                        "type" to TransactionType.DISPUTE_REFUND.name,
                        "gateway" to PaymentGateway.SYSTEM.name,
                        "amountCents" to dispute.requestedRefundCents,
                        "status" to "COMPLETED",
                        "referenceId" to "dsp_${dispute.id.take(8)}",
                        "description" to "Dispute refund for ${dispute.gameType}",
                        "sandboxMode" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "disputes/${dispute.id}")
            Result.failure(e)
        }

    suspend fun updateFraudAlertStatus(alertId: String, status: String): Result<Unit> =
        try {
            db.collection("fraud_alerts").document(alertId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "fraud_alerts/$alertId")
            Result.failure(e)
        }

    suspend fun updateTransactionStatus(txId: String, status: String): Result<Unit> =
        try {
            db.collection("wallet_transactions").document(txId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "wallet_transactions/$txId")
            Result.failure(e)
        }
}
