package com.example.game

import com.example.data.formatCurrency
import java.util.UUID
import kotlin.random.Random

enum class BotDifficulty(val label: String, val thinkingMs: LongRange) {
    EASY("Easy", 900L..1300L),
    SMART("Smart", 1200L..1700L),
    PRO("Pro", 1400L..2000L)
}

data class RummyBotPersona(
    val id: String,
    val name: String,
    val style: String,
    val winRate: Int,
    val avatarInitial: String
)

data class RummyActivityItem(
    val id: String = UUID.randomUUID().toString(),
    val sender: String,
    val isBot: Boolean,
    val text: String,
    val timeLabel: String
)

enum class MeldKind(val label: String) {
    PURE_SEQUENCE("Pure Seq"),
    IMPURE_SEQUENCE("Impure Seq"),
    SET("Set"),
    INVALID("Invalid")
}

data class MeldGroup(
    val id: String = UUID.randomUUID().toString(),
    val cards: List<PlayingCard>
)

data class EvaluatedMeld(
    val group: MeldGroup,
    val kind: MeldKind,
    val points: Int,
    val reason: String
)

data class DeclarationValidation(
    val isValid: Boolean,
    val pureSequenceCount: Int,
    val totalSequenceCount: Int,
    val setCount: Int,
    val invalidGroupCount: Int,
    val deadwoodPoints: Int,
    val groupEvaluations: List<EvaluatedMeld>,
    val summary: String
)

enum class RummyPhase {
    IDLE,
    PLAYER_DRAW,
    PLAYER_DISCARD,
    AI_TURN,
    FINISHED
}

data class RummyGameState(
    val roundId: Int = 0,
    val phase: RummyPhase = RummyPhase.IDLE,
    val stakeCents: Long = 500L,
    val closedDeck: List<PlayingCard> = emptyList(),
    val openDiscardPile: List<PlayingCard> = emptyList(),
    val wildJokerRank: Int = 2,
    val wildJokerCard: PlayingCard? = null,
    val finishCard: PlayingCard? = null,
    val playerGroups: List<MeldGroup> = emptyList(),
    val opponentHand: List<PlayingCard> = emptyList(),
    val opponentLastAction: String = "Waiting for deal",
    val turnNumber: Int = 0,
    val playerHasDrawnEver: Boolean = false,
    val reshuffleCount: Int = 0,
    val statusMessage: String = "Tap Deal Hand to start a 13-card double-deck Points Rummy round.",
    val lastResult: String? = null, // "WIN" or "LOSS"
    val lastPlayerPoints: Int = 0,
    val lastOpponentPoints: Int = 0,
    val lastPayoutCents: Long = 0L,
    val startedAtMs: Long = 0L
) {
    val playerCardCount: Int get() = playerGroups.sumOf { it.cards.size }
    val topDiscardCard: PlayingCard? get() = openDiscardPile.lastOrNull()
    val canPickDiscard: Boolean
        get() = phase == RummyPhase.PLAYER_DRAW && topDiscardCard != null && topDiscardCard?.isPrintedJoker != true
}

/**
 * Pure Indian 13-Card Points Rummy deck manager, meld validator,
 * scoring engine, and intelligent AI opponent controller.
 */
object RummyEngine {

    const val HAND_SIZE = 13
    const val MAX_POINTS = 80
    const val FIRST_DROP_POINTS = 20
    const val MIDDLE_DROP_POINTS = 40
    const val DOUBLE_DECK_SIZE = 106 // 2 * 52 + 2 printed jokers

    val BOT_PERSONAS = listOf(
        RummyBotPersona("aarav", "Aarav S.", "Sequence Builder", 64, "A"),
        RummyBotPersona("priya", "Priya M.", "Fast Declarer", 69, "P"),
        RummyBotPersona("rohan", "Rohan K.", "Safe Dropper", 58, "R"),
        RummyBotPersona("neha", "Neha V.", "Pro Strategist", 74, "N")
    )

    val QUICK_CHATS = listOf("Good Luck!", "Nice Move", "Hurry Up", "GG!")

