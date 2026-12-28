package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameRoom
import com.example.data.GameType
import com.example.data.KycStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatCurrency
import com.example.game.FeedbackCue
import com.example.game.rememberGameFeedback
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
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian

@Composable
fun LobbyScreen(
    profile: UserProfile?,
    roomsState: UiState<List<GameRoom>>,
    bonusClaimedToday: Boolean,
    onOpenWallet: () -> Unit,
    onClaimDailyBonus: () -> Unit,
    onPlaySolo: (GameType, Long) -> Unit,
    onCreateRoom: (GameType, String, Long, Long, Boolean) -> Unit,
    onJoinRoom: (GameRoom) -> Unit,
    onJoinByCode: (String) -> Unit
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var selectedStakeCents by remember { mutableLongStateOf(500L) }
    val feedback = rememberGameFeedback(true)

    val rooms = (roomsState as? UiState.Success)?.data.orEmpty()
        .filter { it.status != "FINISHED" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TopBalanceHeader(
                title = "Royal Felt",
                subtitle = "Welcome, ${profile?.displayName ?: "Player"}",
                balanceCents = profile?.balanceCents ?: 0L,
                isKycVerified = profile?.kycStatus == KycStatus.VERIFIED.name,
                onWalletClick = onOpenWallet
            )
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onPlaySolo(GameType.RUMMY, 500L) }
                    .testTag("hero_banner_card")
            ) {
                FeltImage(
                    resId = R.drawable.img_hero_lounge_1798394348176,
                    contentDescription = "Luxury card lounge hero",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to VoidObsidian.copy(alpha = 0.92f),
                                0.58f to VoidObsidian.copy(alpha = 0.65f),
                                1f to VoidObsidian.copy(alpha = 0.15f)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(
                        text = "VIRTUAL POINTS • 18+ PRACTICE",
                        color = TableEmerald,
                        containerColor = EmeraldContainer
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Royal Felt Rummy Lounge",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ChampagneGoldBright
                        )
                        Text(
                            text = "Rummy • Teen Patti • Pappu • Andar Bahar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IvoryText.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onPlaySolo(GameType.RUMMY, maxOf(selectedStakeCents, GameType.RUMMY.minStakeCents)) },
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("hero_quick_play_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Quick Play", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showCreateDialog = true },
                                border = BorderStroke(1.dp, ChampagneGold),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_create_table_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = ChampagneGoldBright, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Host Room", color = IvoryText)
                            }
                        }
                    }
                }
            }
        }

        // Daily Loyalty Bonus Card
        item {
            FeltCard(
                elevated = true,
                accentBorder = if (bonusClaimedToday) FeltBorder else ChampagneGold.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (bonusClaimedToday) "Daily Reward Claimed" else "Daily Check-In Reward",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (bonusClaimedToday) MutedSage else ChampagneGoldBright
                        )
                        Text(
                            text = if (bonusClaimedToday) "Come back tomorrow for another ₹10.00 bonus." else "Claim ₹10.00 loyalty chips every day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSage
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onClaimDailyBonus,
                        enabled = !bonusClaimedToday,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TableEmerald,
                            contentColor = VoidObsidian,
                            disabledContainerColor = FeltSurfaceElevated,
                            disabledContentColor = MutedSage
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("claim_daily_bonus_button")
                    ) {
                        Text(if (bonusClaimedToday) "Claimed" else "Claim +₹10", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Game Grid + Preferred Stake Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Featured Games", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "Buy-in: ${selectedStakeCents.formatCurrency()}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = ChampagneGoldBright
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100L, 200L, 500L, 1000L, 2500L).forEach { stake ->
                        StakeChip(
                            label = stake.formatCurrency().replace(".00", ""),
                            selected = selectedStakeCents == stake,
                            onClick = {
                                feedback.play(FeedbackCue.CARD_TAP)
                                selectedStakeCents = stake
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    GamePosterCard(
                        gameType = GameType.RUMMY,
                        imageRes = R.drawable.img_game_rummy_1798394348859,
                        badge = "SKILL CLASSIC",
                        onClick = {
                            feedback.play(FeedbackCue.ACTION)
                            onPlaySolo(GameType.RUMMY, maxOf(selectedStakeCents, GameType.RUMMY.minStakeCents))
                        }
                    )
                }
                item {
                    GamePosterCard(
                        gameType = GameType.TEEN_PATTI,
                        imageRes = R.drawable.img_game_teen_patti_1798394348229,
                        badge = "HOT TABLES",
                        onClick = {
                            feedback.play(FeedbackCue.ACTION)
                            onPlaySolo(GameType.TEEN_PATTI, maxOf(selectedStakeCents, GameType.TEEN_PATTI.minStakeCents))
                        }
                    )
                }
                item {
                    GamePosterCard(
                        gameType = GameType.PAPPU,
                        imageRes = R.drawable.img_game_pappu_1798394349692,
                        badge = "6-DICE BOARD",
                        onClick = {
                            feedback.play(FeedbackCue.ACTION)
                            onPlaySolo(GameType.PAPPU, maxOf(selectedStakeCents, GameType.PAPPU.minStakeCents))
                        }
                    )
                }
                item {
                    AndarBaharPosterCard(
                        onClick = {
                            feedback.play(FeedbackCue.ACTION)
                            onPlaySolo(GameType.ANDAR_BAHAR, maxOf(selectedStakeCents, GameType.ANDAR_BAHAR.minStakeCents))
                        }
                    )
                }
            }
        }

        // Live Multiplayer Tables Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Practice Rooms", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("2–6 player rooms • Private codes • Auto-reconnect", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showJoinCodeDialog = true },
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("join_private_code_button")
                    ) {
                        Icon(Icons.Filled.VpnKey, contentDescription = "Join by code", tint = ChampagneGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Join Code", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldContainer,
                        border = BorderStroke(1.dp, TableEmerald.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("new_room_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "New room", tint = TableEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Room", color = TableEmerald, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (roomsState is UiState.Loading) {
            items(2) {
                GlassShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    cornerRadius = 18.dp
                )
            }
        } else if (rooms.isEmpty()) {
            item {
                FeltCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(32.dp))
                        Text("No open practice rooms yet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Host a public or private Rummy room (2–6 players) and share the invite code with friends.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        GoldPrimaryButton(text = "Host First Room", onClick = { showCreateDialog = true })
                    }
                }
            }
        } else {
            items(rooms, key = { it.id }) { room ->
                LiveRoomCard(
                    room = room,
                    isJoined = profile?.userId?.let { room.playerIds.contains(it) } == true,
                    onJoin = { onJoinRoom(room) },
                    onShareInvite = { code ->
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join my private Royal Felt ${GameType.fromRaw(room.gameType).displayName} room '${room.title}'! Invite code: $code"
                            )
                        }
                        context.startActivity(Intent.createChooser(share, "Share Private Room Code"))
                    }
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateTableDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { game, title, stake, maxPlayers, isPrivate ->
                showCreateDialog = false
                onCreateRoom(game, title, stake, maxPlayers, isPrivate)
            }
        )
    }

    if (showJoinCodeDialog) {
        JoinByCodeDialog(
            onDismiss = { showJoinCodeDialog = false },
            onJoin = { code ->
                showJoinCodeDialog = false
                onJoinByCode(code)
            }
        )
    }
}

