package dev.slne.surf.lobby.core.client.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.EffectDetails
import dev.slne.surf.lobby.api.cosmetic.model.EffectShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What a shape is drawn for.
 *
 * @property tick ticks since the effect started (continuous effects: a running counter; one-shot
 *   effects like [EffectShape.BURST] on a jump or arrival: ticks since the trigger)
 * @property yaw the owner's yaw (footprints and the triangle follow it)
 * @property seed varies the pseudo-random shapes per player (e.g. `uuid.hashCode()`)
 */
data class EffectFrame(val tick: Long, val yaw: Float = 0f, val seed: Int = 0)

/**
 * The particle shapes as pure point functions. Every function returns the points of one frame as
 * offsets from the owner's feet (y up), at most [MAX_POINTS] of them (`density` is capped there),
 * so the renderer sends at most 12 particles per player and tick.
 *
 * `radius` and `height` come from [EffectDetails]; shapes that do not use one of them ignore it.
 */
object EffectShapes {
    const val MAX_POINTS = 12

    /** How long a one-shot [EffectShape.BURST] expands, in ticks. */
    const val BURST_TICKS = 10

    fun points(details: EffectDetails, frame: EffectFrame): List<Vec3> =
        points(details.shape, details.radius.toDouble(), details.height.toDouble(), details.density, frame)

    fun points(shape: EffectShape, radius: Double, height: Double, density: Int, frame: EffectFrame): List<Vec3> {
        val count = density.coerceIn(1, MAX_POINTS)
        return when (shape) {
            EffectShape.SINE_RING -> sineRing(radius, height, count, frame)
            EffectShape.HELIX -> helix(radius, height, count, frame, strands = 1)
            EffectShape.DOUBLE_HELIX -> helix(radius, height, count, frame, strands = 2)
            EffectShape.HALO -> ring(radius, height, count, frame.tick * 0.1)
            EffectShape.SPHERE -> sphere(radius, height / 2, count, frame.tick * 0.05)
            EffectShape.RAIN_CLOUD -> rainCloud(radius, height, count, frame)
            EffectShape.RISING -> rising(radius, height, count, frame)
            EffectShape.TRIANGLE -> triangle(radius, height, count, frame)
            EffectShape.GROUND_RING -> ring(radius, GROUND_OFFSET, count, frame.tick * 0.05)
            EffectShape.FOOTPRINTS -> footprints(frame)
            EffectShape.BURST -> burst(radius, height, count, frame)
            EffectShape.BEAM -> beam(height, count)
            EffectShape.SMOKE -> smoke(radius, height, count, frame)
        }
    }

    /** Just above the ground, so ground particles are not hidden in the block. */
    const val GROUND_OFFSET = 0.05

    private fun ring(radius: Double, y: Double, count: Int, rotation: Double): List<Vec3> =
        List(count) { i ->
            val angle = rotation + 2 * PI * i / count
            Vec3(cos(angle) * radius, y, sin(angle) * radius)
        }

    /** A ring at half [height] whose points wave up and down. */
    private fun sineRing(radius: Double, height: Double, count: Int, frame: EffectFrame): List<Vec3> =
        List(count) { i ->
            val angle = frame.tick * 0.08 + 2 * PI * i / count
            val y = height / 2 + sin(angle * 3 + frame.tick * 0.2) * 0.25
            Vec3(cos(angle) * radius, y, sin(angle) * radius)
        }

    /** [strands] spirals from the feet to [height], turning with the ticks. */
    private fun helix(radius: Double, height: Double, count: Int, frame: EffectFrame, strands: Int): List<Vec3> {
        val perStrand = (count / strands).coerceAtLeast(1)
        return buildList {
            for (strand in 0 until strands) {
                for (i in 0 until perStrand) {
                    val fraction = if (perStrand == 1) 0.5 else i.toDouble() / (perStrand - 1)
                    val angle = frame.tick * 0.2 + fraction * 2 * PI * 1.5 + strand * PI
                    add(Vec3(cos(angle) * radius, fraction * height, sin(angle) * radius))
                }
            }
        }
    }

    /** Evenly spread points on a sphere (Fibonacci lattice) around [centerY], slowly rotating. */
    private fun sphere(radius: Double, centerY: Double, count: Int, rotation: Double): List<Vec3> {
        val golden = PI * (3 - sqrt(5.0))
        return List(count) { i ->
            val y = if (count == 1) 0.0 else 1 - 2.0 * i / (count - 1)
            val r = sqrt((1 - y * y).coerceAtLeast(0.0))
            val angle = golden * i + rotation
            Vec3(cos(angle) * r * radius, centerY + y * radius, sin(angle) * r * radius)
        }
    }