    fun botReplyForQuickChat(
        botName: String,
        message: String,
        random: Random = Random.Default
    ): String {
        val options = when {
            message.contains("Good Luck", ignoreCase = true) -> listOf(
                "Good luck to you too! Let's play clean.",
                "Thanks! May the pure sequence come fast.",
                "All the best! Watch the open pile."
            )
            message.contains("Nice", ignoreCase = true) -> listOf(
                "Thanks! Trying to lock my pure run.",
                "Appreciate it, you're playing sharp too.",
                "Just reading the discards carefully."
            )
            message.contains("Hurry", ignoreCase = true) -> listOf(
                "Making my move right now!",
                "Just checking my melds, one sec!",
                "On it — no stalling here."
            )
            message.contains("GG", ignoreCase = true) -> listOf(
                "GG! Ready for another hand anytime.",
                "Great game! That was a close table.",
                "Well played! Shuffle up again?"
            )
            else -> listOf(
                "Good hand! Let's see how this round goes.",
                "I'm watching the wild joker closely."
            )
        }
        return options[random.nextInt(options.size)]
    }

    /**
     * Builds and shuffles a standard 106-card double deck (with 2 printed jokers).
     */
    fun createDoubleDeck(random: Random = Random.Default): List<PlayingCard> {
        val cards = mutableListOf<PlayingCard>()
        repeat(2) { deckIdx ->
            for (suit in Suit.entries) {
                for (rank in 2..14) {
                    cards.add(
                        PlayingCard(
                            id = "d${deckIdx}_${suit.name}_$rank",
                            rank = rank,
                            suit = suit,
                            isPrintedJoker = false
                        )
                    )
                }
            }
            cards.add(
                PlayingCard(
                    id = "d${deckIdx}_PJ",
                    rank = 0,
                    suit = Suit.SPADES,
                    isPrintedJoker = true
                )
            )
        }
        return cards.shuffled(random)
    }

    fun isWildJoker(card: PlayingCard, wildJokerRank: Int): Boolean =
        card.isPrintedJoker || card.rank == wildJokerRank

    fun cardPoints(card: PlayingCard, wildJokerRank: Int): Int =
        if (isWildJoker(card, wildJokerRank)) 0 else card.pointValue

    fun cardLabel(card: PlayingCard): String =
        if (card.isPrintedJoker) "JKR" else "${card.rankLabel}${card.suit.symbol}"

    fun dealNewRound(
        stakeCents: Long,
        roundId: Int = 1,
        random: Random = Random.Default,
        nowMs: Long = System.currentTimeMillis()
    ): RummyGameState {
        val deck = createDoubleDeck(random).toMutableList()
        val playerCards = deck.take(HAND_SIZE)
        repeat(HAND_SIZE) { deck.removeAt(0) }
        val opponentCards = deck.take(HAND_SIZE)
        repeat(HAND_SIZE) { deck.removeAt(0) }

        // Select a non-printed joker card as the Cut Wild Joker indicator
        val wildIdx = deck.indexOfFirst { !it.isPrintedJoker }.coerceAtLeast(0)
        val wildCard = deck.removeAt(wildIdx)
        val wildRank = wildCard.rank

        // Flip top non-printed card as first open discard when possible
        val openIdx = deck.indexOfFirst { !it.isPrintedJoker }.takeIf { it >= 0 } ?: 0
        val firstDiscard = deck.removeAt(openIdx)

        val groups = autoGroupBestMelds(playerCards, wildRank)

        return RummyGameState(
            roundId = roundId,
            phase = RummyPhase.PLAYER_DRAW,
            stakeCents = stakeCents,
            closedDeck = deck.toList(),
            openDiscardPile = listOf(firstDiscard),
            wildJokerRank = wildRank,
            wildJokerCard = wildCard,
            finishCard = null,
            playerGroups = groups,
            opponentHand = opponentCards,
            opponentLastAction = "Ready (13 cards)",
            turnNumber = 1,
            playerHasDrawnEver = false,
            reshuffleCount = 0,
            statusMessage = "Turn 1: Draw from Closed Deck or Open Discard (${cardLabel(firstDiscard)}).",
            lastResult = null,
            startedAtMs = nowMs
        )
    }

    /**
     * Ensures the closed deck has at least 1 card by reshuffling the discard pile
     * (preserving the top visible open card).
     */
    fun ensureClosedDeck(
        state: RummyGameState,
        random: Random = Random.Default
    ): RummyGameState {
        if (state.closedDeck.isNotEmpty()) return state
        if (state.openDiscardPile.size <= 1) return state
        val topCard = state.openDiscardPile.last()
        val recycled = state.openDiscardPile.dropLast(1).shuffled(random)
        return state.copy(
            closedDeck = recycled,
            openDiscardPile = listOf(topCard),
            reshuffleCount = state.reshuffleCount + 1,
            statusMessage = "Closed deck reshuffled from discard pile (${recycled.size} cards)."
        )
    }

