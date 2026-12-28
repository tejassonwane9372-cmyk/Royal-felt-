package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DisputeTicket
import com.example.data.KycSubmission
import com.example.data.ReferralEntry
import com.example.data.RoyalFeltNotifications
import com.example.data.RoyalFeltPrefs
import com.example.data.UserProfile
import com.example.data.formatCurrency
import com.example.data.formatShortDate
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBorder
import com.example.ui.theme.FeltSurfaceElevated
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.RubyContainer
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    kyc: KycSubmission?,
    referrals: List<ReferralEntry>,
    disputes: List<DisputeTicket>,
    isAdminUser: Boolean,
    isBusy: Boolean,
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSubmitKyc: (String, String, String, String, String, String) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onApplyReferral: (String) -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var editName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var editPhone by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber.orEmpty()) }

    var fullName by remember(kyc) { mutableStateOf(kyc?.fullName ?: profile?.displayName.orEmpty()) }
    var docType by remember(kyc) { mutableStateOf(kyc?.documentType ?: "AADHAAR") }
    var docLast4 by remember(kyc) { mutableStateOf(kyc?.documentLast4.orEmpty()) }
    var country by remember(kyc) { mutableStateOf(kyc?.country ?: "India") }
    var dob by remember(kyc) { mutableStateOf(kyc?.dateOfBirth ?: "1995-05-15") }
    var attachedHint by remember(kyc) { mutableStateOf(kyc?.documentHint.orEmpty()) }

    var inviteInput by remember { mutableStateOf("") }
    var autoLoginEnabled by remember { mutableStateOf(RoyalFeltPrefs.isAutoLoginEnabled(context)) }
    var notificationsEnabled by remember { mutableStateOf(RoyalFeltPrefs.isNotificationsEnabled(context)) }
    var notifPermissionGranted by remember { mutableStateOf(RoyalFeltNotifications.hasNotificationPermission(context)) }
    var legalDocDialog by remember { mutableStateOf<LegalDocType?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        if (granted) {
            RoyalFeltNotifications.ensureChannel(context)
            RoyalFeltNotifications.notifyTestAlert(context)
            onNotice("Notifications enabled! Test alert sent.")
        } else {
            onNotice("Notification permission denied. You can enable it in Android Settings.")
        }
    }

    // Zero-permission Android Photo Picker per Google Play Policy
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedHint = "ID_${uri.lastPathSegment?.takeLast(24) ?: "document"}.jpg"
            onNotice("ID image selected securely via Android Photo Picker.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header
        item {
            FeltCard(elevated = true, accentBorder = ChampagneGold.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlayerAvatar(profile?.displayName ?: "R", size = 54.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(profile?.displayName ?: "Player", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        if (!profile?.phoneNumber.isNullOrBlank()) {
                            Text(profile?.phoneNumber.orEmpty(), fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium, color = TableEmerald)
                        }
                        Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        KycStatusBadge(profile?.kycStatus ?: "NOT_SUBMITTED")
                    }
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = RoyalRuby)
                    }
                }
            }
        }

        // Appearance (Dark / Light Mode) & Achievements
        item {
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = "Theme mode",
                            tint = ChampagneGold
                        )
                        Column {
                            Text(if (isDarkTheme) "Emerald Dark Mode" else "Champagne Light Mode", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("Liquid Glass UI adapts automatically", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleDarkTheme,
                        modifier = Modifier.testTag("profile_theme_switch")
                    )
                }
            }
        }

        item {
            val badges = remember(profile, referrals.size) {
                listOf(
                    Triple("First Deal", (profile?.matchesPlayed ?: 0) >= 1, "Play 1 match"),
                    Triple("First Win", (profile?.matchesWon ?: 0) >= 1, "Win 1 match"),
                    Triple("3-Streak", (profile?.winStreak ?: 0) >= 3, "3 wins in a row"),
                    Triple("Veteran", (profile?.matchesPlayed ?: 0) >= 25, "25 matches"),
                    Triple("1000+ Pts", (profile?.totalEarnedCents ?: 0L) >= 100_000L, "1,000+ practice pts"),
                    Triple("Social Ace", referrals.isNotEmpty(), "Invite 1 friend")
                )
            }
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ChampagneGold)
                        Text("Achievements & Badges", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    badges.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (title, unlocked, desc) ->
                                Surface(
                                    color = if (unlocked) EmeraldContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, if (unlocked) TableEmerald.copy(alpha = 0.6f) else FeltBorder.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (unlocked) "★ $title" else title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (unlocked) TableEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editable Account & Mobile Details
        item {
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Player Profile & Mobile", style = MaterialTheme.typography.titleMedium, color = ChampagneGoldBright)
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(60) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it.filter { c -> c.isDigit() || c == '+' }.take(20) },
                        label = { Text("Mobile Number (e.g. +919876543210)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input")
                    )
                    OutlinedButton(
                        onClick = { onUpdateProfile(editName, editPhone) },
                        enabled = !isBusy && editName.trim().length >= 2,
                        border = BorderStroke(1.dp, ChampagneGold),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_save_button")
                    ) {
                        Text("Save Account Details", color = ChampagneGoldBright, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Notifications, Permissions & Auto-Login Card
        item {
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = ChampagneGold)
                            Text("Alerts & Auto-Login", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        }
                        StatusPill(
                            text = if (notifPermissionGranted) "ALLOWED" else "OFF",
                            color = if (notifPermissionGranted) TableEmerald else AmberWarn,
                            containerColor = if (notifPermissionGranted) EmeraldContainer else AmberContainer
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Royal Felt Notifications", style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                            Text("Login alerts, daily bonus & match wins", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { enabled ->
                                notificationsEnabled = enabled
                                RoyalFeltPrefs.setNotificationsEnabled(context, enabled)
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("profile_notifications_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fast Auto-Login", style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                            Text("Stay signed in automatically on app launch", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                        }
                        Switch(
                            checked = autoLoginEnabled,
                            onCheckedChange = { enabled ->
                                autoLoginEnabled = enabled
                                RoyalFeltPrefs.setAutoLoginEnabled(context, enabled)
                                onNotice(if (enabled) "Auto-login enabled." else "Auto-login disabled.")
                            },
                            modifier = Modifier.testTag("profile_autologin_switch")
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                border = BorderStroke(1.dp, AmberWarn),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Allow Alerts", color = AmberWarn, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    RoyalFeltNotifications.notifyTestAlert(context)
                                    onNotice("Test notification sent from Royal Felt!")
                                }
                            },
                            border = BorderStroke(1.dp, TableEmerald.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_test_notification_button")
                        ) {
                            Text("Send Test Alert", color = TableEmerald, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "Permissions used: Notifications, Internet & Vibration only. No SMS or storage read permissions are requested.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage
                    )
                }
            }
        }

        // Admin Panel Entry (only for verified admin)
        if (isAdminUser) {
            item {
                Button(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("open_admin_panel_button")
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Console", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // KYC Verification Section
        item {
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = TableEmerald)
                        Text("KYC Identity Verification", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                    }
                    if (!kyc?.reviewerNote.isNullOrBlank()) {
                        Text("Admin Note: ${kyc?.reviewerNote}", style = MaterialTheme.typography.bodyMedium, color = AmberWarn)
                    }
                    val locked = profile?.kycStatus == "VERIFIED"
                    if (locked) {
                        Text(
                            "Your identity is verified. Higher withdrawal limits and fraud clearance are active.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TableEmerald
                        )
                    } else {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it.take(80) },
                            label = { Text("Full Legal Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("AADHAAR" to "Aadhaar", "PAN" to "PAN").forEach { (key, label) ->
                                StakeChip(label, docType == key, { docType = key }, Modifier.weight(1f))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("PASSPORT" to "Passport", "DRIVERS_LICENSE" to "License").forEach { (key, label) ->
                                StakeChip(label, docType == key, { docType = key }, Modifier.weight(1f))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = docLast4,
                                onValueChange = { docLast4 = it.filter { c -> c.isLetterOrDigit() }.take(4) },
                                label = { Text("Last 4 Digits") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = dob,
                                onValueChange = { dob = it.take(12) },
                                label = { Text("DOB (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it.take(50) },
                            label = { Text("Country") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, FeltBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("kyc_attach_id_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (attachedHint.isNotBlank()) "Attached: $attachedHint" else "Attach ID Photo (Photo Picker)",
                                color = IvoryText
                            )
                        }
                        GoldPrimaryButton(
                            text = if (profile?.kycStatus == "PENDING") "Update KYC Submission" else "Submit for Verification",
                            enabled = !isBusy,
                            onClick = { onSubmitKyc(fullName, docType, docLast4, country, dob, attachedHint) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kyc_submit_button")
                        )
                    }
                }
            }
        }

        // Referral Program Section
        item {
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Referral Program • Earn ₹15.00", style = MaterialTheme.typography.titleMedium, color = ChampagneGoldBright)
                    val code = profile?.referralCode.orEmpty()
                    Surface(
                        color = FeltSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("YOUR INVITE CODE", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                Text(code, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = ChampagneGoldBright)
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(code))
                                        onNotice("Invite code $code copied!")
                                    }
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy code", tint = ChampagneGold)
                                }
                                IconButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Join me on Royal Felt for Rummy, Teen Patti & Pappu! Use code $code for a ₹15 sandbox bonus.")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Invite Code"))
                                    }
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share code", tint = TableEmerald)
                                }
                            }
                        }
                    }

                    if (profile?.referredBy.isNullOrBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = inviteInput,
                                onValueChange = { inviteInput = it.uppercase().take(12) },
                                label = { Text("Enter Friend's Code") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onApplyReferral(inviteInput); inviteInput = "" },
                                enabled = inviteInput.length >= 4 && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = TableEmerald, contentColor = VoidObsidian),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(54.dp)
                            ) {
                                Text("Claim", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text("Referral redeemed: ${profile?.referredBy}", style = MaterialTheme.typography.bodyMedium, color = TableEmerald)
                    }

                    if (referrals.isNotEmpty()) {
                        Text("Invited Friends (${referrals.size})", style = MaterialTheme.typography.labelLarge, color = IvoryText)
                        referrals.forEach { ref ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ref.displayName, style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                                Text("+${ref.bonusCents.formatCurrency()}", fontFamily = JetBrainsMonoFamily, color = TableEmerald)
                            }
                        }
                    }
                }
            }
        }

        // My Disputes
        if (disputes.isNotEmpty()) {
            item {
                Text("My Dispute Tickets", style = MaterialTheme.typography.titleMedium, color = IvoryText)
            }
            items(disputes, key = { it.id }) { d ->
                FeltCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(d.reason, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                            StatusPill(
                                text = d.status,
                                color = if (d.status == "RESOLVED_REFUND") TableEmerald else if (d.status == "REJECTED") RoyalRuby else AmberWarn,
                                containerColor = if (d.status == "RESOLVED_REFUND") EmeraldContainer else if (d.status == "REJECTED") RubyContainer else AmberContainer
                            )
                        }
                        Text(d.description, style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                        Text("Requested: ${d.requestedRefundCents.formatCurrency()} • ${d.createdAt.formatShortDate()}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        if (!d.adminNote.isNullOrBlank()) {
                            Text("Admin: ${d.adminNote}", style = MaterialTheme.typography.bodyMedium, color = TableEmerald)
                        }
                    }
                }
            }
        }

        // Legal Policies (28 Dec 2026) & Account Deletion
        item {
            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = ChampagneGold)
                        Text("Legal, Privacy & Support", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        "Royal Felt is a 18+ practice app using virtual points with no monetary value. Last updated: 28 December 2026.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { legalDocDialog = LegalDocType.PRIVACY },
                            border = BorderStroke(1.dp, FeltBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_privacy_policy_button")
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Privacy", color = MaterialTheme.colorScheme.onSurface)
                        }
                        OutlinedButton(
                            onClick = { legalDocDialog = LegalDocType.TERMS },
                            border = BorderStroke(1.dp, FeltBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_terms_button")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Terms (18+)", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        border = BorderStroke(1.dp, RoyalRuby.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_delete_account_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = "Delete account", tint = RoyalRuby, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Account & Data", color = RoyalRuby, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    legalDocDialog?.let { doc ->
        LegalPolicyDialog(docType = doc, onDismiss = { legalDocDialog = null })
    }

    if (showDeleteDialog) {
        AccountDeletionDialog(
            isBusy = isBusy,
            onDismiss = { showDeleteDialog = false },
            onConfirmDelete = {
                showDeleteDialog = false
                onDeleteAccount()
            }
        )
    }
}
