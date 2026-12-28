package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.RoyalFeltNotifications
import com.example.data.RoyalFeltPrefs
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.FeltBackground
import com.example.ui.theme.FeltBorder
import com.example.ui.theme.FeltSurface
import com.example.ui.theme.FeltSurfaceElevated
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

private fun sendPhoneOtp(
    context: Context,
    e164Phone: String,
    scope: CoroutineScope,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    onCodeSent: (String, PhoneAuthProvider.ForceResendingToken?) -> Unit,
    onAuthSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to start OTP verification without an Activity.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAuthSuccess()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("Auth", "Phone auto-verification failed", e)
                    onError(e.localizedMessage ?: "Phone sign-in failed.")
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w("Auth", "Phone OTP failed: ${e.message}", e)
            val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            val message = when {
                code.contains("OPERATION_NOT_ALLOWED") ||
                    e.message?.contains("not enabled", ignoreCase = true) == true ->
                    "Phone OTP is not enabled on Firebase yet. Enable Phone Sign-In in Firebase Console → Authentication → Sign-in method, or use Sign in with Google below."
                code.contains("INVALID_PHONE_NUMBER") ->
                    "Please enter a valid mobile number with country code."
                code.contains("TOO_MANY_REQUESTS") || code.contains("QUOTA") ->
                    "SMS quota or rate limit reached. Try again later or use Sign in with Google."
                e.message?.contains("BILLING", ignoreCase = true) == true ->
                    "Firebase SMS billing is required for real OTP. Use Sign in with Google below to play immediately."
                else -> e.localizedMessage
                    ?: "Could not send OTP right now. You can use Sign in with Google below."
            }
            onError(message)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(e164Phone)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    try {
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    } catch (e: Exception) {
        Log.e("Auth", "verifyPhoneNumber threw", e)
        onError(e.localizedMessage ?: "Phone OTP unavailable. Please use Sign in with Google.")
    }
}

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isOtpLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf(false) }

    // Mobile OTP state (pre-filled with last saved number for instant entry)
    var countryCode by remember { mutableStateOf(RoyalFeltPrefs.getCountryCode(context)) }
    var phoneDigits by remember { mutableStateOf(RoyalFeltPrefs.getPhoneDigits(context)) }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendCountdown by remember { mutableIntStateOf(0) }
    var showPhoneMode by remember { mutableStateOf(false) }
    var notifGranted by remember { mutableStateOf(RoyalFeltNotifications.hasNotificationPermission(context)) }
    var legalDialogType by remember { mutableStateOf<LegalDocType?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        if (granted) {
            RoyalFeltNotifications.ensureChannel(context)
            RoyalFeltNotifications.notifyTestAlert(context)
        }
    }

    LaunchedEffect(Unit) {
        revealed = true
        if (RoyalFeltPrefs.isAutoLoginEnabled(context)) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {}
            )
        }
    }

    LaunchedEffect(resendCountdown) {
        if (resendCountdown > 0) {
            delay(1000L)
            resendCountdown -= 1
        }
    }

    val isBusy = isGoogleLoading || isOtpLoading
    val minDigits = if (countryCode == "+91" || countryCode == "+1") 10 else 8
    val isPhoneValid = phoneDigits.length >= minDigits

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        FeltImage(
            resId = R.drawable.img_hero_lounge_1798394348176,
            contentDescription = "Royal Felt cardroom hero",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to VoidObsidian.copy(alpha = 0.25f),
                        0.42f to FeltBackground.copy(alpha = 0.90f),
                        0.68f to FeltBackground,
                        1.0f to VoidObsidian
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SandboxNoticePill(modifier = Modifier.padding(top = 6.dp))

            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ROYAL FELT",
                        style = MaterialTheme.typography.displayLarge,
                        color = ChampagneGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Skill-based Rummy, Teen Patti, Pappu & Andar Bahar in a live multiplayer card lounge.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = IvoryText.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuthFeatureChip(Icons.Filled.Casino, "Live Tables", Modifier.weight(1f))
                        AuthFeatureChip(Icons.Filled.VerifiedUser, "KYC Ready", Modifier.weight(1f))
                        AuthFeatureChip(Icons.Filled.Security, "Anti-Fraud", Modifier.weight(1f))
                    }

                    Surface(
                        color = FeltSurface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.38f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "18+ Rummy Practice Lounge • Virtual points have no monetary value.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TableEmerald,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold
                            )

                            // Notification Permission Pill (only prompts when not granted on Android 13+)
                            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Surface(
                                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = AmberContainer,
                                    border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("auth_enable_notifications_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.NotificationsActive,
                                            contentDescription = "Enable notifications",
                                            tint = AmberWarn,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Allow Notifications for Royal Felt Alerts",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AmberWarn,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Login Mode Switcher (Google Instant first for fast 1-tap login)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StakeChip(
                                    label = "Fast Google Login",
                                    selected = !showPhoneMode,
                                    onClick = { showPhoneMode = false; errorMessage = null },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_mode_google")
                                )
                                StakeChip(
                                    label = "Mobile OTP",
                                    selected = showPhoneMode,
                                    onClick = { showPhoneMode = true; errorMessage = null },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_mode_phone")
                                )
                            }

                            if (showPhoneMode) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (verificationId == null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf("+91", "+1", "+44", "+971").forEach { code ->
                                                StakeChip(
                                                    label = code,
                                                    selected = countryCode == code,
                                                    onClick = {
                                                        countryCode = code
                                                        RoyalFeltPrefs.savePhone(context, code, phoneDigits)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = phoneDigits,
                                            onValueChange = { raw ->
                                                val cleaned = raw.filter(Char::isDigit).take(12)
                                                phoneDigits = cleaned
                                                RoyalFeltPrefs.savePhone(context, countryCode, cleaned)
                                            },
                                            label = { Text("Mobile Number ($countryCode)") },
                                            leadingIcon = {
                                                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = ChampagneGold)
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("phone_number_input")
                                        )
                                        Text(
                                            text = "Note: Carrier SMS OTP from 'ROYAL FELT' requires enabling Phone Auth + SMS billing/DLT sender ID in Firebase Console. For instant login right now, use Fast Google Login.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberWarn,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = {
                                                errorMessage = null
                                                infoMessage = null
                                                isOtpLoading = true
                                                val e164 = "$countryCode$phoneDigits"
                                                sendPhoneOtp(
                                                    context = context,
                                                    e164Phone = e164,
                                                    scope = scope,
                                                    resendToken = resendToken,
                                                    onCodeSent = { vid, token ->
                                                        isOtpLoading = false
                                                        verificationId = vid
                                                        resendToken = token
                                                        resendCountdown = 30
                                                        infoMessage = "OTP sent to $e164 via Firebase Auth."
                                                    },
                                                    onAuthSuccess = {
                                                        isOtpLoading = false
                                                        onAuthSuccess()
                                                    },
                                                    onError = { msg ->
                                                        isOtpLoading = false
                                                        errorMessage = msg
                                                    }
                                                )
                                            },
                                            enabled = isPhoneValid && !isBusy,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TableEmerald,
                                                contentColor = VoidObsidian,
                                                disabledContainerColor = FeltSurfaceElevated,
                                                disabledContentColor = MutedSage
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("send_otp_button")
                                        ) {
                                            if (isOtpLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    color = VoidObsidian,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text("Send OTP Code", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "Enter the 6-digit OTP sent to $countryCode$phoneDigits",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IvoryText
                                        )
                                        OutlinedTextField(
                                            value = otpCode,
                                            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                            label = { Text("6-Digit OTP") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("otp_code_input")
                                        )
                                        Button(
                                            onClick = {
                                                val vid = verificationId ?: return@Button
                                                errorMessage = null
                                                isOtpLoading = true
                                                scope.launch {
                                                    try {
                                                        val credential = PhoneAuthProvider.getCredential(vid, otpCode)
                                                        Firebase.auth.signInWithCredential(credential).await()
                                                        isOtpLoading = false
                                                        onAuthSuccess()
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        isOtpLoading = false
                                                        errorMessage = e.localizedMessage ?: "Invalid OTP code. Please try again."
                                                    }
                                                }
                                            },
                                            enabled = otpCode.length == 6 && !isBusy,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TableEmerald,
                                                contentColor = VoidObsidian
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("verify_otp_button")
                                        ) {
                                            if (isOtpLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    color = VoidObsidian,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text("Verify & Enter Lounge", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    verificationId = null
                                                    otpCode = ""
                                                    errorMessage = null
                                                    infoMessage = null
                                                }
                                            ) {
                                                Text("Change Number", color = MutedSage)
                                            }
                                            TextButton(
                                                enabled = resendCountdown == 0 && !isBusy,
                                                onClick = {
                                                    errorMessage = null
                                                    isOtpLoading = true
                                                    val e164 = "$countryCode$phoneDigits"
                                                    sendPhoneOtp(
                                                        context = context,
                                                        e164Phone = e164,
                                                        scope = scope,
                                                        resendToken = resendToken,
                                                        onCodeSent = { vid, token ->
                                                            isOtpLoading = false
                                                            verificationId = vid
                                                            resendToken = token
                                                            resendCountdown = 30
                                                            infoMessage = "New OTP sent to $e164."
                                                        },
                                                        onAuthSuccess = {
                                                            isOtpLoading = false
                                                            onAuthSuccess()
                                                        },
                                                        onError = { msg ->
                                                            isOtpLoading = false
                                                            errorMessage = msg
                                                        }
                                                    )
                                                }
                                            ) {
                                                Text(
                                                    text = if (resendCountdown > 0) "Resend in ${resendCountdown}s" else "Resend OTP",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = if (resendCountdown == 0) ChampagneGold else MutedSage
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HorizontalDivider(modifier = Modifier.weight(1f), color = FeltBorder)
                                    Text("OR", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                    HorizontalDivider(modifier = Modifier.weight(1f), color = FeltBorder)
                                }
                            }

                            // Google Sign-In button ALWAYS visible (primary on Google tab, instant 1-tap fallback on Phone tab)
                            val googleClick = {
                                errorMessage = null
                                infoMessage = null
                                isGoogleLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isGoogleLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGoogleLoading = false
                                        errorMessage = msg
                                    },
                                    onAuthCancelled = {
                                        isGoogleLoading = false
                                    }
                                )
                            }

                            if (!showPhoneMode) {
                                Button(
                                    onClick = googleClick,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChampagneGold,
                                        contentColor = VoidObsidian
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isGoogleLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = VoidObsidian,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Sign in with Google",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = googleClick,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ChampagneGold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isGoogleLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = ChampagneGold,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Continue with Google",
                                            color = ChampagneGoldBright,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (infoMessage != null) {
                                Text(
                                    text = infoMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TableEmerald,
                                    textAlign = TextAlign.Center
                                )
                            }

                            if (errorMessage != null) {
                                Text(
                                    text = errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (errorMessage!!.contains("Firebase Console")) AmberWarn else RoyalRuby,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Text(
                                text = "Virtual points are for entertainment only and cannot be redeemed for cash or prizes. By continuing, you confirm you are 18+ and agree to our policies.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { legalDialogType = LegalDocType.PRIVACY },
                                    modifier = Modifier.testTag("auth_privacy_policy_button")
                                ) {
                                    Text("Privacy Policy", color = ChampagneGoldBright, style = MaterialTheme.typography.labelSmall)
                                }
                                Text("•", color = MutedSage)
                                TextButton(
                                    onClick = { legalDialogType = LegalDocType.TERMS },
                                    modifier = Modifier.testTag("auth_terms_button")
                                ) {
                                    Text("Terms & Conditions", color = ChampagneGoldBright, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    legalDialogType?.let { doc ->
        LegalPolicyDialog(docType = doc, onDismiss = { legalDialogType = null })
    }
}

@Composable
private fun AuthFeatureChip(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = FeltSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = ChampagneGold, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = IvoryText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
