package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.core.common.cosmetic.catalog.COSMETIC_PLAYER_CHANGED_CHANNEL
import dev.slne.surf.lobby.core.common.cosmetic.catalog.CosmeticPlayerChangedMessage
import dev.slne.surf.lobby.core.common.lobbyRedisKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.*

class CosmeticPlayerChangedMessageTest {

    private val uuid = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5")

    @Test
    fun `the channel follows the lobby redis key scheme`() {
        assertEquals(lobbyRedisKey("cosmetic", "player-changed"), COSMETIC_PLAYER_CHANGED_CHANNEL)
    }

    @Test
    fun `a message survives a json round trip`() {
        val json = CosmeticPlayerChangedMessage.of(uuid).toJson()

        assertEquals("""{"playerUuid":"069a79f4-44e9-4726-a5be-fca90e38aaf5"}""", json)
        assertEquals(uuid, CosmeticPlayerChangedMessage.fromJson(json)?.uuidOrNull())
    }

    @Test
    fun `unknown keys from other senders are ignored`() {
        val message = CosmeticPlayerChangedMessage.fromJson("""{"playerUuid":"$uuid","source":"surf-web"}""")

        assertEquals(uuid, message?.uuidOrNull())
    }

    @Test
    fun `malformed payloads are rejected`() {
        assertNull(CosmeticPlayerChangedMessage.fromJson("not json"))
        assertNull(CosmeticPlayerChangedMessage.fromJson("{}"))
        assertNull(CosmeticPlayerChangedMessage.fromJson("""{"playerUuid":"nope"}""")?.uuidOrNull())
    }
}
