package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

const val BOOTSTRAPPED_ADMIN_EMAIL = "tejassonwane9372@gmail.com"

enum class GameType(val displayName: String, val subtitle: String, val minStakeCents: Long) {
    RUMMY("Rummy", "13-card points & sequence skill", 500L),
    TEEN_PATTI("Teen Patti", "3-card bluff, blind & showdown", 200L),
    PAPPU("Pappu", "6-symbol brass dice board", 100L),
    ANDAR_BAHAR("Andar Bahar", "Fast joker match showdown", 100L);

    companion object {
        fun fromRaw(raw: String?): GameType =
            entries.firstOrNull { it.name == raw } ?: RUMMY
    }
}

enum class KycStatus(val label: String) {
    NOT_SUBMITTED("Unverified"),
    PENDING("Under Review"),
    VERIFIED("Verified"),
    REJECTED("Action Needed");

    companion object {
        fun fromRaw(raw: String?): KycStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_SUBMITTED
    }
}

enum class AccountStatus(val label: String) {
    ACTIVE("Active"),
    FLAGGED("Flagged"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class PaymentGateway(val label: String) {
    STRIPE("Stripe"),
    PAYPAL("PayPal"),
    UPI("UPI"),
    WALLET("Wallet"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): PaymentGateway =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class TransactionType(val label: String) {
    DEPOSIT("Deposit"),
    WITHDRAWAL("Withdrawal"),
    MATCH_WIN("Match Win"),
    MATCH_BUYIN("Table Buy-in"),
    REFERRAL_BONUS("Referral Bonus"),
    DAILY_BONUS("Daily Bonus"),
    DISPUTE_REFUND("Dispute Refund");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: MATCH_WIN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String? = null,
    val photoUrl: String? = null,
    val referralCode: String = "",
    val referredBy: String? = null,
    val balanceCents: Long = 10000L,
    val bonusBalanceCents: Long = 1000L,
    val totalEarnedCents: Long = 0L,
    val totalWageredCents: Long = 0L,
    val matchesPlayed: Long = 0L,
    val matchesWon: Long = 0L,
    val winStreak: Long = 0L,
    val kycStatus: String = KycStatus.NOT_SUBMITTED.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val riskScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val winRatePercent: Int
        get() = if (matchesPlayed <= 0L) 0 else ((matchesWon * 100L) / matchesPlayed).toInt()
}

@Keep
@IgnoreExtraProperties
data class ReferralEntry(
    @DocumentId val id: String = "",
    val referredUid: String = "",
    val displayName: String = "",
    val bonusCents: Long = 0L,
    val status: String = "CREDITED",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.DEPOSIT.name,
    val gateway: String = PaymentGateway.STRIPE.name,
    val amountCents: Long = 0L,
    val status: String = "COMPLETED",
    val referenceId: String = "",
    val description: String = "",
    val sandboxMode: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KycSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val documentType: String = "PASSPORT",
    val documentLast4: String = "",
    val country: String = "",
    val dateOfBirth: String = "",
    val documentAttached: Boolean = false,
    val documentHint: String = "",
    val status: String = KycStatus.PENDING.name,
    val reviewerNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val gameType: String = GameType.TEEN_PATTI.name,
    val title: String = "",
    val stakeCents: Long = 500L,
    val maxPlayers: Long = 4L,
    val playerIds: List<String> = emptyList(),
    val playerNames: List<String> = emptyList(),
    val potCents: Long = 0L,
    val roundNumber: Long = 1L,
    val status: String = "WAITING",
    val winnerId: String? = null,
    val winnerName: String? = null,
    val isPrivate: Boolean = false,
    val inviteCode: String? = null,
    val lastActionText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val matchesWon: Long = 0L,
    val matchesPlayed: Long = 0L,
    val winStreak: Long = 0L,
    val totalEarnedCents: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val winRatePercent: Int
        get() = if (matchesPlayed <= 0L) 0 else ((matchesWon * 100L) / matchesPlayed).toInt()
}

@Keep
@IgnoreExtraProperties
data class RoomEvent(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val actionType: String = "MOVE",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String? = null,
    val gameType: String = GameType.RUMMY.name,
    val entryFeeCents: Long = 0L,
    val payoutCents: Long = 0L,
    val netCents: Long = 0L,
    val result: String = "WIN",
    val opponentSummary: String = "",
    val scoreDetail: String = "",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DisputeTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val matchId: String = "",
    val gameType: String = GameType.RUMMY.name,
    val reason: String = "",
    val description: String = "",
    val requestedRefundCents: Long = 0L,
    val status: String = "OPEN",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FraudAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val category: String = "HIGH_STAKE",
    val severity: String = "LOW",
    val scoreDelta: Long = 10L,
    val summary: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun Long.formatCurrency(): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.Builder().setLanguage("en").setRegion("IN").build())
    return formatter.format(this / 100.0)
}

fun Timestamp?.formatShortDate(): String {
    val ts = this ?: return "Just now"
    val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.US)
    return sdf.format(ts.toDate())
}

fun generateReferralCode(uid: String): String {
    val clean = uid.uppercase(Locale.US).filter { it.isLetterOrDigit() }
    val suffix = clean.take(4).padEnd(4, 'R')
    val hash = (uid.hashCode() and 0xFFFF).toString(16).uppercase(Locale.US).padStart(4, '0')
    return (suffix + hash).take(8)
}

fun generateRoomInviteCode(seed: Long = System.nanoTime()): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    var x = seed xor (seed ushr 16)
    if (x < 0) x = -x
    return buildString(6) {
        repeat(6) {
            append(alphabet[(x % alphabet.length).toInt()])
            x = (x * 1103515245L + 12345L) and 0x7FFFFFFFL
        }
    }
}

fun Long.formatPoints(): String {
    val pts = this / 100L
    val nf = NumberFormat.getIntegerInstance(Locale.Builder().setLanguage("en").setRegion("IN").build())
    return "${nf.format(pts)} pts"
}

