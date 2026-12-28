package com.example.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RummyEngineTest {

    private fun card(rank: Int, suit: Suit, id: String = "${suit.name}_$rank", pj: Boolean = false) =
        PlayingCard(id = id, rank = rank, suit = suit, isPrintedJoker = pj)

    private fun printedJoker(id: String = "PJ_1") =
        PlayingCard(id = id, rank = 0, suit = Suit.SPADES, isPrintedJoker = true)

    @Test
    fun createDoubleDeck_has106CardsAnd2PrintedJokers() {
        val deck = RummyEngine.createDoubleDeck(Random(42))
        assertEquals(106, deck.size)
        assertEquals(2, deck.count { it.isPrintedJoker })
        assertEquals(104, deck.count { !it.isPrintedJoker })
        assertEquals(106, deck.map { it.id }.distinct().size)
    }

    @Test
    fun dealNewRound_deals13EachWildAndOpenDiscard() {
        val state = RummyEngine.dealNewRound(stakeCents = 500L, roundId = 7, random = Random(99))
        assertEquals(7, state.roundId)
        assertEquals(RummyPhase.PLAYER_DRAW, state.phase)
        assertEquals(13, state.playerCardCount)
        assertEquals(13, state.opponentHand.size)
        assertNotNull(state.wildJokerCard)
        assertFalse(state.wildJokerCard?.isPrintedJoker ?: true)
        assertEquals(state.wildJokerCard?.rank, state.wildJokerRank)
        assertEquals(1, state.openDiscardPile.size)
        assertFalse(state.openDiscardPile.first().isPrintedJoker)
        // 106 - 13 (player) - 13 (opponent) - 1 (wild) - 1 (open discard) = 78
        assertEquals(78, state.closedDeck.size)
        assertEquals(0, state.reshuffleCount)
        assertEquals(1, state.turnNumber)
    }

    @Test
    fun ensureClosedDeck_reshufflesDiscardExcludingTopCard() {
        val c1 = card(2, Suit.SPADES, "c1")
        val c2 = card(5, Suit.HEARTS, "c2")
        val top = card(9, Suit.CLUBS, "top")
        val emptyState = RummyGameState(
            phase = RummyPhase.PLAYER_DRAW,
            closedDeck = emptyList(),
            openDiscardPile = listOf(c1, c2, top),
            reshuffleCount = 0
        )
        val reshuffled = RummyEngine.ensureClosedDeck(emptyState, Random(7))
        assertEquals(2, reshuffled.closedDeck.size)
        assertEquals(listOf(top), reshuffled.openDiscardPile)
        assertEquals(1, reshuffled.reshuffleCount)
        assertTrue(reshuffled.closedDeck.containsAll(listOf(c1, c2)))
    }

    @Test
    fun isPureSequence_acceptsNormalAceLowAceHighAndNaturalWild() {
        assertTrue(
            RummyEngine.isPureSequence(
                listOf(card(4, Suit.HEARTS), card(5, Suit.HEARTS), card(6, Suit.HEARTS))
            )
        )
        // Ace-low A-2-3
        assertTrue(
            RummyEngine.isPureSequence(
                listOf(card(14, Suit.SPADES), card(2, Suit.SPADES), card(3, Suit.SPADES))
            )
        )
        // Ace-high Q-K-A
        assertTrue(
            RummyEngine.isPureSequence(
                listOf(card(12, Suit.DIAMONDS), card(13, Suit.DIAMONDS), card(14, Suit.DIAMONDS))
            )
        )
        // Natural wild-rank card used in its own suit and consecutive position is still pure
        val eval = RummyEngine.evaluateGroup(
            MeldGroup(cards = listOf(card(4, Suit.CLUBS), card(5, Suit.CLUBS), card(6, Suit.CLUBS))),
            wildJokerRank = 5
        )
        assertEquals(MeldKind.PURE_SEQUENCE, eval.kind)
        assertEquals(0, eval.points)
    }

    @Test
    fun isPureSequence_rejectsWrapAroundMixedSuitDuplicatesAndPrintedJoker() {
        // K-A-2 wrap-around invalid
        assertFalse(
            RummyEngine.isPureSequence(
                listOf(card(13, Suit.SPADES), card(14, Suit.SPADES), card(2, Suit.SPADES))
            )
        )
        // Mixed suits invalid
        assertFalse(
            RummyEngine.isPureSequence(
                listOf(card(4, Suit.HEARTS), card(5, Suit.SPADES), card(6, Suit.HEARTS))
            )
        )
        // Duplicate ranks invalid
        assertFalse(
            RummyEngine.isPureSequence(
                listOf(card(4, Suit.HEARTS, "a"), card(4, Suit.HEARTS, "b"), card(5, Suit.HEARTS))
            )
        )
        // Printed joker forbidden in pure sequence
        assertFalse(
            RummyEngine.isPureSequence(
                listOf(card(4, Suit.HEARTS), printedJoker(), card(6, Suit.HEARTS))
            )
        )
    }

    @Test
    fun isImpureSequence_allowsGapAndEndJokersAndRejectsMixedSuits() {
        // Gap filled by printed joker: 5♣, JKR, 7♣
        assertTrue(
            RummyEngine.isImpureSequence(
                listOf(card(5, Suit.CLUBS), printedJoker(), card(7, Suit.CLUBS)),
                wildJokerRank = 9
            )
        )
        // Extended by wild joker (rank 9 of Hearts acting as wild)
        assertTrue(
            RummyEngine.isImpureSequence(
                listOf(card(12, Suit.DIAMONDS), card(13, Suit.DIAMONDS), card(9, Suit.HEARTS)),
                wildJokerRank = 9
            )
        )
        // Mixed natural suits invalid even with joker
        assertFalse(
            RummyEngine.isImpureSequence(
                listOf(card(5, Suit.CLUBS), printedJoker(), card(7, Suit.SPADES)),
                wildJokerRank = 9
            )
        )
    }

    @Test
    fun isValidSet_acceptsDistinctSuitsAndJokersRejectsDuplicatesAndTooLarge() {
        // 3 distinct suits
        assertTrue(
            RummyEngine.isValidSet(
                listOf(card(8, Suit.SPADES), card(8, Suit.HEARTS), card(8, Suit.DIAMONDS)),
                wildJokerRank = 3
            )
        )
        // 4 distinct suits with wild joker substitute
        assertTrue(
            RummyEngine.isValidSet(
                listOf(
                    card(10, Suit.SPADES),
                    card(10, Suit.HEARTS),
                    card(10, Suit.CLUBS),
                    card(3, Suit.DIAMONDS)
                ),
                wildJokerRank = 3
            )
        )
        // Duplicate suit rejected
        assertFalse(
            RummyEngine.isValidSet(
                listOf(card(8, Suit.SPADES, "s1"), card(8, Suit.SPADES, "s2"), card(8, Suit.HEARTS)),
                wildJokerRank = 3
            )
        )
        // 5 cards rejected
        assertFalse(
            RummyEngine.isValidSet(
                listOf(
                    card(8, Suit.SPADES),
                    card(8, Suit.HEARTS),
                    card(8, Suit.DIAMONDS),
                    card(8, Suit.CLUBS),
                    printedJoker()
                ),
                wildJokerRank = 3
            )
        )
        // Mismatched ranks rejected
        assertFalse(
            RummyEngine.isValidSet(
                listOf(card(8, Suit.SPADES), card(9, Suit.HEARTS), card(8, Suit.CLUBS)),
                wildJokerRank = 3
            )
        )
    }

    @Test
    fun validateGroups_scoresAccordingToIndianRummyRules() {
        val pure1 = MeldGroup(cards = listOf(card(2, Suit.SPADES), card(3, Suit.SPADES), card(4, Suit.SPADES)))
        val impure2 = MeldGroup(cards = listOf(card(5, Suit.HEARTS), printedJoker(), card(7, Suit.HEARTS)))
        val set1 = MeldGroup(cards = listOf(card(9, Suit.SPADES), card(9, Suit.HEARTS), card(9, Suit.CLUBS)))
        val set2 = MeldGroup(
            cards = listOf(
                card(12, Suit.SPADES),
                card(12, Suit.HEARTS),
                card(12, Suit.DIAMONDS),
                card(12, Suit.CLUBS)
            )
        )

        // Valid 13-card declaration: 0 points
        val valid = RummyEngine.validateGroups(listOf(pure1, impure2, set1, set2), wildJokerRank = 6)
        assertTrue(valid.isValid)
        assertEquals(0, valid.deadwoodPoints)
        assertEquals(1, valid.pureSequenceCount)
        assertEquals(2, valid.totalSequenceCount)
        assertEquals(2, valid.setCount)

        // 0 pure sequences => all non-jokers counted, capped at 80
        val noPure = RummyEngine.validateGroups(listOf(impure2, set1, set2), wildJokerRank = 6)
        assertFalse(noPure.isValid)
        assertEquals(79, noPure.deadwoodPoints) // 5+7 + 27 + 40 = 79

        // 1 pure seq, no 2nd seq => non-pure groups counted
        val onlyOneSeq = RummyEngine.validateGroups(listOf(pure1, set1, set2), wildJokerRank = 6)
        assertFalse(onlyOneSeq.isValid)
        assertEquals(67, onlyOneSeq.deadwoodPoints) // 27 + 40

        // 2+ seqs with >=1 pure => only invalid group counted
        val badGroup = MeldGroup(cards = listOf(card(13, Suit.DIAMONDS), card(14, Suit.CLUBS)))
        val partialInvalid = RummyEngine.validateGroups(listOf(pure1, impure2, badGroup), wildJokerRank = 6)
        assertFalse(partialInvalid.isValid)
        assertEquals(20, partialInvalid.deadwoodPoints) // K (10) + A (10)
    }

    @Test
    fun gameplayCycle_drawOpenBlocksPrintedJokerAndGroupingPreservesAllCards() {
        val base = RummyEngine.dealNewRound(stakeCents = 1000L, roundId = 1, random = Random(123))
        val lockedState = base.copy(openDiscardPile = listOf(printedJoker("open_pj")))
        assertFalse(lockedState.canPickDiscard)
        val blockedDraw = RummyEngine.drawFromOpen(lockedState)
        assertEquals(RummyPhase.PLAYER_DRAW, blockedDraw.phase)
        assertEquals(13, blockedDraw.playerCardCount)

        // Draw from closed deck transitions to PLAYER_DISCARD with 14 cards
        val afterClosed = RummyEngine.drawFromClosed(base, Random(123))
        assertEquals(RummyPhase.PLAYER_DISCARD, afterClosed.phase)
        assertEquals(14, afterClosed.playerCardCount)
        assertTrue(afterClosed.playerHasDrawnEver)

        // Group 2 selected cards preserves total count
        val twoIds = afterClosed.playerGroups.flatMap { it.cards }.take(2).map { it.id }.toSet()
        val regrouped = RummyEngine.groupSelectedCards(afterClosed.playerGroups, twoIds)
        assertEquals(14, regrouped.sumOf { it.cards.size })
        assertEquals(twoIds, regrouped.last().cards.map { it.id }.toSet())

        // Discard runs AI turn and returns to turn 2 (unless AI declared)
        val discardId = afterClosed.playerGroups.flatMap { it.cards }.first().id
        val postTurn = RummyEngine.discardAndRunAiTurn(afterClosed, discardId, Random(123))
        assertTrue(postTurn.phase == RummyPhase.PLAYER_DRAW || postTurn.phase == RummyPhase.FINISHED)
        assertEquals(13, postTurn.playerCardCount)
        assertEquals(13, postTurn.opponentHand.size)
    }

    @Test
    fun declareShow_handlesValidWinAndWrongShowPenalty() {
        val pure1 = MeldGroup(cards = listOf(card(2, Suit.SPADES), card(3, Suit.SPADES), card(4, Suit.SPADES)))
        val impure2 = MeldGroup(cards = listOf(card(5, Suit.HEARTS), printedJoker(), card(7, Suit.HEARTS)))
        val set1 = MeldGroup(cards = listOf(card(9, Suit.SPADES), card(9, Suit.HEARTS), card(9, Suit.CLUBS)))
        val set2 = MeldGroup(
            cards = listOf(
                card(12, Suit.SPADES),
                card(12, Suit.HEARTS),
                card(12, Suit.DIAMONDS),
                card(12, Suit.CLUBS)
            )
        )
        val extraCard = card(13, Suit.HEARTS, "extra_k")
        val winningState = RummyGameState(
            roundId = 2,
            phase = RummyPhase.PLAYER_DISCARD,
            stakeCents = 1000L,
            wildJokerRank = 6,
            playerGroups = listOf(pure1, impure2, set1, set2, MeldGroup(cards = listOf(extraCard))),
            opponentHand = listOf(card(13, Suit.CLUBS, "ok1"), card(14, Suit.CLUBS, "ok2"), card(11, Suit.DIAMONDS, "ok3"))
        )

        val winResult = RummyEngine.declareShow(winningState, finishingCardId = extraCard.id)
        assertEquals(RummyPhase.FINISHED, winResult.phase)
        assertEquals("WIN", winResult.lastResult)
        assertEquals(0, winResult.lastPlayerPoints)
        assertEquals(1850L, winResult.lastPayoutCents)
        assertEquals(extraCard, winResult.finishCard)

        // Wrong show => 80-pt penalty and 0 payout
        val badState = winningState.copy(
            phase = RummyPhase.PLAYER_DRAW,
            playerGroups = listOf(
                MeldGroup(cards = listOf(card(2, Suit.SPADES), card(8, Suit.HEARTS), card(13, Suit.DIAMONDS)))
            )
        )
        val lossResult = RummyEngine.declareShow(badState)
        assertEquals(RummyPhase.FINISHED, lossResult.phase)
        assertEquals("LOSS", lossResult.lastResult)
        assertEquals(80, lossResult.lastPlayerPoints)
        assertEquals(0L, lossResult.lastPayoutCents)
    }

    @Test
    fun dropHand_calculatesFirstDropAndMiddleDropCorrectly() {
        val fresh = RummyGameState(
            roundId = 3,
            phase = RummyPhase.PLAYER_DRAW,
            stakeCents = 1000L,
            playerHasDrawnEver = false
        )
        val firstDrop = RummyEngine.dropHand(fresh)
        assertEquals(RummyPhase.FINISHED, firstDrop.phase)
        assertEquals(20, firstDrop.lastPlayerPoints)
        assertEquals(750L, firstDrop.lastPayoutCents)

        val mid = fresh.copy(playerHasDrawnEver = true)
        val middleDrop = RummyEngine.dropHand(mid)
        assertEquals(RummyPhase.FINISHED, middleDrop.phase)
        assertEquals(40, middleDrop.lastPlayerPoints)
        assertEquals(500L, middleDrop.lastPayoutCents)
        assertTrue(firstDrop.statusMessage.contains("₹"))
        assertTrue(middleDrop.statusMessage.contains("₹"))
    }

    @Test
    fun twoStepBotTurn_transitionsThroughAiTurnForAllDifficulties() {
        val base = RummyEngine.dealNewRound(stakeCents = 1000L, roundId = 10, random = Random(55))
        val drawn = RummyEngine.drawFromClosed(base, Random(55))
        val cardId = drawn.playerGroups.flatMap { it.cards }.first().id

        BotDifficulty.entries.forEach { diff ->
            val waitingForBot = RummyEngine.playerDiscardCard(drawn, cardId, botName = "Aarav S.")
            assertEquals(RummyPhase.AI_TURN, waitingForBot.phase)
            assertEquals(13, waitingForBot.playerCardCount)

            val afterBot = RummyEngine.runAiTurn(
                waitingForBot,
                random = Random(55),
                difficulty = diff,
                botName = "Aarav S."
            )
            assertTrue(afterBot.phase == RummyPhase.PLAYER_DRAW || afterBot.phase == RummyPhase.FINISHED)
            assertEquals(13, afterBot.opponentHand.size)
        }
    }

    @Test
    fun botReplyForQuickChat_returnsNonBlankFriendlyResponse() {
        RummyEngine.QUICK_CHATS.forEach { msg ->
            val reply = RummyEngine.botReplyForQuickChat("Priya M.", msg, Random(7))
            assertTrue(reply.isNotBlank())
        }
        assertEquals(4, RummyEngine.BOT_PERSONAS.size)
    }

    @Test
    fun sortGroupsAndReorder_preserveAllCardsAndUpdateOrder() {
        val c1 = card(10, Suit.HEARTS, "h10")
        val c2 = card(4, Suit.CLUBS, "c4")
        val c3 = card(10, Suit.SPADES, "s10")
        val c4 = card(2, Suit.HEARTS, "h2")
        val groups = listOf(MeldGroup(cards = listOf(c1, c2, c3, c4)))

        val bySuit = RummyEngine.sortGroupsBySuit(groups, wildJokerRank = 7)
        assertEquals(3, bySuit.size)
        assertEquals(4, bySuit.sumOf { it.cards.size })
        val suitOrder = bySuit.flatMap { it.cards }.map { it.suit }
        assertEquals(listOf(Suit.SPADES, Suit.HEARTS, Suit.HEARTS, Suit.CLUBS), suitOrder)

        val byValue = RummyEngine.sortGroupsByValue(groups, wildJokerRank = 7)
        assertEquals(4, byValue.sumOf { it.cards.size })
        assertEquals(listOf(2, 4, 10, 10), byValue.first().cards.map { it.rank })

        val gId = groups.first().id
        val movedRight = RummyEngine.reorderCardInGroup(groups, gId, c1.id, +1)
        assertEquals(listOf("c4", "h10", "s10", "h2"), movedRight.first().cards.map { it.id })

        val movedOutOfBounds = RummyEngine.reorderCardInGroup(groups, gId, c1.id, -1)
        assertEquals(listOf("h10", "c4", "s10", "h2"), movedOutOfBounds.first().cards.map { it.id })

        val code = com.example.data.generateRoomInviteCode()
        assertEquals(6, code.length)
        assertTrue(code.all { it in 'A'..'Z' || it in '0'..'9' })
    }
}
