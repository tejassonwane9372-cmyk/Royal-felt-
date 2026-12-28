package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class RoyalFeltRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val root = extractFirestoreRootError(error) ?: throw error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, op, path)
        }
        throw error
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { handleStreamError(it, OperationType.GET, "users/$uid", uid) }

    fun observeTransactions(uid: String): Flow<List<WalletTransaction>> =
        db.collection("wallet_transactions")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { handleStreamError(it, OperationType.LIST, "wallet_transactions", uid) }

    fun observeMatches(uid: String): Flow<List<MatchRecord>> =
        db.collection("matches")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { handleStreamError(it, OperationType.LIST, "matches", uid) }

    fun observeReferrals(uid: String): Flow<List<ReferralEntry>> =
        db.collection("users").document(uid).collection("referrals")
            .snapshots()
            .map { snap ->
                snap.toObjects(ReferralEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { handleStreamError(it, OperationType.LIST, "users/$uid/referrals", uid) }

    fun observeKyc(uid: String): Flow<KycSubmission?> =
        db.collection("kyc_submissions").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(KycSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { handleStreamError(it, OperationType.GET, "kyc_submissions/$uid", uid) }

    fun observeDisputes(uid: String): Flow<List<DisputeTicket>> =
        db.collection("disputes")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DisputeTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { handleStreamError(it, OperationType.LIST, "disputes", uid) }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard")
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<LeaderboardEntry> { it.totalEarnedCents }
                            .thenByDescending { it.matchesWon }
                    )
                    .take(25)
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "leaderboard")
                throw error
            }

    suspend fun syncLeaderboardEntry(profile: UserProfile): Result<Unit> {
        var path = "leaderboard"
        return try {
            val uid = requireUid()
            val ref = db.collection("leaderboard").document(uid)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Royal Player" }.take(60),
                    "matchesWon" to profile.matchesWon.coerceAtLeast(0L),
                    "matchesPlayed" to profile.matchesPlayed.coerceAtLeast(0L),
                    "winStreak" to profile.winStreak.coerceAtLeast(0L),
                    "totalEarnedCents" to profile.totalEarnedCents.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
            val uid = user.uid
            path = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val phone = user.phoneNumber?.takeIf { it.isNotBlank() }?.take(20)
                val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                    ?: phone?.let { "Player ${it.takeLast(4)}" }
                    ?: "Royal Player").take(60)
                val email = (user.email?.takeIf { it.isNotBlank() }
                    ?: if (phone != null) "${uid}@phone.royalfelt.local" else "$uid@royalfelt.local").take(120)
                val referralCode = generateReferralCode(uid)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "phoneNumber" to phone,
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "referralCode" to referralCode,
                    "balanceCents" to 10000L,
                    "bonusBalanceCents" to 1000L,
                    "totalEarnedCents" to 0L,
                    "totalWageredCents" to 0L,
                    "matchesPlayed" to 0L,
                    "matchesWon" to 0L,
                    "winStreak" to 0L,
                    "kycStatus" to KycStatus.NOT_SUBMITTED.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "riskScore" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(payload).await()

                val codeRef = db.collection("referral_codes").document(referralCode)
                if (!codeRef.get().await().exists()) {
                    codeRef.set(
                        mapOf(
                            "ownerUserId" to uid,
                            "ownerName" to displayName,
                            "code" to referralCode,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            val latest = userRef.get().await().toObject(UserProfile::class.java)
            if (latest != null) {
                runCatching { syncLeaderboardEntry(latest) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(displayName: String, phoneNumber: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUid()
            val cleanName = displayName.trim()
            val cleanPhone = phoneNumber.trim().filter { it.isDigit() || it == '+' }
            require(cleanName.length in 2..60) { "Display name must be 2 to 60 characters." }
            require(cleanPhone.isEmpty() || cleanPhone.length in 8..20) { "Enter a valid mobile number (e.g. +919876543210)." }
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "phoneNumber" to cleanPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun depositSandbox(
        profile: UserProfile,
        amountCents: Long,
        gateway: PaymentGateway,
        channelLabel: String = gateway.label
    ): Result<String> {
        var path = "wallet_transactions"
        return try {
            val uid = requireUid()
            require(amountCents in 1000L..5000000L) { "Deposit must be between ₹10 and ₹50,000." }
            require(profile.accountStatus != AccountStatus.SUSPENDED.name) { "Account is suspended." }
            val refId = "${gateway.name.lowercase(Locale.US)}_sbx_${UUID.randomUUID().toString().take(8)}"
            val txRef = db.collection("wallet_transactions").document()
            path = txRef.path

            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.DEPOSIT.name,
                    "gateway" to gateway.name,
                    "amountCents" to amountCents,
                    "status" to "COMPLETED",
                    "referenceId" to refId,
                    "description" to "Sandbox deposit via ${channelLabel.take(30)}".take(160),
                    "sandboxMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "balanceCents" to (profile.balanceCents + amountCents).coerceAtMost(100000000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(refId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Records a UPI app response strictly as PENDING for server-side webhook verification.
     * NEVER credits wallet balance from a client-side UPI intent callback.
     */
    suspend fun recordPendingUpiDeposit(
        profile: UserProfile,
        amountCents: Long,
        channelLabel: String,
        referenceId: String,
        upiStatus: String
    ): Result<String> {
        var path = "wallet_transactions"
        return try {
            val uid = requireUid()
            require(amountCents in 1000L..5000000L) { "Deposit must be between ₹10 and ₹50,000." }
            require(profile.accountStatus != AccountStatus.SUSPENDED.name) { "Account is suspended." }
            val cleanRef = referenceId.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(80)
                .ifEmpty { "upi_${UUID.randomUUID().toString().take(8)}" }
            val txRef = db.collection("wallet_transactions").document()
            path = txRef.path

            txRef.set(
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.DEPOSIT.name,
                    "gateway" to PaymentGateway.UPI.name,
                    "amountCents" to amountCents,
                    "status" to "PENDING",
                    "referenceId" to cleanRef,
                    "description" to "UPI ${upiStatus.uppercase(Locale.US)} via ${channelLabel.take(24)} • Awaiting server verify".take(160),
                    "sandboxMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(cleanRef)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun withdrawSandbox(
        profile: UserProfile,
        amountCents: Long,
        gateway: PaymentGateway,
        destinationHandle: String,
        recentWithdrawalsInHour: Int,
        channelLabel: String = gateway.label
    ): Result<String> {
        var path = "wallet_transactions"
        return try {
            val uid = requireUid()
            require(amountCents in 30000L..5000000L) { "Minimum withdrawal is ₹300 (max ₹50,000)." }
            require(amountCents <= profile.balanceCents) { "Insufficient available balance." }
            val cleanHandle = destinationHandle.trim()
            if (gateway == PaymentGateway.UPI) {
                require(Regex("^[a-zA-Z0-9.\\-_]{2,}@[a-zA-Z]{2,}$").matches(cleanHandle)) {
                    "Enter a valid UPI ID (e.g. name@ybl or name@okicici)."
                }
            } else {
                require(cleanHandle.length >= 4) { "Enter a valid payout email or destination handle." }
            }
            require(profile.accountStatus != AccountStatus.SUSPENDED.name) { "Account is suspended." }

            val signal = AntiFraudEngine.evaluateWithdrawal(profile, amountCents, recentWithdrawalsInHour)
            val status = if (signal != null) "FLAGGED" else "PENDING"
            val newRisk = if (signal != null) (profile.riskScore + signal.scoreDelta).coerceAtMost(100L) else profile.riskScore
            val newAccountStatus = if (newRisk >= 60L) AccountStatus.FLAGGED.name else profile.accountStatus
            val refId = "${gateway.name.lowercase(Locale.US)}_wd_${UUID.randomUUID().toString().take(8)}"

            val txRef = db.collection("wallet_transactions").document()
            path = txRef.path
            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.WITHDRAWAL.name,
                    "gateway" to gateway.name,
                    "amountCents" to amountCents,
                    "status" to status,
                    "referenceId" to refId,
                    "description" to "Sandbox payout to ${cleanHandle.take(40)} via ${channelLabel.take(30)}".take(160),
                    "sandboxMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "balanceCents" to (profile.balanceCents - amountCents).coerceAtLeast(0L),
                    "riskScore" to newRisk,
                    "accountStatus" to newAccountStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (signal != null) {
                val alertRef = db.collection("fraud_alerts").document()
                batch.set(
                    alertRef,
                    mapOf(
                        "userId" to uid,
                        "userName" to profile.displayName.take(60),
                        "category" to signal.category,
                        "severity" to signal.severity,
                        "scoreDelta" to signal.scoreDelta,
                        "summary" to signal.summary.take(240),
                        "status" to "OPEN",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(if (signal != null) "Flagged for security review ($refId)" else "Payout queued ($refId)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        profile: UserProfile,
        gameType: GameType,
        entryFeeCents: Long,
        payoutCents: Long,
        result: String,
        opponentSummary: String,
        scoreDetail: String,
        durationSeconds: Long,
        roomId: String? = null
    ): Result<Unit> {
        var path = "matches"
        return try {
            val uid = requireUid()
            require(profile.accountStatus != AccountStatus.SUSPENDED.name) { "Account suspended." }
            val netCents = payoutCents - entryFeeCents
            val newBalance = (profile.balanceCents + netCents).coerceIn(0L, 100000000L)
            val won = result == "WIN"
            val newStreak = if (won) profile.winStreak + 1L else 0L
            val stakeSignal = AntiFraudEngine.evaluateStake(profile.copy(winStreak = newStreak), entryFeeCents)
            val newRisk = if (stakeSignal != null) (profile.riskScore + stakeSignal.scoreDelta).coerceAtMost(100L) else profile.riskScore

            val matchRef = db.collection("matches").document()
            path = matchRef.path
            val batch = db.batch()
            val matchPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "roomId" to roomId?.takeIf { it.isNotBlank() },
                "gameType" to gameType.name,
                "entryFeeCents" to entryFeeCents.coerceAtLeast(0L),
                "payoutCents" to payoutCents.coerceAtLeast(0L),
                "netCents" to netCents,
                "result" to result,
                "opponentSummary" to opponentSummary.take(80),
                "scoreDetail" to scoreDetail.take(120),
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(matchRef, matchPayload)

            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "balanceCents" to newBalance,
                    "totalEarnedCents" to (profile.totalEarnedCents + if (payoutCents > 0L) payoutCents else 0L),
                    "totalWageredCents" to (profile.totalWageredCents + entryFeeCents),
                    "matchesPlayed" to (profile.matchesPlayed + 1L),
                    "matchesWon" to (profile.matchesWon + if (won) 1L else 0L),
                    "winStreak" to newStreak,
                    "riskScore" to newRisk,
                    "accountStatus" to if (newRisk >= 60L) AccountStatus.FLAGGED.name else profile.accountStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            if (entryFeeCents > 0L) {
                val txRef = db.collection("wallet_transactions").document()
                val txType = if (won) TransactionType.MATCH_WIN else TransactionType.MATCH_BUYIN
                val txAmount = if (won) payoutCents.coerceAtLeast(entryFeeCents) else entryFeeCents
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to txType.name,
                        "gateway" to PaymentGateway.WALLET.name,
                        "amountCents" to txAmount,
                        "status" to "COMPLETED",
                        "referenceId" to "gm_${matchRef.id.take(10)}",
                        "description" to "${gameType.displayName} ${if (won) "win payout" else "table buy-in"}",
                        "sandboxMode" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (stakeSignal != null) {
                val alertRef = db.collection("fraud_alerts").document()
                batch.set(
                    alertRef,
                    mapOf(
                        "userId" to uid,
                        "userName" to profile.displayName.take(60),
                        "category" to stakeSignal.category,
                        "severity" to stakeSignal.severity,
                        "scoreDelta" to stakeSignal.scoreDelta,
                        "summary" to stakeSignal.summary.take(240),
                        "status" to "OPEN",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            val updatedProfile = profile.copy(
                totalEarnedCents = profile.totalEarnedCents + if (payoutCents > 0L) payoutCents else 0L,
                matchesPlayed = profile.matchesPlayed + 1L,
                matchesWon = profile.matchesWon + if (won) 1L else 0L,
                winStreak = newStreak
            )
            runCatching { syncLeaderboardEntry(updatedProfile) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitKyc(
        fullName: String,
        documentType: String,
        documentLast4: String,
        country: String,
        dateOfBirth: String,
        documentHint: String,
        existingSubmission: KycSubmission?
    ): Result<Unit> {
        var path = "kyc_submissions"
        return try {
            val uid = requireUid()
            val cleanName = fullName.trim()
            val cleanLast4 = documentLast4.trim().filter { it.isLetterOrDigit() }.takeLast(4)
            require(cleanName.length in 2..80) { "Enter your full legal name." }
            require(cleanLast4.length == 4) { "Enter the last 4 characters of your ID document." }
            require(country.trim().length >= 2) { "Enter your country." }
            require(dateOfBirth.trim().length >= 8) { "Enter your date of birth (YYYY-MM-DD)." }

            val kycRef = db.collection("kyc_submissions").document(uid)
            path = kycRef.path
            val batch = db.batch()
            if (existingSubmission == null) {
                batch.set(
                    kycRef,
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "documentType" to documentType,
                        "documentLast4" to cleanLast4.uppercase(Locale.US),
                        "country" to country.trim().take(60),
                        "dateOfBirth" to dateOfBirth.trim().take(20),
                        "documentAttached" to documentHint.isNotBlank(),
                        "documentHint" to documentHint.take(120),
                        "status" to KycStatus.PENDING.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.update(
                    kycRef,
                    mapOf(
                        "fullName" to cleanName,
                        "documentType" to documentType,
                        "documentLast4" to cleanLast4.uppercase(Locale.US),
                        "country" to country.trim().take(60),
                        "dateOfBirth" to dateOfBirth.trim().take(20),
                        "documentAttached" to documentHint.isNotBlank(),
                        "documentHint" to documentHint.take(120),
                        "status" to KycStatus.PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "kycStatus" to KycStatus.PENDING.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun applyReferralCode(profile: UserProfile, rawCode: String): Result<String> {
        var path = "referral_codes"
        return try {
            val uid = requireUid()
            val code = rawCode.trim().uppercase(Locale.US).filter { it.isLetterOrDigit() }
            require(code.length in 4..16) { "Enter a valid invite code." }
            require(profile.referredBy.isNullOrBlank()) { "A referral code has already been applied." }
            require(code != profile.referralCode) { "You cannot apply your own referral code." }

            path = "referral_codes/$code"
            val codeSnap = db.collection("referral_codes").document(code).get().await()
            if (!codeSnap.exists()) return Result.failure(IllegalArgumentException("Referral code not found."))
            val ownerUid = codeSnap.getString("ownerUserId")
                ?: return Result.failure(IllegalArgumentException("Invalid referral record."))
            val ownerName = codeSnap.getString("ownerName") ?: "Player"
            if (ownerUid == uid) return Result.failure(IllegalArgumentException("You cannot refer yourself."))

            val bonusCents = 1500L // ₹15 sandbox bonus
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "referredBy" to code,
                    "balanceCents" to (profile.balanceCents + bonusCents),
                    "bonusBalanceCents" to (profile.bonusBalanceCents + bonusCents),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("users").document(ownerUid).collection("referrals").document(uid),
                mapOf(
                    "referredUid" to uid,
                    "displayName" to profile.displayName.take(60),
                    "bonusCents" to bonusCents,
                    "status" to "CREDITED",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("wallet_transactions").document(),
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.REFERRAL_BONUS.name,
                    "gateway" to PaymentGateway.SYSTEM.name,
                    "amountCents" to bonusCents,
                    "status" to "COMPLETED",
                    "referenceId" to "ref_$code",
                    "description" to "Referral bonus from $ownerName",
                    "sandboxMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success("+₹15.00 referral bonus credited!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyBonus(profile: UserProfile): Result<String> {
        var path = "wallet_transactions"
        return try {
            val uid = requireUid()
            require(profile.accountStatus != AccountStatus.SUSPENDED.name) { "Account is suspended." }
            val startOfDaySec = (System.currentTimeMillis() / 86_400_000L) * 86_400L
            val existing = db.collection("wallet_transactions")
                .whereEqualTo("userId", uid)
                .get()
                .await()
                .toObjects(WalletTransaction::class.java)
            val alreadyClaimed = existing.any {
                it.type == TransactionType.DAILY_BONUS.name && (it.createdAt?.seconds ?: 0L) >= startOfDaySec
            }
            if (alreadyClaimed) {
                return Result.failure(IllegalStateException("Today's bonus is already claimed. Come back tomorrow!"))
            }

            val bonusCents = 1000L // ₹10.00 daily check-in reward
            val txRef = db.collection("wallet_transactions").document()
            path = txRef.path
            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.DAILY_BONUS.name,
                    "gateway" to PaymentGateway.SYSTEM.name,
                    "amountCents" to bonusCents,
                    "status" to "COMPLETED",
                    "referenceId" to "day_${System.currentTimeMillis() / 86_400_000L}",
                    "description" to "Daily loyalty check-in bonus",
                    "sandboxMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "balanceCents" to (profile.balanceCents + bonusCents).coerceAtMost(100000000L),
                    "bonusBalanceCents" to (profile.bonusBalanceCents + bonusCents).coerceAtMost(10000000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success("+₹10.00 daily bonus added!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDispute(
        profile: UserProfile,
        match: MatchRecord,
        reason: String,
        description: String
    ): Result<Unit> {
        var path = "disputes"
        return try {
            val uid = requireUid()
            require(reason.trim().length in 3..80) { "Select or enter a dispute reason." }
            require(description.trim().length in 10..600) { "Describe the issue in at least 10 characters." }

            val docRef = db.collection("disputes").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "userName" to profile.displayName.take(60),
                    "matchId" to (match.id.ifBlank { "manual_${System.currentTimeMillis()}" }),
                    "gameType" to match.gameType,
                    "reason" to reason.trim().take(80),
                    "description" to description.trim().take(600),
                    "requestedRefundCents" to match.entryFeeCents.coerceIn(0L, 5000000L),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes the signed-in player's personal data (profile, leaderboard entry, KYC)
     * and attempts to delete their Firebase Authentication account.
     */
    suspend fun deleteAccountAndData(): Result<Unit> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not signed in.")
            val uid = user.uid
            path = "users/$uid"

            val batch = db.batch()
            batch.delete(db.collection("users").document(uid))
            batch.delete(db.collection("kyc_submissions").document(uid))
            batch.delete(db.collection("leaderboard").document(uid))
            batch.commit().await()

            user.delete().await()
            Result.success(Unit)
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("For security, please sign out, sign back in, and tap Delete Account again.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
