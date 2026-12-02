package dev.slne.surf.lobby.core.client.lobby.visibility

import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*

class PlayerVisibilityStatesTest {

    @Test
    fun `the item cycles all, team, friends, none and back to all`() {
        assertEquals(PlayerVisibilityState.TEAM, PlayerVisibilityState.ALL.next())
        assertEquals(PlayerVisibilityState.FRIENDS, PlayerVisibilityState.TEAM.next())
        assertEquals(PlayerVisibilityState.NONE, PlayerVisibilityState.FRIENDS.next())
        assertEquals(PlayerVisibilityState.ALL, PlayerVisibilityState.NONE.next())
    }

    @Test
    fun `players start seeing everybody and forget their state when they leave`() {
        val uuid = UUID.randomUUID()

        assertEquals(PlayerVisibilityState.ALL, PlayerVisibilityStates.get(uuid))

        PlayerVisibilityStates.set(uuid, PlayerVisibilityState.NONE)
        assertEquals(PlayerVisibilityState.NONE, PlayerVisibilityStates.get(uuid))

        PlayerVisibilityStates.remove(uuid)
        assertEquals(PlayerVisibilityState.ALL, PlayerVisibilityStates.get(uuid))
    }

    @Test
    fun `all and none ignore who the other player is`() {
        assertTrue(PlayerVisibilityState.ALL.shows({ false }, { false }))
        assertFalse(PlayerVisibilityState.NONE.shows({ true }, { true }))
    }

    @Test
    fun `team shows team members only`() {
        assertTrue(PlayerVisibilityState.TEAM.shows({ true }, { false }))
        assertFalse(PlayerVisibilityState.TEAM.shows({ false }, { true }))
    }

    @Test
    fun `friends shows friends only`() {
        assertTrue(PlayerVisibilityState.FRIENDS.shows({ false }, { true }))
        assertFalse(PlayerVisibilityState.FRIENDS.shows({ true }, { false }))
    }

    @Test
    fun `a state only asks for what it needs`() {
        PlayerVisibilityState.TEAM.shows({ true }, { error("friends must not be looked up") })
        PlayerVisibilityState.FRIENDS.shows({ error("permissions must not be checked") }, { true })
    }
}
