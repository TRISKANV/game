package com.kotlinsurvivors.engine

import kotlin.math.hypot

/**
 * The first thing to do in the police station: plug the USB stick into the PC of the interrogation room and let it
 * work for [HACK_SECONDS]. Until then the station's keys cannot be searched for (the engine does not let the
 * search start); once it is done the way is open for the rest of the run.
 *
 * Like [KeySearch] it needs a finger that goes down next to the PC: a button already down when the player walks up
 * does nothing, and letting go (or walking away) loses the progress. Pure Kotlin, no Android types.
 */
class PcHack(private val x: Float, private val y: Float) {
    /** True once the USB is in and the hack has run. */
    var plugged = false; private set
    /** 0..1 while the button is held at the PC. */
    var progress = 0f; private set
    /** The player is close enough to use the PC and it has not been used. */
    var near = false; private set
    private var armed = false

    fun reset() { plugged = false; progress = 0f; near = false; armed = false }

    /**
     * [pressed] is true on the frame the button went down, [held] while it stays down; [canUse] is false while
     * something else has the player's hands. Returns true on the one frame the hack finishes.
     */
    fun update(dt: Float, px: Float, py: Float, pressed: Boolean, held: Boolean, canUse: Boolean): Boolean {
        near = !plugged && canUse && hypot(x - px, y - py) < REACH
        if (!near) { progress = 0f; armed = false; return false }
        if (pressed) armed = true
        if (!held) armed = false
        progress = if (armed) (progress + dt / HACK_SECONDS).coerceAtMost(1f) else 0f
        if (progress >= 1f) {
            plugged = true; near = false; progress = 0f; armed = false
            return true
        }
        return false
    }

    companion object {
        const val REACH = 90f
        const val HACK_SECONDS = 2.2f
    }
}