    /** Half the points form a cloud at [height], the others are drops falling from it. */
    private fun rainCloud(radius: Double, height: Double, count: Int, frame: EffectFrame): List<Vec3> {
        val cloud = (count + 1) / 2
        return buildList {
            for (i in 0 until cloud) {
                val angle = 2 * PI * random(frame.seed, i, frame.tick / 4)
                val distance = radius * sqrt(random(frame.seed + 1, i, frame.tick / 4))
                add(Vec3(cos(angle) * distance, height, sin(angle) * distance))
            }
            for (i in 0 until count - cloud) {
                val angle = 2 * PI * random(frame.seed + 2, i, 0)
                val distance = radius * sqrt(random(frame.seed + 3, i, 0))
                val fall = ((frame.tick + i * 7) % 20) / 20.0
                add(Vec3(cos(angle) * distance, height * (1 - fall), sin(angle) * distance))
            }
        }
    }

    /** Points on a circle climbing from the feet to [height] and starting over. */
    private fun rising(radius: Double, height: Double, count: Int, frame: EffectFrame): List<Vec3> =
        List(count) { i ->
            val angle = 2 * PI * i / count
            val progress = ((frame.tick * 0.05) + i.toDouble() / count) % 1.0
            Vec3(cos(angle) * radius, progress * height, sin(angle) * radius)
        }

    /** The outline of an equilateral triangle at [height], pointing where the owner looks, slowly turning. */
    private fun triangle(radius: Double, height: Double, count: Int, frame: EffectFrame): List<Vec3> {
        val base = Math.toRadians(frame.yaw.toDouble() + 90) + frame.tick * 0.03
        val corners = List(3) { i ->
            val angle = base + 2 * PI * i / 3
            Vec3(cos(angle) * radius, height, sin(angle) * radius)
        }
        return List(count) { i ->
            val position = 3.0 * i / count
            val edge = position.toInt().coerceAtMost(2)
            val t = position - edge
            val from = corners[edge]
            val to = corners[(edge + 1) % 3]
            from + (to - from) * t
        }
    }

    /** One footprint per frame, alternating left and right of the feet (every 8 ticks). */
    private fun footprints(frame: EffectFrame): List<Vec3> {
        val left = (frame.tick / 8) % 2 == 0L
        val side = Vec3.right(frame.yaw) * (if (left) -0.15 else 0.15)
        return listOf(side.withY(GROUND_OFFSET))
    }

    /** A sphere growing from the centre to [radius] within [BURST_TICKS]; empty afterwards. */
    private fun burst(radius: Double, height: Double, count: Int, frame: EffectFrame): List<Vec3> {
        if (frame.tick < 0 || frame.tick >= BURST_TICKS) return emptyList()
        val progress = (frame.tick + 1).toDouble() / BURST_TICKS
        return sphere(radius * progress, height / 2, count, frame.seed.toDouble())
    }

    /** A vertical line from the feet to [height]. */
    private fun beam(height: Double, count: Int): List<Vec3> =
        List(count) { i -> Vec3(0.0, if (count == 1) height else height * i / (count - 1), 0.0) }

    /** Puffs rising from random spots within [radius] to [height]. */
    private fun smoke(radius: Double, height: Double, count: Int, frame: EffectFrame): List<Vec3> =
        List(count) { i ->
            val cycle = (frame.tick + i * 5) / 20
            val angle = 2 * PI * random(frame.seed, i, cycle)
            val distance = radius * sqrt(random(frame.seed + 1, i, cycle))
            val progress = ((frame.tick + i * 5) % 20) / 20.0
            Vec3(cos(angle) * distance, progress * height, sin(angle) * distance)
        }

    /** A deterministic pseudo-random number in `[0, 1)` for the given inputs. */
    internal fun random(seed: Int, index: Int, step: Long): Double {
        var h = seed.toLong() * 0x9E3779B97F4A7C15uL.toLong() + index * 0xBF58476D1CE4E5B9uL.toLong() + step * 0x94D049BB133111EBuL.toLong()
        h = (h xor (h ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        h = (h xor (h ushr 27)) * 0x94D049BB133111EBuL.toLong()
        h = h xor (h ushr 31)
        return (h ushr 11).toDouble() / (1L shl 53).toDouble()
    }
}
