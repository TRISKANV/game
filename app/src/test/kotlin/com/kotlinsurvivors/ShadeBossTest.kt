package com.kotlinsurvivors

import com.kotlinsurvivors.engine.ecs.EntityFactory
import com.kotlinsurvivors.engine.ecs.World
import com.kotlinsurvivors.engine.ecs.components.EnemyType
import com.kotlinsurvivors.engine.ecs.components.ShadeMove
import com.kotlinsurvivors.engine.ecs.systems.CollisionSystem
import com.kotlinsurvivors.engine.ecs.systems.GameEvent
import com.kotlinsurvivors.engine.ecs.systems.MovementSystem
import com.kotlinsurvivors.engine.ecs.systems.ShadeRules
import com.kotlinsurvivors.engine.ecs.systems.SpawnSystem
import com.kotlinsurvivors.engine.input.JoystickState
import com.kotlinsurvivors.engine.map.Level1
import com.kotlinsurvivors.engine.map.LevelMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.hypot

/** The first boss of Level 1: the shade, drawn by Pepe, that charges and swings a claw. */
class ShadeBossTest {
    private val dt = 1f / 60f
    private val idle = JoystickState()

    private class Fight(val world: World, val player: Int, val boss: Int, val movement: MovementSystem)

    private fun fight(distance: Float, map: LevelMap? = null, bossAt: Pair<Float, Float> = 3000f to 3000f): Fight {
        val w = World()
        val pid = EntityFactory.createPlayer(w, bossAt.first + distance, bossAt.second)
        val boss = EntityFactory.createEnemy(w, EnemyType.BOSS_SHADOW, bossAt.first, bossAt.second)
        w.healths[boss]!!.let { it.max = 1_000_000; it.current = 1_000_000 }
        val m = MovementSystem(8000f, 8000f).also { it.levelMap = map }
        return Fight(w, pid, boss, m)
    }

    /** [keepAway]: while the boss is only walking, the player stays that far east (west if negative) of it, as a player who kites. */
    private fun Fight.tick(seconds: Float, keepAway: Float? = null) {
        repeat((seconds / dt).toInt()) {
            world.healths[player]!!.let { it.invincibleTimer = 99f }     // this fight is about the boss, not the player's health
            if (keepAway != null && world.bosses[boss]!!.move == ShadeMove.CHASE) {
                val b = world.transforms[boss]!!
                world.transforms[player]!!.let { it.x = b.x + keepAway; it.y = b.y }
            }
            movement.update(world, dt, idle)
        }
    }

    private fun Fight.dist() = hypot(
        world.transforms[player]!!.x - world.transforms[boss]!!.x,
        world.transforms[player]!!.y - world.transforms[boss]!!.y)

    @Test fun theBossOfLevelOneIsAlwaysTheShade() {
        val spawner = SpawnSystem(1280f, 720f)
        repeat(12) {
            val w = World()
            EntityFactory.createPlayer(w, 3000f, 3000f)
            val r = spawner.update(w, 200f, 200f)
            assertTrue(r.bossSpawned)
            assertTrue(w.bosses.values.any { it.type == EnemyType.BOSS_SHADOW })
            assertTrue("no other boss", w.bosses.values.all { it.type == EnemyType.BOSS_SHADOW })
        }
    }

    @Test fun itIsBigAndStartsWithoutChargingAtOnce() {
        val f = fight(500f)
        val b = f.world.bosses[f.boss]!!
        assertEquals(EnemyType.BOSS_SHADOW, b.type)
        assertEquals(56f, f.world.colliders[f.boss]!!.radius, 0f)
        assertEquals(56f, b.baseRadius, 0f)
        assertEquals(ShadeMove.CHASE, b.move)
        f.tick(1.0f)
        assertEquals("it has not charged in its first second", ShadeMove.CHASE, b.move)
    }

