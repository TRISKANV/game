package com.kotlinsurvivors

import com.kotlinsurvivors.engine.CityChase
import com.kotlinsurvivors.engine.CasinoCommand
import com.kotlinsurvivors.engine.CasinoRules
import com.kotlinsurvivors.engine.GameEngine
import com.kotlinsurvivors.engine.Wardrobe
import com.kotlinsurvivors.engine.WardrobeCommand
import com.kotlinsurvivors.features.game.domain.model.CarPrompt
import com.kotlinsurvivors.engine.ecs.components.EnemyType
import com.kotlinsurvivors.engine.ecs.components.PatrolState
import com.kotlinsurvivors.engine.lab.LabCommand
import com.kotlinsurvivors.engine.map.Level1
import com.kotlinsurvivors.engine.map.Level2
import com.kotlinsurvivors.engine.map.Level3
import com.kotlinsurvivors.engine.map.Level4
import com.kotlinsurvivors.engine.map.LevelFlow
import com.kotlinsurvivors.engine.map.LevelMap
import com.kotlinsurvivors.engine.map.Levels
import com.kotlinsurvivors.features.game.domain.model.LevelNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/** The city across the east bridge: its files, the bridge, the officers on their rounds and the chase. */
class CityTest {

    private val dir = File("src/main/assets/sprites")
    private fun levelOne() = LevelMap(Level1.CELLS, Level1.CELL_SIZE, File(dir, "level1_solid.bin").readBytes())
    private fun levelTwo() = LevelMap(Level2.CELLS, Level2.CELL_SIZE, File(dir, "level2_solid.bin").readBytes())
    private fun station()  = LevelMap(Level3.CELLS, Level3.CELL_SIZE, File(dir, "station_solid.bin").readBytes())
    private fun city()     = LevelMap(Level4.CELLS, Level4.CELL_SIZE, File(dir, "city_solid.bin").readBytes())

    // ── files and places ─────────────────────────────────────────────────────

    @Test fun theCityFilesMatchTheMetadata() {
        val info = Levels.CITY
        assertEquals(4, info.number)
        assertEquals(4, Levels.COUNT)
        assertEquals(info, Levels.of(4))
        assertEquals(Level4.CELLS * Level4.CELLS, File(dir, info.solidFile).length().toInt())
        val picture = ImageIO.read(File(dir, info.artFile))
        assertEquals((Level4.WORLD_SIZE / Level4.IMAGE_SCALE).toInt(), picture.width)
        assertEquals(picture.width, picture.height)
    }

    @Test fun theCityIsMediumSized() {
        assertTrue(Level4.WORLD_SIZE < Level2.WORLD_SIZE)
        assertTrue(Level4.WORLD_SIZE >= 2000f)
    }

    @Test fun theSpawnTheDoorsTheBeatsAndTheReinforcementsAreOnFreeGround() {
        val m = city()
        assertFalse(m.isBlockedAt(Level4.SPAWN_X, Level4.SPAWN_Y))
        assertTrue(m.isBlockedAt(5f, 5f))
        assertFalse("the shop door can be reached", m.isBlockedAt(Level4.CLOTHES_DOOR_X, Level4.CLOTHES_DOOR_Y + 24f))
        assertFalse(m.isBlockedAt(Level4.CASINO_DOOR_X, Level4.CASINO_DOOR_Y + 24f))
        assertFalse(m.isBlockedAt(Level4.MISSION_DOOR_X, Level4.MISSION_DOOR_Y + 24f))
        val spots = Level4.REINFORCEMENTS
        assertTrue(spots.size / 2 >= 6)
        for (k in 0 until spots.size / 2) assertFalse("spot $k", m.isBlockedAt(spots[k * 2], spots[k * 2 + 1]))
        assertTrue("enough officers walking about", Level4.COP_ROUTES.size >= 10)
        for (route in Level4.COP_ROUTES) {
            val n = route.size / 2
            for (k in 0 until n) assertFalse(m.isBlockedAt(route[k * 2], route[k * 2 + 1]))
            if (n > 1) for (k in 0 until n) {
                val a = k * 2; val b = ((k + 1) % n) * 2
                assertTrue("a beat crosses a wall", m.hasLineOfSight(route[a], route[a + 1], route[b], route[b + 1]))
            }
        }
    }

