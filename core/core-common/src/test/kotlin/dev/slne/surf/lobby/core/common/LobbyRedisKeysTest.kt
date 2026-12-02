package dev.slne.surf.lobby.core.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LobbyRedisKeysTest {

    @Test
    fun `keys live below the connection name`() {
        assertEquals("surf-lobby:cosmetic:catalog-changed", lobbyRedisKey("cosmetic", "catalog-changed"))
    }
}
