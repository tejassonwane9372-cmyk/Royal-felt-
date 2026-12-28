package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.DisputeTicket
import com.example.data.FraudAlert
import com.example.data.KycSubmission
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.data.formatCurrency
import com.example.data.formatShortDate
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBackground
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.RubyContainer
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian

private enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    KYC("KYC Queue"),
    DISPUTES("Disputes"),
    FRAUD("Fraud Alerts"),
    PAYOUTS("Payouts")
}

@Composable
fun AdminPanelScreen(
    isAuthorized: Boolean,
    users: List<UserProfile>,
    kycList: List<KycSubmission>,
    disputes: List<DisputeTicket>,
    fraudAlerts: List<FraudAlert>,
    transactions: List<WalletTransaction>,
    onBack: () -> Unit,
    onReviewKyc: (String, Boolean, String) -> Unit,
    onUpdateAccountStatus: (String, AccountStatus) -> Unit,
    onResolveDispute: (DisputeTicket, Boolean, String) -> Unit,
    onUpdateFraudAlert: (String, String) -> Unit,
    onUpdateTransactionStatus: (String, String) -> Unit
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableStateOf(AdminTab.OVERVIEW) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FeltBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (!isAuthorized) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Admin Access Required", style = MaterialTheme.typography.headlineLarge, color = RoyalRuby)
                Text(
                    "Sign in with a verified administrator account to access platform moderation tools.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSage
                )
                OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) {
                    Text("Go Back", color = IvoryText)
                }
            }
            return@Box
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IvoryText)
                }
                Text("Admin Console", style = MaterialTheme.typography.headlineLarge, color = ChampagneGoldBright)
                StatusPill("OPS", ChampagneGoldBright, VoidObsidian)
            }

            // Tab chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminTab.entries.forEach { t ->
                    StakeChip(t.label, tab == t, { tab = t })
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    AdminTab.OVERVIEW -> {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile("USERS", users.size.toString(), ChampagneGoldBright, Modifier.weight(1f))
                                MetricTile("PENDING KYC", kycList.count { it.status == "PENDING" }.toString(), AmberWarn, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile("OPEN DISPUTES", disputes.count { it.status == "OPEN" }.toString(), RoyalRuby, Modifier.weight(1f))
                                MetricTile("FRAUD ALERTS", fraudAlerts.count { it.status == "OPEN" }.toString(), RoyalRuby, Modifier.weight(1f))
                            }
                        }
                        item {
                            FeltCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("System Integrity Snapshot", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                                    Text(
                                        "Total ledger transactions: ${transactions.size} • Flagged withdrawals: ${transactions.count { it.status == "FLAGGED" }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSage
                                    )
                                    Text(
                                        "Verified players: ${users.count { it.kycStatus == "VERIFIED" }} • Suspended: ${users.count { it.accountStatus == "SUSPENDED" }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TableEmerald
                                    )
                                }
                            }
                        }
                    }

                    AdminTab.USERS -> {
                        items(users, key = { it.userId }) { u ->
                            FeltCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(u.displayName, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                                            Text(u.email, style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                        }
                                        StatusPill(
                                            text = u.accountStatus,
                                            color = if (u.accountStatus == "ACTIVE") TableEmerald else RoyalRuby,
                                            containerColor = if (u.accountStatus == "ACTIVE") EmeraldContainer else RubyContainer
                                        )
                                    }
                                    Text(
                                        "Bal ${u.balanceCents.formatCurrency()} • Risk ${u.riskScore}/100 • ${u.matchesPlayed} matches",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChampagneGold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onUpdateAccountStatus(u.userId, AccountStatus.ACTIVE) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Activate", color = TableEmerald) }
                                        OutlinedButton(
                                            onClick = { onUpdateAccountStatus(u.userId, AccountStatus.SUSPENDED) },
                                            border = BorderStroke(1.dp, RoyalRuby),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Suspend", color = RoyalRuby) }
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.KYC -> {
                        if (kycList.isEmpty()) {
                            item { Text("No KYC submissions yet.", color = MutedSage) }
                        } else {
                            items(kycList, key = { it.userId }) { item ->
                                FeltCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(item.fullName, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                                            KycStatusBadge(item.status)
                                        }
                                        Text(
                                            "${item.documentType} • ****${item.documentLast4} • ${item.country} • DOB ${item.dateOfBirth}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MutedSage
                                        )
                                        Text(
                                            if (item.documentAttached) "Attachment: ${item.documentHint}" else "No image attached",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneGold
                                        )
                                        if (item.status == "PENDING") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onReviewKyc(item.userId, true, "Identity documents verified.") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = TableEmerald, contentColor = VoidObsidian),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Approve", fontWeight = FontWeight.Bold) }
                                                OutlinedButton(
                                                    onClick = { onReviewKyc(item.userId, false, "Document unclear. Please resubmit.") },
                                                    border = BorderStroke(1.dp, RoyalRuby),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Reject", color = RoyalRuby) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.DISPUTES -> {
                        if (disputes.isEmpty()) {
                            item { Text("No player disputes in queue.", color = MutedSage) }
                        } else {
                            items(disputes, key = { it.id }) { d ->
                                FeltCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${d.userName} • ${d.reason}", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                                            StatusPill(d.status, AmberWarn, AmberContainer)
                                        }
                                        Text(d.description, style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                                        Text(
                                            "Refund Req: ${d.requestedRefundCents.formatCurrency()} • ${d.createdAt.formatShortDate()}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneGold
                                        )
                                        if (d.status == "OPEN") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onResolveDispute(d, true, "Refund approved & credited.") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Refund", fontWeight = FontWeight.Bold) }
                                                OutlinedButton(
                                                    onClick = { onResolveDispute(d, false, "Match log confirmed valid play.") },
                                                    border = BorderStroke(1.dp, RoyalRuby),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Reject", color = RoyalRuby) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.FRAUD -> {
                        if (fraudAlerts.isEmpty()) {
                            item { Text("No anti-fraud alerts flagged.", color = MutedSage) }
                        } else {
                            items(fraudAlerts, key = { it.id }) { alert ->
                                FeltCard(
                                    accentBorder = if (alert.severity == "HIGH") RoyalRuby else AmberWarn,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${alert.category} • ${alert.userName}", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                                            StatusPill(alert.severity, RoyalRuby, RubyContainer)
                                        }
                                        Text(alert.summary, style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                                        if (alert.status == "OPEN") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onUpdateFraudAlert(alert.id, "REVIEWED") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = TableEmerald, contentColor = VoidObsidian),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Mark Reviewed", fontWeight = FontWeight.Bold) }
                                                OutlinedButton(
                                                    onClick = { onUpdateFraudAlert(alert.id, "DISMISSED") },
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Dismiss", color = MutedSage) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.PAYOUTS -> {
                        val payouts = transactions.filter { it.type == "WITHDRAWAL" }
                        if (payouts.isEmpty()) {
                            item { Text("No withdrawal requests yet.", color = MutedSage) }
                        } else {
                            items(payouts, key = { it.id }) { tx ->
                                FeltCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tx.amountCents.formatCurrency(), fontFamily = JetBrainsMonoFamily, color = ChampagneGoldBright, fontWeight = FontWeight.Bold)
                                            StatusPill(tx.status, AmberWarn, AmberContainer)
                                        }
                                        Text(tx.description, style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                                        if (tx.status == "PENDING" || tx.status == "FLAGGED") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onUpdateTransactionStatus(tx.id, "COMPLETED") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = TableEmerald, contentColor = VoidObsidian),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Approve", fontWeight = FontWeight.Bold) }
                                                OutlinedButton(
                                                    onClick = { onUpdateTransactionStatus(tx.id, "REJECTED") },
                                                    border = BorderStroke(1.dp, RoyalRuby),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) { Text("Reject", color = RoyalRuby) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
