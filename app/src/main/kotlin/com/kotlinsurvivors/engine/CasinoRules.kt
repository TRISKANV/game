package com.kotlinsurvivors.engine

import kotlin.random.Random

/**
 * The games of the casino: a slot machine and a simple roulette. The odds are fixed and shown to the player on the
 * screen, so everything here is plain arithmetic that can be tested on its own. A prize is either coins or a chest
 * (the same chest the bosses leave, see [ChestRules]).
 *
 * Pure Kotlin, no Android types.
 */
object CasinoRules {

    const val SLOTS_BET = 20
    const val ROULETTE_BET = 30

    /** The symbols of the reels, with how often each one shows up on a reel (out of [REEL_TOTAL]). */
    enum class Symbol(val weight: Int, val threeOfAKind: Int) {
        CHEST(31, 0),       // three of them: a chest
        CHERRY(24, 6),
        LEMON(18, 10),
        BELL(13, 15),
        BAR(9, 30),
        SEVEN(5, 100)
    }

    val REEL_TOTAL: Int = Symbol.values().sumOf { it.weight }

    /** Any two equal symbols (the third one different) give the bet back. */
    const val PAIR_MULTIPLIER = 1

    /** What came out of one pull of the lever. [payout] is what is paid in total (the bet is already paid when the lever is pulled). */
    data class SlotsResult(val reels: List<Symbol>, val payout: Int, val chest: Boolean)

    private fun spinReel(random: Random): Symbol {
        var pick = random.nextInt(REEL_TOTAL)
        for (s in Symbol.values()) {
            if (pick < s.weight) return s
            pick -= s.weight
        }
        return Symbol.CHERRY
    }

    fun spinSlots(random: Random = Random.Default): SlotsResult = judgeSlots(List(3) { spinReel(random) })

    /** What three symbols pay. Separate from the spin so every combination can be checked. */
    fun judgeSlots(reels: List<Symbol>): SlotsResult {
        val first = reels[0]
        if (reels.all { it == first }) {
            return if (first == Symbol.CHEST) SlotsResult(reels, 0, true)
            else SlotsResult(reels, first.threeOfAKind * SLOTS_BET, false)
        }
        if (reels[0] == reels[1] || reels[1] == reels[2] || reels[0] == reels[2]) return SlotsResult(reels, PAIR_MULTIPLIER * SLOTS_BET, false)
        return SlotsResult(reels, 0, false)
    }

    /** Every combination of the three reels with its probability: what the odds shown on the screen are computed from. */
    private fun allSlotCombinations(): Sequence<Pair<SlotsResult, Double>> = sequence {
        for (a in Symbol.values()) for (b in Symbol.values()) for (c in Symbol.values()) {
            val p = a.weight.toDouble() * b.weight * c.weight / REEL_TOTAL / REEL_TOTAL / REEL_TOTAL
            yield(judgeSlots(listOf(a, b, c)) to p)
        }
    }

    /** Coins paid back per coin bet on the slots, on average, leaving the chests out. */
    fun slotsCoinReturn(): Double = allSlotCombinations().sumOf { (r, p) -> r.payout * p } / SLOTS_BET

    /** The chance that a pull of the lever wins a chest. */
    fun slotsChestChance(): Double = allSlotCombinations().filter { it.first.chest }.sumOf { it.second }

    /** The chance that a pull pays anything at all. */
    fun slotsWinChance(): Double = allSlotCombinations().filter { it.first.chest || it.first.payout > 0 }.sumOf { it.second }

    // ── roulette ─────────────────────────────────────────────────────────────

    enum class Color { RED, BLACK, GREEN }

    private val REDS = setOf(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)

    /** A single zero, as in the European wheel: 37 pockets. */
    const val POCKETS = 37

    fun colorOf(number: Int): Color = when {
        number == 0 -> Color.GREEN
        number in REDS -> Color.RED
        else -> Color.BLACK
    }

    /** Red or black pay double; the zero pays a chest and nothing else. */
    const val COLOR_MULTIPLIER = 2

    data class RouletteResult(val number: Int, val color: Color, val bet: Color, val payout: Int, val chest: Boolean)

    fun spinRoulette(bet: Color, random: Random = Random.Default): RouletteResult = judgeRoulette(bet, random.nextInt(POCKETS))

    fun judgeRoulette(bet: Color, number: Int): RouletteResult {
        val color = colorOf(number)
        return when {
            color != bet -> RouletteResult(number, color, bet, 0, false)
            color == Color.GREEN -> RouletteResult(number, color, bet, 0, true)
            else -> RouletteResult(number, color, bet, COLOR_MULTIPLIER * ROULETTE_BET, false)
        }
    }

    /** How many of the 37 pockets win for each bet. */
    fun pocketsFor(bet: Color): Int = (0 until POCKETS).count { colorOf(it) == bet }
}

/** What the casino screen can ask of the engine. */
sealed class CasinoCommand {
    object PullLever : CasinoCommand()
    data class Spin(val bet: CasinoRules.Color) : CasinoCommand()
    /** The screen finished showing the result: a chest that was won comes out now. */
    object Shown : CasinoCommand()
    object Leave : CasinoCommand()
}

/** The last result of the casino, for the screen to show. [spin] grows with every spin so a repeated result still counts as new. */
data class CasinoResult(
    val spin: Int = 0,
    /** 1 = slots, 2 = roulette, 0 = nothing played yet. */
    val game: Int = 0,
    val reel1: Int = 0, val reel2: Int = 0, val reel3: Int = 0,
    val number: Int = 0,
    val bet: Int = 0,
    val payout: Int = 0,
    val chest: Boolean = false
)
