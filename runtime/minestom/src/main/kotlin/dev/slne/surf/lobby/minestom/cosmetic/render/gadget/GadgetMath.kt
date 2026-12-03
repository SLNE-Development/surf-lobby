package dev.slne.surf.lobby.minestom.cosmetic.render.gadget

import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import kotlin.time.Duration

/** The pure parts of the gadgets. */
object GadgetMath {
    /** The grapple never reaches further than this (spec 7.7), whatever the catalog says. */
    const val GRAPPLE_MAX_RANGE = 40

    /** Fraction of the distance covered by the pull per tick of velocity. */
    const val GRAPPLE_PULL = 0.16

    /** Upper limit of the pull in blocks per tick. */
    const val GRAPPLE_MAX_SPEED = 2.6

    /** Extra lift so the player clears the edge in front of the target. */
    const val GRAPPLE_LIFT = 0.45

    /** The range of a grapple with the catalog's [maxRange] (`null`: the maximum). */
    fun grappleRange(maxRange: Int?): Int = (maxRange ?: GRAPPLE_MAX_RANGE).coerceIn(1, GRAPPLE_MAX_RANGE)

    /** The velocity (blocks per tick) pulling a player at [from] towards [to]. */
    fun grappleVelocity(from: Vec3, to: Vec3): Vec3 {
        val pull = (to - from) * GRAPPLE_PULL
        val length = pull.length()
        val capped = if (length > GRAPPLE_MAX_SPEED) pull * (GRAPPLE_MAX_SPEED / length) else pull
        return Vec3(capped.x, capped.y + GRAPPLE_LIFT, capped.z)
    }

    /** `[from, to]` sampled in [count] points (the grapple line). */
    fun line(from: Vec3, to: Vec3, count: Int): List<Vec3> {
        if (count <= 1) return listOf(to)
        return List(count) { i -> from + (to - from) * (i.toDouble() / (count - 1)) }
    }

    /** The remaining cooldown as shown in the action bar: `3,2s` (one decimal, rounded up). */
    fun cooldownText(remaining: Duration): String {
        val tenths = ((remaining.inWholeMilliseconds.coerceAtLeast(0) + 99) / 100)
        return "${tenths / 10},${tenths % 10}s"
    }

    /** A progress bar of [length] cells, filled by the elapsed part of [total]. */
    fun cooldownBar(remaining: Duration, total: Duration, length: Int = 10): Pair<Int, Int> {
        if (total <= Duration.ZERO) return length to 0
        val elapsed = (1.0 - remaining / total).coerceIn(0.0, 1.0)
        val filled = (elapsed * length).toInt().coerceIn(0, length)
        return filled to length - filled
    }
}