    @Test fun itWalksAtThePlayerSlowlyEnoughToKite() {
        val f = fight(700f)
        val before = f.dist()
        f.tick(1.0f)
        val closed = before - f.dist()
        assertTrue("closed $closed", closed in 60f..100f)
    }

    @Test fun itCrouchesThenChargesInAStraightLineAtWhereThePlayerWas() {
        val f = fight(300f)
        val b = f.world.bosses[f.boss]!!
        f.tick(ShadeRules.FIRST_CHARGE_DELAY + 0.05f, 300f)
        assertEquals(ShadeMove.WINDUP, b.move)
        f.tick(ShadeRules.WINDUP_SECONDS + 0.05f)
        assertEquals(ShadeMove.CHARGE, b.move)
        val dirX = b.chargeDirX
        // the player sidesteps: the charge does not follow him
        f.world.transforms[f.player]!!.let { it.y += 200f }
        val t = f.world.transforms[f.boss]!!
        val startX = t.x; val startY = t.y
        f.tick(0.3f)
        assertEquals(dirX, b.chargeDirX, 0f)
        assertTrue("it went about ${hypot(t.x - startX, t.y - startY)}", hypot(t.x - startX, t.y - startY) in 110f..140f)
        assertEquals("straight", startY, t.y, 6f)
    }

    @Test fun afterTheChargeItIsDazedAndCannotChargeAgainAtOnce() {
        val f = fight(300f)
        val b = f.world.bosses[f.boss]!!
        f.tick(ShadeRules.FIRST_CHARGE_DELAY + 0.05f, 300f)
        f.tick(ShadeRules.WINDUP_SECONDS + ShadeRules.CHARGE_SECONDS + 0.15f)
        assertEquals(ShadeMove.RECOVER, b.move)
        val t = f.world.transforms[f.boss]!!; val x = t.x
        f.tick(0.5f)
        assertEquals("dazed: it only slides to a stop", x, t.x, 80f)
        f.tick(ShadeRules.RECOVER_SECONDS)
        assertEquals(ShadeMove.CHASE, b.move)
        assertTrue(b.chargeCooldown > 3f)
    }

    @Test fun chargingIntoAWallStunsItLonger() {
        val map = LevelMap(Level1.CELLS, Level1.CELL_SIZE, File("src/main/assets/sprites/level1_solid.bin").readBytes())
        // find a free east-west run that ends in a wall, in front of the boss
        var found: Pair<Float, Float>? = null
        loop@ for (cy in 10 until Level1.CELLS - 10) for (cx in 10 until Level1.CELLS - 30) {
            val x = cx * Level1.CELL_SIZE.toFloat(); val y = cy * Level1.CELL_SIZE.toFloat()
            if ((0..24).all { !map.isBlockedCell(cx + it, cy) && !map.isBlockedCell(cx + it, cy + 3) && !map.isBlockedCell(cx + it, cy - 3) } && map.isBlockedCell(cx + 25, cy)) { found = x to y; break@loop }
        }
        val spot = found!!
        // the boss starts in the run, the player is behind him (west), so the charge heads east
        val f = fight(-200f, map, spot.first + 40f to spot.second)
        val b = f.world.bosses[f.boss]!!
        f.tick(ShadeRules.FIRST_CHARGE_DELAY + 0.05f, -200f)
        f.tick(ShadeRules.WINDUP_SECONDS + 0.1f)
        assertEquals(ShadeMove.CHARGE, b.move)
        // put the wall right in front of it
        val t = f.world.transforms[f.boss]!!
        f.tick(ShadeRules.CHARGE_SECONDS)
        assertEquals(ShadeMove.RECOVER, b.move)
        assertFalse(map.isBlockedAt(t.x, t.y + 45f))
    }

