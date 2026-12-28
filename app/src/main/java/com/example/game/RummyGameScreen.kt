package com.example.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GameRoom
import com.example.data.RoomEvent
import com.example.data.formatCurrency
import com.example.ui.FeltCard
import com.example.ui.GoldPrimaryButton
import com.example.ui.PlayerAvatar
import com.example.ui.StatusPill
import com.example.ui.theme.AmberWarn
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
import com.example.ui.theme.RubyContainer
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun RummyGameScreen(
    stakeCents: Long,
    balanceCents: Long,
    room: GameRoom?,
    roomEvents: List<RoomEvent>,
    onBack: () -> Unit,
    onActionEvent: (String, String, Long) -> Unit,
    onMatchFinished: (payoutCents: Long, result: String, detail: String, durationSec: Long) -> Unit
) {
    BackHandler(onBack = onBack)

    var gameState by remember { mutableStateOf(RummyGameState(stakeCents = stakeCents)) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var nextRoundId by remember { mutableIntStateOf(1) }
    var reportedRoundId by remember { mutableIntStateOf(-1) }
    var soundEnabled by remember { mutableStateOf(true) }
    var turnSecondsLeft by remember { mutableIntStateOf(30) }
    var botIndex by remember { mutableIntStateOf(0) }
    var botDifficulty by remember { mutableStateOf(BotDifficulty.SMART) }
    var botThinkingText by remember { mutableStateOf("") }
    var undoStack by remember { mutableStateOf<List<List<MeldGroup>>>(emptyList()) }
    var floatingEmoji by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var activityFeed by remember {
        mutableStateOf(
            listOf(
                RummyActivityItem(
                    sender = RummyEngine.BOT_PERSONAS.first().name,
                    isBot = true,
                    text = "Table ready! Deal a hand when you're set.",
                    timeLabel = formatActivityTime()
                )
            )
        )
    }

    val coroutineScope = rememberCoroutineScope()
    val feedback = rememberGameFeedback(soundEnabled)
    val currentBot = RummyEngine.BOT_PERSONAS[botIndex % RummyEngine.BOT_PERSONAS.size]

    fun pushUndoSnapshot() {
        undoStack = (listOf(gameState.playerGroups) + undoStack).take(12)
    }

    fun appendActivity(sender: String, isBot: Boolean, text: String) {
        val entry = RummyActivityItem(
            sender = sender,
            isBot = isBot,
            text = text,
            timeLabel = formatActivityTime()
        )
        activityFeed = (listOf(entry) + activityFeed).take(8)
    }

    fun triggerEmoji(emoji: String) {
        feedback.play(FeedbackCue.CARD_TAP)
        floatingEmoji = System.currentTimeMillis() to emoji
        appendActivity("You", false, emoji)
        onActionEvent("CHAT", emoji, 0L)
        coroutineScope.launch {
            delay(1600L)
            if (floatingEmoji?.second == emoji) floatingEmoji = null
        }
    }

    val validation = remember(gameState.playerGroups, gameState.wildJokerRank) {
        RummyEngine.validateGroups(gameState.playerGroups, gameState.wildJokerRank)
    }

    // Preview validation if the currently selected single card is placed in the Finish Slot
    val finishPreviewValid = remember(gameState, selectedIds) {
        if (gameState.phase == RummyPhase.PLAYER_DISCARD && selectedIds.size == 1) {
            val (rem, _) = RummyEngine.removeCardFromGroups(gameState.playerGroups, selectedIds.first())
            RummyEngine.validateGroups(rem, gameState.wildJokerRank).isValid
        } else {
            gameState.phase == RummyPhase.PLAYER_DRAW &&
                gameState.playerCardCount == RummyEngine.HAND_SIZE &&
                validation.isValid
        }
    }

    // Guarantee onMatchFinished fires exactly once per finished round (including bot declarations)
    LaunchedEffect(gameState.phase, gameState.roundId) {
        if (gameState.phase == RummyPhase.FINISHED &&
            gameState.roundId > 0 &&
            reportedRoundId != gameState.roundId
        ) {
            reportedRoundId = gameState.roundId
            feedback.play(if (gameState.lastResult == "WIN") FeedbackCue.WIN else FeedbackCue.LOSS)
            val duration = ((System.currentTimeMillis() - gameState.startedAtMs) / 1000L).coerceAtLeast(1L)
            val result = gameState.lastResult ?: "LOSS"
            val detail = "Rummy R${gameState.roundId} vs ${currentBot.name} (BOT) • ${gameState.lastPlayerPoints} vs ${gameState.lastOpponentPoints} pts"
            onMatchFinished(gameState.lastPayoutCents, result, detail, duration)
            appendActivity(
                sender = currentBot.name,
                isBot = true,
                text = if (result == "WIN") {
                    "Well played! You won ${gameState.lastPayoutCents.formatCurrency()}."
                } else {
                    "Round finished (${gameState.lastPlayerPoints} pts). Rematch?"
                }
            )
        }
    }

    val isPlayable = gameState.phase == RummyPhase.PLAYER_DRAW || gameState.phase == RummyPhase.PLAYER_DISCARD
    val isBotTurn = gameState.phase == RummyPhase.AI_TURN

    // Animated realistic bot thinking turn
    LaunchedEffect(gameState.phase, gameState.turnNumber) {
        if (gameState.phase == RummyPhase.AI_TURN) {
            val totalDelay = Random.nextLong(
                botDifficulty.thinkingMs.first,
                botDifficulty.thinkingMs.last + 1L
            )
            val stepDelay = totalDelay / 3L
            botThinkingText = "${currentBot.name} is checking open discard..."
            delay(stepDelay)
            botThinkingText = "${currentBot.name} is evaluating sequences..."
            delay(stepDelay)
            botThinkingText = "${currentBot.name} is choosing a discard..."
            delay(stepDelay)

            val beforeReshuffles = gameState.reshuffleCount
            val updated = RummyEngine.runAiTurn(
                state = gameState,
                difficulty = botDifficulty,
                botName = currentBot.name
            )
            botThinkingText = ""
            gameState = updated

            if (updated.reshuffleCount > beforeReshuffles) {
                appendActivity("Table", true, "Closed deck reshuffled from discard pile.")
            }
            if (updated.phase == RummyPhase.FINISHED) {
                appendActivity(currentBot.name, true, "Declared a valid show!")
                feedback.play(FeedbackCue.LOSS)
            } else {
                appendActivity(currentBot.name, true, updated.opponentLastAction)
                feedback.play(FeedbackCue.CARD_TAP)
            }
            onActionEvent("BOT", "${currentBot.name}: ${updated.opponentLastAction}", 0L)
        }
    }

    // Live 30-second turn timer with automatic timeout protection (pauses during bot turn)
    LaunchedEffect(gameState.phase, gameState.turnNumber) {
        if (isPlayable) {
            turnSecondsLeft = 30
            while (turnSecondsLeft > 0) {
                delay(1000L)
                turnSecondsLeft -= 1
                if (turnSecondsLeft in 1..5) {
                    feedback.play(FeedbackCue.TICK)
                }
            }
            if (gameState.phase == RummyPhase.PLAYER_DRAW) {
                val updated = RummyEngine.drawFromClosed(gameState)
                if (updated !== gameState) {
                    gameState = updated.copy(statusMessage = "Timer expired — auto-drew from Closed Deck.")
                    selectedIds = emptySet()
                    appendActivity("You", false, "Timer expired — auto-drew from Closed Deck.")
                    feedback.play(FeedbackCue.ACTION)
                }
            } else if (gameState.phase == RummyPhase.PLAYER_DISCARD) {
                val allCards = gameState.playerGroups.flatMap { it.cards }
                val autoDiscard = allCards
                    .filterNot { RummyEngine.isWildJoker(it, gameState.wildJokerRank) }
                    .maxByOrNull { RummyEngine.cardPoints(it, gameState.wildJokerRank) }
                    ?: allCards.firstOrNull()
                if (autoDiscard != null) {
                    gameState = RummyEngine.playerDiscardCard(gameState, autoDiscard.id, currentBot.name)
                    selectedIds = emptySet()
                    appendActivity("You", false, "Auto-discarded ${RummyEngine.cardLabel(autoDiscard)}.")
                    feedback.play(FeedbackCue.ACTION)
                }
            }
        }
    }

    val rivalShowdownMelds = remember(gameState.phase, gameState.opponentHand, gameState.wildJokerRank) {
        if (gameState.phase == RummyPhase.FINISHED && gameState.opponentHand.isNotEmpty()) {
            RummyEngine.validateGroups(
                RummyEngine.autoGroupBestMelds(gameState.opponentHand, gameState.wildJokerRank),
                gameState.wildJokerRank
            ).groupEvaluations
        } else {
            emptyList()
        }
    }

    // Clear undo history whenever turn/phase shifts so card counts always match
    LaunchedEffect(gameState.phase, gameState.turnNumber) {
        undoStack = emptyList()
    }

    fun startNewRound() {
        val roundId = nextRoundId++
        selectedIds = emptySet()
        undoStack = emptyList()
        botThinkingText = ""
        gameState = RummyEngine.dealNewRound(stakeCents = stakeCents, roundId = roundId)
        feedback.play(FeedbackCue.DEAL)
        val wildLabel = gameState.wildJokerCard?.rankLabel ?: "?"
        appendActivity("Table", true, "Round $roundId dealt vs ${currentBot.name} (${botDifficulty.label}). Wild: $wildLabel.")
        appendActivity(currentBot.name, true, "Good luck! Let's see your best melds.")
        onActionEvent("MOVE", "Dealt 13-card double-deck hand (Wild: $wildLabel)", 0L)
    }

    fun toggleSelection(cardId: String) {
        feedback.play(FeedbackCue.CARD_TAP)
        selectedIds = if (selectedIds.contains(cardId)) selectedIds - cardId else selectedIds + cardId
    }

    fun sendQuickChat(message: String) {
        feedback.play(FeedbackCue.CARD_TAP)
        appendActivity("You", false, message)
        onActionEvent("CHAT", message, 0L)
        val replyingBot = currentBot.name
        coroutineScope.launch {
            delay(Random.nextLong(650L, 1100L))
            val reply = RummyEngine.botReplyForQuickChat(replyingBot, message)
            appendActivity(replyingBot, true, reply)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0C261D), FeltBackground, VoidObsidian))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("rummy_back_button")) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to lobby",
                        tint = IvoryText
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "POINTS RUMMY",
                        style = MaterialTheme.typography.titleLarge,
                        color = ChampagneGoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Stake ${stakeCents.formatCurrency()} • Bal ${balanceCents.formatCurrency()}" +
                            if (gameState.turnNumber > 0) " • T${gameState.turnNumber}" else "",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = { soundEnabled = !soundEnabled },
                        modifier = Modifier.testTag("rummy_sound_toggle")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Mute table sounds" else "Unmute table sounds",
                            tint = if (soundEnabled) ChampagneGold else MutedSage
                        )
                    }
                    StatusPill(
                        text = if (room != null) "LIVE" else "BOT",
                        color = if (room != null) TableEmerald else ChampagneGold,
                        containerColor = if (room != null) EmeraldContainer else FeltSurfaceElevated
                    )
                }
            }

            // Realistic Bot Rival Card
            FeltCard(
                accentBorder = if (isBotTurn) ChampagneGold else FeltBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayerAvatar(name = currentBot.name, size = 40.dp, accent = ChampagneGold)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentBot.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IvoryText,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusPill(
                                    text = "BOT",
                                    color = ChampagneGoldBright,
                                    containerColor = VoidObsidian
                                )
                            }
                            Text(
                                text = if (isBotTurn && botThinkingText.isNotEmpty()) {
                                    botThinkingText
                                } else {
                                    "${currentBot.style} • ${currentBot.winRate}% WR • ${gameState.opponentHand.size} cards"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBotTurn) ChampagneGold else MutedSage,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isBotTurn) {
                                Text(
                                    text = gameState.opponentLastAction,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        StatusPill(
                            text = when (gameState.phase) {
                                RummyPhase.PLAYER_DRAW -> "DRAW"
                                RummyPhase.PLAYER_DISCARD -> "DISCARD"
                                RummyPhase.AI_TURN -> "THINKING"
                                RummyPhase.FINISHED -> gameState.lastResult ?: "DONE"
                                RummyPhase.IDLE -> botDifficulty.label.uppercase(Locale.US)
                            },
                            color = when (gameState.phase) {
                                RummyPhase.PLAYER_DRAW, RummyPhase.PLAYER_DISCARD -> TableEmerald
                                RummyPhase.FINISHED -> if (gameState.lastResult == "WIN") TableEmerald else RoyalRuby
                                else -> ChampagneGold
                            },
                            containerColor = when (gameState.phase) {
                                RummyPhase.PLAYER_DRAW, RummyPhase.PLAYER_DISCARD -> EmeraldContainer
                                RummyPhase.FINISHED -> if (gameState.lastResult == "WIN") EmeraldContainer else RubyContainer
                                else -> FeltSurfaceElevated
                            }
                        )
                    }

                    if (isBotTurn) {
                        LinearProgressIndicator(
                            color = ChampagneGold,
                            trackColor = FeltSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                    }

                    // Switch Bot Persona & Difficulty when between rounds
                    if (!isPlayable && !isBotTurn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BotDifficulty.entries.forEach { diff ->
                                val selected = botDifficulty == diff
                                Surface(
                                    onClick = {
                                        botDifficulty = diff
                                        feedback.play(FeedbackCue.CARD_TAP)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) ChampagneGold.copy(alpha = 0.2f) else FeltSurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) ChampagneGold else FeltBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("rummy_bot_diff_${diff.name.lowercase(Locale.US)}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = diff.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) ChampagneGoldBright else MutedSage
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = {
                                    botIndex = (botIndex + 1) % RummyEngine.BOT_PERSONAS.size
                                    val nextBot = RummyEngine.BOT_PERSONAS[botIndex]
                                    feedback.play(FeedbackCue.CARD_TAP)
                                    appendActivity(nextBot.name, true, "Joined table (${nextBot.style}).")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = FeltSurfaceElevated,
                                border = BorderStroke(1.dp, FeltBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("rummy_switch_bot_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = "Switch bot player",
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Table Status & Deck Row
            FeltCard(
                elevated = true,
                accentBorder = when {
                    gameState.phase == RummyPhase.FINISHED && gameState.lastResult == "WIN" -> TableEmerald
                    gameState.phase == RummyPhase.FINISHED -> RoyalRuby
                    else -> ChampagneGold.copy(alpha = 0.35f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Match Pot & Live Turn Timer
                    val potCents = stakeCents * 2L
                    val winPayoutCents = (stakeCents * 185L) / 100L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pot ${potCents.formatCurrency()} • Win ${winPayoutCents.formatCurrency()} (7.5% fee)",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        if (isPlayable) {
                            val timerColor = when {
                                turnSecondsLeft <= 5 -> RoyalRuby
                                turnSecondsLeft <= 10 -> AmberWarn
                                else -> TableEmerald
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = "Turn timer",
                                    tint = timerColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${turnSecondsLeft}s",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = timerColor
                                )
                            }
                        }
                    }
                    if (isPlayable) {
                        LinearProgressIndicator(
                            progress = { (turnSecondsLeft / 30f).coerceIn(0f, 1f) },
                            color = when {
                                turnSecondsLeft <= 5 -> RoyalRuby
                                turnSecondsLeft <= 10 -> AmberWarn
                                else -> TableEmerald
                            },
                            trackColor = FeltSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                    }
                    RummyDeckRow(
                        state = gameState,
                        onDrawClosed = {
                            val beforeReshuffles = gameState.reshuffleCount
                            val updated = RummyEngine.drawFromClosed(gameState)
                            if (updated !== gameState) {
                                gameState = updated
                                selectedIds = emptySet()
                                feedback.play(FeedbackCue.ACTION)
                                if (updated.reshuffleCount > beforeReshuffles) {
                                    appendActivity("Table", true, "Closed deck reshuffled.")
                                }
                                appendActivity("You", false, "Drew from Closed Deck.")
                                onActionEvent("MOVE", "Drew from closed deck", 0L)
                            }
                        },
                        onDrawOpen = {
                            val updated = RummyEngine.drawFromOpen(gameState)
                            gameState = updated
                            if (updated.phase == RummyPhase.PLAYER_DISCARD) {
                                selectedIds = emptySet()
                                feedback.play(FeedbackCue.ACTION)
                                val picked = updated.playerGroups.lastOrNull()?.cards?.lastOrNull()
                                val label = picked?.let { RummyEngine.cardLabel(it) } ?: "card"
                                appendActivity("You", false, "Picked $label from Open Pile.")
                                onActionEvent("MOVE", "Picked $label from open pile", 0L)
                            } else {
                                feedback.play(FeedbackCue.LOSS)
                            }
                        }
                    )
                    Text(
                        text = gameState.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IvoryText
                    )
                }
            }

            // Showdown Summary when Finished
            AnimatedVisibility(visible = gameState.phase == RummyPhase.FINISHED) {
                FeltCard(
                    elevated = true,
                    accentBorder = if (gameState.lastResult == "WIN") TableEmerald else RoyalRuby,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (gameState.lastResult == "WIN") "VICTORY • VALID SHOW" else "ROUND OVER",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (gameState.lastResult == "WIN") TableEmerald else RoyalRuby
                            )
                            Text(
                                text = "Payout ${gameState.lastPayoutCents.formatCurrency()}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = ChampagneGoldBright
                            )
                        }
                        Text(
                            text = "You: ${gameState.lastPlayerPoints} pts  •  ${currentBot.name}: ${gameState.lastOpponentPoints} pts",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = IvoryText
                        )
                        if (rivalShowdownMelds.isNotEmpty()) {
                            Text(
                                text = "${currentBot.name}'s Hand Reveal (BOT)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold
                            )
                            rivalShowdownMelds.forEach { eval ->
                                MeldGroupTray(
                                    evaluation = eval,
                                    wildJokerRank = gameState.wildJokerRank,
                                    selectedIds = emptySet(),
                                    interactive = false,
                                    onCardToggle = {}
                                )
                            }
                        }
                    }
                }
            }

            // Live Meld Checklist & Grouped Hand Board
            if (gameState.playerGroups.isNotEmpty()) {
                FeltCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "YOUR HAND (${gameState.playerCardCount})",
                                style = MaterialTheme.typography.labelLarge,
                                color = ChampagneGoldBright
                            )
                            if (selectedIds.isNotEmpty()) {
                                Text(
                                    text = "${selectedIds.size} selected",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TableEmerald
                                )
                            }
                        }

                        MeldValidationChecklist(validation = validation)

                        Text(
                            text = "Tip: Drag cards left/right to reorder, or tap to select & group.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage
                        )

                        AnimatedVisibility(visible = floatingEmoji != null) {
                            floatingEmoji?.let { (_, emoji) ->
                                Surface(
                                    color = EmeraldContainer,
                                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$emoji  Table Reaction",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampagneGoldBright,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        validation.groupEvaluations.forEach { eval ->
                            MeldGroupTray(
                                evaluation = eval,
                                wildJokerRank = gameState.wildJokerRank,
                                selectedIds = selectedIds,
                                interactive = isPlayable,
                                onCardToggle = ::toggleSelection,
                                onReorderCard = { groupId, cardId, delta ->
                                    pushUndoSnapshot()
                                    val reordered = RummyEngine.reorderCardInGroup(
                                        gameState.playerGroups, groupId, cardId, delta
                                    )
                                    gameState = gameState.copy(playerGroups = reordered)
                                    feedback.play(FeedbackCue.CARD_TAP)
                                }
                            )
                        }
                    }
                }
            }

            // Action Controls
            if (!isPlayable && !isBotTurn) {
                GoldPrimaryButton(
                    text = if (balanceCents >= stakeCents) {
                        if (gameState.phase == RummyPhase.FINISHED) "Deal Next Hand (${stakeCents.formatCurrency()})"
                        else "Deal Hand vs ${currentBot.name} (${stakeCents.formatCurrency()})"
                    } else {
                        "Insufficient Balance — Top Up in Wallet"
                    },
                    enabled = balanceCents >= stakeCents,
                    onClick = ::startNewRound,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rummy_deal_button")
                )
            } else if (isBotTurn) {
                FeltCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = "Bot taking turn",
                            tint = ChampagneGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = botThinkingText.ifEmpty { "${currentBot.name} is making a move..." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChampagneGoldBright,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Row 1: Group, Auto-Arrange, Undo + Quick Sort & Reactions Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pushUndoSnapshot()
                            val updatedGroups = RummyEngine.groupSelectedCards(gameState.playerGroups, selectedIds)
                            gameState = gameState.copy(playerGroups = updatedGroups)
                            selectedIds = emptySet()
                            feedback.play(FeedbackCue.ACTION)
                        },
                        enabled = selectedIds.size >= 2,
                        border = BorderStroke(
                            1.dp,
                            if (selectedIds.size >= 2) ChampagneGold else FeltBorder
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rummy_group_button")
                    ) {
                        Icon(
                            Icons.Filled.Layers,
                            contentDescription = "Group selected cards",
                            tint = if (selectedIds.size >= 2) ChampagneGoldBright else MutedSage,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (selectedIds.size >= 2) "Group (${selectedIds.size})" else "Group",
                            color = if (selectedIds.size >= 2) IvoryText else MutedSage,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            pushUndoSnapshot()
                            val allCards = gameState.playerGroups.flatMap { it.cards }
                            val sorted = RummyEngine.autoGroupBestMelds(allCards, gameState.wildJokerRank)
                            gameState = gameState.copy(playerGroups = sorted)
                            selectedIds = emptySet()
                            feedback.play(FeedbackCue.DEAL)
                        },
                        border = BorderStroke(1.dp, FeltBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rummy_auto_sort_button")
                    ) {
                        Icon(
                            Icons.Filled.AutoFixHigh,
                            contentDescription = "Auto-arrange melds",
                            tint = ChampagneGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Auto", color = IvoryText, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val previous = undoStack.firstOrNull() ?: return@OutlinedButton
                            undoStack = undoStack.drop(1)
                            if (previous.sumOf { it.cards.size } == gameState.playerCardCount) {
                                gameState = gameState.copy(playerGroups = previous)
                                selectedIds = emptySet()
                                feedback.play(FeedbackCue.CARD_TAP)
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        border = BorderStroke(1.dp, if (undoStack.isNotEmpty()) TableEmerald else FeltBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp)
                            .testTag("rummy_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo last move",
                            tint = if (undoStack.isNotEmpty()) TableEmerald else MutedSage,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("Undo", color = if (undoStack.isNotEmpty()) IvoryText else MutedSage, maxLines = 1)
                    }

                    if (selectedIds.isNotEmpty()) {
                        Surface(
                            onClick = { selectedIds = emptySet() },
                            shape = RoundedCornerShape(12.dp),
                            color = FeltSurfaceElevated,
                            border = BorderStroke(1.dp, FeltBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("rummy_clear_selection_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Clear,
                                    contentDescription = "Clear card selection",
                                    tint = MutedSage,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Sort by Suit / Value + Emoji Reactions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            pushUndoSnapshot()
                            val sorted = RummyEngine.sortGroupsBySuit(gameState.playerGroups, gameState.wildJokerRank)
                            gameState = gameState.copy(playerGroups = sorted)
                            selectedIds = emptySet()
                            feedback.play(FeedbackCue.CARD_TAP)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = FeltSurfaceElevated,
                        border = BorderStroke(1.dp, FeltBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rummy_sort_suit_button")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("Sort Suit", style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                        }
                    }
                    Surface(
                        onClick = {
                            pushUndoSnapshot()
                            val sorted = RummyEngine.sortGroupsByValue(gameState.playerGroups, gameState.wildJokerRank)
                            gameState = gameState.copy(playerGroups = sorted)
                            selectedIds = emptySet()
                            feedback.play(FeedbackCue.CARD_TAP)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = FeltSurfaceElevated,
                        border = BorderStroke(1.dp, FeltBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rummy_sort_value_button")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("Sort Value", style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                        }
                    }
                    listOf("🔥", "👏", "😎", "🎉", "♠️").forEach { emoji ->
                        Surface(
                            onClick = { triggerEmoji(emoji) },
                            shape = RoundedCornerShape(10.dp),
                            color = FeltSurfaceElevated,
                            border = BorderStroke(1.dp, FeltBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }

                // Row 2: Discard & Declare Show
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val canDiscard = gameState.phase == RummyPhase.PLAYER_DISCARD && selectedIds.size == 1
                    val canDeclare = (gameState.phase == RummyPhase.PLAYER_DISCARD && selectedIds.size == 1) ||
                        (gameState.phase == RummyPhase.PLAYER_DRAW && gameState.playerCardCount == RummyEngine.HAND_SIZE && validation.isValid)

                    Button(
                        onClick = {
                            val cardId = selectedIds.firstOrNull() ?: return@Button
                            val discarded = gameState.playerGroups.flatMap { it.cards }.firstOrNull { it.id == cardId }
                            val updated = RummyEngine.playerDiscardCard(gameState, cardId, currentBot.name)
                            gameState = updated
                            selectedIds = emptySet()
                            feedback.play(FeedbackCue.ACTION)
                            if (discarded != null) {
                                val label = RummyEngine.cardLabel(discarded)
                                appendActivity("You", false, "Discarded $label.")
                                onActionEvent("MOVE", "Discarded $label", 0L)
                            }
                        },
                        enabled = canDiscard,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FeltSurfaceElevated,
                            contentColor = IvoryText,
                            disabledContainerColor = FeltSurfaceElevated.copy(alpha = 0.45f),
                            disabledContentColor = MutedSage
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("rummy_discard_button")
                    ) {
                        Icon(
                            Icons.Filled.Style,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Discard", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            val finishId = if (gameState.playerCardCount == RummyEngine.HAND_SIZE + 1) {
                                selectedIds.firstOrNull()
                            } else null
                            val updated = RummyEngine.declareShow(gameState, finishId)
                            gameState = updated
                            selectedIds = emptySet()
                            appendActivity("You", false, "Declared show (${updated.lastPlayerPoints} pts).")
                            onActionEvent("SHOW", "Declared hand (${updated.lastPlayerPoints} pts)", 0L)
                        },
                        enabled = canDeclare,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (finishPreviewValid) TableEmerald else AmberWarn,
                            contentColor = VoidObsidian,
                            disabledContainerColor = FeltSurfaceElevated.copy(alpha = 0.45f),
                            disabledContentColor = MutedSage
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("rummy_declare_button")
                    ) {
                        Text(
                            text = if (finishPreviewValid) "Declare Show" else "Show (Risk 80)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Row 3: Drop Button
                val isFirstDrop = !gameState.playerHasDrawnEver
                OutlinedButton(
                    onClick = {
                        val updated = RummyEngine.dropHand(gameState)
                        gameState = updated
                        selectedIds = emptySet()
                        val msg = if (isFirstDrop) "First drop (20 pts)" else "Middle drop (40 pts)"
                        appendActivity("You", false, "Took $msg.")
                        onActionEvent("MOVE", msg, 0L)
                    },
                    border = BorderStroke(1.dp, RoyalRuby.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("rummy_drop_button")
                ) {
                    Text(
                        text = if (isFirstDrop) "First Drop (20 pts • 75% Refund)" else "Middle Drop (40 pts • 50% Refund)",
                        color = RoyalRuby,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick-Chat Bar & Live Activity Bot Feed
            RummyActivityBotCard(
                botName = currentBot.name,
                items = activityFeed,
                onQuickChat = ::sendQuickChat
            )

            if (roomEvents.isNotEmpty()) {
                RoomEventsFeed(roomEvents)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun RummyActivityBotCard(
    botName: String,
    items: List<RummyActivityItem>,
    onQuickChat: (String) -> Unit
) {
    FeltCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Activity bot feed",
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Activity Bot",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampagneGoldBright,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(
                    text = "BOT ACTIVITY",
                    color = ChampagneGold,
                    containerColor = FeltSurfaceElevated
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RummyEngine.QUICK_CHATS.forEach { msg ->
                    Surface(
                        onClick = { onQuickChat(msg) },
                        shape = RoundedCornerShape(10.dp),
                        color = FeltSurfaceElevated,
                        border = BorderStroke(1.dp, FeltBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rummy_chat_${msg.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = IvoryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items.take(6).forEach { item ->
                    Surface(
                        color = if (item.isBot) FeltSurfaceElevated else EmeraldContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (item.sender == botName) "$botName (BOT)" else item.sender,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isBot) ChampagneGold else TableEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.timeLabel,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IvoryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatActivityTime(): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

@Composable
fun RoomEventsFeed(events: List<RoomEvent>) {
    FeltCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Live Table Feed", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
            events.take(5).forEach { ev ->
                Surface(
                    color = FeltSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            ev.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TableEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            ev.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = IvoryText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
