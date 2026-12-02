package dev.slne.surf.lobby.core.client.cosmetic.render

import kotlin.math.PI
import kotlin.math.sin

/** Position and velocity (blocks per tick) of a balloon. */
data class BalloonState(val position: Vec3, val velocity: Vec3 = Vec3.ZERO)

/**
 * The balloon's spring physics, one [step] per tick:
 *
 * - target: [HEIGHT] above the owner's feet and [BEHIND] blocks behind them (opposite of the yaw),
 *   bobbing up and down by [BOB_AMPLITUDE] with a period of [BOB_PERIOD_TICKS],
 * - `velocity = (velocity + (target - position) * STIFFNESS) * DAMPING`, `position += velocity`,
 * - snap to the target (velocity zero) when it is more than [SNAP_DISTANCE] away, after a teleport
 *   and after a world change ([shouldSnap]).
 *
 * The renderer moves the display with an interpolation of [INTERPOLATION_TICKS].
 */
object BalloonPhysics {
    const val HEIGHT = 2.4
    const val BEHIND = 0.8
    const val STIFFNESS = 0.12
    const val DAMPING = 0.75
    const val BOB_AMPLITUDE = 0.08
    const val BOB_PERIOD_TICKS = 60
    const val SNAP_DISTANCE = 8.0
    const val INTERPOLATION_TICKS = 2

    /** Where the balloon wants to be at [tick] for an owner standing at [feet] looking along [yaw]. */
    fun target(feet: Vec3, yaw: Float, tick: Long): Vec3 {
        val bob = sin(2 * PI * (tick % BOB_PERIOD_TICKS) / BOB_PERIOD_TICKS) * BOB_AMPLITUDE
        return feet + Vec3.facing(yaw) * -BEHIND + Vec3(0.0, HEIGHT + bob, 0.0)
    }

    /** A balloon resting at its target. */
    fun spawn(feet: Vec3, yaw: Float, tick: Long) = BalloonState(target(feet, yaw, tick))

    /** Whether the balloon jumps straight to its target instead of flying there. */
    fun shouldSnap(distanceToTarget: Double, teleported: Boolean, worldChanged: Boolean): Boolean =
        teleported || worldChanged || distanceToTarget > SNAP_DISTANCE

    /**
     * The balloon one tick later. [teleported] / [worldChanged] report what happened to the owner
     * since the last tick.
     */
    fun step(
        state: BalloonState,
        feet: Vec3,
        yaw: Float,
        tick: Long,
        teleported: Boolean = false,
        worldChanged: Boolean = false,
    ): BalloonState {
        val target = target(feet, yaw, tick)
        if (shouldSnap(state.position.distance(target), teleported, worldChanged)) return BalloonState(target)

        val acceleration = (target - state.position) * STIFFNESS
        val velocity = (state.velocity + acceleration) * DAMPING
        return BalloonState(state.position + velocity, velocity)
    }
}
