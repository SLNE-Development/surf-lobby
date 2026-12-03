package dev.slne.surf.lobby.core.client.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.EffectDetails
import dev.slne.surf.lobby.api.cosmetic.model.EffectMode
import dev.slne.surf.lobby.api.cosmetic.model.EffectShape
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class EffectShapesTest {

    @Test
    fun `every shape stays within twelve points per frame`() {
        for (shape in EffectShape.entries) {
            for (tick in 0L until 50L) {
                val points = EffectShapes.points(shape, 1.0, 2.0, 100, EffectFrame(tick, 45f, 7))
                assertTrue(points.size <= EffectShapes.MAX_POINTS) { "$shape: ${points.size} points" }
                assertTrue(points.all { it.x.isFinite() && it.y.isFinite() && it.z.isFinite() }) { "$shape" }
            }
        }
    }

    @Test
    fun `continuous shapes draw density points`() {
        val continuous = EffectShape.entries - setOf(EffectShape.FOOTPRINTS, EffectShape.BURST)
        for (shape in continuous) {
            assertEquals(6, EffectShapes.points(shape, 1.0, 2.0, 6, EffectFrame(3)).size, shape.name)
        }
    }

    @Test
    fun `rings keep their radius and height`() {
        for (point in EffectShapes.points(EffectShape.HALO, 0.4, 2.2, 8, EffectFrame(17))) {
            assertEquals(0.4, Vec3(point.x, 0.0, point.z).length(), 1e-9)
            assertEquals(2.2, point.y, 1e-9)
        }
        for (point in EffectShapes.points(EffectShape.GROUND_RING, 1.5, 0.0, 8, EffectFrame(0))) {
            assertEquals(1.5, Vec3(point.x, 0.0, point.z).length(), 1e-9)
            assertEquals(EffectShapes.GROUND_OFFSET, point.y, 1e-9)
        }
    }

    @Test
    fun `the helix climbs from the feet to the height`() {
        val points = EffectShapes.points(EffectShape.HELIX, 1.0, 2.0, 5, EffectFrame(0))
        assertEquals(0.0, points.first().y, 1e-9)
        assertEquals(2.0, points.last().y, 1e-9)
        val double = EffectShapes.points(EffectShape.DOUBLE_HELIX, 1.0, 2.0, 6, EffectFrame(0))
        assertEquals(-double[0].x, double[3].x, 1e-9)
    }

    @Test
    fun `the sphere lies on its radius around half the height`() {
        for (point in EffectShapes.points(EffectShape.SPHERE, 1.0, 2.0, 12, EffectFrame(5))) {
            assertEquals(1.0, (point - Vec3(0.0, 1.0, 0.0)).length(), 1e-9)
        }
    }

    @Test
    fun `rising and smoke points stay between the feet and the height`() {
        for (shape in listOf(EffectShape.RISING, EffectShape.SMOKE, EffectShape.RAIN_CLOUD, EffectShape.BEAM)) {
            for (tick in 0L until 40L) {
                for (point in EffectShapes.points(shape, 1.0, 2.0, 10, EffectFrame(tick, seed = 3))) {
                    assertTrue(point.y in 0.0..2.0) { "$shape at $tick: $point" }
                    assertTrue(Vec3(point.x, 0.0, point.z).length() <= 1.0 + 1e-9) { "$shape at $tick: $point" }
                }
            }
        }
    }

    @Test
    fun `the triangle points lie on its three edges`() {
        val points = EffectShapes.points(EffectShape.TRIANGLE, 1.0, 1.5, 12, EffectFrame(0, 0f))
        assertEquals(12, points.size)
        assertTrue(points.all { abs(it.y - 1.5) < 1e-9 && Vec3(it.x, 0.0, it.z).length() <= 1.0 + 1e-9 })
    }

    @Test
    fun `footprints alternate between the feet`() {
        val left = EffectShapes.points(EffectShape.FOOTPRINTS, 1.0, 0.0, 4, EffectFrame(0, 0f)).single()
        val right = EffectShapes.points(EffectShape.FOOTPRINTS, 1.0, 0.0, 4, EffectFrame(8, 0f)).single()
        assertEquals(-left.x, right.x, 1e-9)
        assertEquals(EffectShapes.GROUND_OFFSET, left.y, 1e-9)
    }

    @Test
    fun `a burst grows and then ends`() {
        val first = EffectShapes.points(EffectShape.BURST, 2.0, 2.0, 8, EffectFrame(0))
        val last = EffectShapes.points(EffectShape.BURST, 2.0, 2.0, 8, EffectFrame(EffectShapes.BURST_TICKS - 1L))
        val center = Vec3(0.0, 1.0, 0.0)
        assertTrue(first.maxOf { it.distance(center) } < last.maxOf { it.distance(center) })
        assertTrue(EffectShapes.points(EffectShape.BURST, 2.0, 2.0, 8, EffectFrame(EffectShapes.BURST_TICKS.toLong())).isEmpty())
    }

    @Test
    fun `shapes are deterministic`() {
        val details = EffectDetails(EffectShape.SMOKE, "minecraft:smoke", 1f, 2f, 8)
        assertEquals(EffectShapes.points(details, EffectFrame(9, seed = 4)), EffectShapes.points(details, EffectFrame(9, seed = 4)))
    }

    @Test
    fun `continuous effects draw once per interval, spread over players, and animate slower`() {
        for (seed in listOf(0, 7, -3, Int.MIN_VALUE)) {
            val drawn = (0L until 40L).count { EffectRules.drawsContinuous(it, seed) }
            assertEquals(40 / EffectRules.CONTINUOUS_INTERVAL_TICKS, drawn, "seed $seed")
        }
        assertTrue(EffectRules.drawsContinuous(0, 0))
        assertFalse(EffectRules.drawsContinuous(0, 1))
        assertEquals(5L, EffectRules.animationTick(10))
    }

    @Test
    fun `effect modes follow movement`() {
        assertTrue(EffectRules.isShown(EffectMode.ALWAYS, moving = true))
        assertTrue(EffectRules.isShown(EffectMode.WALKING, moving = true))
        assertFalse(EffectRules.isShown(EffectMode.WALKING, moving = false))
        assertTrue(EffectRules.isShown(EffectMode.STANDING, moving = false))
        assertFalse(EffectRules.isShown(EffectMode.STANDING, moving = false, ticksStanding = 3))
        assertFalse(EffectRules.isShown(EffectMode.STANDING, moving = true))
        assertTrue(EffectRules.isMoving(Vec3.ZERO, Vec3(0.1, 0.0, 0.0)))
        assertFalse(EffectRules.isMoving(Vec3.ZERO, Vec3(0.0, 1.0, 0.01)))
    }

    @Test
    fun `effect slots have their trigger`() {
        assertEquals(EffectTrigger.CONTINUOUS, EffectRules.trigger(CosmeticSlot.PARTICLE))
        assertEquals(EffectTrigger.CONTINUOUS, EffectRules.trigger(CosmeticSlot.GROUND))
        assertEquals(EffectTrigger.MOVEMENT, EffectRules.trigger(CosmeticSlot.TRAIL))
        assertEquals(EffectTrigger.JUMP, EffectRules.trigger(CosmeticSlot.JUMP))
        assertEquals(EffectTrigger.ARRIVAL, EffectRules.trigger(CosmeticSlot.ARRIVAL))
        assertEquals(null, EffectRules.trigger(CosmeticSlot.HEAD))
    }

    @Test
    fun `trails are spaced and footprints need the ground`() {
        assertTrue(TrailRules.shouldEmit(EffectShape.RISING, null, Vec3.ZERO, onGround = false))
        assertFalse(TrailRules.shouldEmit(EffectShape.RISING, Vec3.ZERO, Vec3(0.2, 0.0, 0.0), onGround = true))
        assertTrue(TrailRules.shouldEmit(EffectShape.RISING, Vec3.ZERO, Vec3(0.4, 0.0, 0.0), onGround = false))
        assertFalse(TrailRules.shouldEmit(EffectShape.FOOTPRINTS, null, Vec3.ZERO, onGround = false))
        assertEquals(-TrailRules.BEHIND, TrailRules.origin(Vec3.ZERO, 0f).z, 1e-9)
    }
}