@Composable
private fun GamePosterCard(
    gameType: GameType,
    imageRes: Int,
    badge: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = FeltSurface,
        border = BorderStroke(1.dp, FeltBorder),
        modifier = Modifier
            .width(196.dp)
            .height(210.dp)
            .testTag("game_card_${gameType.name.lowercase()}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                FeltImage(
                    resId = imageRes,
                    contentDescription = gameType.displayName,
                    modifier = Modifier.fillMaxSize()
                )
                StatusPill(
                    text = badge,
                    color = ChampagneGoldBright,
                    containerColor = VoidObsidian.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(gameType.displayName, style = MaterialTheme.typography.titleMedium, color = IvoryText, maxLines = 1)
                    Text(
                        gameType.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "From ${gameType.minStakeCents.formatCurrency()}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = TableEmerald
                )
            }
        }
    }
}

@Composable
private fun AndarBaharPosterCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = FeltSurface,
        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(196.dp)
            .height(210.dp)
            .testTag("game_card_andar_bahar")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(FeltSurfaceElevated, Color(0xFF0E2D22))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Style, contentDescription = "Andar Bahar", tint = ChampagneGold, modifier = Modifier.size(56.dp))
                StatusPill(
                    text = "FAST DEAL",
                    color = TableEmerald,
                    containerColor = VoidObsidian.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Andar Bahar", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                    Text("Fast joker match showdown", style = MaterialTheme.typography.labelSmall, color = MutedSage, maxLines = 1)
                }
                Text("From ₹1.00", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium, color = TableEmerald)
            }
        }
    }
}

