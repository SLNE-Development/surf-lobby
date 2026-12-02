package dev.slne.surf.lobby.core.client.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.PetBehavior

/** What a pet does this tick, see [PetFollow.decide]. */
enum class PetMovement {
    /** Stand (or sit) where it is; stop a running path. */
    STAY,

    /** Walk towards the owner (path finding). */
    FOLLOW,

    /** Appear next to the owner ([PetFollow.teleportTarget]). */
    TELEPORT,
}

/**
 * When a pet follows its owner: it starts walking when the owner is more than
 * [START_FOLLOW_DISTANCE] away and stops within [STOP_DISTANCE] (the gap avoids jitter); beyond
 * [TELEPORT_DISTANCE] or in another world it teleports. A sitting pet ([PetBehavior.SIT]) stays
 * unless the owner changed the world.
 */
object PetFollow {
    const val START_FOLLOW_DISTANCE = 3.0
    const val STOP_DISTANCE = 2.0
    const val TELEPORT_DISTANCE = 12.0

    /** How far behind and to the side of the owner a teleported pet appears. */
    const val TELEPORT_BEHIND = 1.5
    const val TELEPORT_SIDE = 1.0

    /**
     * @param distance distance between pet and owner (ignored when not [sameWorld])
     * @param following whether the pet was following in the previous tick
     */
    fun decide(distance: Double, following: Boolean, behavior: PetBehavior, sameWorld: Boolean = true): PetMovement {
        if (!sameWorld) return PetMovement.TELEPORT
        if (behavior == PetBehavior.SIT) return PetMovement.STAY
        if (distance > TELEPORT_DISTANCE) return PetMovement.TELEPORT
        val threshold = if (following) STOP_DISTANCE else START_FOLLOW_DISTANCE
        return if (distance > threshold) PetMovement.FOLLOW else PetMovement.STAY
    }

    /** Where a teleported pet appears: behind the owner, slightly to the right. */
    fun teleportTarget(ownerFeet: Vec3, yaw: Float): Vec3 =
        ownerFeet + Vec3.facing(yaw) * -TELEPORT_BEHIND + Vec3.right(yaw) * TELEPORT_SIDE
}