    @Test fun theBridgeIsOpenWaterIsNotAndBothEndsLineUp() {
        val two = levelTwo(); val c = city()
        var x = Level2.BRIDGE_X - 160f
        while (x < Level2.WORLD_SIZE - 40f) {
            assertFalse("deck of the plaza side at x=$x", two.isBlockedAt(x, (Level2.BRIDGE_Y0 + Level2.BRIDGE_Y1) / 2f))
            x += 16f
        }
        assertTrue("the water beside the deck blocks", two.isBlockedAt(Level2.WORLD_SIZE - 60f, Level2.BRIDGE_Y0 - 24f))
        assertTrue(two.isBlockedAt(Level2.WORLD_SIZE - 60f, Level2.BRIDGE_Y1 + 24f))
        val midY = (Level4.BRIDGE_Y0 + Level4.BRIDGE_Y1) / 2f
        x = 100f
        while (x < Level4.SPAWN_X) {
            assertFalse("deck of the city side at x=$x", c.isBlockedAt(x, midY))
            x += 16f
        }
        assertTrue(c.isBlockedAt(200f, Level4.BRIDGE_Y0 - 40f))
        assertFalse("where he comes back to is open", two.isBlockedAt(Level2.BRIDGE_RETURN_X, Level2.BRIDGE_RETURN_Y))
    }

    // ── the way across ───────────────────────────────────────────────────────

    private fun toLevel2(flow: LevelFlow) {
        flow.openExit(); flow.startTrip()
        var guard = 0
        while (flow.level == 1 && guard++ < 600) flow.update(1f / 60f, 0f, 0f)
        while (flow.isTravelling && guard++ < 1200) flow.update(1f / 60f, 0f, 0f)
        assertEquals(2, flow.level)
    }

    @Test fun theBridgeTakesTheWalkerToTheCityAndBack() {
        val flow = LevelFlow()
        toLevel2(flow)
        val midY = (Level2.BRIDGE_Y0 + Level2.BRIDGE_Y1) / 2f
        assertFalse("before the bridge nothing happens", flow.update(1f / 60f, Level2.BRIDGE_X - 100f, midY))
        assertFalse(flow.isTravelling)
        var swaps = 0; var steps = 0
        while ((flow.level == 2 || flow.isTravelling || steps == 0) && steps++ < 600)
            if (flow.update(1f / 60f, Level2.BRIDGE_X + 10f, midY)) swaps++
        assertEquals(1, swaps)
        assertEquals(4, flow.level)
        assertEquals(2, flow.previous)

        swaps = 0; steps = 0
        val cityMidY = (Level4.BRIDGE_Y0 + Level4.BRIDGE_Y1) / 2f
        while ((flow.level == 4 || flow.isTravelling || steps == 0) && steps++ < 600)
            if (flow.update(1f / 60f, Level4.BRIDGE_EXIT_X - 10f, cityMidY)) swaps++
        assertEquals(1, swaps)
        assertEquals(2, flow.level)
        assertEquals(4, flow.previous)
    }

    @Test fun nobodyDrivesAcrossTheBridge() {
        val flow = LevelFlow()
        toLevel2(flow)
        val midY = (Level2.BRIDGE_Y0 + Level2.BRIDGE_Y1) / 2f
        repeat(300) { flow.update(1f / 60f, Level2.BRIDGE_X + 10f, midY, driving = true) }
        assertEquals(2, flow.level)
        assertFalse(flow.isTravelling)
    }

    // ── the rules of the chase ───────────────────────────────────────────────

    @Test fun theChaseStartsOnceAndEndsAfterTheQuota() {
        val c = CityChase()
        assertEquals(CityChase.Phase.CALM, c.phase)
        assertEquals("kills in calm do not count", false, c.copKilled())
        assertEquals(0, c.kills)
        assertTrue(c.alarm())
        assertFalse("the alarm goes once", c.alarm())
        repeat(CityChase.GOAL - 1) { assertFalse(c.copKilled()) }
        assertEquals(CityChase.Phase.CHASE, c.phase)
        assertTrue(c.copKilled())
        assertEquals(CityChase.Phase.CLEARED, c.phase)
        assertEquals(0, c.reinforcements(100f, 0))
        assertFalse(c.alarm())
    }

    @Test fun reinforcementsComeInWavesAndNeverExceedTheLimitsOrTheQuota() {
        val c = CityChase(); c.alarm()
        assertEquals("first wave waits", 0, c.reinforcements(1f, 12))
        var alive = 12; var brought = 0
        var t = 0f
        while (c.phase == CityChase.Phase.CHASE && t < 2000f) {
            val n = c.reinforcements(0.1f, alive)
            assertTrue(n in 0..CityChase.WAVE_SIZE)
            alive += n; brought += n
            assertTrue("never above the limit", alive <= CityChase.MAX_ALIVE)
            assertTrue("never more than the quota in total", c.kills + alive <= CityChase.GOAL)
            if (alive > 0 && (t * 10).toInt() % 7 == 0) { alive--; c.copKilled() }
            t += 0.1f
        }
        assertEquals(CityChase.Phase.CLEARED, c.phase)
        assertEquals("every officer needed was brought", CityChase.GOAL - 12, brought)
    }

