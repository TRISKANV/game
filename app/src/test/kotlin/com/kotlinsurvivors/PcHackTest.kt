package com.kotlinsurvivors

import com.kotlinsurvivors.engine.PcHack
import com.kotlinsurvivors.engine.map.Level3
import com.kotlinsurvivors.engine.map.LevelMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/** The USB in the PC of the interrogation room: what has to happen before the keys of the station can be searched for. */
class PcHackTest {
    private val dt = 1f / 60f
    private fun hack() = PcHack(Level3.PC_X, Level3.PC_Y)

    private fun hold(h: PcHack, x: Float = Level3.PC_X, y: Float = Level3.PC_Y, seconds: Float = PcHack.HACK_SECONDS + 0.2f): Boolean {
        var done = false
        var t = 0f; var first = true
        while (t < seconds && !done) { done = h.update(dt, x, y, first, true, true); first = false; t += dt }
        return done
    }

    @Test fun holdingTheButtonAtThePcPlugsTheUsbAfterAFewSeconds() {
        val h = hack()
        assertFalse(h.plugged)
        assertFalse("not yet after a second", hold(h, seconds = 1.0f))
        assertTrue(h.progress > 0.3f)
        assertTrue(hold(h))
        assertTrue(h.plugged)
        assertFalse("once plugged the PC offers nothing more", h.near)
    }

    @Test fun letGoOrWalkAwayAndTheProgressIsLost() {
        val h = hack()
        hold(h, seconds = 1.0f)
        h.update(dt, Level3.PC_X, Level3.PC_Y, false, false, true)
        assertEquals(0f, h.progress, 0f)
        hold(h, seconds = 1.0f)
        h.update(dt, Level3.PC_X + 500f, Level3.PC_Y, false, true, true)
        assertEquals(0f, h.progress, 0f)
        assertFalse(h.near)
    }

    @Test fun aButtonAlreadyDownWhenTheGuyWalksUpPlugsNothing() {
        val h = hack()
        repeat(400) { assertFalse(h.update(dt, Level3.PC_X, Level3.PC_Y, false, true, true)) }
        assertFalse(h.plugged); assertEquals(0f, h.progress, 0f)
    }

    @Test fun nothingHappensWhilePlayerCannotUseIt() {
        val h = hack()
        repeat(400) { assertFalse(h.update(dt, Level3.PC_X, Level3.PC_Y, it == 0, true, false)) }
        assertFalse(h.near)
    }

    @Test fun resetPutsTheUsbBackInThePocket() {
        val h = hack(); hold(h); assertTrue(h.plugged)
        h.reset()
        assertFalse(h.plugged)
    }

    @Test fun theStandingPlaceIsFreeReachableFromTheDoorAndAwayFromEveryPlaceToSearch() {
        val map = LevelMap(Level3.CELLS, Level3.CELL_SIZE, File("src/main/assets/sprites/station_solid.bin").readBytes())
        assertFalse(map.isBlockedAt(Level3.PC_X, Level3.PC_Y))
        val n = map.cells; val cs = map.cellSize
        val seen = BooleanArray(n * n); val stack = ArrayDeque<Int>()
        val s = (Level3.SPAWN_Y / cs).toInt() * n + (Level3.SPAWN_X / cs).toInt()
        stack.addLast(s); seen[s] = true
        while (stack.isNotEmpty()) {
            val c = stack.removeLast(); val cx = c % n; val cy = c / n
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                if (map.isBlockedCell(cx + dx, cy + dy)) continue
                val i = (cy + dy) * n + cx + dx
                if (!seen[i]) { seen[i] = true; stack.addLast(i) }
            }
        }
        assertTrue("the PC cannot be reached", seen[(Level3.PC_Y / cs).toInt() * n + (Level3.PC_X / cs).toInt()])
        for (i in Level3.SPOT_X.indices)
            assertTrue("${Level3.SPOT_NAMES[i]} is too close to the PC", hypot(Level3.SPOT_X[i] - Level3.PC_X, Level3.SPOT_Y[i] - Level3.PC_Y) > 2 * PcHack.REACH)
        // the screen and the socket are on the desk, not on the floor the player walks
        assertTrue(map.isBlockedAt(Level3.PC_SCREEN_X, Level3.PC_SCREEN_Y + 30f) || map.isBlockedAt(Level3.PC_PORT_X, Level3.PC_PORT_Y + 30f))
    }
}
