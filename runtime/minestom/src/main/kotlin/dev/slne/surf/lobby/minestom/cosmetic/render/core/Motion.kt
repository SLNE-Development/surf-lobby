package dev.slne.surf.lobby.minestom.cosmetic.render.core

import dev.slne.surf.lobby.core.client.cosmetic.render.EffectRules
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import java.util.*
import kotlin.math.abs

/**
 * How a player moved since the previous tick, computed once per tick for every renderer.
 *
 * @property feet the player's feet now
 * @property yaw the head yaw (Minestom only knows the head rotation)
 * @property bodyYaw the estimated body yaw ([BodyYaw])
 * @property world the instance the player is in
 * @property moving whether they moved horizontally ([EffectRules.isMoving])
 * @property ticksStanding ticks since they last moved (0 while moving)
 * @property teleported whether they jumped more than [MotionRules.TELEPORT_DISTANCE] in one tick
 * @property worldChanged whether they changed the instance since the previous tick
 */
data class Motion(
    val feet: Vec3,
    val yaw: Float,
    val bodyYaw: Float,
    val world: UUID?,
    val onGround: Boolean,
    val moving: Boolean,
    val ticksStanding: Int,
    val teleported: Boolean,
    val worldChanged: Boolean,
)

/** Derives the next [Motion] from the previous one. */
object MotionRules {
    /** A move longer than this within one tick counts as a teleport. */
    const val TELEPORT_DISTANCE = 8.0

    /** A player standing still this long counts as away (pets sit down), in ticks. */
    const val AFK_TICKS = 60 * 20

    fun next(previous: Motion?, feet: Vec3, yaw: Float, world: UUID?, onGround: Boolean): Motion {
        if (previous == null) {
            return Motion(feet, yaw, yaw, world, onGround, moving = false, ticksStanding = 0, teleported = false, worldChanged = false)
        }
        val worldChanged = previous.world != world
        val teleported = !worldChanged && previous.feet.distance(feet) > TELEPORT_DISTANCE
        val moving = !worldChanged && !teleported && EffectRules.isMoving(previous.feet, feet)
        val standing = if (moving || teleported || worldChanged) 0 else (previous.ticksStanding + 1).coerceAtMost(Int.MAX_VALUE - 1)
        return Motion(
            feet = feet,
            yaw = yaw,
            bodyYaw = BodyYaw.next(previous.bodyYaw, yaw, moving),
            world = world,
            onGround = onGround,
            moving = moving,
            ticksStanding = standing,
            teleported = teleported,
            worldChanged = worldChanged,
        )
    }

    fun isAway(motion: Motion): Boolean = motion.ticksStanding >= AFK_TICKS
}

/**
 * An estimate of the body yaw, which the server is not told: while moving the body faces where
 * the head looks; standing, it only turns once the head is more than [MAX_HEAD_OFFSET] degrees
 * away (like the vanilla client).
 */
object BodyYaw {
    const val MAX_HEAD_OFFSET = 50f

    fun next(body: Float, head: Float, moving: Boolean): Float {
        if (moving) return wrap(head)
        val delta = wrap(head - body)
        if (abs(delta) <= MAX_HEAD_OFFSET) return wrap(body)
        val offset = if (delta > 0) MAX_HEAD_OFFSET else -MAX_HEAD_OFFSET
        return wrap(head - offset)
    }

    /** [degrees] in `[-180, 180)`. */
    fun wrap(degrees: Float): Float {
        var d = degrees % 360f
        if (d >= 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }
}