    // ── the engine ───────────────────────────────────────────────────────────

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var engine: GameEngine? = null

    @After fun stopEngine() { engine?.release() }

    private fun waitFor(what: String, millis: Long = 9000L, test: () -> Boolean) {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) { if (test()) return; Thread.sleep(20) }
        throw AssertionError("timed out waiting for $what")
    }

    private fun startInTheCity(casinoRandom: kotlin.random.Random = kotlin.random.Random.Default): GameEngine {
        val e = GameEngine(1280f, 720f, loadLevelMap = { levelOne() }, laboratory = true,
            loadNextLevelMap = { levelTwo() }, loadStationMap = { station() }, loadCityMap = { city() }, casinoRandom = casinoRandom)
        engine = e
        e.start(scope)
        waitFor("engine running") { e.world.getPlayerEntity() != -1 }
        e.sendLabCommand(LabCommand.GoToLevel2)
        waitFor("level 2") { e.gameState.value.levelNumber == 2 && e.gameState.value.levelFade == 0f }
        e.sendLabCommand(LabCommand.ClearEnemies)
        val pid = e.world.getPlayerEntity()
        e.world.transforms[pid]!!.let { it.x = Level2.BRIDGE_X + 20f; it.y = (Level2.BRIDGE_Y0 + Level2.BRIDGE_Y1) / 2f }
        waitFor("the city") { e.gameState.value.levelNumber == 4 && e.gameState.value.levelFade == 0f }
        return e
    }

    private fun cops(e: GameEngine) = e.world.enemies.filterValues { it.type == EnemyType.COP }

    @Test fun crossingTheBridgeLeavesTheWalkerAtTheWestEndOfTheCity() {
        val e = startInTheCity()
        val t = e.world.transforms[e.world.getPlayerEntity()]!!
        assertEquals(Level4.SPAWN_X, t.x, 2f)
        assertEquals(Level4.SPAWN_Y, t.y, 2f)
        assertEquals(LevelNotice.CITY, e.gameState.value.levelNotice)
        assertEquals(-1, e.gameState.value.cityKills)
    }

    @Test fun theOfficersWalkTheirRoundsAndNothingElseSpawnsInTheCity() {
        val e = startInTheCity()
        assertEquals(Level4.COP_ROUTES.size, cops(e).size)
        assertTrue(cops(e).values.all { it.patrol == PatrolState.WALK })
        val before = cops(e).keys.associateWith { e.world.transforms[it]!!.let { p -> p.x to p.y } }
        Thread.sleep(2500)
        assertEquals("no random monsters in the streets", Level4.COP_ROUTES.size, e.world.enemies.size)
        val moved = before.count { (id, p) -> e.world.transforms[id]?.let { q -> Math.hypot((q.x - p.first).toDouble(), (q.y - p.second).toDouble()) > 15.0 } == true }
        assertTrue("officers on a beat walk, $moved moved", moved >= 4)
    }

    @Test fun anOfficerWhoSeesThePlayerMakesEveryoneComeAndMoreArrive() {
        val e = startInTheCity()
        val pid = e.world.getPlayerEntity()
        e.sendLabCommand(LabCommand.SetInvincible(true))
        // the player steps right in front of an officer's beat
        val route = Level4.COP_ROUTES[0]
        e.world.transforms[pid]!!.let { it.x = route[0] + 60f; it.y = route[1] + 40f }
        waitFor("the chase", 12000L) { e.gameState.value.cityKills >= 0 }
        waitFor("everyone chases", 12000L) { cops(e).values.all { it.patrol == PatrolState.NONE } }
        // all of the walking officers are on him; once the streets are empty the reinforcements come from the ends of the city
        e.sendLabCommand(LabCommand.ClearEnemies)
        waitFor("reinforcements", 15000L) { cops(e).isNotEmpty() }
        assertTrue("they come after him", cops(e).values.all { it.patrol == PatrolState.NONE })
        Thread.sleep(6000)
        assertTrue("never more than the limit at once", cops(e).size <= CityChase.MAX_ALIVE)
    }

    @Test fun walkingBackAcrossTheBridgeLeavesThePlazaWithoutOfficers() {
        val e = startInTheCity()
        val pid = e.world.getPlayerEntity()
        e.world.transforms[pid]!!.let { it.x = Level4.BRIDGE_EXIT_X - 20f; it.y = (Level4.BRIDGE_Y0 + Level4.BRIDGE_Y1) / 2f }
        waitFor("the plaza") { e.gameState.value.levelNumber == 2 && e.gameState.value.levelFade == 0f }
        assertTrue(cops(e).isEmpty())
        val t = e.world.transforms[pid]!!
        assertEquals(Level2.BRIDGE_RETURN_X, t.x, 2f)
        assertEquals(Level2.BRIDGE_RETURN_Y, t.y, 2f)
        Thread.sleep(800)
        assertEquals("he is not taken back at once", 2, e.gameState.value.levelNumber)
    }

    // ── the clothes shop ─────────────────────────────────────────────────────

    private fun atTheClothesDoor(e: GameEngine) {
        val pid = e.world.getPlayerEntity()
        e.world.transforms[pid]!!.let { it.x = Level4.CLOTHES_DOOR_X; it.y = Level4.CLOTHES_DOOR_Y + 40f }
        waitFor("the button of the shop") { e.gameState.value.carPrompt == CarPrompt.SHOP }
    }

    private fun press(e: GameEngine) { e.setCarButton(true); Thread.sleep(150); e.setCarButton(false) }

    @Test fun theFittingRoomOpensAtTheDoorFreezesTheGameAndSellsClothes() {
        val e = startInTheCity()
        val pid = e.world.getPlayerEntity()
        assertEquals("no button away from the door", CarPrompt.NONE, e.gameState.value.carPrompt)
        atTheClothesDoor(e)
        press(e)
        waitFor("the fitting room") { e.gameState.value.wardrobeOpen }
        val frozenAt = e.gameState.value.elapsedTime
        Thread.sleep(500)
        assertEquals("the game waits", frozenAt, e.gameState.value.elapsedTime, 0.001f)

        e.world.players[pid]!!.coins = Wardrobe.HOOD_PRICE - 1
        e.wardrobeCommand(WardrobeCommand.Buy(Wardrobe.Slot.HOOD, 1))
        Thread.sleep(300)
        assertEquals("too poor", 0, e.gameState.value.outfitHood)
        assertEquals(Wardrobe.HOOD_PRICE - 1, e.world.players[pid]!!.coins)

        e.world.players[pid]!!.coins = Wardrobe.HOOD_PRICE + Wardrobe.CAP_PRICE + 5
        e.wardrobeCommand(WardrobeCommand.Buy(Wardrobe.Slot.HOOD, 1))
        e.wardrobeCommand(WardrobeCommand.Buy(Wardrobe.Slot.HEAD, 1))
        waitFor("both on") { e.gameState.value.outfitHood == 1 && e.gameState.value.outfitHead == 1 }
        assertEquals(5, e.world.players[pid]!!.coins)
        assertEquals(5, e.gameState.value.playerCoins)

        e.wardrobeCommand(WardrobeCommand.Wear(Wardrobe.Slot.HOOD, 0))
        waitFor("black again") { e.gameState.value.outfitHood == 0 }
        assertTrue("still owns the crimson one", (e.gameState.value.ownedHoods shr 1) and 1 == 1)

        e.wardrobeCommand(WardrobeCommand.Leave)
        waitFor("closed") { !e.gameState.value.wardrobeOpen }
        waitFor("the game runs again") { e.gameState.value.elapsedTime > frozenAt + 0.3f }
        assertEquals("the clothes stay on", 1, e.gameState.value.outfitHead)
    }

    @Test fun noFittingRoomWhileTheWholeCityIsAfterHim() {
        val e = startInTheCity()
        e.sendLabCommand(LabCommand.SetInvincible(true))
        val route = Level4.COP_ROUTES[0]
        e.world.transforms[e.world.getPlayerEntity()]!!.let { it.x = route[0] + 60f; it.y = route[1] + 40f }
        waitFor("the chase", 12000L) { e.gameState.value.cityKills >= 0 }
        e.world.transforms[e.world.getPlayerEntity()]!!.let { it.x = Level4.CLOTHES_DOOR_X; it.y = Level4.CLOTHES_DOOR_Y + 40f }
        Thread.sleep(600)
        assertTrue(e.gameState.value.carPrompt != CarPrompt.SHOP)
        press(e)
        Thread.sleep(300)
        assertFalse(e.gameState.value.wardrobeOpen)
    }

    // ── the casino ───────────────────────────────────────────────────────────

    /** A random source that always comes up with the lowest value: the zero of the wheel and the first symbol (the chest) of the reels. */
    private val alwaysZero = object : kotlin.random.Random() { override fun nextBits(bitCount: Int) = 0 }

    private fun atTheCasinoDoor(e: GameEngine) {
        e.world.transforms[e.world.getPlayerEntity()]!!.let { it.x = Level4.CASINO_DOOR_X; it.y = Level4.CASINO_DOOR_Y + 40f }
        waitFor("the button of the casino") { e.gameState.value.carPrompt == CarPrompt.CASINO }
    }

    @Test fun theCasinoOpensAtItsDoorAndTheGameWaitsInside() {
        val e = startInTheCity()
        atTheCasinoDoor(e)
        press(e)
        waitFor("the casino") { e.gameState.value.casinoOpen }
        val frozenAt = e.gameState.value.elapsedTime
        Thread.sleep(500)
        assertEquals(frozenAt, e.gameState.value.elapsedTime, 0.001f)
        e.casinoCommand(CasinoCommand.Leave)
        waitFor("closed") { !e.gameState.value.casinoOpen }
        waitFor("running again") { e.gameState.value.elapsedTime > frozenAt + 0.3f }
    }

    @Test fun aBetNeedsTheCoinsAndTakesThemWhenPlayed() {
        val e = startInTheCity(alwaysZero)
        val pid = e.world.getPlayerEntity()
        atTheCasinoDoor(e); press(e)
        waitFor("the casino") { e.gameState.value.casinoOpen }
        e.world.players[pid]!!.coins = CasinoRules.ROULETTE_BET - 1
        e.casinoCommand(CasinoCommand.Spin(CasinoRules.Color.RED))
        Thread.sleep(300)
        assertEquals("not enough coins: nothing is played", 0, e.gameState.value.casinoResult.spin)
        assertEquals(CasinoRules.ROULETTE_BET - 1, e.world.players[pid]!!.coins)

        e.world.players[pid]!!.coins = 100
        e.casinoCommand(CasinoCommand.Spin(CasinoRules.Color.RED))      // the wheel always stops on the zero: red loses
        waitFor("the spin") { e.gameState.value.casinoResult.spin == 1 }
        val r = e.gameState.value.casinoResult
        assertEquals(0, r.number); assertEquals(0, r.payout); assertFalse(r.chest)
        assertEquals(70, e.world.players[pid]!!.coins)
        assertEquals(70, e.gameState.value.playerCoins)
    }

    @Test fun aChestWonAtTheCasinoComesOutThroughTheChestScreenOnlyOnceShown() {
        val e = startInTheCity(alwaysZero)
        val pid = e.world.getPlayerEntity()
        atTheCasinoDoor(e); press(e)
        waitFor("the casino") { e.gameState.value.casinoOpen }
        e.world.players[pid]!!.coins = 100
        e.casinoCommand(CasinoCommand.Spin(CasinoRules.Color.GREEN))    // the zero: a chest
        waitFor("the spin") { e.gameState.value.casinoResult.chest }
        assertEquals("the coins of the bet are gone", 70, e.world.players[pid]!!.coins)
        Thread.sleep(300)
        assertEquals("the chest waits until the screen has shown the result", null, e.gameState.value.chestReward)
        e.casinoCommand(CasinoCommand.Spin(CasinoRules.Color.RED))
        Thread.sleep(300)
        assertEquals("no new game while a chest is due", 1, e.gameState.value.casinoResult.spin)

        e.casinoCommand(CasinoCommand.Shown)
        waitFor("the chest") { e.gameState.value.chestReward != null }
        e.confirmChest()
        waitFor("the chest is done") { e.gameState.value.chestReward == null }
        assertTrue(e.gameState.value.casinoOpen)
    }

    @Test fun theSlotsPayAndTheChestSymbolsGiveAChest() {
        val e = startInTheCity(alwaysZero)
        val pid = e.world.getPlayerEntity()
        atTheCasinoDoor(e); press(e)
        waitFor("the casino") { e.gameState.value.casinoOpen }
        e.world.players[pid]!!.coins = 50
        e.casinoCommand(CasinoCommand.PullLever)                         // three chests on the reels
        waitFor("the pull") { e.gameState.value.casinoResult.spin == 1 }
        val r = e.gameState.value.casinoResult
        assertEquals(1, r.game); assertTrue(r.chest)
        assertEquals(CasinoRules.Symbol.CHEST.ordinal, r.reel1)
        assertEquals(50 - CasinoRules.SLOTS_BET, e.world.players[pid]!!.coins)
    }
}
