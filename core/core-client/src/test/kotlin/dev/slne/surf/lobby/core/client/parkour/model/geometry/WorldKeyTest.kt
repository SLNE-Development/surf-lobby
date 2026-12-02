package dev.slne.surf.lobby.core.client.parkour.model.geometry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorldKeyTest {

    @Test
    fun `matches a world configured by the value of the key`() {
        assertTrue(matchesWorld("surf:lobby", "lobby"))
    }

    @Test
    fun `matches a world configured by the full key`() {
        assertTrue(matchesWorld("surf:lobby", "surf:lobby"))
    }

    @Test
    fun `does not match another world`() {
        assertFalse(matchesWorld("surf:lobby", "lobby2"))
        assertFalse(matchesWorld("surf:lobby", "other:lobby2"))
    }

    @Test
    fun `names a world by the value of its key`() {
        assertEquals("lobby", worldNameOf("surf:lobby"))
        assertEquals("lobby", worldNameOf("lobby"))
    }
}