    /**
     * Validates a single player meld group according to Indian 13-Card Rummy rules.
     */
    fun evaluateGroup(group: MeldGroup, wildJokerRank: Int): EvaluatedMeld {
        val cards = group.cards
        val rawPoints = cards.sumOf { cardPoints(it, wildJokerRank) }.coerceAtMost(MAX_POINTS)
        if (cards.size < 3) {
            return EvaluatedMeld(
                group = group,
                kind = MeldKind.INVALID,
                points = rawPoints,
                reason = "Need at least 3 cards"
            )
        }

        if (isPureSequence(cards)) {
            return EvaluatedMeld(group, MeldKind.PURE_SEQUENCE, 0, "Valid pure run")
        }

        if (isImpureSequence(cards, wildJokerRank)) {
            return EvaluatedMeld(group, MeldKind.IMPURE_SEQUENCE, 0, "Valid joker sequence")
        }

        if (isValidSet(cards, wildJokerRank)) {
            return EvaluatedMeld(group, MeldKind.SET, 0, "Valid set (distinct suits)")
        }

        return EvaluatedMeld(group, MeldKind.INVALID, rawPoints, "Not a valid sequence or set")
    }

    /**
     * Pure sequence: 3+ consecutive cards of the exact same suit, zero printed jokers,
     * and wild-rank cards are ONLY allowed when matching their natural suit & position.
     * Supports A-2-3 (Ace low) and Q-K-A (Ace high). Rejects K-A-2 wrap-around and duplicates.
     */
    fun isPureSequence(cards: List<PlayingCard>): Boolean {
        if (cards.size < 3) return false
        if (cards.any { it.isPrintedJoker }) return false
        if (cards.map { it.suit }.distinct().size != 1) return false

        val ranks = cards.map { it.rank }.sorted()
        if (ranks.distinct().size != ranks.size) return false
        val normal = ranks.zipWithNext().all { (a, b) -> b - a == 1 }
        if (normal) return true

        // Ace-low check: A becomes 1
        if (ranks.contains(14)) {
            val aceLow = ranks.map { if (it == 14) 1 else it }.sorted()
            if (aceLow.distinct().size == aceLow.size && aceLow.zipWithNext().all { (a, b) -> b - a == 1 }) {
                return true
            }
        }
        return false
    }

    /**
     * Impure sequence: 3+ cards of the same suit where printed or wild jokers fill gaps
     * or extend either end.
     */
    fun isImpureSequence(cards: List<PlayingCard>, wildJokerRank: Int): Boolean {
        if (cards.size < 3) return false
        val jokers = cards.count { isWildJoker(it, wildJokerRank) }
        val naturals = cards.filterNot { isWildJoker(it, wildJokerRank) }
        if (naturals.isEmpty()) return true // all jokers treated as sequence
        if (naturals.map { it.suit }.distinct().size != 1) return false

        val ranks = naturals.map { it.rank }
        if (ranks.distinct().size != ranks.size) return false

        fun fitsWindow(mappedRanks: List<Int>): Boolean {
            val sorted = mappedRanks.sorted()
            val gapsNeeded = sorted.zipWithNext().sumOf { (a, b) -> (b - a - 1) }
            if (gapsNeeded > jokers) return false
            // Ensure remaining jokers can legally sit inside 1..14
            val minRank = sorted.first()
            val maxRank = sorted.last()
            val span = (maxRank - minRank + 1)
            val totalLength = span + (jokers - gapsNeeded)
            return totalLength <= 13
        }

        if (fitsWindow(ranks)) return true
        if (ranks.contains(14)) {
            val aceLow = ranks.map { if (it == 14) 1 else it }
            if (fitsWindow(aceLow)) return true
        }
        return false
    }

    /**
     * Set: 3 or 4 cards of the same rank with strictly distinct suits among non-jokers.
     */
    fun isValidSet(cards: List<PlayingCard>, wildJokerRank: Int): Boolean {
        if (cards.size !in 3..4) return false
        val naturals = cards.filterNot { isWildJoker(it, wildJokerRank) }
        if (naturals.isEmpty()) return true
        if (naturals.map { it.rank }.distinct().size != 1) return false
        return naturals.map { it.suit }.distinct().size == naturals.size
    }

