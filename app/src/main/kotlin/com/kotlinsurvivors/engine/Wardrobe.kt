package com.kotlinsurvivors.engine

/**
 * What the character wears and what he has bought in this run. Purely cosmetic: nothing here changes how the game plays.
 *
 * There are three slots, each with a plain default (index 0) that is always owned and free:
 *  - [Slot.HOOD]  the colour of the hoodie: 0 black, 1 crimson, 2 cobalt, 3 violet, 4 orange, 5 ash, 6 teal, 7 pink
 *  - [Slot.HEAD]  0 nothing, 1 cap, 2 headphones
 *  - [Slot.FACE]  0 nothing, 1 sunglasses, 2 mask
 *
 * Pure Kotlin, no Android types.
 */
class Wardrobe {
    enum class Slot(val count: Int) { HOOD(8), HEAD(3), FACE(3) }

    var hood = 0; private set
    var head = 0; private set
    var face = 0; private set

    /** One bit per index, per slot. Bit 0 is always set. */
    var ownedHoods = 1; private set
    var ownedHeads = 1; private set
    var ownedFaces = 1; private set

    /** Bumped on every change, so the engine can tell the screen something happened while the game is stopped. */
    var revision = 0; private set

    fun reset() {
        hood = 0; head = 0; face = 0
        ownedHoods = 1; ownedHeads = 1; ownedFaces = 1
        revision++
    }

    fun worn(slot: Slot) = when (slot) { Slot.HOOD -> hood; Slot.HEAD -> head; Slot.FACE -> face }

    private fun mask(slot: Slot) = when (slot) { Slot.HOOD -> ownedHoods; Slot.HEAD -> ownedHeads; Slot.FACE -> ownedFaces }

    fun owns(slot: Slot, index: Int) = index in 0 until slot.count && (mask(slot) shr index) and 1 == 1

    /** What an item costs in coins; the default of each slot is free. */
    fun price(slot: Slot, index: Int): Int = when {
        index <= 0 -> 0
        slot == Slot.HOOD -> HOOD_PRICE
        slot == Slot.HEAD -> if (index == 1) CAP_PRICE else HEADPHONES_PRICE
        else -> if (index == 1) SUNGLASSES_PRICE else MASK_PRICE
    }

    /**
     * Buys the item with [coins] and puts it on. Returns what it cost, or -1 when it is not possible
     * (unknown item, already owned, not enough coins) and nothing changes.
     */
    fun buy(slot: Slot, index: Int, coins: Int): Int {
        if (index !in 1 until slot.count || owns(slot, index)) return -1
        val cost = price(slot, index)
        if (coins < cost) return -1
        when (slot) {
            Slot.HOOD -> ownedHoods = ownedHoods or (1 shl index)
            Slot.HEAD -> ownedHeads = ownedHeads or (1 shl index)
            Slot.FACE -> ownedFaces = ownedFaces or (1 shl index)
        }
        wear(slot, index)
        return cost
    }

    /** Puts on something already owned (index 0 takes the slot's piece off). */
    fun equip(slot: Slot, index: Int): Boolean {
        if (!owns(slot, index)) return false
        wear(slot, index)
        return true
    }

    private fun wear(slot: Slot, index: Int) {
        when (slot) { Slot.HOOD -> hood = index; Slot.HEAD -> head = index; Slot.FACE -> face = index }
        revision++
    }

    companion object {
        const val HOOD_PRICE = 40
        const val CAP_PRICE = 60
        const val HEADPHONES_PRICE = 90
        const val SUNGLASSES_PRICE = 70
        const val MASK_PRICE = 50
    }
}

/** What the fitting room screen can ask of the engine. */
sealed class WardrobeCommand {
    data class Buy(val slot: Wardrobe.Slot, val index: Int) : WardrobeCommand()
    data class Wear(val slot: Wardrobe.Slot, val index: Int) : WardrobeCommand()
    object Leave : WardrobeCommand()
}
