package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.VoidObsidian

enum class LegalDocType(val title: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms & Conditions")
}

private const val PRIVACY_POLICY_TEXT = """Last Updated: 28 December 2026

1. Introduction
Welcome to Royal Felt. We respect your privacy and are committed to protecting your personal information. This Privacy Policy explains how Royal Felt collects, uses, stores and protects user information.

2. Information We Collect
We may collect:
• Player name
• Email address
• Account information
• Game history and scores
• Device and app information
• Technical diagnostic information

3. How We Use Information
We use collected information to:
• Create and manage player accounts.
• Provide multiplayer gaming features.
• Save game progress and scores.
• Improve app performance.
• Prevent cheating and unauthorized access.
• Provide customer support.

4. Data Storage
Royal Felt uses Firebase services provided by Google to store and manage certain app data. Data is handled according to applicable privacy requirements and Firebase service policies.

5. Data Sharing
We do not sell users' personal information. Information may be shared with service providers when necessary to operate and maintain the application or when legally required.

6. Children's Privacy
Royal Felt is intended for users aged 18 and above. We do not knowingly collect personal information from children.

7. Data Security
We use reasonable security measures to protect user information against unauthorized access, alteration or disclosure.

8. Account and Data Deletion
Users may request account deletion and deletion of associated personal information by contacting our support team or using the in-app Delete Account control in Profile. Certain records may be retained where legally required.

9. Changes to Privacy Policy
We may update this Privacy Policy when necessary. Updated policies will be published within the application.

10. Contact Us
App Name: Royal Felt"""

private const val TERMS_CONDITIONS_TEXT = """Last Updated: 28 December 2026

1. Acceptance of Terms
By accessing or using Royal Felt, users agree to these Terms & Conditions.

2. Eligibility
The application is intended for users aged 18 and above.

3. Game Rules
• Users must follow the official rules of the game.
• Cheating, hacking and manipulation of game results are prohibited.
• Users must not exploit application bugs.

4. Virtual Points
• Virtual points are used only for entertainment and gameplay.
• Virtual points have no real-world monetary value.
• Virtual points cannot be exchanged for cash or prizes.
• Virtual points are not transferable for monetary consideration.

5. User Accounts
Users are responsible for maintaining the security of their accounts. Users must provide accurate account information.

6. Prohibited Activities
Users must not:
• Use unauthorized software.
• Manipulate game results.
• Attempt unauthorized access.
• Abuse other players.
• Disrupt application services.

7. Account Suspension
Royal Felt may restrict accounts involved in cheating, abuse or violations of these terms.

8. Service Availability
We aim to provide reliable services but do not guarantee uninterrupted availability.

9. Changes to Terms
We reserve the right to update these Terms & Conditions when necessary.

10. Contact Information
Application: Royal Felt

11. Agreement
By using Royal Felt, users acknowledge that they have read and understood these Terms & Conditions."""

@Composable
fun LegalPolicyDialog(
    docType: LegalDocType,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Royal Felt — ${docType.title}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (docType == LegalDocType.PRIVACY) PRIVACY_POLICY_TEXT else TERMS_CONDITIONS_TEXT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = VoidObsidian
                )
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun AccountDeletionDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    var confirmText by remember { mutableStateOf("") }
    val ready = confirmText.trim().equals("DELETE", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Delete Account & Data",
                color = RoyalRuby,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This permanently deletes your Royal Felt profile, leaderboard entry, KYC submission, and Firebase login. Certain transaction records may be retained where legally required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = confirmText,
                    onValueChange = { confirmText = it.take(12) },
                    label = { Text("Type DELETE to confirm") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_confirm_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = ready && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalRuby),
                modifier = Modifier.testTag("delete_account_confirm_button")
            ) {
                Text(if (isBusy) "Deleting..." else "Delete Forever", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