    /**
     * Computes official Indian Rummy validation & penalty score across a player's groups.
     */
    fun validateGroups(groups: List<MeldGroup>, wildJokerRank: Int): DeclarationValidation {
        val evals = groups.filter { it.cards.isNotEmpty() }.map { evaluateGroup(it, wildJokerRank) }
        val pureCount = evals.count { it.kind == MeldKind.PURE_SEQUENCE }
        val impureCount = evals.count { it.kind == MeldKind.IMPURE_SEQUENCE }
        val totalSeq = pureCount + impureCount
        val setCount = evals.count { it.kind == MeldKind.SET }
        val invalidCount = evals.count { it.kind == MeldKind.INVALID }
        val totalCards = evals.sumOf { it.group.cards.size }

        // Standard Indian Rummy scoring:
        // - 0 pure sequences => all non-joker cards count (max 80)
        // - 1 pure sequence, 0 other sequences => non-sequence groups count (max 80)
        // - 2+ sequences with >=1 pure => only invalid groups count (max 80)
        val rawScore = when {
            pureCount == 0 -> evals.sumOf { e ->
                e.group.cards.sumOf { cardPoints(it, wildJokerRank) }
            }
            totalSeq < 2 -> evals
                .filter { it.kind != MeldKind.PURE_SEQUENCE }
                .sumOf { e -> e.group.cards.sumOf { cardPoints(it, wildJokerRank) } }
            else -> evals
                .filter { it.kind == MeldKind.INVALID }
                .sumOf { it.points }
        }.coerceAtMost(MAX_POINTS)

        val valid = totalCards == HAND_SIZE && pureCount >= 1 && totalSeq >= 2 && invalidCount == 0
        val summary = when {
            valid -> "Valid declaration! 0 points."
            pureCount == 0 -> "Need at least 1 Pure Sequence (no jokers)."
            totalSeq < 2 -> "Need a 2nd Sequence (pure or impure)."
            invalidCount > 0 -> "$invalidCount group(s) still invalid ($rawScore pts)."
            totalCards != HAND_SIZE -> "Hand must contain 13 cards (found $totalCards)."
            else -> "Incomplete melds ($rawScore pts)."
        }
        return DeclarationValidation(
            isValid = valid,
            pureSequenceCount = pureCount,
            totalSequenceCount = totalSeq,
            setCount = setCount,
            invalidGroupCount = invalidCount,
            deadwoodPoints = rawScore,
            groupEvaluations = evals,
            summary = summary
        )
    }

