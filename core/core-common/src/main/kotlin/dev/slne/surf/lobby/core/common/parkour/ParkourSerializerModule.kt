package dev.slne.surf.lobby.core.common.parkour

import kotlinx.serialization.modules.SerializersModule

/**
 * The serializers the parkour feature adds to the shared connection
 * ([dev.slne.surf.lobby.core.common.LobbySerializerModule]).
 *
 * The parkour payloads are plain `@Serializable` classes without polymorphism, so the module is
 * empty; it exists so a polymorphic payload added later has its place.
 */
object ParkourSerializerModule {
    val module = SerializersModule {
    }
}
