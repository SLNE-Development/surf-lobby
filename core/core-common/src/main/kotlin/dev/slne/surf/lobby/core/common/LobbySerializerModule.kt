package dev.slne.surf.lobby.core.common

import dev.slne.surf.lobby.core.common.parkour.ParkourSerializerModule
import kotlinx.serialization.modules.SerializersModule

/**
 * Name of the single RabbitMQ connection (and Redis owner) shared by every surf-lobby feature.
 * The microservice and all clients must use the same name, because the server consumes requests
 * from the queue with this name.
 */
const val LOBBY_CONNECTION_NAME = "surf-lobby"

/**
 * Serializers required on the shared `surf-lobby` RabbitMQ connection. Both the microservice and
 * the clients must use this module so polymorphic payloads of every feature can be (de)serialized.
 *
 * A feature with polymorphic RPC payloads adds its own module here with `include(...)`.
 */
object LobbySerializerModule {
    val module = SerializersModule {
        include(ParkourSerializerModule.module)
    }
}