    /**
     * Automatically organizes cards into the best pure sequences, impure sequences,
     * sets, and remaining deadwood group.
     */
    fun autoGroupBestMelds(cards: List<PlayingCard>, wildJokerRank: Int): List<MeldGroup> {
        val remaining = cards.toMutableList()
        val result = mutableListOf<MeldGroup>()

        // 1. Pure sequences first (using non-printed-joker cards)
        for (suit in Suit.entries) {
            val suited = remaining.filter { !it.isPrintedJoker && it.suit == suit }
                .sortedBy { it.rank }
                .distinctBy { it.rank }
            val run = mutableListOf<PlayingCard>()
            fun flushRun() {
                if (run.size >= 3) {
                    result.add(MeldGroup(cards = run.toList()))
                    run.forEach { c -> remaining.removeAll { it.id == c.id } }
                }
                run.clear()
            }
            for (card in suited) {
                if (run.isEmpty() || card.rank == run.last().rank + 1) {
                    run.add(card)
                } else {
                    flushRun()
                    run.add(card)
                }
            }
            flushRun()
        }

        // 2. Try Ace-low pure sequence (A-2-3...)
        for (suit in Suit.entries) {
            val ace = remaining.firstOrNull { !it.isPrintedJoker && it.suit == suit && it.rank == 14 } ?: continue
            val two = remaining.firstOrNull { !it.isPrintedJoker && it.suit == suit && it.rank == 2 } ?: continue
            val three = remaining.firstOrNull { !it.isPrintedJoker && it.suit == suit && it.rank == 3 } ?: continue
            val seq = listOf(ace, two, three)
            result.add(MeldGroup(cards = seq))
            seq.forEach { c -> remaining.removeAll { it.id == c.id } }
        }

        // 3. Sets of 3-4 distinct suits (excluding jokers for pure natural sets)
        val byRank = remaining.filterNot { isWildJoker(it, wildJokerRank) }.groupBy { it.rank }
        for ((_, group) in byRank) {
            val distinctSuits = group.distinctBy { it.suit }
            if (distinctSuits.size >= 3) {
                val chosen = distinctSuits.take(4)
                result.add(MeldGroup(cards = chosen))
                chosen.forEach { c -> remaining.removeAll { it.id == c.id } }
            }
        }

        // 4. Impure sequences using remaining jokers to bridge 1-gap pairs
        val availableJokers = remaining.filter { isWildJoker(it, wildJokerRank) }.toMutableList()
        if (availableJokers.isNotEmpty()) {
            for (suit in Suit.entries) {
                if (availableJokers.isEmpty()) break
                val suited = remaining.filter { !isWildJoker(it, wildJokerRank) && it.suit == suit }
                    .sortedBy { it.rank }
                    .distinctBy { it.rank }
                for (i in 0 until suited.size - 1) {
                    if (availableJokers.isEmpty()) break
                    val a = suited[i]
                    val b = suited[i + 1]
                    if (b.rank - a.rank in 1..2 &&
                        remaining.any { it.id == a.id } &&
                        remaining.any { it.id == b.id }
                    ) {
                        val joker = availableJokers.removeAt(0)
                        val seq = listOf(a, b, joker)
                        result.add(MeldGroup(cards = seq))
                        seq.forEach { c -> remaining.removeAll { it.id == c.id } }
                    }
                }
            }
        }

        // 5. Remaining cards sorted by suit & rank
        if (remaining.isNotEmpty()) {
            val leftovers = remaining.sortedWith(
                compareBy({ isWildJoker(it, wildJokerRank) }, { it.suit.ordinal }, { it.rank })
            )
            result.add(MeldGroup(cards = leftovers))
        }
        return result
    }

    /**
     * Moves selected cards into their own new group tray while preserving all other cards.
     */
    fun groupSelectedCards(groups: List<MeldGroup>, selectedIds: Set<String>): List<MeldGroup> {
        if (selectedIds.isEmpty()) return groups
        val extracted = mutableListOf<PlayingCard>()
        val updated = groups.mapNotNull { g ->
            val keep = mutableListOf<PlayingCard>()
            g.cards.forEach { card ->
                if (selectedIds.contains(card.id)) extracted.add(card) else keep.add(card)
            }
            if (keep.isEmpty()) null else g.copy(cards = keep)
        }.toMutableList()
        if (extracted.isNotEmpty()) {
            updated.add(MeldGroup(cards = extracted))
        }
        return updated
    }

    /**
     * Organizes all player cards into suit-grouped trays sorted by rank.
     */
    fun sortGroupsBySuit(groups: List<MeldGroup>, wildJokerRank: Int): List<MeldGroup> {
        val all = groups.flatMap { it.cards }
        if (all.isEmpty()) return groups
        val jokers = all.filter { isWildJoker(it, wildJokerRank) }.sortedBy { it.suit.ordinal }
        val nonJokers = all.filterNot { isWildJoker(it, wildJokerRank) }
        val result = mutableListOf<MeldGroup>()
        Suit.entries.forEach { suit ->
            val suited = nonJokers.filter { it.suit == suit }.sortedBy { it.rank }
            if (suited.isNotEmpty()) result.add(MeldGroup(cards = suited))
        }
        if (jokers.isNotEmpty()) result.add(MeldGroup(cards = jokers))
        return result
    }

    /**
     * Organizes all player cards into a single ascending rank-ordered sequence view.
     */
    fun sortGroupsByValue(groups: List<MeldGroup>, wildJokerRank: Int): List<MeldGroup> {
        val all = groups.flatMap { it.cards }
        if (all.isEmpty()) return groups
        val sorted = all.sortedWith(
            compareBy({ isWildJoker(it, wildJokerRank) }, { it.rank }, { it.suit.ordinal })
        )
        return listOf(MeldGroup(cards = sorted))
    }

    /**
     * Moves a card by offset (-1 left, +1 right) within its group tray for drag-and-drop reordering.
     */
    fun reorderCardInGroup(groups: List<MeldGroup>, groupId: String, cardId: String, delta: Int): List<MeldGroup> {
        return groups.map { group ->
            if (group.id != groupId) return@map group
            val idx = group.cards.indexOfFirst { it.id == cardId }
            if (idx < 0) return@map group
            val target = (idx + delta).coerceIn(0, group.cards.lastIndex)
            if (target == idx) return@map group
            val mutable = group.cards.toMutableList()
            val card = mutable.removeAt(idx)
            mutable.add(target, card)
            group.copy(cards = mutable)
        }
    }

