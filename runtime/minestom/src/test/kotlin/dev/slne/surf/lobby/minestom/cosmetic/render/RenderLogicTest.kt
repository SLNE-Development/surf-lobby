package dev.slne.surf.lobby.minestom.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticStyle
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import dev.slne.surf.lobby.minestom.cosmetic.render.back.BackMotion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.BodyYaw
import dev.slne.surf.lobby.minestom.cosmetic.render.core.MotionRules
import dev.slne.surf.lobby.minestom.cosmetic.render.effect.ParticleBudget
import dev.slne.surf.lobby.minestom.cosmetic.render.gadget.GadgetMath
import dev.slne.surf.lobby.minestom.cosmetic.render.pet.PetTrick
import dev.slne.surf.lobby.minestom.cosmetic.render.pet.PetVariants
import dev.slne.surf.lobby.minestom.cosmetic.render.wearable.OverlayStack
import dev.slne.surf.lobby.minestom.cosmetic.render.wearable.WearablePart
import dev.slne.surf.lobby.minestom.cosmetic.render.wearable.WearableSpecs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RenderLogicTest {

    private fun resolved(slot: CosmeticSlot, model: String?, tintable: Boolean = false, color: String? = null): ResolvedCosmetic {
        val cosmetic = Cosmetic(
            id = "test", slot = slot, nameKey = "cosmetic.catalog.test.name", model = model, tintable = tintable,
            defaultColor = color?.let(CosmeticColor::fromHex), unlockType = UnlockType.FREE,
        )
        return ResolvedCosmetic.resolve(cosmetic, null as CosmeticStyle?) { true }
    }

    // ------------------------------------------------------------------ wearables

    @Test
    fun `a hat with a model is plain paper with the item model and dye`() {
        val spec = WearableSpecs.of(CosmeticSlot.HEAD, resolved(CosmeticSlot.HEAD, "surf:chef_hat", tintable = true, color = "#FF8800"))!!
        assertEquals(WearablePart.HEAD, spec.part)
        assertEquals(WearableSpecs.MODEL_BASE, spec.material)
        assertEquals("surf:chef_hat", spec.itemModel)
        assertNull(spec.equipmentAsset)
        assertEquals(0xFF8800, spec.dyeRgb)
    }

    @Test
    fun `armour pieces with a model get the model as equipment asset`() {
        for (slot in listOf(CosmeticSlot.CHEST, CosmeticSlot.LEGS, CosmeticSlot.FEET)) {
            val spec = WearableSpecs.of(slot, resolved(slot, "surf:knight"))!!
            assertEquals("surf:knight", spec.equipmentAsset)
            assertEquals("surf:knight", spec.itemModel)
            assertNull(spec.dyeRgb)
        }
    }

    @Test
    fun `wearables without a model fall back to leather and trophies to gold`() {
        assertEquals("minecraft:leather_boots", WearableSpecs.of(CosmeticSlot.FEET, resolved(CosmeticSlot.FEET, null))!!.material)
        val trophy = WearableSpecs.of(CosmeticSlot.TROPHY, resolved(CosmeticSlot.TROPHY, null, tintable = true, color = "#123456"))!!
        assertEquals(WearablePart.OFFHAND, trophy.part)
        assertEquals("minecraft:gold_ingot", trophy.material)
        assertNull(trophy.dyeRgb)
    }

    @Test
    fun `non worn slots have no wearable`() {
        assertNull(WearableSpecs.of(CosmeticSlot.BALLOON, resolved(CosmeticSlot.BALLOON, "surf:balloon")))
    }

    @Test
    fun `an untinted cosmetic ignores its default colour`() {
        assertNull(WearableSpecs.of(CosmeticSlot.HEAD, resolved(CosmeticSlot.HEAD, "surf:hat", tintable = false, color = "#FF0000"))!!.dyeRgb)
    }

    // ------------------------------------------------------------------ overlay stack

    @Test
    fun `an overlay hides the base until it is removed`() {
        val stack = OverlayStack<String>()
        stack.base = "chest"
        stack.push("elytra", "elytra")
        assertEquals("elytra", stack.shown)
        assertTrue(stack.remove("elytra"))
        assertEquals("chest", stack.shown)
        assertFalse(stack.remove("elytra"))
    }

    @Test
    fun `changing the base under an overlay shows the new base afterwards`() {
        val stack = OverlayStack<String>()
        stack.push("elytra", "elytra")
        stack.base = "new chest"
        assertEquals("elytra", stack.shown)
        stack.remove("elytra")
        assertEquals("new chest", stack.shown)
    }

    @Test
    fun `the overlay pushed last wins and pushing again moves it on top`() {
        val stack = OverlayStack<String>()
        stack.push("a", "A")
        stack.push("b", "B")
        assertEquals("B", stack.shown)
        stack.push("a", "A2")
        assertEquals("A2", stack.shown)
        stack.remove("a")
        assertEquals("B", stack.shown)
        stack.remove("b")
        assertNull(stack.shown)
        assertTrue(stack.isEmpty)
    }

    // ------------------------------------------------------------------ motion

    @Test
    fun `motion detects moving, standing, teleports and world changes`() {
        val world = UUID.randomUUID()
        val first = MotionRules.next(null, Vec3(0.0, 64.0, 0.0), 0f, world, true)
        assertFalse(first.moving)

        val walked = MotionRules.next(first, Vec3(0.2, 64.0, 0.0), 0f, world, true)
        assertTrue(walked.moving)
        assertEquals(0, walked.ticksStanding)

        val stood = MotionRules.next(walked, Vec3(0.2, 64.0, 0.0), 0f, world, true)
        assertEquals(1, stood.ticksStanding)

        val teleported = MotionRules.next(stood, Vec3(50.0, 64.0, 0.0), 0f, world, true)
        assertTrue(teleported.teleported)
        assertFalse(teleported.moving)

        val changed = MotionRules.next(teleported, Vec3(50.0, 64.0, 0.0), 0f, UUID.randomUUID(), true)
        assertTrue(changed.worldChanged)
    }

    @Test
    fun `the body follows the head only beyond the offset while standing`() {
        assertEquals(0f, BodyYaw.next(0f, 30f, moving = false))
        assertEquals(20f, BodyYaw.next(0f, 70f, moving = false), 1e-4f)
        assertEquals(70f, BodyYaw.next(0f, 70f, moving = true))
        assertEquals(-170f, BodyYaw.next(170f, -120f, moving = false), 1e-4f)
    }

    // ------------------------------------------------------------------ pets

    @Test
    fun `pet variants are matched leniently`() {
        assertEquals(4, PetVariants.parrotColor("gray"))
        assertEquals(1, PetVariants.parrotColor("minecraft:blue"))
        assertNull(PetVariants.parrotColor("purple"))
        assertEquals(1, PetVariants.foxVariant("Snow"))
        assertEquals("minecraft:all_black", PetVariants.registryKey("All Black"))
        assertEquals("surf:custom", PetVariants.registryKey("surf:custom"))
        assertNull(PetVariants.registryKey("  "))
    }

    @Test
    fun `the trick is one hop that starts and ends on the ground with a full turn`() {
        assertEquals(0.0, PetTrick.height(0))
        assertEquals(0.0, PetTrick.height(PetTrick.DURATION_TICKS))
        assertEquals(PetTrick.HEIGHT, PetTrick.height(PetTrick.DURATION_TICKS / 2), 1e-9)
        assertTrue((0..PetTrick.DURATION_TICKS).all { PetTrick.height(it) in 0.0..PetTrick.HEIGHT })
        assertEquals(0.0, PetTrick.height(PetTrick.DURATION_TICKS + 5))
        assertEquals(0f, PetTrick.spin(0))
        assertEquals(360f, PetTrick.spin(PetTrick.DURATION_TICKS))
    }

    // ------------------------------------------------------------------ particles

    @Test
    fun `the particle budget is shared by all groups in order`() {
        val groups = listOf("jump" to List(5) { it }, "particle" to List(12) { it }, "trail" to List(3) { it })
        val taken = ParticleBudget.take(groups)
        assertEquals(listOf("jump", "particle"), taken.map { it.first })
        assertEquals(ParticleBudget.MAX_PER_TICK, taken.sumOf { it.second.size })
        assertEquals(7, taken[1].second.size)
    }

    // ------------------------------------------------------------------ gadgets

    @Test
    fun `the grapple range is capped at 40`() {
        assertEquals(40, GadgetMath.grappleRange(null))
        assertEquals(40, GadgetMath.grappleRange(50))
        assertEquals(30, GadgetMath.grappleRange(30))
        assertEquals(8, GadgetMath.grappleRange(8))
        assertEquals(1, GadgetMath.grappleRange(0))
    }

    @Test
    fun `the grapple pulls towards the target with a capped speed and some lift`() {
        val from = Vec3(0.0, 64.0, 0.0)
        val near = GadgetMath.grappleVelocity(from, Vec3(0.0, 64.0, 5.0))
        assertTrue(near.z > 0)
        assertEquals(GadgetMath.GRAPPLE_LIFT, near.y, 1e-9)

        val far = GadgetMath.grappleVelocity(from, Vec3(0.0, 64.0, 100.0))
        assertTrue(abs(far.z - GadgetMath.GRAPPLE_MAX_SPEED) < 1e-9)
    }

    @Test
    fun `the cooldown text rounds up to tenths`() {
        assertEquals("3,2s", GadgetMath.cooldownText(3150.milliseconds))
        assertEquals("0,1s", GadgetMath.cooldownText(1.milliseconds))
        assertEquals("10,0s", GadgetMath.cooldownText(10.seconds))
    }

    @Test
    fun `the cooldown bar fills with the elapsed time`() {
        assertEquals(0 to 10, GadgetMath.cooldownBar(10.seconds, 10.seconds))
        assertEquals(5 to 5, GadgetMath.cooldownBar(5.seconds, 10.seconds))
        assertEquals(10 to 0, GadgetMath.cooldownBar(0.seconds, 10.seconds))
    }

    @Test
    fun `wings flap within their amplitude`() {
        assertTrue(BackMotion.flaps("surf:angel_wings"))
        assertFalse(BackMotion.flaps("surf:backpack"))
        for (tick in 0L until 40L) {
            assertTrue(abs(BackMotion.flapAngle(tick, airborne = false)) <= BackMotion.GROUND_AMPLITUDE_DEGREES + 1e-9)
        }
        val quaternion = BackMotion.xRotation(0.0)
        assertEquals(1f, quaternion[3], 1e-6f)
    }
}
