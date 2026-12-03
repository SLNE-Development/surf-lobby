package dev.slne.surf.lobby.core.client.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.EffectMode
import dev.slne.surf.lobby.api.cosmetic.model.EffectShape

/** How an effect slot is triggered. */
enum class EffectTrigger {
    /** Drawn every tick while [EffectRules.isShown] (PARTICLE, GROUND). */
    CONTINUOUS,

    /** Drawn behind a moving player ([TrailRules]) (TRAIL). */
    MOVEMENT,

    /** Drawn once when the player jumps or double-jumps (JUMP). */
    JUMP,

    /** Drawn once when the player arrives on the lobby (ARRIVAL). */
    ARRIVAL,
}

/** When particle effects are drawn. */
object EffectRules {
    /** Horizontal movement per tick above which a player counts as moving. */
    const val MOVING_THRESHOLD = 0.05

    /** How long a player must stand still before STANDING effects start, in ticks. */
    const val STANDING_DELAY_TICKS = 10

    /** Particles are only sent to viewers within this distance. */
    const val VIEW_DISTANCE = 32.0

    /**
     * Continuous effects (PARTICLE, GROUND) are drawn every this many ticks, not every tick: each
     * particle lives for several ticks, so drawing every tick piled them up into a dense column.
     */
    const val CONTINUOUS_INTERVAL_TICKS = 4

    /** One-shot effects (JUMP, ARRIVAL) draw a frame every this many ticks. */
    const val ONE_SHOT_INTERVAL_TICKS = 2

    /** The shapes animate at 1 / this of the tick rate (they turned and rose too fast). */
    const val ANIMATION_SLOWDOWN = 2

    /**
     * Whether a continuous effect of the player with [seed] is drawn in [tick]; the players are
     * spread over the interval so the packets do not all go out in the same tick.
     */
    fun drawsContinuous(tick: Long, seed: Int): Boolean =
        Math.floorMod(tick + seed, CONTINUOUS_INTERVAL_TICKS.toLong()) == 0L

    /** The animation time of the shapes for the render [tick]. */
    fun animationTick(tick: Long): Long = tick / ANIMATION_SLOWDOWN

    fun trigger(slot: CosmeticSlot): EffectTrigger? = when (slot) {
        CosmeticSlot.PARTICLE, CosmeticSlot.GROUND -> EffectTrigger.CONTINUOUS
        CosmeticSlot.TRAIL -> EffectTrigger.MOVEMENT
        CosmeticSlot.JUMP -> EffectTrigger.JUMP
        CosmeticSlot.ARRIVAL -> EffectTrigger.ARRIVAL
        else -> null
    }

    /** Whether the player moved horizontally between two ticks. */
    fun isMoving(previous: Vec3, current: Vec3): Boolean = previous.horizontalDistance(current) > MOVING_THRESHOLD

    /**
     * Whether a continuous effect with [mode] is drawn: STANDING only after the player stood still
     * for [STANDING_DELAY_TICKS], WALKING only while moving, ALWAYS always.
     */
    fun isShown(mode: EffectMode, moving: Boolean, ticksStanding: Int = Int.MAX_VALUE): Boolean = when (mode) {
        EffectMode.STANDING -> !moving && ticksStanding >= STANDING_DELAY_TICKS
        EffectMode.WALKING -> moving
        EffectMode.ALWAYS -> true
    }
}

/**
 * Where trail particles go: one frame of the trail's shape every [SPACING] blocks the player walks,
 * placed [BEHIND] blocks behind their feet. [EffectShape.FOOTPRINTS] trails only on the ground.
 */
object TrailRules {
    const val SPACING = 0.35
    const val BEHIND = 0.3

    /**
     * Whether a trail frame is emitted at [current], given where the last one was emitted
     * ([lastEmitted], `null` = none yet).
     */
    fun shouldEmit(shape: EffectShape, lastEmitted: Vec3?, current: Vec3, onGround: Boolean): Boolean {
        if (shape == EffectShape.FOOTPRINTS && !onGround) return false
        return lastEmitted == null || lastEmitted.horizontalDistance(current) >= SPACING
    }

    /** The origin of a trail frame for a player at [feet] looking along [yaw]. */
    fun origin(feet: Vec3, yaw: Float): Vec3 = feet + Vec3.facing(yaw) * -BEHIND
}
