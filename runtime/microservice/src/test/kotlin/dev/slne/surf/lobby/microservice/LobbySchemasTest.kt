package dev.slne.surf.lobby.microservice

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LobbySchemasTest {

    @Test
    fun `lowercase names with dashes are accepted`() {
        assertEquals("surf-lobby", validateSchemaName("VAR", "surf-lobby"))
        assertEquals("public", validateSchemaName("VAR", "public"))
    }

    @Test
    fun `uppercase names are rejected`() {
        assertThrows<IllegalArgumentException> { validateSchemaName("VAR", "Surf-Lobby") }
    }

    @Test
    fun `dots and quotes are rejected`() {
        assertThrows<IllegalArgumentException> { validateSchemaName("VAR", "surf.lobby") }
        assertThrows<IllegalArgumentException> { validateSchemaName("VAR", "surf\"lobby") }
    }
}
