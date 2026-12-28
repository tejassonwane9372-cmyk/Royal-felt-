package com.example.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PaymentGateway
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UpiApp
import com.example.data.UpiPaymentHelper
import com.example.data.UpiPaymentOutcome
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.data.formatCurrency
import com.example.data.formatShortDate
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBorder
import com.example.ui.theme.FeltSurface
import com.example.ui.theme.FeltSurfaceElevated
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.PayPalBlue
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.RubyContainer
import com.example.ui.theme.StripeIndigo
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian
import java.util.UUID

private const val MIN_DEPOSIT_PAISE = 1000L       // ₹10.00
private const val MIN_WITHDRAWAL_PAISE = 30000L   // ₹300.00
private const val MAX_TX_PAISE = 5000000L         // ₹50,000.00

@Composable
fun WalletScreen(
    profile: UserProfile?,
    transactionsState: UiState<List<WalletTransaction>>,
    isBusy: Boolean,
    onDeposit: (Long, PaymentGateway, String) -> Unit,
    onWithdraw: (Long, PaymentGateway, String, String) -> Unit,
    onPendingUpiDeposit: (Long, String, String, String) -> Unit = { _, _, _, _ -> },
    onNotice: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showDepositDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var selectedGateway by remember { mutableStateOf(PaymentGateway.UPI) }
    var selectedUpiApp by remember { mutableStateOf(UpiApp.GPAY) }
    var ledgerFilter by remember { mutableStateOf("ALL") }
    var lastWithdrawApp by remember { mutableStateOf<UpiApp?>(null) }

    // Track in-flight UPI intent parameters across Activity result
    var pendingAmountPaise by remember { mutableLongStateOf(0L) }
    var pendingChannelLabel by remember { mutableStateOf("") }
    var pendingClientRef by remember { mutableStateOf("") }

    val merchantConfigured = remember { UpiPaymentHelper.isMerchantConfigured() }
    val installedUpiIds = remember { UpiPaymentHelper.getInstalledUpiAppIds(context) }

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val outcome = UpiPaymentHelper.parseUpiResult(result.resultCode, result.data)
        val amt = pendingAmountPaise
        val channel = pendingChannelLabel.ifBlank { selectedUpiApp.label }
        val fallbackRef = pendingClientRef.ifBlank { "upi_${UUID.randomUUID().toString().take(8)}" }

        when (outcome) {
            is UpiPaymentOutcome.Success -> {
                if (amt >= MIN_DEPOSIT_PAISE) {
                    onPendingUpiDeposit(amt, channel, outcome.txnId.ifBlank { fallbackRef }, outcome.rawStatus)
                } else {
                    onNotice("UPI app returned success (Ref ${outcome.txnId.ifBlank { fallbackRef }}). Awaiting server verification.")
                }
            }
            is UpiPaymentOutcome.Submitted -> {
                if (amt >= MIN_DEPOSIT_PAISE) {
                    onPendingUpiDeposit(amt, channel, outcome.txnId.ifBlank { fallbackRef }, outcome.rawStatus)
                } else {
                    onNotice("UPI payment submitted — awaiting bank confirmation.")
                }
            }
            is UpiPaymentOutcome.Failed -> onNotice("${outcome.message} No ₹ balance was added.")
            is UpiPaymentOutcome.Cancelled -> onNotice("${outcome.message} No ₹ balance was added.")
        }
        pendingAmountPaise = 0L
    }

    fun launchSelectedUpiDeposit(amountPaise: Long, app: UpiApp) {
        if (!merchantConfigured) {
            onNotice("Set UPI_MERCHANT_VPA in AI Studio Secrets first. Use Sandbox Demo for testing.")
            return
        }
        val txnRef = "RF${System.currentTimeMillis().toString().takeLast(10)}"
        val intent = UpiPaymentHelper.buildUpiPayIntent(
            context = context,
            app = app,
            amountPaise = amountPaise,
            txnRef = txnRef,
            note = "Royal Felt deposit"
        )
        if (intent == null) {
            onNotice("${app.shortName} or another UPI app is not installed on this device.")
            return
        }
        pendingAmountPaise = amountPaise
        pendingChannelLabel = app.label
        pendingClientRef = txnRef
        try {
            upiLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onNotice("Could not launch ${app.shortName}. Install a UPI app on your phone.")
        }
    }

    fun openUpiAppToCheckPayout(app: UpiApp) {
        val intent = UpiPaymentHelper.buildOpenUpiAppIntent(context, app)
        if (intent == null) {
            onNotice("${app.shortName} is not installed on this device.")
            return
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onNotice("Unable to open ${app.shortName}.")
        }
    }

    val allTxs = (transactionsState as? UiState.Success)?.data.orEmpty()
    val txs = remember(allTxs, ledgerFilter) {
        when (ledgerFilter) {
            "DEPOSITS" -> allTxs.filter { it.type in listOf("DEPOSIT", "REFERRAL_BONUS", "DAILY_BONUS", "DISPUTE_REFUND") }
            "PAYOUTS" -> allTxs.filter { it.type == "WITHDRAWAL" }
            "GAMES" -> allTxs.filter { it.type in listOf("MATCH_WIN", "MATCH_BUYIN") }
            else -> allTxs
        }
    }

    val totalDepositedPaise = remember(allTxs) {
        allTxs.filter { it.type == TransactionType.DEPOSIT.name && it.status == "COMPLETED" }
            .sumOf { it.amountCents }
    }
    val totalWithdrawnPaise = remember(allTxs) {
        allTxs.filter { it.type == TransactionType.WITHDRAWAL.name && it.status != "REJECTED" }
            .sumOf { it.amountCents }
    }
    val pendingCount = remember(allTxs) { allTxs.count { it.status == "PENDING" } }
    val balancePaise = profile?.balanceCents ?: 0L
    val withdrawEligible = balancePaise >= MIN_WITHDRAWAL_PAISE

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Secure Wallet", style = MaterialTheme.typography.headlineLarge, color = IvoryText)
                    Text("INR (₹) • Direct UPI App Launch", style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                }
                StatusPill(
                    text = if (merchantConfigured) "UPI READY" else "SANDBOX",
                    color = if (merchantConfigured) TableEmerald else AmberWarn,
                    containerColor = if (merchantConfigured) EmeraldContainer else AmberContainer
                )
            }
        }

        // Balance Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(FeltSurfaceElevated, FeltSurface, VoidObsidian)
                            )
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Lock, contentDescription = "Protected wallet", tint = TableEmerald, modifier = Modifier.size(14.dp))
                            Text("TOTAL BALANCE (INR)", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        }
                        KycStatusBadge(profile?.kycStatus ?: "NOT_SUBMITTED")
                    }

                    Text(
                        text = balancePaise.formatCurrency(),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        color = ChampagneGoldBright
                    )

                    // Limits strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = "Min Deposit: ₹10",
                            color = TableEmerald,
                            containerColor = EmeraldContainer
                        )
                        StatusPill(
                            text = "Min Withdraw: ₹300",
                            color = if (withdrawEligible) ChampagneGoldBright else AmberWarn,
                            containerColor = if (withdrawEligible) FeltSurfaceElevated else AmberContainer
                        )
                        if (pendingCount > 0) {
                            StatusPill(
                                text = "$pendingCount Pending",
                                color = AmberWarn,
                                containerColor = AmberContainer
                            )
                        }
                    }

                    // Balance Breakdown Metrics
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BalanceStat(
                            label = "Bonus Credits",
                            value = (profile?.bonusBalanceCents ?: 0L).formatCurrency(),
                            color = TableEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        BalanceStat(
                            label = "Total Won",
                            value = (profile?.totalEarnedCents ?: 0L).formatCurrency(),
                            color = ChampagneGoldBright,
                            modifier = Modifier.weight(1f)
                        )
                        BalanceStat(
                            label = "Risk Score",
                            value = "${profile?.riskScore ?: 0L}/100",
                            color = when {
                                (profile?.riskScore ?: 0L) >= 50L -> RoyalRuby
                                (profile?.riskScore ?: 0L) >= 20L -> AmberWarn
                                else -> TableEmerald
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BalanceStat(
                            label = "Total Deposited",
                            value = totalDepositedPaise.formatCurrency(),
                            color = IvoryText,
                            modifier = Modifier.weight(1f)
                        )
                        BalanceStat(
                            label = "Total Withdrawn",
                            value = totalWithdrawnPaise.formatCurrency(),
                            color = IvoryText,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showDepositDialog = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("wallet_deposit_button")
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Cash", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showWithdrawDialog = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (withdrawEligible) ChampagneGold else FeltBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("wallet_withdraw_button")
                        ) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = null,
                                tint = if (withdrawEligible) ChampagneGoldBright else MutedSage,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Withdraw",
                                color = if (withdrawEligible) IvoryText else MutedSage,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!withdrawEligible) {
                        val needed = (MIN_WITHDRAWAL_PAISE - balancePaise).coerceAtLeast(0L)
                        Text(
                            text = "Add or win ${needed.formatCurrency()} more to unlock ₹300 minimum withdrawal.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarn
                        )
                    }
                }
            }
        }

        // Quick shortcut to open the UPI app after submitting a withdrawal
        if (lastWithdrawApp != null) {
            val wApp = lastWithdrawApp!!
            val installed = installedUpiIds.contains(wApp.id)
            item {
                FeltCard(accentBorder = TableEmerald.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Payout queued via ${wApp.shortName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TableEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Check incoming credit inside ${wApp.shortName} once backend payout settles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage
                            )
                        }
                        if (installed && wApp.packageName != null) {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { openUpiAppToCheckPayout(wApp) },
                                border = BorderStroke(1.dp, TableEmerald),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Open ${wApp.shortName}", color = TableEmerald, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // All UPI Apps Strip with real installed status
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select UPI App", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UpiApp.entries.forEach { app ->
                        val isInstalled = installedUpiIds.contains(app.id)
                        val selected = selectedGateway == PaymentGateway.UPI && selectedUpiApp == app
                        Surface(
                            onClick = {
                                selectedGateway = PaymentGateway.UPI
                                selectedUpiApp = app
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) ChampagneGold.copy(alpha = 0.18f) else FeltSurface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) ChampagneGold else FeltBorder
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wallet_upi_${app.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isInstalled) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "${app.shortName} installed",
                                        tint = TableEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        app.shortName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ChampagneGoldBright else IvoryText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        if (isInstalled) "Installed" else "Not found",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isInstalled) TableEmerald else MutedSage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Gateway Cards
        item {
            Text("Payment Gateways", style = MaterialTheme.typography.titleMedium, color = IvoryText)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GatewayCard(
                    name = "UPI",
                    subtitle = if (merchantConfigured) "Direct App Pay" else "Needs VPA Setup",
                    color = TableEmerald,
                    selected = selectedGateway == PaymentGateway.UPI,
                    onClick = { selectedGateway = PaymentGateway.UPI },
                    modifier = Modifier.weight(1f)
                )
                GatewayCard(
                    name = "Stripe",
                    subtitle = "Sandbox Cards",
                    color = StripeIndigo,
                    selected = selectedGateway == PaymentGateway.STRIPE,
                    onClick = { selectedGateway = PaymentGateway.STRIPE },
                    modifier = Modifier.weight(1f)
                )
                GatewayCard(
                    name = "PayPal",
                    subtitle = "Sandbox Pay",
                    color = PayPalBlue,
                    selected = selectedGateway == PaymentGateway.PAYPAL,
                    onClick = { selectedGateway = PaymentGateway.PAYPAL },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Honest Real-Money & UPI Security Disclosure
        item {
            FeltCard(
                accentBorder = if (merchantConfigured) TableEmerald.copy(alpha = 0.4f) else AmberWarn.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = if (merchantConfigured) TableEmerald else AmberWarn,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (merchantConfigured) {
                                "Direct UPI Launch Active (${UpiPaymentHelper.merchantVpa()})"
                            } else {
                                "Setup Required for Real UPI Money"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (merchantConfigured) TableEmerald else AmberWarn,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (merchantConfigured) {
                                "Deposits open your chosen UPI app directly. For fraud protection, returned UPI confirmations stay PENDING until a server webhook (Razorpay / Cashfree / PhonePe PG) verifies settlement. Withdrawals cannot be pushed from the phone — real bank payouts run via backend Payout APIs."
                            } else {
                                "Add UPI_MERCHANT_VPA in AI Studio Secrets to launch GPay/PhonePe/Paytm/BHIM directly. Real INR credits and bank withdrawals also require a verified merchant gateway backend with webhooks and Payout APIs (RazorpayX / Cashfree Payouts). Sandbox Demo ₹ stays available for testing."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSage
                        )
                    }
                }
            }
        }

        // Transaction Ledger Header + Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Transaction History", style = MaterialTheme.typography.titleLarge, color = IvoryText)
                    Text(
                        text = "${txs.size} entries",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "All",
                        "DEPOSITS" to "Credits",
                        "PAYOUTS" to "Payouts",
                        "GAMES" to "Games"
                    ).forEach { (key, label) ->
                        StakeChip(
                            label = label,
                            selected = ledgerFilter == key,
                            onClick = { ledgerFilter = key },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (txs.isEmpty()) {
            item {
                FeltCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(30.dp))
                        Text("No transactions in this filter", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text("Add ₹10+ via UPI or play a table to populate your ledger.", style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                    }
                }
            }
        } else {
            items(txs, key = { it.id }) { tx ->
                val txUpiApp = remember(tx.description) {
                    UpiApp.entries.firstOrNull {
                        it.packageName != null && tx.description.contains(it.shortName, ignoreCase = true)
                    }
                }
                val canOpenTxApp = tx.type == TransactionType.WITHDRAWAL.name &&
                    txUpiApp != null &&
                    installedUpiIds.contains(txUpiApp.id)

                TransactionRow(
                    tx = tx,
                    openAppLabel = if (canOpenTxApp) txUpiApp.shortName else null,
                    onOpenApp = if (canOpenTxApp) {
                        { openUpiAppToCheckPayout(txUpiApp) }
                    } else null
                )
            }
        }
    }

    if (showDepositDialog) {
        DepositDialog(
            initialGateway = selectedGateway,
            initialUpiApp = selectedUpiApp,
            merchantConfigured = merchantConfigured,
            installedUpiIds = installedUpiIds,
            onDismiss = { showDepositDialog = false },
            onLaunchUpi = { amount, app ->
                showDepositDialog = false
                selectedUpiApp = app
                launchSelectedUpiDeposit(amount, app)
            },
            onSandboxDeposit = { amount, gw, channel ->
                showDepositDialog = false
                onDeposit(amount, gw, channel)
            }
        )
    }

    if (showWithdrawDialog) {
        WithdrawDialog(
            initialGateway = selectedGateway,
            initialUpiApp = selectedUpiApp,
            maxBalanceCents = balancePaise,
            onDismiss = { showWithdrawDialog = false },
            onConfirm = { amount, gw, handle, channel ->
                showWithdrawDialog = false
                if (gw == PaymentGateway.UPI) {
                    lastWithdrawApp = UpiApp.fromLabel(channel)
                }
                onWithdraw(amount, gw, handle, channel)
            }
        )
    }
}

@Composable
private fun BalanceStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSage, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GatewayCard(
    name: String,
    subtitle: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) FeltSurfaceElevated else FeltSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) color else FeltBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (name) {
                            "Stripe" -> Icons.Filled.CreditCard
                            "UPI" -> Icons.Filled.QrCode2
                            else -> Icons.Filled.AccountBalance
                        },
                        contentDescription = name,
                        tint = color,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(name, style = MaterialTheme.typography.titleSmall, color = IvoryText, fontWeight = FontWeight.Bold)
            }
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MutedSage, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TransactionRow(
    tx: WalletTransaction,
    openAppLabel: String? = null,
    onOpenApp: (() -> Unit)? = null
) {
    val isCredit = tx.type in listOf(
        TransactionType.DEPOSIT.name,
        TransactionType.MATCH_WIN.name,
        TransactionType.REFERRAL_BONUS.name,
        TransactionType.DAILY_BONUS.name,
        TransactionType.DISPUTE_REFUND.name
    )
    val (statusFg, statusBg) = when (tx.status) {
        "COMPLETED" -> TableEmerald to EmeraldContainer
        "FLAGGED", "REJECTED" -> RoyalRuby to RubyContainer
        else -> AmberWarn to AmberContainer
    }

    FeltCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(tx.description, style = MaterialTheme.typography.titleMedium, color = IvoryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${PaymentGateway.fromRaw(tx.gateway).label} • ${tx.createdAt.formatShortDate()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage
                    )
                    Text(
                        "Ref: ${tx.referenceId}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${if (isCredit) "+" else "-"}${tx.amountCents.formatCurrency()}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isCredit) TableEmerald else IvoryText
                    )
                    StatusPill(text = tx.status, color = statusFg, containerColor = statusBg)
                }
            }
            if (openAppLabel != null && onOpenApp != null) {
                OutlinedButton(
                    onClick = onOpenApp,
                    border = BorderStroke(1.dp, TableEmerald.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open $openAppLabel",
                        tint = TableEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Check payout in $openAppLabel", color = TableEmerald)
                }
            }
        }
    }
}

