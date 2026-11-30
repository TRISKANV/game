package com.kotlinsurvivors

import com.kotlinsurvivors.engine.Wardrobe
import com.kotlinsurvivors.engine.Wardrobe.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/** The clothes of the character: what can be bought, what is kept, and the pictures that go with them. */
class WardrobeTest {

    @Test fun heStartsWithTheBlackHoodieAndNothingElse() {
        val w = Wardrobe()
        assertEquals(0, w.hood); assertEquals(0, w.head); assertEquals(0, w.face)
        for (slot in Slot.values()) {
            assertTrue(w.owns(slot, 0))
            assertEquals(0, w.price(slot, 0))
            for (i in 1 until slot.count) assertFalse(w.owns(slot, i))
        }
    }

    @Test fun buyingNeedsEnoughCoinsAndPutsTheItemOn() {
        val w = Wardrobe()
        assertEquals("not enough", -1, w.buy(Slot.HEAD, 2, Wardrobe.HEADPHONES_PRICE - 1))
        assertEquals(0, w.head)
        assertFalse(w.owns(Slot.HEAD, 2))
        assertEquals(Wardrobe.HEADPHONES_PRICE, w.buy(Slot.HEAD, 2, Wardrobe.HEADPHONES_PRICE))
        assertEquals(2, w.head)
        assertTrue(w.owns(Slot.HEAD, 2))
    }

    @Test fun anItemIsPaidOnlyOnce() {
        val w = Wardrobe()
        assertEquals(Wardrobe.HOOD_PRICE, w.buy(Slot.HOOD, 3, 500))
        assertEquals("already his", -1, w.buy(Slot.HOOD, 3, 500))
        w.equip(Slot.HOOD, 0)
        assertEquals(0, w.hood)
        assertTrue("he can wear it again without paying", w.equip(Slot.HOOD, 3))
        assertEquals(3, w.hood)
    }

    @Test fun whatHeDoesNotOwnCannotBeWornAndUnknownItemsAreRefused() {
        val w = Wardrobe()
        assertFalse(w.equip(Slot.FACE, 1))
        assertEquals(0, w.face)
        assertEquals(-1, w.buy(Slot.FACE, 0, 500))
        assertEquals(-1, w.buy(Slot.FACE, 3, 500))
        assertEquals(-1, w.buy(Slot.HOOD, 8, 500))
        assertEquals(-1, w.buy(Slot.HOOD, -1, 500))
    }

    @Test fun theSlotsAreIndependent() {
        val w = Wardrobe()
        w.buy(Slot.HOOD, 1, 500); w.buy(Slot.HEAD, 1, 500); w.buy(Slot.FACE, 2, 500)
        assertEquals(1, w.hood); assertEquals(1, w.head); assertEquals(2, w.face)
        w.equip(Slot.HEAD, 0)
        assertEquals(0, w.head); assertEquals(1, w.hood); assertEquals(2, w.face)
    }

    @Test fun everyChangeBumpsTheRevisionAndAFailedOneDoesNot() {
        val w = Wardrobe()
        val r0 = w.revision
        w.buy(Slot.HOOD, 1, 0)
        assertEquals(r0, w.revision)
        w.buy(Slot.HOOD, 1, 100)
        assertTrue(w.revision > r0)
    }

    @Test fun aNewRunStartsFromScratch() {
        val w = Wardrobe()
        w.buy(Slot.HOOD, 4, 500); w.buy(Slot.FACE, 1, 500)
        w.reset()
        assertEquals(0, w.hood); assertEquals(0, w.face)
        assertFalse(w.owns(Slot.HOOD, 4)); assertFalse(w.owns(Slot.FACE, 1))
    }

    @Test fun theHoodiePicturesAndTheGearSheetMatchThePlayerSheet() {
        val dir = File("src/main/assets/sprites")
        val player = ImageIO.read(File(dir, "player.png"))
        for (i in 1 until Slot.HOOD.count) {
            val hood = ImageIO.read(File(dir, "player_hood_$i.png"))
            assertEquals(player.width, hood.width); assertEquals(player.height, hood.height)
            var changed = 0
            for (y in 0 until player.height) for (x in 0 until player.width) {
                val a = player.getRGB(x, y); val b = hood.getRGB(x, y)
                assertEquals("transparency of the hood $i at $x,$y", (a ushr 24) == 0, (b ushr 24) == 0)
                if (a != b) changed++
            }
            assertTrue("hood $i really is another colour", changed > 1500)
        }
        val gear = ImageIO.read(File(dir, "player_gear.png"))
        assertEquals(player.width * 4, gear.width)
        assertEquals(player.height, gear.height)
    }

    @Test fun theGearOnlyPaintsWhereTheCharacterIs() {
        // a piece of clothing must never float away from the body: every opaque pixel is on the sprite or at most 4 px beside it
        val dir = File("src/main/assets/sprites")
        val player = ImageIO.read(File(dir, "player.png"))
        val gear = ImageIO.read(File(dir, "player_gear.png"))
        val cw = player.width / 5; val ch = player.height / 6
        var floating = 0
        for (piece in 0 until 4) for (row in 0 until 6) for (col in 0 until 5) for (y in 0 until ch) for (x in 0 until cw) {
            if ((gear.getRGB((piece * 5 + col) * cw + x, row * ch + y) ushr 24) == 0) continue
            var near = false
            for (dy in -4..4) for (dx in -4..4) {
                val px = x + dx; val py = y + dy
                if (px in 0 until cw && py in 0 until ch && (player.getRGB(col * cw + px, row * ch + py) ushr 24) != 0) near = true
            }
            if (!near) floating++
        }
        assertEquals(0, floating)
    }
}
