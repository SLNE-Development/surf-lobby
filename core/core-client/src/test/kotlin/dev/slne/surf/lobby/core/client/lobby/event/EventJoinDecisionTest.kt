package dev.slne.surf.lobby.core.client.lobby.event

import dev.slne.surf.event.state.EventServerState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EventJoinDecisionTest {

    @Test
    fun `an open event server queues the player`() {
        assertEquals(
            EventJoinAction.QUEUE,
            decideEventJoin(usesExternalEvent = false, state = EventServerState.OPEN, mayBypassClosed = false)
        )
    }

    @Test
    fun `a closed event server turns players without bypass away`() {
        assertEquals(
            EventJoinAction.CLOSED_MESSAGE,
            decideEventJoin(usesExternalEvent = false, state = EventServerState.CLOSED, mayBypassClosed = false)
        )
    }

    @Test
    fun `the bypass queues the player to a closed event server`() {
        assertEquals(
            EventJoinAction.QUEUE,
            decideEventJoin(usesExternalEvent = false, state = EventServerState.CLOSED, mayBypassClosed = true)
        )
    }

    @Test
    fun `an external event wins over the event server state`() {
        for (state in EventServerState.entries) {
            assertEquals(
                EventJoinAction.EXTERNAL_TELEPORT,
                decideEventJoin(usesExternalEvent = true, state = state, mayBypassClosed = false)
            )
        }
    }
}
