package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdminRepository
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.GameRoom
import com.example.data.GameType
import com.example.data.MultiplayerRepository
import com.example.data.RoyalFeltNotifications
import com.example.data.RoyalFeltPrefs
import com.example.data.RoyalFeltRepository
import com.example.data.UiState
import com.example.data.formatCurrency
import com.example.game.AndarBaharGameScreen
import com.example.game.PappuGameScreen
import com.example.game.RummyGameScreen
import com.example.game.TeenPattiGameScreen
import com.example.ui.AdminPanelScreen
import com.example.ui.AnimatedSplashOverlay
import com.example.ui.AuthScreen
import com.example.ui.DashboardScreen
import com.example.ui.LobbyScreen
import com.example.ui.NetworkStatusBanner
import com.example.ui.ProfileScreen
import com.example.ui.WalletScreen
import com.example.ui.performSignOut
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.FeltBackground
import com.example.ui.theme.FeltSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalFeltTheme
import androidx.compose.material3.MaterialTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.RoyalFeltViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            var isDarkTheme by remember { mutableStateOf(RoyalFeltPrefs.isDarkTheme(context)) }
            var showSplash by remember { mutableStateOf(true) }

            RoyalFeltTheme(darkTheme = isDarkTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RoyalFeltAppRoot(
                        isDarkTheme = isDarkTheme,
                        onToggleDarkTheme = { enabled ->
                            isDarkTheme = enabled
                            RoyalFeltPrefs.setDarkTheme(context, enabled)
                        }
                    )
                    if (showSplash) {
                        AnimatedSplashOverlay(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LOBBY("Lobby", Icons.Filled.Casino, Icons.Outlined.Casino, "nav_lobby"),
    WALLET("Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
    DASHBOARD("Stats", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_dashboard"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

private sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data class Game(val gameType: GameType, val stakeCents: Long, val room: GameRoom?) : ActiveOverlay
    data object Admin : ActiveOverlay
}

@Composable
private fun RoyalFeltAppRoot(
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val isAdmin = user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
        key(user.uid) {
            AuthenticatedLounge(
                currentUserId = user.uid,
                isAdminUser = isAdmin,
                isDarkTheme = isDarkTheme,
                onToggleDarkTheme = onToggleDarkTheme
            )
        }
    }
}

@Composable
private fun AuthenticatedLounge(
    currentUserId: String,
    isAdminUser: Boolean,
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RoyalFeltViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                RoyalFeltViewModel(
                    repo = RoyalFeltRepository(db),
                    multiplayerRepo = MultiplayerRepository(db),
                    currentUserId = currentUserId,
                    isAdminUser = isAdminUser
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val txState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
    val referrals by viewModel.referralsState.collectAsStateWithLifecycle()
    val kyc by viewModel.kycState.collectAsStateWithLifecycle()
    val disputes by viewModel.disputesState.collectAsStateWithLifecycle()
    val roomEvents by viewModel.activeRoomEvents.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(MainTab.LOBBY) }
    var overlay by remember { mutableStateOf<ActiveOverlay>(ActiveOverlay.None) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            RoyalFeltNotifications.ensureChannel(context)
            RoyalFeltNotifications.notifyLoginSuccess(context, profile?.displayName ?: "Player")
        }
    }

    LaunchedEffect(currentUserId) {
        RoyalFeltNotifications.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !RoyalFeltNotifications.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            RoyalFeltNotifications.notifyLoginSuccess(context, Firebase.auth.currentUser?.displayName ?: "Player")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
            if (msg.contains("daily bonus added", ignoreCase = true)) {
                RoyalFeltNotifications.notifyDailyBonus(context)
            }
        }
    }

    when (val active = overlay) {
        is ActiveOverlay.Game -> {
            val bal = profile?.balanceCents ?: 0L
            val liveRoom = active.room?.let { stub ->
                (roomsState as? UiState.Success)?.data?.firstOrNull { it.id == stub.id } ?: stub
            }
            val back = {
                viewModel.selectActiveRoom(null)
                overlay = ActiveOverlay.None
            }
            when (active.gameType) {
                GameType.RUMMY -> RummyGameScreen(
                    stakeCents = active.stakeCents,
                    balanceCents = bal,
                    room = liveRoom,
                    roomEvents = roomEvents,
                    onBack = back,
                    onActionEvent = { type, msg, delta -> viewModel.postRoomAction(liveRoom, type, msg, delta) },
                    onMatchFinished = { payout, res, detail, dur ->
                        viewModel.recordMatch(GameType.RUMMY, active.stakeCents, payout, res, if (liveRoom != null) "Live Table" else "Lounge AI", detail, dur, liveRoom)
                        if (res == "WIN") RoyalFeltNotifications.notifyMatchWin(context, "Rummy", payout.formatCurrency())
                    }
                )
                GameType.TEEN_PATTI -> TeenPattiGameScreen(
                    stakeCents = active.stakeCents,
                    balanceCents = bal,
                    room = liveRoom,
                    roomEvents = roomEvents,
                    onBack = back,
                    onActionEvent = { type, msg, delta -> viewModel.postRoomAction(liveRoom, type, msg, delta) },
                    onMatchFinished = { entry, payout, res, detail, dur ->
                        viewModel.recordMatch(GameType.TEEN_PATTI, entry, payout, res, if (liveRoom != null) "Live Table" else "Lounge Rival", detail, dur, liveRoom)
                        if (res == "WIN") RoyalFeltNotifications.notifyMatchWin(context, "Teen Patti", payout.formatCurrency())
                    }
                )
                GameType.PAPPU -> PappuGameScreen(
                    initialStakeCents = active.stakeCents,
                    balanceCents = bal,
                    room = liveRoom,
                    roomEvents = roomEvents,
                    onBack = back,
                    onActionEvent = { type, msg, delta -> viewModel.postRoomAction(liveRoom, type, msg, delta) },
                    onMatchFinished = { entry, payout, res, detail, dur ->
                        viewModel.recordMatch(GameType.PAPPU, entry, payout, res, "Brass Dice Board", detail, dur, liveRoom)
                        if (res == "WIN") RoyalFeltNotifications.notifyMatchWin(context, "Pappu", payout.formatCurrency())
                    }
                )
                GameType.ANDAR_BAHAR -> AndarBaharGameScreen(
                    initialStakeCents = active.stakeCents,
                    balanceCents = bal,
                    room = liveRoom,
                    roomEvents = roomEvents,
                    onBack = back,
                    onActionEvent = { type, msg, delta -> viewModel.postRoomAction(liveRoom, type, msg, delta) },
                    onMatchFinished = { entry, payout, res, detail, dur ->
                        viewModel.recordMatch(GameType.ANDAR_BAHAR, entry, payout, res, "Dealer Shoe", detail, dur, liveRoom)
                        if (res == "WIN") RoyalFeltNotifications.notifyMatchWin(context, "Andar Bahar", payout.formatCurrency())
                    }
                )
            }
        }

        ActiveOverlay.Admin -> {
            val adminVm: AdminViewModel = viewModel(
                key = "admin_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        AdminViewModel(AdminRepository(db))
                    }
                }
            )
            val users by adminVm.users.collectAsStateWithLifecycle()
            val kycs by adminVm.kycSubmissions.collectAsStateWithLifecycle()
            val allDisputes by adminVm.disputes.collectAsStateWithLifecycle()
            val fraudAlerts by adminVm.fraudAlerts.collectAsStateWithLifecycle()
            val allTx by adminVm.transactions.collectAsStateWithLifecycle()

            LaunchedEffect(adminVm) {
                adminVm.notice.collect { snackbarHostState.showSnackbar(it) }
            }

            AdminPanelScreen(
                isAuthorized = adminVm.isAuthorized,
                users = users,
                kycList = kycs,
                disputes = allDisputes,
                fraudAlerts = fraudAlerts,
                transactions = allTx,
                onBack = { overlay = ActiveOverlay.None },
                onReviewKyc = adminVm::reviewKyc,
                onUpdateAccountStatus = adminVm::setAccountStatus,
                onResolveDispute = adminVm::resolveDispute,
                onUpdateFraudAlert = adminVm::updateFraudAlert,
                onUpdateTransactionStatus = adminVm::updateTransactionStatus
            )
        }

        ActiveOverlay.None -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val glass = LocalGlassTokens.current

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(ChampagneGold.copy(alpha = 0.25f))
                                )
                                NavigationBar(
                                    containerColor = glass.navBg,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ChampagneGold,
                                                selectedTextColor = ChampagneGold,
                                                indicatorColor = GoldContainer,
                                                unselectedIconColor = MutedSage,
                                                unselectedTextColor = MutedSage
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { paddingValues ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = glass.navBg) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = ChampagneGold,
                                            selectedTextColor = ChampagneGold,
                                            indicatorColor = GoldContainer,
                                            unselectedIconColor = MutedSage,
                                            unselectedTextColor = MutedSage
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            NetworkStatusBanner(modifier = Modifier.widthIn(max = 720.dp))
                            Crossfade(
                                targetState = currentTab,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp),
                                label = "mainTabCrossfade"
                            ) { tab ->
                                when (tab) {
                                    MainTab.LOBBY -> {
                                        val startOfDaySec = (System.currentTimeMillis() / 86_400_000L) * 86_400L
                                        val bonusClaimedToday = (txState as? UiState.Success)?.data?.any {
                                            it.type == "DAILY_BONUS" && (it.createdAt?.seconds ?: 0L) >= startOfDaySec
                                        } == true
                                        LobbyScreen(
                                            profile = profile,
                                            roomsState = roomsState,
                                            bonusClaimedToday = bonusClaimedToday,
                                            onOpenWallet = { currentTab = MainTab.WALLET },
                                            onClaimDailyBonus = viewModel::claimDailyBonus,
                                            onPlaySolo = { game, stake ->
                                                viewModel.selectActiveRoom(null)
                                                overlay = ActiveOverlay.Game(game, stake, null)
                                            },
                                            onCreateRoom = { game, title, stake, maxPlayers, isPrivate ->
                                                viewModel.createMultiplayerRoom(game, title, stake, maxPlayers, isPrivate) { roomId ->
                                                    val createdRoom = (roomsState as? UiState.Success)?.data?.firstOrNull { it.id == roomId }
                                                        ?: GameRoom(
                                                            id = roomId,
                                                            hostId = currentUserId,
                                                            hostName = profile?.displayName ?: "Host",
                                                            gameType = game.name,
                                                            title = title,
                                                            stakeCents = stake,
                                                            maxPlayers = maxPlayers,
                                                            playerIds = listOf(currentUserId),
                                                            playerNames = listOf(profile?.displayName ?: "Host"),
                                                            potCents = stake,
                                                            isPrivate = isPrivate
                                                        )
                                                    overlay = ActiveOverlay.Game(game, stake, createdRoom)
                                                }
                                            },
                                            onJoinRoom = { room ->
                                                viewModel.joinMultiplayerRoom(room) {
                                                    overlay = ActiveOverlay.Game(GameType.fromRaw(room.gameType), room.stakeCents, room)
                                                }
                                            },
                                            onJoinByCode = { code ->
                                                viewModel.joinRoomByCode(code) { room ->
                                                    overlay = ActiveOverlay.Game(GameType.fromRaw(room.gameType), room.stakeCents, room)
                                                }
                                            }
                                        )
                                    }
                                    MainTab.WALLET -> WalletScreen(
                                        profile = profile,
                                        transactionsState = txState,
                                        isBusy = isBusy,
                                        onDeposit = viewModel::deposit,
                                        onWithdraw = viewModel::withdraw,
                                        onPendingUpiDeposit = viewModel::recordPendingUpiDeposit,
                                        onNotice = viewModel::showNotice
                                    )
                                    MainTab.DASHBOARD -> DashboardScreen(
                                        profile = profile,
                                        matchesState = matchesState,
                                        leaderboardState = leaderboardState,
                                        currentUserId = currentUserId,
                                        onOpenWallet = { currentTab = MainTab.WALLET },
                                        onSubmitDispute = viewModel::submitDispute
                                    )
                                    MainTab.PROFILE -> ProfileScreen(
                                        profile = profile,
                                        kyc = kyc,
                                        referrals = referrals,
                                        disputes = disputes,
                                        isAdminUser = isAdminUser,
                                        isBusy = isBusy,
                                        isDarkTheme = isDarkTheme,
                                        onToggleDarkTheme = onToggleDarkTheme,
                                        onSubmitKyc = viewModel::submitKyc,
                                        onUpdateProfile = viewModel::updateProfileDetails,
                                        onApplyReferral = viewModel::applyReferralCode,
                                        onOpenAdmin = { overlay = ActiveOverlay.Admin },
                                        onSignOut = { performSignOut(credentialManager, scope) },
                                        onDeleteAccount = {
                                            viewModel.deleteAccount {
                                                RoyalFeltPrefs.clearAll(context)
                                                performSignOut(credentialManager, scope)
                                            }
                                        },
                                        onNotice = viewModel::showNotice
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