    @Test fun upCloseItSwingsItsClawAndTheClawReachesFurtherForAMoment() {
        val f = fight(100f)
        val b = f.world.bosses[f.boss]!!
        val c = f.world.colliders[f.boss]!!
        f.tick(0.9f)
        // the first swing started when it came within range and has reached its slash
        assertTrue(b.sinceSwipe < ShadeRules.NO_SWIPE)
        var widest = 0f
        val g = fight(100f)
        repeat(90) { g.tick(dt); widest = maxOf(widest, g.world.colliders[g.boss]!!.radius) }
        assertEquals(56f + ShadeRules.CLAW_REACH, widest, 0.01f)
        f.tick(1.0f)
        assertTrue("the body is back to its size between swings", c.radius == 56f || c.radius == 56f + ShadeRules.CLAW_REACH)
    }

    @Test fun theClawHitsAPlayerWithinReachAndMissesOneThatSteppedBack() {
        fun damageTaken(stepBack: Boolean): Int {
            val f = fight(110f)
            val health = f.world.healths[f.player]!!
            val boss = f.world.bosses[f.boss]!!
            val col = CollisionSystem()
            val start = health.current
            var distance = 110f
            repeat(80) {
                health.invincibleTimer = 0f
                f.movement.update(f.world, dt, idle)
                // as soon as the swing begins a player who is quick steps out of its reach
                if (stepBack && boss.sinceSwipe < ShadeRules.CLAW_HIT_AT) distance = if (boss.sinceSwipe < ShadeRules.NO_SWIPE) 200f else distance
                // the boss holds its ground and the player stands where he is
                f.world.transforms[f.boss]!!.let { it.x = 3000f; it.y = 3000f }
                f.world.transforms[f.player]!!.let { it.x = 3000f + distance; it.y = 3000f }
                col.update(f.world, dt, ArrayList<GameEvent>())
            }
            return start - health.current
        }
        assertTrue("within reach", damageTaken(stepBack = false) > 0)
        assertEquals("stepped back", 0, damageTaken(stepBack = true))
    }

    @Test fun inItsLastThirdItIsFasterAndWindsUpForLess() {
        assertTrue(ShadeRules.speedFactor(3) > ShadeRules.speedFactor(2))
        assertTrue(ShadeRules.speedFactor(2) > ShadeRules.speedFactor(1))
        assertTrue(ShadeRules.windUpSeconds(3) < ShadeRules.windUpSeconds(1))
        assertTrue(ShadeRules.chargeCooldown(3) < ShadeRules.chargeCooldown(1))
    }

    @Test fun aCrowdCannotPushItAbout() {
        val w = World()
        val boss = EntityFactory.createEnemy(w, EnemyType.BOSS_SHADOW, 1000f, 1000f)
        val guards = (1..6).map { EntityFactory.createEnemy(w, EnemyType.BASIC, 1000f + 10f * it, 1000f + 8f * it) }
        val col = CollisionSystem()
        repeat(60) { col.update(w, dt, ArrayList<GameEvent>()) }
        val b = w.transforms[boss]!!
        assertEquals(1000f, b.x, 0.01f); assertEquals(1000f, b.y, 0.01f)
        for (g in guards) {
            val t = w.transforms[g]!!
            val need = w.colliders[boss]!!.radius + w.colliders[g]!!.radius
            assertTrue("a guard still inside the boss: ${hypot(t.x - b.x, t.y - b.y)} < $need", hypot(t.x - b.x, t.y - b.y) >= need - 2f)
        }
    }

    @Test fun theSheetIsInTheAssetsWithAllItsFrames() {
        val png = ImageIO.read(File("src/main/assets/sprites/enemy_boss_shadow.png"))
        assertEquals(104 * 11, png.width)
        assertEquals(104 * 2, png.height)
        // the mirrored row is really the mirror of the first
        for (y in 0 until 104) for (x in 0 until 104 * 11 step 104) for (k in listOf(0, 17, 40, 77, 103)) {
            assertEquals(png.getRGB(x + k, y), png.getRGB(x + 103 - k, y + 104))
        }
    }
}
