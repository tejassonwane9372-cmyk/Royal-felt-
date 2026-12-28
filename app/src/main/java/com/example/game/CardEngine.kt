package com.example.game

import kotlin.random.Random

enum class Suit(val symbol: String, val isRed: Boolean, val label: String) {
    SPADES("♠", false, "Spades"),
    HEARTS("♥", true, "Hearts"),
    DIAMONDS("♦", true, "Diamonds"),
    CLUBS("♣", false, "Clubs")
}

data class PlayingCard(
    val id: String,
    val rank: Int, // 2..14 (14 = Ace), 0 for printed joker
    val suit: Suit,
    val isPrintedJoker: Boolean = false
) {
    val rankLabel: String
        get() = when {
            isPrintedJoker -> "JKR"
            rank == 14 -> "A"
            rank == 13 -> "K"
            rank == 12 -> "Q"
            rank == 11 -> "J"
            else -> rank.toString()
        }

    val pointValue: Int
        get() = when {
            isPrintedJoker -> 0
            rank >= 11 -> 10
            else -> rank
        }
}

enum class PappuSymbol(val label: String, val glyph: String, val isRed: Boolean) {
    HEART("Heart", "♥", true),
    SPADE("Spade", "♠", false),
    DIAMOND("Diamond", "♦", true),
    CLUB("Club", "♣", false),
    FLAG("Flag", "⚑", true),
    CROWN("Crown", "♛", false)
}

data class TeenPattiEval(
    val tier: Int, // 6=Trail, 5=PureSeq, 4=Seq, 3=Color, 2=Pair, 1=High
    val name: String,
    val tieBreakers: List<Int>
) : Comparable<TeenPattiEval> {
    override fun compareTo(other: TeenPattiEval): Int {
        if (tier != other.tier) return tier.compareTo(other.tier)
        for (i in 0 until minOf(tieBreakers.size, other.tieBreakers.size)) {
            if (tieBreakers[i] != other.tieBreakers[i]) return tieBreakers[i].compareTo(other.tieBreakers[i])
        }
        return 0
    }
}

object CardEngine {

    fun createShuffledDeck(prefix: String = "d"): MutableList<PlayingCard> {
        val deck = mutableListOf<PlayingCard>()
        var idx = 0
        for (suit in Suit.entries) {
            for (rank in 2..14) {
                deck.add(PlayingCard(id = "${prefix}_${idx++}_${suit.name}_$rank", rank = rank, suit = suit))
            }
        }
        deck.shuffle(Random.Default)
        return deck
    }

    fun evaluateTeenPatti(hand: List<PlayingCard>): TeenPattiEval {
        require(hand.size == 3)
        val sortedDesc = hand.map { it.rank }.sortedDescending()
        val sameSuit = hand.map { it.suit }.distinct().size == 1
        val isSequential = isThreeCardSequence(sortedDesc)
        val counts = hand.groupingBy { it.rank }.eachCount()

        return when {
            counts.size == 1 -> TeenPattiEval(6, "Trail (Three of a Kind)", sortedDesc)
            sameSuit && isSequential -> TeenPattiEval(5, "Pure Sequence", sequenceScore(sortedDesc))
            isSequential -> TeenPattiEval(4, "Sequence (Run)", sequenceScore(sortedDesc))
            sameSuit -> TeenPattiEval(3, "Color (Flush)", sortedDesc)
            counts.size == 2 -> {
                val pairRank = counts.entries.first { it.value == 2 }.key
                val kicker = counts.entries.first { it.value == 1 }.key
                TeenPattiEval(2, "Pair", listOf(pairRank, kicker))
            }
            else -> TeenPattiEval(1, "High Card", sortedDesc)
        }
    }

    private fun isThreeCardSequence(desc: List<Int>): Boolean {
        if (desc == listOf(14, 3, 2)) return true // A-2-3 valid
        return desc[0] - desc[1] == 1 && desc[1] - desc[2] == 1
    }

    private fun sequenceScore(desc: List<Int>): List<Int> =
        if (desc == listOf(14, 3, 2)) listOf(14, 2, 1) else desc

    /**
     * Checks if a 3+ card group forms a pure sequence (same suit consecutive ranks).
     */
    fun isPureSequence(cards: List<PlayingCard>): Boolean {
        if (cards.size < 3) return false
        if (cards.map { it.suit }.distinct().size != 1) return false
        val ranks = cards.map { it.rank }.sorted()
        val normal = ranks.zipWithNext().all { (a, b) -> b - a == 1 }
        if (normal) return true
        // Support Ace-low sequence (A-2-3...)
        val aceLow = ranks.map { if (it == 14) 1 else it }.sorted()
        return aceLow.zipWithNext().all { (a, b) -> b - a == 1 }
    }

    /**
     * Checks if a 3+ card group forms a valid set (same rank, distinct suits).
     */
    fun isValidSet(cards: List<PlayingCard>): Boolean {
        if (cards.size !in 3..4) return false
        val sameRank = cards.map { it.rank }.distinct().size == 1
        val uniqueSuits = cards.map { it.suit }.distinct().size == cards.size
        return sameRank && uniqueSuits
    }

    /**
     * Automatically organizes a 13-card Rummy hand and computes best deadwood points
     * for instant player feedback.
     */
    data class RummyAnalysis(
        val pureSequences: List<List<PlayingCard>>,
        val sets: List<List<PlayingCard>>,
        val deadwood: List<PlayingCard>,
        val deadwoodPoints: Int,
        val canDeclare: Boolean
    )

    fun analyzeRummyHand(hand: List<PlayingCard>): RummyAnalysis {
        val remaining = hand.toMutableList()
        val pureSeqs = mutableListOf<List<PlayingCard>>()
        val sets = mutableListOf<List<PlayingCard>>()

        // Extract pure sequences greedily by suit
        for (suit in Suit.entries) {
            val suited = remaining.filter { it.suit == suit }.sortedBy { it.rank }
            var i = 0
            while (i < suited.size) {
                val run = mutableListOf(suited[i])
                var j = i + 1
                while (j < suited.size) {
                    if (suited[j].rank == run.last().rank + 1) {
                        run.add(suited[j])
                    } else if (suited[j].rank > run.last().rank + 1) {
                        break
                    }
                    j++
                }
                if (run.size >= 3) {
                    pureSeqs.add(run)
                    remaining.removeAll(run.toSet())
                    i = j
                } else {
                    i++
                }
            }
        }

        // Extract sets from remaining
        val byRank = remaining.groupBy { it.rank }
        for ((_, group) in byRank) {
            val distinctSuit = group.distinctBy { it.suit }
            if (distinctSuit.size >= 3) {
                val chosen = distinctSuit.take(4)
                sets.add(chosen)
                remaining.removeAll(chosen.toSet())
            }
        }

        val points = remaining.sumOf { it.pointValue }.coerceAtMost(80)
        val canDeclare = pureSeqs.isNotEmpty() && (pureSeqs.size + sets.size >= 2) && points <= 15
        return RummyAnalysis(pureSeqs, sets, remaining, points, canDeclare)
    }

    fun sortRummyHand(hand: List<PlayingCard>): List<PlayingCard> =
        hand.sortedWith(compareBy({ it.suit.ordinal }, { it.rank }))
}
