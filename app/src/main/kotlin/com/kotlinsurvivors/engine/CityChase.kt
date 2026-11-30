package com.kotlinsurvivors.engine

/**
 * The rules of the chase in the city, apart from the engine so they can be tested on their own.
 *
 * The officers walk their beats until one of them sees the player; then every officer in the city goes after him
 * and reinforcements keep arriving from the ends of the streets until [GOAL] officers have been put down
 * (the ones who were walking about count). After that the city is quiet for good.
 *
 * Pure Kotlin, no Android types.
 */
class CityChase {
    enum class Phase { CALM, CHASE, CLEARED }

    var phase = Phase.CALM;  private set
    /** Officers put down since the alarm went. */
    var kills = 0;           private set
    private var waveClock = 0f

    fun reset() { phase = Phase.CALM; kills = 0; waveClock = 0f }

    /** An officer saw the player. True only the first time. */
    fun alarm(): Boolean {
        if (phase != Phase.CALM) return false
        phase = Phase.CHASE
        kills = 0
        waveClock = FIRST_WAVE_DELAY
        return true
    }

    /** An officer fell. True on the one kill that completes the quota. */
    fun copKilled(): Boolean {
        if (phase != Phase.CHASE) return false
        kills++
        if (kills < GOAL) return false
        phase = Phase.CLEARED
        return true
    }

    /**
     * How many officers to bring in now, given how many are on the streets. A wave comes every [WAVE_EVERY] seconds,
     * never more than [MAX_ALIVE] at a time and never more than are needed to reach [GOAL] together with those already down.
     */
    fun reinforcements(dt: Float, alive: Int): Int {
        if (phase != Phase.CHASE) return 0
        waveClock -= dt
        if (waveClock > 0f) return 0
        val missing = GOAL - kills - alive
        val room    = MAX_ALIVE - alive
        val n = minOf(WAVE_SIZE, missing, room)
        waveClock = if (n > 0) WAVE_EVERY else RETRY_EVERY
        return n.coerceAtLeast(0)
    }

    companion object {
        const val GOAL = 30
        const val MAX_ALIVE = 12
        const val WAVE_SIZE = 3
        const val WAVE_EVERY = 4f
        const val RETRY_EVERY = 1f
        const val FIRST_WAVE_DELAY = 3f
    }
}
