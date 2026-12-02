package dev.slne.surf.lobby.core.client.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.PetBehavior
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BalloonAndPetTest {
    private val feet = Vec3(10.0, 64.0, 10.0)

    @Test
    fun `facing follows the minecraft yaw`() {
        assertVec(Vec3(0.0, 0.0, 1.0), Vec3.facing(0f))
        assertVec(Vec3(-1.0, 0.0, 0.0), Vec3.facing(90f))
        assertVec(Vec3(-1.0, 0.0, 0.0), Vec3.right(0f))
        assertVec(Vec3(0.0, 0.0, -1.0), Vec3.right(90f))
    }

    @Test
    fun `the balloon target is above and behind the feet`() {
        val target = BalloonPhysics.target(feet, 0f, 0)
        assertEquals(10.0, target.x, 1e-9)
        assertEquals(64.0 + BalloonPhysics.HEIGHT, target.y, 1e-9)
        assertEquals(10.0 - BalloonPhysics.BEHIND, target.z, 1e-9)
    }

    @Test
    fun `the balloon bobs within its amplitude`() {
        for (tick in 0L until BalloonPhysics.BOB_PERIOD_TICKS) {
            val y = BalloonPhysics.target(feet, 0f, tick).y - 64.0 - BalloonPhysics.HEIGHT
            assertTrue(y in -BalloonPhysics.BOB_AMPLITUDE - 1e-9..BalloonPhysics.BOB_AMPLITUDE + 1e-9)
        }
    }

    @Test
    fun `the balloon flies towards its target and settles`() {
        var state = BalloonState(feet + Vec3(3.0, 2.0, 0.0))
        val target = BalloonPhysics.target(feet, 0f, 0)
        val start = state.position.distance(target)
        state = BalloonPhysics.step(state, feet, 0f, 0)
        assertTrue(state.position.distance(target) < start)

        repeat(200) { state = BalloonPhysics.step(state, feet, 0f, 0) }
        assertTrue(state.position.distance(target) < 0.01)
        assertTrue(state.velocity.length() < 0.01)
    }

    @Test
    fun `the balloon snaps when far away after a teleport or a world change`() {
        val target = BalloonPhysics.target(feet, 0f, 0)
        val far = BalloonState(feet + Vec3(20.0, 0.0, 0.0), Vec3(1.0, 0.0, 0.0))
        assertEquals(BalloonState(target), BalloonPhysics.step(far, feet, 0f, 0))

        val near = BalloonState(target + Vec3(1.0, 0.0, 0.0))
        assertEquals(BalloonState(target), BalloonPhysics.step(near, feet, 0f, 0, teleported = true))
        assertEquals(BalloonState(target), BalloonPhysics.step(near, feet, 0f, 0, worldChanged = true))
        assertTrue(BalloonPhysics.shouldSnap(8.01, teleported = false, worldChanged = false))
        assertTrue(!BalloonPhysics.shouldSnap(8.0, teleported = false, worldChanged = false))
    }

    @Test
    fun `a pet starts following beyond three blocks and stops within two`() {
        assertEquals(PetMovement.STAY, PetFollow.decide(2.5, following = false, PetBehavior.FOLLOW))
        assertEquals(PetMovement.FOLLOW, PetFollow.decide(3.5, following = false, PetBehavior.FOLLOW))
        assertEquals(PetMovement.FOLLOW, PetFollow.decide(2.5, following = true, PetBehavior.FOLLOW))
        assertEquals(PetMovement.STAY, PetFollow.decide(1.5, following = true, PetBehavior.FOLLOW))
    }

    @Test
    fun `a pet teleports when far away or in another world`() {
        assertEquals(PetMovement.TELEPORT, PetFollow.decide(12.5, following = true, PetBehavior.FOLLOW))
        assertEquals(PetMovement.FOLLOW, PetFollow.decide(12.0, following = true, PetBehavior.FOLLOW))
        assertEquals(PetMovement.TELEPORT, PetFollow.decide(0.0, following = false, PetBehavior.FOLLOW, sameWorld = false))
    }

    @Test
    fun `a sitting pet stays unless the world changed`() {
        assertEquals(PetMovement.STAY, PetFollow.decide(50.0, following = false, PetBehavior.SIT))
        assertEquals(PetMovement.TELEPORT, PetFollow.decide(50.0, following = false, PetBehavior.SIT, sameWorld = false))
    }

    @Test
    fun `a teleported pet appears behind the owner`() {
        val target = PetFollow.teleportTarget(feet, 0f)
        assertVec(Vec3(10.0 - PetFollow.TELEPORT_SIDE, 64.0, 10.0 - PetFollow.TELEPORT_BEHIND), target)
    }

    private fun assertVec(expected: Vec3, actual: Vec3) {
        assertTrue(expected.distance(actual) < 1e-9) { "expected $expected but was $actual" }
    }
}