    fun drawFromClosed(state: RummyGameState, random: Random = Random.Default): RummyGameState {
        if (state.phase != RummyPhase.PLAYER_DRAW) return state
        val ready = ensureClosedDeck(state, random)
        if (ready.closedDeck.isEmpty()) return ready
        val drawn = ready.closedDeck.first()
        val groups = addCardToLastGroup(ready.playerGroups, drawn)
        return ready.copy(
            closedDeck = ready.closedDeck.drop(1),
            playerGroups = groups,
            phase = RummyPhase.PLAYER_DISCARD,
            playerHasDrawnEver = true,
            statusMessage = "Drew ${cardLabel(drawn)}. Select 1 card to Discard (or Declare)."
        )
    }

    fun drawFromOpen(state: RummyGameState): RummyGameState {
        if (!state.canPickDiscard) {
            return state.copy(
                statusMessage = if (state.topDiscardCard?.isPrintedJoker == true) {
                    "Printed Jokers cannot be picked from the Open Discard pile."
                } else state.statusMessage
            )
        }
        val drawn = state.openDiscardPile.last()
        val groups = addCardToLastGroup(state.playerGroups, drawn)
        return state.copy(
            openDiscardPile = state.openDiscardPile.dropLast(1),
            playerGroups = groups,
            phase = RummyPhase.PLAYER_DISCARD,
            playerHasDrawnEver = true,
            statusMessage = "Picked ${cardLabel(drawn)} from Open Pile. Select 1 card to Discard."
        )
    }

    private fun addCardToLastGroup(groups: List<MeldGroup>, card: PlayingCard): List<MeldGroup> {
        if (groups.isEmpty()) return listOf(MeldGroup(cards = listOf(card)))
        val mutable = groups.toMutableList()
        val last = mutable.removeAt(mutable.lastIndex)
        mutable.add(last.copy(cards = last.cards + card))
        return mutable
    }

    fun removeCardFromGroups(groups: List<MeldGroup>, cardId: String): Pair<List<MeldGroup>, PlayingCard?> {
        var removed: PlayingCard? = null
        val updated = groups.mapNotNull { g ->
            val kept = g.cards.filterNot { c ->
                val match = c.id == cardId && removed == null
                if (match) removed = c
                match
            }
            if (kept.isEmpty()) null else g.copy(cards = kept)
        }
        return updated to removed
    }

    /**
     * Step 1 of a turn: places the player's selected card onto the open discard pile
     * and transitions to [RummyPhase.AI_TURN] so the UI can animate a realistic bot turn.
     */
    fun playerDiscardCard(
        state: RummyGameState,
        cardId: String,
        botName: String = "Bot"
    ): RummyGameState {
        if (state.phase != RummyPhase.PLAYER_DISCARD) return state
        val (remainingGroups, discarded) = removeCardFromGroups(state.playerGroups, cardId)
        if (discarded == null) return state

        return state.copy(
            playerGroups = remainingGroups,
            openDiscardPile = state.openDiscardPile + discarded,
            phase = RummyPhase.AI_TURN,
            opponentLastAction = "Analyzing open pile...",
            statusMessage = "You discarded ${cardLabel(discarded)}. $botName is thinking..."
        )
    }

