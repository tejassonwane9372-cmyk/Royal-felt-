package com.example.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRoom
import com.example.data.RoomEvent
import com.example.data.formatCurrency
import com.example.ui.FeltCard
import com.example.ui.GoldPrimaryButton
import com.example.ui.PappuDieView
import com.example.ui.StakeChip
import com.example.ui.StatusPill
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBackground
import com.example.ui.theme.FeltBorder
import com.example.ui.theme.FeltSurfaceElevated
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun PappuGameScreen(
    initialStakeCents: Long,
    balanceCents: Long,
    room: GameRoom?,
    roomEvents: List<RoomEvent>,
    onBack: () -> Unit,
    onActionEvent: (String, String, Long) -> Unit,
    onMatchFinished: (entryCents: Long, payoutCents: Long, result: String, detail: String, durationSec: Long) -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val symbols = PappuSymbol.entries
    var chipCents by remember { mutableStateOf(initialStakeCents.coerceIn(100L, 1000L)) }
    var bets by remember { mutableStateOf<Map<PappuSymbol, Long>>(emptyMap()) }
    var diceResult by remember { mutableStateOf(List(6) { symbols[it % symbols.size] }) }
    var isRolling by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Tap any symbols on the board to place chips, then Shake & Roll 6 brass dice.") }
    var lastWon by remember { mutableStateOf<Boolean?>(null) }
    val shakeAngle = remember { Animatable(0f) }

    val totalBetCents = bets.values.sum()

    fun rollDice() {
        if (totalBetCents <= 0L || totalBetCents > balanceCents || isRolling) return
        isRolling = true
        lastWon = null
        scope.launch {
            val startMs = System.currentTimeMillis()
            repeat(8) { step ->
                diceResult = List(6) { symbols[Random.nextInt(symbols.size)] }
                shakeAngle.animateTo(if (step % 2 == 0) 9f else -9f, tween(55))
                delay(40)
            }
            shakeAngle.animateTo(0f, tween(90))
            val finalDice = List(6) { symbols[Random.nextInt(symbols.size)] }
            diceResult = finalDice

            var payout = 0L
            val hitSummaries = mutableListOf<String>()
            bets.forEach { (symbol, stake) ->
                val hits = finalDice.count { it == symbol }
                if (hits >= 2) {
                    val winForSymbol = stake * (hits + 1)
                    payout += winForSymbol
                    hitSummaries.add("${symbol.label} x$hits")
                }
            }
            val won = payout > 0L
            lastWon = won
            isRolling = false
            message = if (won) {
                "Matched ${hitSummaries.joinToString(", ")}! Payout ${payout.formatCurrency()}."
            } else {
                "No symbol appeared 2+ times on your stakes. Try another roll."
            }
            val duration = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(1L)
            onActionEvent("ROLL", "Rolled 6 dice • ${if (won) "Won ${payout.formatCurrency()}" else "House round"}", totalBetCents)
            onMatchFinished(
                totalBetCents,
                payout,
                if (won) "WIN" else "LOSS",
                "Pappu • ${if (hitSummaries.isNotEmpty()) hitSummaries.joinToString(", ") else "No hits"}",
                duration
            )
            bets = emptyMap()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF10241D), FeltBackground, VoidObsidian)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("pappu_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IvoryText)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PAPPU DICE", style = MaterialTheme.typography.titleLarge, color = ChampagneGoldBright)
                    Text(
                        "Bal ${balanceCents.formatCurrency()} • Bet ${totalBetCents.formatCurrency()}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSage
                    )
                }
                StatusPill(
                    text = if (room != null) "LIVE" else "6 DICE",
                    color = TableEmerald,
                    containerColor = EmeraldContainer
                )
            }

            // Dice Shaker Tray
            FeltCard(
                elevated = true,
                accentBorder = when (lastWon) {
                    true -> TableEmerald
                    false -> RoyalRuby
                    null -> ChampagneGold.copy(alpha = 0.4f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("BRASS DICE RESULT", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    Row(
                        modifier = Modifier.rotate(shakeAngle.value),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        diceResult.forEach { sym ->
                            PappuDieView(symbol = sym, size = 48.dp)
                        }
                    }
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                }
            }

            // Chip Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(100L, 200L, 500L, 1000L).forEach { value ->
                    StakeChip(
                        label = value.formatCurrency().replace(".00", ""),
                        selected = chipCents == value,
                        onClick = { chipCents = value },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2x3 Traditional Board
            symbols.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { symbol ->
                        val betAmount = bets[symbol] ?: 0L
                        val matches = diceResult.count { it == symbol }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (betAmount > 0L) FeltSurfaceElevated else Color(0xFF101B16),
                            border = BorderStroke(
                                width = if (betAmount > 0L) 2.dp else 1.dp,
                                color = if (betAmount > 0L) ChampagneGold else FeltBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(104.dp)
                                .clickable(enabled = !isRolling) {
                                    if (totalBetCents + chipCents <= balanceCents) {
                                        bets = bets + (symbol to (betAmount + chipCents))
                                    }
                                }
                                .testTag("pappu_symbol_${symbol.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(symbol.label, style = MaterialTheme.typography.labelLarge, color = IvoryText)
                                    Text(
                                        text = "Last: $matches",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (matches >= 2) TableEmerald else MutedSage
                                    )
                                }
                                Text(
                                    text = symbol.glyph,
                                    fontSize = 34.sp,
                                    color = if (symbol.isRed) RoyalRuby else ChampagneGoldBright
                                )
                                Text(
                                    text = if (betAmount > 0L) "Stake ${betAmount.formatCurrency()}" else "Tap to bet",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (betAmount > 0L) TableEmerald else MutedSage
                                )
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { if (!isRolling) bets = emptyMap() },
                    shape = RoundedCornerShape(14.dp),
                    color = FeltSurfaceElevated,
                    border = BorderStroke(1.dp, FeltBorder),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Clear", color = MutedSage, fontWeight = FontWeight.Bold)
                    }
                }
                GoldPrimaryButton(
                    text = if (isRolling) "Rolling..." else "Shake & Roll (${totalBetCents.formatCurrency()})",
                    enabled = totalBetCents > 0L && totalBetCents <= balanceCents && !isRolling,
                    onClick = { rollDice() },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("pappu_roll_button")
                )
            }

            Text(
                text = "Payouts: 2 matches = 3x • 3 matches = 4x • 4+ matches = up to 7x per symbol staked.",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSage
            )

            if (roomEvents.isNotEmpty()) {
                RoomEventsFeed(roomEvents)
            }
        }
    }
}
