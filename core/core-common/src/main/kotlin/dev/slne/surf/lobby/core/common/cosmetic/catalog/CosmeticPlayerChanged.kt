package dev.slne.surf.lobby.core.common.cosmetic.catalog

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.*

/**
 * Plain Redis pub/sub channel (no surf-redis envelope) on which the cosmetic data of one player is
 * announced as changed outside the lobby server they are on: grants and revokes from another lobby
 * server or from surf-web (trophy holders added or cleared in the panel). Equal to
 * `lobbyRedisKey("cosmetic", "player-changed")`.
 *
 * Lobby servers subscribe like [COSMETIC_CATALOG_CHANGED_CHANNEL] and reload the player's data if
 * the player is online on them, e.g.
 * `PUBLISH surf-lobby:cosmetic:player-changed '{"playerUuid":"069a79f4-44e9-4726-a5be-fca90e38aaf5"}'`.
 */
const val COSMETIC_PLAYER_CHANGED_CHANNEL = "surf-lobby:cosmetic:player-changed"

/**
 * Message on [COSMETIC_PLAYER_CHANGED_CHANNEL]: `{"playerUuid":"<uuid with dashes>"}`. Unknown keys
 * are ignored so senders may add fields.
 *
 * @property playerUuid the player whose unlocks, equipped cosmetics or settings changed
 */
@Serializable
data class CosmeticPlayerChangedMessage(val playerUuid: String) {

    /** [playerUuid] parsed, `null` if it is not a UUID. */
    fun uuidOrNull(): UUID? = try {
        UUID.fromString(playerUuid)
    } catch (_: IllegalArgumentException) {
        null
    }

    /** This message as JSON. */
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** The message for [playerUuid]. */
        fun of(playerUuid: UUID) = CosmeticPlayerChangedMessage(playerUuid.toString())

        /** Parses a message; `null` if [text] is not a JSON object of this shape. */
        fun fromJson(text: String): CosmeticPlayerChangedMessage? = try {
            json.decodeFromString(serializer(), text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
