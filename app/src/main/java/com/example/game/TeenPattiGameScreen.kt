package com.example.game

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.PlayingCardView
import com.example.ui.StatusPill
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBackground
import com.example.ui.theme.FeltSurfaceElevated
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian

@Composable
fun TeenPattiGameScreen(
    stakeCents: Long,
    balanceCents: Long,
    room: GameRoom?,
    roomEvents: List<RoomEvent>,
    onBack: () -> Unit,
    onActionEvent: (String, String, Long) -> Unit,
    onMatchFinished: (entryCents: Long, payoutCents: Long, result: String, detail: String, durationSec: Long) -> Unit
) {
    BackHandler(onBack = onBack)

    var startTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var playerCards by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var rivalCards by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var isSeen by remember { mutableStateOf(false) }
    var revealRival by remember { mutableStateOf(false) }
    var potCents by remember { mutableLongStateOf(stakeCents * 2L) }
    var investedCents by remember { mutableLongStateOf(stakeCents) }
    var roundNumber by remember { mutableIntStateOf(1) }
    var statusText by remember { mutableStateOf("Place boot & deal 3 cards to enter Teen Patti.") }
    var roundActive by remember { mutableStateOf(false) }
    var wonLast by remember { mutableStateOf<Boolean?>(null) }

    fun dealRound() {
        val deck = CardEngine.createShuffledDeck("tp${System.currentTimeMillis()}")
        playerCards = deck.take(3)
        rivalCards = deck.drop(3).take(3)
        isSeen = false
        revealRival = false
        investedCents = stakeCents
        potCents = stakeCents * 2L
        roundNumber = 1
        wonLast = null
        roundActive = true
        startTimeMs = System.currentTimeMillis()
        statusText = "Playing BLIND — tap See Cards or call Chaal."
        onActionEvent("BET", "Boot placed (${stakeCents.formatCurrency()}) • Round 1 started", stakeCents)
    }

    val playerEval = remember(playerCards) { if (playerCards.size == 3) CardEngine.evaluateTeenPatti(playerCards) else null }
    val rivalEval = remember(rivalCards) { if (rivalCards.size == 3) CardEngine.evaluateTeenPatti(rivalCards) else null }

    fun doShowdown() {
        val p = playerEval ?: return
        val r = rivalEval ?: return
        revealRival = true
        isSeen = true
        roundActive = false
        val cmp = p.compareTo(r)
        val won = cmp >= 0
        wonLast = won
        val payout = if (won) potCents else 0L
        statusText = if (won) {
            "You win ${potCents.formatCurrency()} with ${p.name} over ${r.name}!"
        } else {
            "Rival wins with ${r.name} over your ${p.name}."
        }
        val duration = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
        onActionEvent("SHOW", "Showdown: ${p.name} vs ${r.name}", 0L)
        onMatchFinished(
            investedCents,
            payout,
            if (won) "WIN" else "LOSS",
            "Teen Patti • ${p.name}",
            duration
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A241A), FeltBackground, VoidObsidian)))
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("teen_patti_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IvoryText)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TEEN PATTI", style = MaterialTheme.typography.titleLarge, color = ChampagneGoldBright)
                    Text(
                        "Boot ${stakeCents.formatCurrency()} • Bal ${balanceCents.formatCurrency()}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSage
                    )
                }
                StatusPill(
                    text = if (room != null) "LIVE" else "FLASH",
                    color = TableEmerald,
                    containerColor = EmeraldContainer
                )
            }

            // Center Pot & Rival Hand
            FeltCard(
                elevated = true,
                accentBorder = ChampagneGold.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("RIVAL SEAT", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (i in 0..2) {
                            PlayingCardView(
                                card = rivalCards.getOrNull(i),
                                faceDown = !revealRival,
                                cardWidth = 66.dp,
                                cardHeight = 94.dp
                            )
                        }
                    }
                    if (revealRival && rivalEval != null) {
                        Text(rivalEval.name, style = MaterialTheme.typography.labelLarge, color = IvoryText)
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("CENTER POT", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    Text(
                        text = potCents.formatCurrency(),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        color = ChampagneGoldBright
                    )
                    Text(
                        text = "Round $roundNumber • Your stake ${investedCents.formatCurrency()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSage
                    )
                }
            }

            // Player Hand
            FeltCard(
                accentBorder = when (wonLast) {
                    true -> TableEmerald
                    false -> RoyalRuby
                    null -> null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isSeen) "YOUR HAND (SEEN)" else "YOUR HAND (BLIND)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampagneGold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (i in 0..2) {
                            PlayingCardView(
                                card = playerCards.getOrNull(i),
                                faceDown = !isSeen,
                                cardWidth = 76.dp,
                                cardHeight = 108.dp
                            )
                        }
                    }
                    if (isSeen && playerEval != null) {
                        StatusPill(
                            text = playerEval.name,
                            color = if (wonLast == false) RoyalRuby else TableEmerald,
                            containerColor = FeltSurfaceElevated
                        )
                    }
                    Text(statusText, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                }
            }

            if (!roundActive) {
                GoldPrimaryButton(
                    text = if (balanceCents >= stakeCents) "Deal New Hand (${stakeCents.formatCurrency()})" else "Top Up Balance in Wallet",
                    enabled = balanceCents >= stakeCents,
                    onClick = { dealRound() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teen_patti_deal_button")
                )
            } else {
                val chaalAmount = if (isSeen) stakeCents else stakeCents / 2L
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            isSeen = true
                            statusText = "Cards revealed: ${playerEval?.name}. Call Chaal or Show."
                            onActionEvent("MOVE", "Turned SEEN", 0L)
                        },
                        enabled = !isSeen,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ChampagneGold),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("teen_patti_see_button")
                    ) {
                        Text("See Cards", color = ChampagneGoldBright, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            investedCents += chaalAmount
                            potCents += chaalAmount * 2L
                            roundNumber++
                            statusText = "Chaal +${chaalAmount.formatCurrency()} • Rival matched the pot."
                            onActionEvent("BET", "Chaal ${chaalAmount.formatCurrency()} (Pot ${potCents.formatCurrency()})", chaalAmount * 2L)
                        },
                        enabled = balanceCents >= investedCents + chaalAmount,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FeltSurfaceElevated, contentColor = IvoryText),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("teen_patti_chaal_button")
                    ) {
                        Text("Chaal ${chaalAmount.formatCurrency()}", fontWeight = FontWeight.Bold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            roundActive = false
                            revealRival = true
                            wonLast = false
                            statusText = "Packed hand. Rival takes the pot."
                            val duration = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
                            onMatchFinished(investedCents, 0L, "LOSS", "Teen Patti • Packed Round $roundNumber", duration)
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RoyalRuby.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("teen_patti_pack_button")
                    ) {
                        Text("Pack", color = RoyalRuby, fontWeight = FontWeight.Bold)
                    }
                    GoldPrimaryButton(
                        text = "Show (${potCents.formatCurrency()})",
                        onClick = { doShowdown() },
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("teen_patti_show_button")
                    )
                }
            }

            if (roomEvents.isNotEmpty()) {
                RoomEventsFeed(roomEvents)
            }
        }
    }
}
