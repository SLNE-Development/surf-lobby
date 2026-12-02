package dev.slne.surf.lobby.minestom.cosmetic.render.back

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The wing flap of back items: a small oscillating tilt, faster in the air. */
object BackMotion {
    const val GROUND_AMPLITUDE_DEGREES = 6.0
    const val AIR_AMPLITUDE_DEGREES = 18.0
    const val GROUND_PERIOD_TICKS = 40
    const val AIR_PERIOD_TICKS = 10

    /** Whether the back item with [model] flaps (models named like wings). */
    fun flaps(model: String?): Boolean = model != null && "wing" in model.lowercase()

    /** The tilt in degrees at [tick]. */
    fun flapAngle(tick: Long, airborne: Boolean): Double {
        val period = if (airborne) AIR_PERIOD_TICKS else GROUND_PERIOD_TICKS
        val amplitude = if (airborne) AIR_AMPLITUDE_DEGREES else GROUND_AMPLITUDE_DEGREES
        return sin(2 * PI * (tick % period) / period) * amplitude
    }

    /** The quaternion `(x, y, z, w)` rotating by [degrees] around the X axis. */
    fun xRotation(degrees: Double): FloatArray {
        val half = Math.toRadians(degrees) / 2
        return floatArrayOf(sin(half).toFloat(), 0f, 0f, cos(half).toFloat())
    }
}
