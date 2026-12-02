package dev.slne.surf.lobby.core.client.lobby.pushback

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*

class PushbackStatesTest {

    @Test
    fun `toggling switches the pushback on and off`() {
        val uuid = UUID.randomUUID()

        assertFalse(PushbackStates.isEnabled(uuid))
        assertTrue(PushbackStates.toggle(uuid))
        assertTrue(PushbackStates.isEnabled(uuid))
        assertTrue(uuid in PushbackStates.all())
        assertFalse(PushbackStates.toggle(uuid))
        assertFalse(PushbackStates.isEnabled(uuid))
    }

    @Test
    fun `removing turns the pushback off`() {
        val uuid = UUID.randomUUID()

        PushbackStates.toggle(uuid)
        PushbackStates.remove(uuid)

        assertFalse(PushbackStates.isEnabled(uuid))
    }
}
