package dev.slne.surf.lobby.core.client.command

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

class ServiceCallsTest {

    private class Unavailable : RuntimeException()

    @Test
    fun `a call that answers in time returns its result`() = runBlocking {
        assertEquals(42, runServiceCall(onUnavailable = { throw Unavailable() }) { 42 })
    }

    @Test
    fun `a call that takes too long counts as unavailable`() {
        assertThrows(Unavailable::class.java) {
            runBlocking {
                runServiceCall(10.milliseconds, { throw Unavailable() }) { delay(1_000) }
            }
        }
    }

    @Test
    fun `other failures are rethrown unchanged`() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                runServiceCall(onUnavailable = { throw Unavailable() }) { error("boom") }
            }
        }
    }

    @Test
    fun `an unavailable service is found in the cause chain`() {
        assertTrue(RuntimeException(ServiceUnavailableException(null)).isServiceUnavailable())
        assertFalse(RuntimeException(IllegalStateException()).isServiceUnavailable())
    }

    @Test
    fun `help lines suggest the command up to its first argument`() {
        assertEquals("/surflobby lobby ", CommandHelp.suggestionOf("/surflobby lobby <aktion>"))
        assertEquals("/spawn", CommandHelp.suggestionOf("/spawn"))
    }
}
