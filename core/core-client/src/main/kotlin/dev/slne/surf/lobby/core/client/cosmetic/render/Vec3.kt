package dev.slne.surf.lobby.core.client.cosmetic.render

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A position or offset in blocks, free of any platform type (Minestom: `Vec(x, y, z)`). */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(factor: Double) = Vec3(x * factor, y * factor, z * factor)
    operator fun unaryMinus() = Vec3(-x, -y, -z)

    fun length(): Double = sqrt(x * x + y * y + z * z)

    fun distance(other: Vec3): Double = (this - other).length()

    /** Distance ignoring the height. */
    fun horizontalDistance(other: Vec3): Double {
        val dx = x - other.x
        val dz = z - other.z
        return sqrt(dx * dx + dz * dz)
    }

    fun withY(y: Double) = Vec3(x, y, z)

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)

        /**
         * The horizontal unit vector a player with Minecraft [yaw] (degrees; 0 = south/+Z,
         * 90 = west/-X) looks along.
         */
        fun facing(yaw: Float): Vec3 {
            val radians = Math.toRadians(yaw.toDouble())
            return Vec3(-sin(radians), 0.0, cos(radians))
        }

        /** The horizontal unit vector to the right of a player looking along [yaw]. */
        fun right(yaw: Float): Vec3 {
            val radians = Math.toRadians(yaw.toDouble())
            return Vec3(-cos(radians), 0.0, -sin(radians))
        }
    }
}