    /**
     * Step 2 of a turn: executes the bot opponent's draw, meld optimization, discard,
     * and optional valid declaration based on [difficulty].
     */
    fun runAiTurn(
        state: RummyGameState,
        random: Random = Random.Default,
        difficulty: BotDifficulty = BotDifficulty.SMART,
        botName: String = "Bot"
    ): RummyGameState {
        if (state.phase != RummyPhase.AI_TURN) return state

        var next = ensureClosedDeck(state, random)
        val topOpen = next.topDiscardCard
        val aiHand = next.opponentHand.toMutableList()
        val currentEval = validateGroups(autoGroupBestMelds(aiHand, next.wildJokerRank), next.wildJokerRank)

        val shouldTakeOpen = topOpen != null && !topOpen.isPrintedJoker && when {
            isWildJoker(topOpen, next.wildJokerRank) ->
                difficulty != BotDifficulty.EASY || random.nextFloat() < 0.65f
            difficulty == BotDifficulty.EASY ->
                aiHand.any { it.suit == topOpen.suit && kotlin.math.abs(it.rank - topOpen.rank) == 1 } &&
                    random.nextFloat() < 0.45f
            else -> {
                val withOpenEval = validateGroups(
                    autoGroupBestMelds(aiHand + topOpen, next.wildJokerRank),
                    next.wildJokerRank
                )
                val improvesMeld = withOpenEval.pureSequenceCount > currentEval.pureSequenceCount ||
                    withOpenEval.totalSequenceCount > currentEval.totalSequenceCount ||
                    withOpenEval.setCount > currentEval.setCount ||
                    withOpenEval.deadwoodPoints < currentEval.deadwoodPoints
                val helpsPotentialRun = difficulty == BotDifficulty.PRO && aiHand.count {
                    !it.isPrintedJoker && it.suit == topOpen.suit && kotlin.math.abs(it.rank - topOpen.rank) in 1..2
                } >= 1
                improvesMeld || helpsPotentialRun
            }
        }

        val aiAction = if (topOpen != null && shouldTakeOpen) {
            aiHand.add(topOpen)
            next = next.copy(openDiscardPile = next.openDiscardPile.dropLast(1))
            "Picked ${cardLabel(topOpen)} from Open Pile"
        } else if (next.closedDeck.isNotEmpty()) {
            val closed = next.closedDeck.first()
            aiHand.add(closed)
            next = next.copy(closedDeck = next.closedDeck.drop(1))
            "Drew from Closed Deck"
        } else {
            "Passed"
        }

        // Choose discard card according to bot skill level
        val nonJokers = aiHand.filterNot { isWildJoker(it, next.wildJokerRank) }
        val dropCard = when (difficulty) {
            BotDifficulty.EASY, BotDifficulty.SMART -> {
                val aiGrouped = autoGroupBestMelds(aiHand, next.wildJokerRank)
                val aiEval = validateGroups(aiGrouped, next.wildJokerRank)
                val invalidCards = aiEval.groupEvaluations
                    .filter { it.kind == MeldKind.INVALID }
                    .flatMap { it.group.cards }
                    .filterNot { isWildJoker(it, next.wildJokerRank) }
                if (difficulty == BotDifficulty.EASY && invalidCards.size >= 2 && random.nextFloat() < 0.3f) {
                    invalidCards.sortedByDescending { cardPoints(it, next.wildJokerRank) }[1]
                } else {
                    invalidCards.maxByOrNull { cardPoints(it, next.wildJokerRank) }
                        ?: nonJokers.maxByOrNull { cardPoints(it, next.wildJokerRank) }
                        ?: aiHand.first()
                }
            }
            BotDifficulty.PRO -> {
                val candidates = nonJokers.ifEmpty { aiHand }
                candidates.minByOrNull { candidate ->
                    val remaining = aiHand.filterNot { it.id == candidate.id }
                    val eval = validateGroups(
                        autoGroupBestMelds(remaining, next.wildJokerRank),
                        next.wildJokerRank
                    )
                    // Lower score is better: prioritize valid show, pure seq, total seqs, low deadwood
                    var score = eval.deadwoodPoints * 10
                    if (eval.isValid) score -= 5000
                    score -= eval.pureSequenceCount * 350
                    score -= eval.totalSequenceCount * 160
                    score -= eval.setCount * 110
                    // Small bonus for keeping cards that connect in suit/rank
                    val synergy = remaining.count {
                        !it.isPrintedJoker && it.id != candidate.id &&
                            (it.suit == candidate.suit && kotlin.math.abs(it.rank - candidate.rank) in 1..2)
                    }
                    score + (synergy * 25) - candidate.pointValue
                } ?: aiHand.first()
            }
        }

        aiHand.removeAll { it.id == dropCard.id }

        // Check if AI achieved a valid declaration
        val aiPostEval = validateGroups(autoGroupBestMelds(aiHand, next.wildJokerRank), next.wildJokerRank)
        if (aiPostEval.isValid && next.turnNumber >= 2) {
            val playerEval = validateGroups(next.playerGroups, next.wildJokerRank)
            val playerPts = playerEval.deadwoodPoints.coerceAtLeast(2)
            return next.copy(
                opponentHand = aiHand,
                finishCard = dropCard,
                phase = RummyPhase.FINISHED,
                opponentLastAction = "Declared valid hand!",
                lastResult = "LOSS",
                lastPlayerPoints = playerPts,
                lastOpponentPoints = 0,
                lastPayoutCents = 0L,
                statusMessage = "$botName declared a valid show! Your hand scored $playerPts pts."
            )
        }

        return next.copy(
            opponentHand = aiHand,
            openDiscardPile = next.openDiscardPile + dropCard,
            turnNumber = next.turnNumber + 1,
            phase = RummyPhase.PLAYER_DRAW,
            opponentLastAction = "$aiAction • Discarded ${cardLabel(dropCard)}",
            statusMessage = "Turn ${next.turnNumber + 1}: Draw from Closed Deck or Open Discard (${cardLabel(dropCard)})."
        )
    }

