package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.core.common.cosmetic.catalog.COSMETIC_CATALOG_CHANGED_CHANNEL
import dev.slne.surf.lobby.core.common.cosmetic.catalog.CosmeticCatalogChangedMessage
import dev.slne.surf.lobby.core.common.lobbyRedisKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CosmeticCatalogChangedMessageTest {

    @Test
    fun `channel follows the redis key convention`() {
        assertEquals(lobbyRedisKey("cosmetic", "catalog-changed"), COSMETIC_CATALOG_CHANGED_CHANNEL)
    }

    @Test
    fun `json form of a single entry and of everything`() {
        assertEquals("""{"cosmeticId":"chef_hat"}""", CosmeticCatalogChangedMessage("chef_hat").toJson())
        assertEquals("{}", CosmeticCatalogChangedMessage().toJson())
    }

    @Test
    fun `parsing accepts both forms explicit null and unknown keys`() {
        assertEquals(CosmeticCatalogChangedMessage("chef_hat"), CosmeticCatalogChangedMessage.fromJson("""{"cosmeticId":"chef_hat"}"""))
        assertEquals(CosmeticCatalogChangedMessage(), CosmeticCatalogChangedMessage.fromJson("{}"))
        assertEquals(CosmeticCatalogChangedMessage(), CosmeticCatalogChangedMessage.fromJson("""{"cosmeticId":null}"""))
        assertEquals(CosmeticCatalogChangedMessage("a"), CosmeticCatalogChangedMessage.fromJson("""{"cosmeticId":"a","by":"surf-web"}"""))
    }

    @Test
    fun `garbage is not a message`() {
        assertNull(CosmeticCatalogChangedMessage.fromJson("chef_hat"))
        assertNull(CosmeticCatalogChangedMessage.fromJson(""))
    }
}
