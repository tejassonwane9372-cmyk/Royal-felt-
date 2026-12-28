package com.example.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameRoom
import com.example.data.RoomEvent
import com.example.data.formatCurrency
import com.example.ui.FeltCard
import com.example.ui.GoldPrimaryButton
import com.example.ui.PlayingCardView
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

@Composable
fun AndarBaharGameScreen(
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
    var stakeCents by remember { mutableStateOf(initialStakeCents.coerceIn(100L, 2500L)) }
    var chosenSide by remember { mutableStateOf("ANDAR") }
    var joker by remember { mutableStateOf<PlayingCard?>(null) }
    var andarPile by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var baharPile by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var isDealing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Pick Andar (Inside) or Bahar (Outside), then deal the Joker!") }
    var wonLast by remember { mutableStateOf<Boolean?>(null) }

    fun dealGame() {
        if (isDealing || stakeCents > balanceCents) return
        isDealing = true
        wonLast = null
        andarPile = emptyList()
        baharPile = emptyList()
        scope.launch {
            val startMs = System.currentTimeMillis()
            val deck = CardEngine.createShuffledDeck("ab${System.currentTimeMillis()}")
            val target = deck.first()
            joker = target
            val rest = deck.drop(1)
            message = "Joker is ${target.rankLabel}${target.suit.symbol}! Dealing alternating cards..."
            delay(250)

            var winnerSide = "ANDAR"
            val andar = mutableListOf<PlayingCard>()
            val bahar = mutableListOf<PlayingCard>()
            for ((idx, card) in rest.withIndex()) {
                val side = if (idx % 2 == 0) "ANDAR" else "BAHAR"
                if (side == "ANDAR") andar.add(card) else bahar.add(card)
                andarPile = andar.toList()
                baharPile = bahar.toList()
                delay(140)
                if (card.rank == target.rank) {
                    winnerSide = side
                    break
                }
            }
            val won = winnerSide == chosenSide
            val payout = if (won) (stakeCents * 190L) / 100L else 0L
            wonLast = won
            isDealing = false
            message = if (won) {
                "Matched on $winnerSide! You won ${payout.formatCurrency()}."
            } else {
                "Matched on $winnerSide. Better luck next deal."
            }
            val duration = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(1L)
            onActionEvent("SHOW", "Andar Bahar: Joker ${target.rankLabel} hit on $winnerSide", stakeCents)
            onMatchFinished(
                stakeCents,
                payout,
                if (won) "WIN" else "LOSS",
                "Andar Bahar • Picked $chosenSide, hit $winnerSide",
                duration
            )
        }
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("andar_bahar_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IvoryText)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ANDAR BAHAR", style = MaterialTheme.typography.titleLarge, color = ChampagneGoldBright)
                    Text(
                        "Bal ${balanceCents.formatCurrency()} • 1.9x payout",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSage
                    )
                }
                StatusPill(
                    text = if (room != null) "LIVE" else "FAST",
                    color = TableEmerald,
                    containerColor = EmeraldContainer
                )
            }

            FeltCard(
                elevated = true,
                accentBorder = when (wonLast) {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("JOKER CARD", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    PlayingCardView(card = joker, faceDown = joker == null, cardWidth = 76.dp, cardHeight = 108.dp)
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                }
            }

            FeltCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Andar (${andarPile.size})", style = MaterialTheme.typography.labelLarge, color = TableEmerald)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        andarPile.takeLast(8).forEach { PlayingCardView(it, cardWidth = 48.dp, cardHeight = 68.dp) }
                    }
                    Text("Bahar (${baharPile.size})", style = MaterialTheme.typography.labelLarge, color = ChampagneGoldBright)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        baharPile.takeLast(8).forEach { PlayingCardView(it, cardWidth = 48.dp, cardHeight = 68.dp) }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("ANDAR" to "Andar (Inside)", "BAHAR" to "Bahar (Outside)").forEach { (key, label) ->
                    val selected = chosenSide == key
                    Surface(
                        onClick = { if (!isDealing) chosenSide = key },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) ChampagneGold else FeltSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) ChampagneGoldBright else FeltBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pick_${key.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                color = if (selected) VoidObsidian else IvoryText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(100L, 500L, 1000L, 2500L).forEach { amt ->
                    StakeChip(
                        label = amt.formatCurrency().replace(".00", ""),
                        selected = stakeCents == amt,
                        onClick = { if (!isDealing) stakeCents = amt },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            GoldPrimaryButton(
                text = if (isDealing) "Dealing..." else "Deal & Match (${stakeCents.formatCurrency()})",
                enabled = !isDealing && stakeCents <= balanceCents,
                onClick = { dealGame() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("andar_bahar_deal_button")
            )

            if (roomEvents.isNotEmpty()) {
                RoomEventsFeed(roomEvents)
            }
        }
    }
}