@Composable
private fun DepositDialog(
    initialGateway: PaymentGateway,
    initialUpiApp: UpiApp,
    merchantConfigured: Boolean,
    installedUpiIds: Set<String>,
    onDismiss: () -> Unit,
    onLaunchUpi: (Long, UpiApp) -> Unit,
    onSandboxDeposit: (Long, PaymentGateway, String) -> Unit
) {
    var gateway by remember { mutableStateOf(initialGateway) }
    var upiApp by remember { mutableStateOf(initialUpiApp) }
    var amountText by remember { mutableStateOf("100") }
    val amountPaise = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).toLong()
    val validAmount = amountPaise in MIN_DEPOSIT_PAISE..MAX_TX_PAISE
    val channelLabel = if (gateway == PaymentGateway.UPI) upiApp.label else gateway.label
    val isAppInstalled = installedUpiIds.contains(upiApp.id) || installedUpiIds.isNotEmpty()
    val canLaunchRealUpi = gateway == PaymentGateway.UPI && validAmount && merchantConfigured && isAppInstalled

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FeltSurface,
        title = { Text("Add Cash (Min ₹10)", color = ChampagneGoldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Payment Method", style = MaterialTheme.typography.labelLarge, color = MutedSage)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StakeChip("UPI", gateway == PaymentGateway.UPI, { gateway = PaymentGateway.UPI }, Modifier.weight(1f))
                    StakeChip("Stripe", gateway == PaymentGateway.STRIPE, { gateway = PaymentGateway.STRIPE }, Modifier.weight(1f))
                    StakeChip("PayPal", gateway == PaymentGateway.PAYPAL, { gateway = PaymentGateway.PAYPAL }, Modifier.weight(1f))
                }
                if (gateway == PaymentGateway.UPI) {
                    Text("Select UPI App to Open", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UpiApp.entries.forEach { app ->
                            StakeChip(
                                label = app.shortName,
                                selected = upiApp == app,
                                onClick = { upiApp = app }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("10", "50", "100", "500").forEach { preset ->
                        StakeChip("₹$preset", amountText == preset, { amountText = preset }, Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                    label = { Text("Amount (INR ₹)") },
                    supportingText = {
                        Text(
                            if (amountText.isNotEmpty() && !validAmount) "Enter between ₹10 and ₹50,000"
                            else "Minimum deposit ₹10 via all UPI apps",
                            color = if (amountText.isNotEmpty() && !validAmount) RoyalRuby else MutedSage
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (gateway == PaymentGateway.UPI) {
                    if (canLaunchRealUpi) {
                        Button(
                            onClick = { onLaunchUpi(amountPaise, upiApp) },
                            colors = ButtonDefaults.buttonColors(containerColor = TableEmerald, contentColor = VoidObsidian),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("launch_upi_app_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open ${upiApp.shortName} & Pay", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = when {
                                !merchantConfigured -> "Real ${upiApp.shortName} launch needs UPI_MERCHANT_VPA in AI Studio Secrets."
                                !isAppInstalled -> "No UPI app installed on this device (emulator)."
                                else -> "Enter ₹10–₹50,000 to open ${upiApp.shortName}."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarn
                        )
                    }
                    Text(
                        "Real ₹ credit requires backend webhook verification. Client callbacks stay PENDING.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSandboxDeposit(amountPaise, gateway, channelLabel) },
                enabled = validAmount,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                modifier = Modifier.testTag("confirm_deposit_button")
            ) {
                Text("Add Demo ₹ (Sandbox)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSage) }
        }
    )
}

@Composable
private fun WithdrawDialog(
    initialGateway: PaymentGateway,
    initialUpiApp: UpiApp,
    maxBalanceCents: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long, PaymentGateway, String, String) -> Unit
) {
    var gateway by remember { mutableStateOf(initialGateway) }
    var upiApp by remember { mutableStateOf(initialUpiApp) }
    var amountText by remember { mutableStateOf("300") }
    var handle by remember { mutableStateOf("") }
    val amountPaise = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).toLong()
    val validAmount = amountPaise in MIN_WITHDRAWAL_PAISE..minOf(maxBalanceCents, MAX_TX_PAISE)
    val validHandle = if (gateway == PaymentGateway.UPI) {
        UpiPaymentHelper.UPI_ID_REGEX.matches(handle.trim())
    } else {
        handle.trim().length >= 4
    }
    val channelLabel = if (gateway == PaymentGateway.UPI) upiApp.label else gateway.label

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FeltSurface,
        title = { Text("Withdraw (Min ₹300)", color = ChampagneGoldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Available: ${maxBalanceCents.formatCurrency()}", style = MaterialTheme.typography.labelLarge, color = TableEmerald)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StakeChip("UPI", gateway == PaymentGateway.UPI, { gateway = PaymentGateway.UPI }, Modifier.weight(1f))
                    StakeChip("Stripe", gateway == PaymentGateway.STRIPE, { gateway = PaymentGateway.STRIPE }, Modifier.weight(1f))
                    StakeChip("PayPal", gateway == PaymentGateway.PAYPAL, { gateway = PaymentGateway.PAYPAL }, Modifier.weight(1f))
                }
                if (gateway == PaymentGateway.UPI) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UpiApp.entries.forEach { app ->
                            StakeChip(
                                label = app.shortName,
                                selected = upiApp == app,
                                onClick = { upiApp = app }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("300", "500", "1000").forEach { preset ->
                        StakeChip("₹$preset", amountText == preset, { amountText = preset }, Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                    label = { Text("Amount (INR ₹)") },
                    supportingText = {
                        val msg = when {
                            amountPaise < MIN_WITHDRAWAL_PAISE -> "Minimum withdrawal is ₹300"
                            amountPaise > maxBalanceCents -> "Insufficient balance (${maxBalanceCents.formatCurrency()} available)"
                            else -> "Queued for KYC & Payout API"
                        }
                        Text(msg, color = if (!validAmount) RoyalRuby else MutedSage)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(50) },
                    label = {
                        Text(
                            when (gateway) {
                                PaymentGateway.UPI -> "UPI ID (e.g. name@ybl, name@okicici)"
                                PaymentGateway.PAYPAL -> "PayPal Email"
                                else -> "Bank Account Last 4 / Handle"
                            }
                        )
                    },
                    supportingText = {
                        if (handle.isNotEmpty() && !validHandle) {
                            Text(
                                if (gateway == PaymentGateway.UPI) "Use format name@bankhandle"
                                else "Enter at least 4 characters",
                                color = RoyalRuby
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Note: UPI apps cannot push withdrawals from the phone. Real bank payouts run via server Payout APIs (RazorpayX / Cashfree) after KYC review (₹1,000+ without KYC triggers fraud check).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarn
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amountPaise, gateway, handle.trim(), channelLabel) },
                enabled = validAmount && validHandle,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                modifier = Modifier.testTag("confirm_withdraw_button")
            ) {
                Text("Queue ₹ Payout", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSage) }
        }
    )
}
