package dev.slne.surf.lobby.core.common.cosmetic.catalog

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Plain Redis pub/sub channel (no surf-redis envelope) on which surf-web and
 * `/surflobby cosmetic reload` announce catalog changes. Equal to
 * `lobbyRedisKey("cosmetic", "catalog-changed")`.
 *
 * Lobby servers subscribe with the Redisson client of `LobbyClient.redisApi` as a raw topic with a
 * String codec, so senders that are not written in Kotlin can publish, e.g.
 * `PUBLISH surf-lobby:cosmetic:catalog-changed '{"cosmeticId":"chef_hat"}'`.
 */
const val COSMETIC_CATALOG_CHANGED_CHANNEL = "surf-lobby:cosmetic:catalog-changed"

/**
 * Message on [COSMETIC_CATALOG_CHANGED_CHANNEL]. Its JSON form is
 *
 * - `{"cosmeticId":"chef_hat"}`: the entry `chef_hat` (or one of its variants or details) was
 *   created, changed or deleted; reload it with `findCosmetic`,
 * - `{}` (or `{"cosmeticId":null}`): reload the whole catalog with `findCatalog`.
 *
 * Unknown keys are ignored so senders may add fields.
 *
 * @property cosmeticId the changed entry, `null` for "everything"
 */
@Serializable
data class CosmeticCatalogChangedMessage(val cosmeticId: String? = null) {

    /** This message as JSON (`{}` when [cosmeticId] is `null`). */
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = false
        }

        /** Parses a message; `null` if [text] is not a JSON object of this shape (treat as "reload everything"). */
        fun fromJson(text: String): CosmeticCatalogChangedMessage? = try {
            json.decodeFromString(serializer(), text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
