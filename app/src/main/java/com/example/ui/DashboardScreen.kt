package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.ReportProblem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameType
import com.example.data.LeaderboardEntry
import com.example.data.MatchRecord
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatCurrency
import com.example.data.formatPoints
import com.example.data.formatShortDate
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBorder
import com.example.ui.theme.FeltSurface
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.RubyContainer
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    matchesState: UiState<List<MatchRecord>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String = "",
    onOpenWallet: () -> Unit,
    onSubmitDispute: (MatchRecord, String, String) -> Unit
) {
    var disputeTarget by remember { mutableStateOf<MatchRecord?>(null) }
    var showLeaderboard by remember { mutableStateOf(false) }
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val leaderboard = (leaderboardState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TopBalanceHeader(
                title = if (showLeaderboard) "Leaderboard" else "Analytics",
                subtitle = if (showLeaderboard) "Top practice players • Virtual points" else "Points, streaks & match history",
                balanceCents = profile?.balanceCents ?: 0L,
                isKycVerified = profile?.kycStatus == "VERIFIED",
                onWalletClick = onOpenWallet
            )
        }

        // Segmented Toggle: Stats & History | Leaderboard
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StakeChip(
                    label = "Stats & History",
                    selected = !showLeaderboard,
                    onClick = { showLeaderboard = false },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_tab_stats")
                )
                StakeChip(
                    label = "Leaderboard",
                    selected = showLeaderboard,
                    onClick = { showLeaderboard = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_tab_leaderboard")
                )
            }
        }

        if (showLeaderboard) {
            if (leaderboardState is UiState.Loading) {
                items(4) {
                    GlassShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp),
                        cornerRadius = 16.dp
                    )
                }
            } else if (leaderboard.isEmpty()) {
                item {
                    FeltCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(32.dp))
                            Text("Rankings warming up", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Complete a practice Rummy match to appear on the Royal Felt leaderboard.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(leaderboard, key = { _, e -> e.userId }) { idx, entry ->
                    LeaderboardRowCard(
                        rank = idx + 1,
                        entry = entry,
                        isCurrentUser = entry.userId == currentUserId
                    )
                }
            }
        } else {

        // KPI Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "TOTAL EARNED",
                    value = (profile?.totalEarnedCents ?: 0L).formatCurrency(),
                    accent = TableEmerald,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "TOTAL WAGERED",
                    value = (profile?.totalWageredCents ?: 0L).formatCurrency(),
                    accent = ChampagneGoldBright,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "WIN RATE",
                    value = "${profile?.winRatePercent ?: 0}%",
                    accent = TableEmerald,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "WIN STREAK",
                    value = "${profile?.winStreak ?: 0} wins",
                    accent = ChampagneGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Win Rate Ring & Cumulative P&L Chart
        item {
            FeltCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val winRate = (profile?.winRatePercent ?: 0) / 100f
                    Canvas(modifier = Modifier.size(92.dp)) {
                        val stroke = 10.dp.toPx()
                        drawArc(
                            color = FeltBorder,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke)
                        )
                        drawArc(
                            color = TableEmerald,
                            startAngle = -90f,
                            sweepAngle = (winRate.coerceIn(0f, 1f) * 360f).coerceAtLeast(4f),
                            useCenter = false,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Session Performance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "${profile?.matchesWon ?: 0} won of ${profile?.matchesPlayed ?: 0} matches",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (matches.size >= 2) {
                            NetEarningsSparkline(matches.reversed().map { it.netCents })
                        } else {
                            Text(
                                "Play 2+ matches to chart your net curve.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Match History", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }

        if (matches.isEmpty()) {
            item {
                FeltCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(30.dp))
                        Text("No completed matches yet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Jump into Rummy, Teen Patti, Pappu, or Andar Bahar to track virtual points here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(matches, key = { it.id }) { match ->
                MatchHistoryCard(match = match, onDispute = { disputeTarget = match })
            }
        }
        }
    }

    disputeTarget?.let { target ->
        DisputeDialog(
            match = target,
            onDismiss = { disputeTarget = null },
            onSubmit = { reason, desc ->
                disputeTarget = null
                onSubmitDispute(target, reason, desc)
            }
        )
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean
) {
    val podiumColor = when (rank) {
        1 -> ChampagneGoldBright
        2 -> Color(0xFFD5DCE2)
        3 -> Color(0xFFC98A55)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    FeltCard(
        elevated = rank <= 3 || isCurrentUser,
        accentBorder = when {
            isCurrentUser -> TableEmerald.copy(alpha = 0.75f)
            rank == 1 -> ChampagneGold
            else -> null
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (rank <= 3) podiumColor.copy(alpha = 0.2f) else FeltBorder.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (rank <= 3) "#$rank" else "$rank",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = podiumColor
                )
            }
            PlayerAvatar(entry.displayName, size = 40.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    if (isCurrentUser) {
                        StatusPill(text = "YOU", color = TableEmerald, containerColor = EmeraldContainer)
                    }
                }
                Text(
                    text = "${entry.matchesWon}/${entry.matchesPlayed} wins • ${entry.winRatePercent}% • ${entry.winStreak} streak",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.totalEarnedCents.formatPoints(),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (rank == 1) ChampagneGoldBright else TableEmerald
                )
                Text("PRACTICE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NetEarningsSparkline(values: List<Long>) {
    val cumulative = remember(values) {
        var acc = 0L
        values.map { acc += it; acc.toFloat() }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        if (cumulative.size < 2) return@Canvas
        val minVal = cumulative.minOrNull() ?: 0f
        val maxVal = cumulative.maxOrNull() ?: 1f
        val range = (maxVal - minVal).coerceAtLeast(100f)
        val path = Path()
        cumulative.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (cumulative.size - 1)) * size.width
            val y = size.height - ((v - minVal) / range) * (size.height - 6.dp.toPx()) - 3.dp.toPx()
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = if (cumulative.last() >= 0f) TableEmerald else RoyalRuby,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun MatchHistoryCard(match: MatchRecord, onDispute: () -> Unit) {
    val won = match.result == "WIN"
    FeltCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${GameType.fromRaw(match.gameType).displayName} • ${match.createdAt.formatShortDate()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )
                    Text(match.scoreDetail, style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (match.netCents >= 0) "+" else ""}${match.netCents.formatCurrency()}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (won) TableEmerald else RoyalRuby
                    )
                    StatusPill(
                        text = match.result,
                        color = if (won) TableEmerald else RoyalRuby,
                        containerColor = if (won) EmeraldContainer else RubyContainer
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Entry ${match.entryFeeCents.formatCurrency()} • ${match.durationSeconds}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage
                )
                OutlinedButton(
                    onClick = onDispute,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dispute_match_button")
                ) {
                    Icon(Icons.Filled.ReportProblem, contentDescription = "Dispute", tint = ChampagneGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Dispute", color = ChampagneGoldBright, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DisputeDialog(
    match: MatchRecord,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var reason by remember { mutableStateOf("Connection drop") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FeltSurface,
        title = { Text("Open Match Dispute", color = ChampagneGoldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${GameType.fromRaw(match.gameType).displayName} • Requested refund ${match.entryFeeCents.formatCurrency()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSage
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(80) },
                    label = { Text("Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Details (min 10 chars)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason, description) },
                enabled = reason.trim().length >= 3 && description.trim().length >= 10,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = VoidObsidian)
            ) {
                Text("Submit Ticket", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSage) }
        }
    )
}