    /**
     * Convenience single-step turn wrapper for unit tests and non-animated callers.
     */
    fun discardAndRunAiTurn(
        state: RummyGameState,
        cardId: String,
        random: Random = Random.Default,
        difficulty: BotDifficulty = BotDifficulty.SMART,
        botName: String = "Bot"
    ): RummyGameState {
        val afterDiscard = playerDiscardCard(state, cardId, botName)
        if (afterDiscard.phase != RummyPhase.AI_TURN) return state
        return runAiTurn(afterDiscard, random, difficulty, botName)
    }

    /**
     * Player declares by optionally placing a 14th finishing card into the Finish Slot,
     * then validates the remaining 13 cards strictly.
     */
    fun declareShow(state: RummyGameState, finishingCardId: String? = null): RummyGameState {
        if (state.phase != RummyPhase.PLAYER_DRAW && state.phase != RummyPhase.PLAYER_DISCARD) {
            return state
        }
        var workingGroups = state.playerGroups
        var finishCard: PlayingCard? = state.finishCard

        if (state.playerCardCount == HAND_SIZE + 1) {
            val id = finishingCardId ?: return state.copy(
                statusMessage = "Select 1 card as your finishing card before declaring."
            )
            val (rem, removed) = removeCardFromGroups(workingGroups, id)
            workingGroups = rem
            finishCard = removed
        }

        val playerValidation = validateGroups(workingGroups, state.wildJokerRank)
        val opponentValidation = validateGroups(
            autoGroupBestMelds(state.opponentHand, state.wildJokerRank),
            state.wildJokerRank
        )

        return if (playerValidation.isValid) {
            val payout = (state.stakeCents * 185L) / 100L
            state.copy(
                playerGroups = workingGroups,
                finishCard = finishCard,
                phase = RummyPhase.FINISHED,
                lastResult = "WIN",
                lastPlayerPoints = 0,
                lastOpponentPoints = opponentValidation.deadwoodPoints.coerceAtLeast(10),
                lastPayoutCents = payout,
                statusMessage = "Valid declaration! You beat Rival (0 vs ${opponentValidation.deadwoodPoints.coerceAtLeast(10)} pts)."
            )
        } else {
            // Wrong show = 80-point penalty in Indian Points Rummy
            state.copy(
                playerGroups = workingGroups,
                finishCard = finishCard,
                phase = RummyPhase.FINISHED,
                lastResult = "LOSS",
                lastPlayerPoints = MAX_POINTS,
                lastOpponentPoints = 0,
                lastPayoutCents = 0L,
                statusMessage = "Wrong declaration (${MAX_POINTS} pt penalty): ${playerValidation.summary}"
            )
        }
    }

    fun dropHand(state: RummyGameState): RummyGameState {
        if (state.phase != RummyPhase.PLAYER_DRAW && state.phase != RummyPhase.PLAYER_DISCARD) {
            return state
        }
        val penaltyPts = if (!state.playerHasDrawnEver) FIRST_DROP_POINTS else MIDDLE_DROP_POINTS
        val refundRatio = if (!state.playerHasDrawnEver) 0.75 else 0.50
        val refund = (state.stakeCents * refundRatio).toLong()
        return state.copy(
            phase = RummyPhase.FINISHED,
            lastResult = "LOSS",
            lastPlayerPoints = penaltyPts,
            lastOpponentPoints = 0,
            lastPayoutCents = refund,
            statusMessage = "${if (!state.playerHasDrawnEver) "First Drop" else "Middle Drop"} ($penaltyPts pts). Refunded ${refund.formatCurrency()}."
        )
    }
}
