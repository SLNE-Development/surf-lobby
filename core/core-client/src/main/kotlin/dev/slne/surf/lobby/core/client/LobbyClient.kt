package dev.slne.surf.lobby.core.client

import dev.slne.surf.lobby.core.client.lobby.event.EventServerStates
import dev.slne.surf.lobby.core.common.LOBBY_CONNECTION_NAME
import dev.slne.surf.lobby.core.common.LobbySerializerModule
import dev.slne.surf.rabbitmq.api.ClientRabbitMQApi
import dev.slne.surf.redis.RedisApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Path

/**
 * Owns the single RabbitMQ and Redis connection that every surf-lobby feature on the lobby server
 * shares.
 *
 * Lifecycle, driven by the platform plugin:
 * 1. [load] once, before any feature is loaded (creates both APIs and registers the Redis state
 *    every feature shares: the event server state).
 * 2. [connectRabbit] once, right after [load]. Clients register nothing on RabbitMQ before
 *    freezing, so features may send requests from their own load phase onwards.
 * 3. Features load and register everything Redis needs before freezing (event listeners,
 *    request handlers, sync structures, event types).
 * 4. [connectRedis] once, after every feature has loaded and before any feature is enabled.
 * 5. [disable] once, after every feature has been disabled.
 *
 * [connectRabbit], [connectRedis] and [disable] are idempotent.
 */
object LobbyClient {
    @Volatile
    private var rabbit: ClientRabbitMQApi? = null

    @Volatile
    private var redis: RedisApi? = null

    private var rabbitConnected = false
    private var redisConnected = false
    private var disabled = false

    val rabbitApi: ClientRabbitMQApi
        get() = rabbit ?: error("LobbyClient.load(dataPath) has not been called yet")

    val redisApi: RedisApi
        get() = redis ?: error("LobbyClient.load(dataPath) has not been called yet")

    @Synchronized
    fun load(dataPath: Path) {
        if (rabbit != null) return

        rabbit = ClientRabbitMQApi.create(
            LOBBY_CONNECTION_NAME,
            dataPath,
            LobbySerializerModule.module
        )
        val redisApi = RedisApi.create(LOBBY_CONNECTION_NAME)
        redis = redisApi

        // A sync value, so it must be created before Redis is frozen.
        EventServerStates.register(redisApi)
    }

    suspend fun connectRabbit() {
        if (rabbitConnected) return
        rabbitConnected = true
        rabbitApi.freezeAndConnect()
    }

    suspend fun connectRedis() {
        if (redisConnected) return
        redisConnected = true
        withContext(Dispatchers.IO) {
            redisApi.freezeAndConnect()
        }
    }

    suspend fun disable() {
        if (disabled) return
        disabled = true

        if (redisConnected) {
            withContext(Dispatchers.IO) {
                redisApi.disconnect()
            }
        }

        if (rabbitConnected) {
            rabbitApi.disconnect()
        }
    }
}