@Composable
private fun LiveRoomCard(
    room: GameRoom,
    isJoined: Boolean,
    onJoin: () -> Unit,
    onShareInvite: (String) -> Unit
) {
    val game = GameType.fromRaw(room.gameType)
    val code = room.inviteCode
    FeltCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = game.displayName.uppercase(),
                        color = ChampagneGoldBright,
                        containerColor = VoidObsidian
                    )
                    StatusPill(
                        text = room.status,
                        color = if (room.status == "PLAYING") TableEmerald else AmberWarn,
                        containerColor = if (room.status == "PLAYING") EmeraldContainer else AmberContainer
                    )
                    if (room.isPrivate) {
                        StatusPill(
                            text = "PRIVATE",
                            color = ChampagneGoldBright,
                            containerColor = VoidObsidian
                        )
                    }
                }
                Text(
                    room.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Host: ${room.hostName} • ${room.playerIds.size}/${room.maxPlayers} seats • Pot ${room.potCents.formatCurrency()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!code.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = "Private code", tint = ChampagneGold, modifier = Modifier.size(13.dp))
                        Text(
                            text = "CODE: $code",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        room.lastActionText,
                        style = MaterialTheme.typography.labelSmall,
                        color = TableEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!code.isNullOrBlank()) {
                    IconButton(onClick = { onShareInvite(code) }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share invite code", tint = TableEmerald)
                    }
                }
                Button(
                    onClick = onJoin,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isJoined) TableEmerald else ChampagneGold,
                        contentColor = VoidObsidian
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (isJoined) "Resume" else "Join", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun JoinByCodeDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Join Private Room", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter the 6-character invite code shared by your friend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                    label = { Text("Invite Code") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_room_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                modifier = Modifier.testTag("join_room_code_confirm")
            ) {
                Text("Join Room", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CreateTableDialog(
    onDismiss: () -> Unit,
    onCreate: (GameType, String, Long, Long, Boolean) -> Unit
) {
    var selectedGame by remember { mutableStateOf(GameType.RUMMY) }
    var title by remember { mutableStateOf("Gold Practice Room") }
    var stakeCents by remember { mutableLongStateOf(500L) }
    var seats by remember { mutableLongStateOf(4L) }
    var isPrivate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Host Practice Room", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Select Game", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    GameType.entries.take(2).forEach { game ->
                        StakeChip(
                            label = game.displayName,
                            selected = selectedGame == game,
                            onClick = { selectedGame = game },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    GameType.entries.drop(2).forEach { game ->
                        StakeChip(
                            label = game.displayName,
                            selected = selectedGame == game,
                            onClick = { selectedGame = game },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Room Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Entry Virtual Points", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(200L, 500L, 1000L).forEach { amt ->
                        StakeChip(
                            label = amt.formatCurrency().replace(".00", ""),
                            selected = stakeCents == amt,
                            onClick = { stakeCents = amt },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text("Max Players: $seats", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2L, 4L, 6L).forEach { cnt ->
                        StakeChip(
                            label = "$cnt",
                            selected = seats == cnt,
                            onClick = { seats = cnt },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Private Room", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Generates a shareable invite code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = { isPrivate = it },
                        modifier = Modifier.testTag("create_room_private_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(selectedGame, title, stakeCents, seats, isPrivate) },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian),
                modifier = Modifier.testTag("create_room_confirm_button")
            ) {
                Text(if (isPrivate) "Create Private" else "Open Room", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
