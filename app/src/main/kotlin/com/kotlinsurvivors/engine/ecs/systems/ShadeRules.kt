package com.kotlinsurvivors.engine.ecs.systems

import com.kotlinsurvivors.engine.ecs.components.BossComponent
import com.kotlinsurvivors.engine.ecs.components.ColliderComponent
import com.kotlinsurvivors.engine.ecs.components.EnemyComponent
import com.kotlinsurvivors.engine.ecs.components.ShadeMove
import com.kotlinsurvivors.engine.ecs.components.VelocityComponent
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The first boss of Level 1: the shade, a black many-horned thing that floats after the player.
 *
 * It fights in three ways, all readable so a player can learn them:
 *  - It drifts towards the player at a walking pace.
 *  - From a distance, with a clear path, it crouches (its eyes turn red) for [WINDUP_SECONDS], then charges
 *    in a straight line, fast, at where the player was when the charge began. Sidestepping dodges it. It
 *    stops after [CHARGE_SECONDS] or when it hits a wall, and then stays dazed for a while: that is the
 *    moment to hit it.
 *  - Close up it swings its claw. The swing takes [CLAW_SECONDS]; at [CLAW_HIT_AT] the body's collider is
 *    widened by [CLAW_REACH] for [CLAW_HIT_WINDOW], so the ordinary collision check lands the hit when the player
 *    is within reach and misses when he has stepped back.
 *
 * Below two thirds and one third of its health ([step] gets the phase) it is faster, charges more
 * often and winds up for less time.
 *
 * Pure Kotlin on the components, so it is tested on the JVM without the engine.
 */
object ShadeRules {
    const val WALK_SPEED         = 80f
    const val CHARGE_SPEED       = 440f
    /** Distances between centres at which it considers a charge. */
    const val CHARGE_MIN         = 170f
    const val CHARGE_MAX         = 440f
    const val WINDUP_SECONDS     = 0.85f
    const val CHARGE_SECONDS     = 0.7f
    const val RECOVER_SECONDS    = 0.9f
    const val WALL_STUN_SECONDS  = 1.6f
    const val FIRST_CHARGE_DELAY = 2.5f
    const val CHARGE_COOLDOWN    = 4.5f

    const val CLAW_RANGE         = 120f
    const val CLAW_REACH         = 70f
    const val CLAW_SECONDS       = 0.5f
    const val CLAW_HIT_AT        = 0.2f
    const val CLAW_HIT_WINDOW    = 0.12f
    const val CLAW_COOLDOWN      = 1.8f
    /** [BossComponent.sinceSwipe] of a boss that has not swung (the renderer reads "long ago"). */
    const val NO_SWIPE           = 99f

    fun speedFactor(phase: Int)     = 1f + (phase - 1) * 0.15f
    fun windUpSeconds(phase: Int)   = WINDUP_SECONDS - (phase - 1) * 0.15f
    fun chargeCooldown(phase: Int)  = CHARGE_COOLDOWN - (phase - 1) * 1.0f

    /** Gives a freshly made boss its opening moves: no charge for a moment, so the player can see it first. */
    fun prepare(boss: BossComponent) {
        boss.move = ShadeMove.CHASE
        boss.chargeCooldown = FIRST_CHARGE_DELAY
        boss.swipeCooldown = 0.8f
        boss.sinceSwipe = NO_SWIPE
        boss.clawLanded = false
    }

    /**
     * One tick of the shade. [dx],[dy] point from it to the player ([dist] is their length). [pathClear] is
     * false while it is going round an obstacle, when it neither charges nor lines up on the player.
     */
    fun step(
        boss: BossComponent, enemy: EnemyComponent, vel: VelocityComponent, collider: ColliderComponent,
        phase: Int, dt: Float, dx: Float, dy: Float, dist: Float, pathClear: Boolean
    ) {
        boss.sinceSwipe = (boss.sinceSwipe + dt).coerceAtMost(NO_SWIPE)
        boss.swipeCooldown -= dt
        boss.chargeCooldown -= dt
        boss.moveTimer -= dt
        if (abs(dx) > 20f) boss.facingRight = dx > 0f

        val ux = dx / dist; val uy = dy / dist
        val speed = WALK_SPEED * speedFactor(phase)
        val swinging = boss.sinceSwipe < CLAW_SECONDS

        // the claw: the body reaches further for an instant
        val inWindow = swinging && boss.sinceSwipe >= CLAW_HIT_AT && boss.sinceSwipe < CLAW_HIT_AT + CLAW_HIT_WINDOW
        collider.radius = boss.baseRadius + if (inWindow) CLAW_REACH else 0f
        if (swinging && !boss.clawLanded && boss.sinceSwipe >= CLAW_HIT_AT) {
            enemy.attackTimer = 0f                      // the collision check may hit now
            boss.clawLanded = true
        }

        when (boss.move) {
            ShadeMove.CHASE -> {
                val k = if (swinging) 0.15f else 1f   // it plants itself to swing
                vel.vx = ux * speed * k; vel.vy = uy * speed * k
                if (!swinging && boss.swipeCooldown <= 0f && dist <= CLAW_RANGE) {
                    boss.sinceSwipe = 0f; boss.swipeCooldown = CLAW_COOLDOWN; boss.clawLanded = false
                } else if (!swinging && boss.chargeCooldown <= 0f && pathClear && dist in CHARGE_MIN..CHARGE_MAX) {
                    boss.move = ShadeMove.WINDUP; boss.moveTimer = windUpSeconds(phase)
                }
            }
            ShadeMove.WINDUP -> {
                vel.vx = -ux * speed * 0.25f; vel.vy = -uy * speed * 0.25f      // leans back
                if (boss.moveTimer <= 0f) {
                    boss.move = ShadeMove.CHARGE; boss.moveTimer = CHARGE_SECONDS
                    boss.chargeDirX = ux; boss.chargeDirY = uy
                    enemy.attackTimer = 0f
                }
            }
            ShadeMove.CHARGE -> {
                // A wall zeroes the speed of the axis it blocks (see MovementSystem); when most of the speed is gone it has hit something.
                val hitWall = CHARGE_SECONDS - boss.moveTimer > 0.1f && hypot(vel.vx, vel.vy) < CHARGE_SPEED * 0.5f
                if (hitWall) {
                    boss.move = ShadeMove.RECOVER; boss.moveTimer = WALL_STUN_SECONDS
                } else if (boss.moveTimer <= 0f) {
                    boss.move = ShadeMove.RECOVER; boss.moveTimer = RECOVER_SECONDS
                } else {
                    vel.vx = boss.chargeDirX * CHARGE_SPEED; vel.vy = boss.chargeDirY * CHARGE_SPEED
                }
            }
            ShadeMove.RECOVER -> {
                val keep = (1f - 6f * dt).coerceAtLeast(0f)
                vel.vx *= keep; vel.vy *= keep
                if (boss.moveTimer <= 0f) {
                    boss.move = ShadeMove.CHASE
                    boss.chargeCooldown = chargeCooldown(phase)
                }
            }
        }
    }
}
