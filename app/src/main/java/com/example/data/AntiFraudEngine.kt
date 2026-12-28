package com.example.data

data class FraudSignal(
    val category: String,
    val severity: String,
    val scoreDelta: Long,
    val summary: String
)

/**
 * Deterministic client-side risk scoring helper that flags anomalous wallet
 * or wager behavior for admin review in Firestore `fraud_alerts`.
 */
object AntiFraudEngine {

    fun evaluateWithdrawal(
        profile: UserProfile,
        withdrawalCents: Long,
        recentWithdrawalCountLastHour: Int
    ): FraudSignal? {
        if (profile.kycStatus != KycStatus.VERIFIED.name && withdrawalCents >= 100000L) {
            return FraudSignal(
                category = "KYC_MISMATCH",
                severity = "HIGH",
                scoreDelta = 25L,
                summary = "Withdrawal of ${withdrawalCents.formatCurrency()} attempted before KYC verification."
            )
        }
        if (recentWithdrawalCountLastHour >= 3) {
            return FraudSignal(
                category = "VELOCITY",
                severity = "HIGH",
                scoreDelta = 20L,
                summary = "Rapid withdrawal velocity detected ($recentWithdrawalCountLastHour requests in 1h)."
            )
        }
        if (profile.matchesPlayed == 0L && withdrawalCents >= 50000L) {
            return FraudSignal(
                category = "WITHDRAWAL_SPIKE",
                severity = "MEDIUM",
                scoreDelta = 15L,
                summary = "Large withdrawal (${withdrawalCents.formatCurrency()}) with zero completed matches."
            )
        }
        return null
    }

    fun evaluateStake(
        profile: UserProfile,
        stakeCents: Long
    ): FraudSignal? {
        if (profile.balanceCents > 0L && stakeCents * 100L >= profile.balanceCents * 85L && stakeCents >= 50000L) {
            return FraudSignal(
                category = "HIGH_STAKE",
                severity = "MEDIUM",
                scoreDelta = 12L,
                summary = "Single stake (${stakeCents.formatCurrency()}) exceeds 85% of available wallet balance."
            )
        }
        if (profile.winStreak >= 8L) {
            return FraudSignal(
                category = "VELOCITY",
                severity = "MEDIUM",
                scoreDelta = 15L,
                summary = "Extended win streak (${profile.winStreak} consecutive wins) queued for fair-play check."
            )
        }
        return null
    }
}
