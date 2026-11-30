package com.kotlinsurvivors

import com.kotlinsurvivors.engine.CasinoRules
import com.kotlinsurvivors.engine.CasinoRules.Color
import com.kotlinsurvivors.engine.CasinoRules.Symbol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The rules of the casino games: what pays, the odds shown on the screen, and that the house always keeps a share. */
class CasinoTest {

    @Test fun threeOfAKindPaysItsMultiple() {
        for (s in Symbol.values()) {
            val r = CasinoRules.judgeSlots(listOf(s, s, s))
            if (s == Symbol.CHEST) { assertTrue(r.chest); assertEquals(0, r.payout) }
            else { assertFalse(r.chest); assertEquals(s.threeOfAKind * CasinoRules.SLOTS_BET, r.payout) }
        }
    }

    @Test fun anyPairGivesTheBetBackAndNothingElseDoes() {
        val bet = CasinoRules.SLOTS_BET
        assertEquals(bet, CasinoRules.judgeSlots(listOf(Symbol.CHERRY, Symbol.LEMON, Symbol.CHERRY)).payout)
        assertEquals(bet, CasinoRules.judgeSlots(listOf(Symbol.BAR, Symbol.BAR, Symbol.SEVEN)).payout)
        assertEquals(bet, CasinoRules.judgeSlots(listOf(Symbol.CHEST, Symbol.CHEST, Symbol.BAR)).payout)
        assertFalse("two chests are not a chest", CasinoRules.judgeSlots(listOf(Symbol.CHEST, Symbol.CHEST, Symbol.BAR)).chest)
        assertEquals(0, CasinoRules.judgeSlots(listOf(Symbol.CHERRY, Symbol.LEMON, Symbol.BELL)).payout)
    }

    @Test fun theHouseKeepsAShareOfTheSlotsAndAChestIsWithinReach() {
        val back = CasinoRules.slotsCoinReturn()
        assertTrue("coins back per coin bet: $back", back in 0.55..0.85)
        val chest = CasinoRules.slotsChestChance()
        assertTrue("chest chance: $chest", chest in 0.02..0.05)
        assertTrue(CasinoRules.slotsWinChance() > chest)
        var total = 0.0
        for (s in Symbol.values()) total += s.weight
        assertEquals(CasinoRules.REEL_TOTAL.toDouble(), total, 0.0)
    }

    @Test fun theSlotsFollowTheirOddsOverManyPulls() {
        val random = Random(7)
        val n = 200_000
        var paid = 0L; var chests = 0
        repeat(n) { val r = CasinoRules.spinSlots(random); paid += r.payout; if (r.chest) chests++ }
        assertEquals(CasinoRules.slotsCoinReturn(), paid.toDouble() / n / CasinoRules.SLOTS_BET, 0.03)
        assertEquals(CasinoRules.slotsChestChance(), chests.toDouble() / n, 0.004)
    }

    @Test fun theWheelHasTheRightPockets() {
        assertEquals(37, CasinoRules.POCKETS)
        assertEquals(18, CasinoRules.pocketsFor(Color.RED))
        assertEquals(18, CasinoRules.pocketsFor(Color.BLACK))
        assertEquals(1, CasinoRules.pocketsFor(Color.GREEN))
        assertEquals(Color.GREEN, CasinoRules.colorOf(0))
        assertEquals(Color.RED, CasinoRules.colorOf(1))
        assertEquals(Color.BLACK, CasinoRules.colorOf(2))
        assertEquals(Color.RED, CasinoRules.colorOf(36))
        assertEquals(Color.BLACK, CasinoRules.colorOf(35))
    }

    @Test fun rouletteBetsPayAsAnnounced() {
        val win = CasinoRules.judgeRoulette(Color.RED, 1)
        assertEquals(2 * CasinoRules.ROULETTE_BET, win.payout); assertFalse(win.chest)
        val lose = CasinoRules.judgeRoulette(Color.RED, 2)
        assertEquals(0, lose.payout); assertFalse(lose.chest)
        val zero = CasinoRules.judgeRoulette(Color.GREEN, 0)
        assertEquals(0, zero.payout); assertTrue(zero.chest)
        val zeroOnRed = CasinoRules.judgeRoulette(Color.RED, 0)
        assertEquals(0, zeroOnRed.payout); assertFalse(zeroOnRed.chest)
        val greenMissed = CasinoRules.judgeRoulette(Color.GREEN, 17)
        assertEquals(0, greenMissed.payout); assertFalse(greenMissed.chest)
    }

    @Test fun theColourBetsKeepTheHouseEdgeOfTheZero() {
        val back = CasinoRules.pocketsFor(Color.RED).toDouble() / CasinoRules.POCKETS * CasinoRules.COLOR_MULTIPLIER
        assertTrue("$back", back < 1.0 && back > 0.95)
    }

    @Test fun everyNumberComesUpOnTheWheel() {
        val random = Random(3)
        val seen = HashSet<Int>()
        repeat(5000) { seen += CasinoRules.spinRoulette(Color.RED, random).number }
        assertEquals(37, seen.size)
    }
}
