package dev.slne.surf.lobby.core.client.lobby.navigator

import com.github.benmanes.caffeine.cache.Caffeine
import com.sksamuel.aedile.core.expireAfterWrite
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.common.SurfCoreApi
import dev.slne.surf.core.api.common.server.SurfServer
import dev.slne.surf.core.api.common.server.state.SurfServerState
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendAlreadyConnecting
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendServerUnreachable
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import kotlinx.coroutines.CancellationException
import java.util.*
import kotlin.time.Duration.Companion.minutes

private val log = logger()

/**
 * Connects players to the lobby server they picked in the selector, making sure a player only
 * has one connection attempt running at a time.
 */
object LobbySelectorService {

    // Expiring, so a connection attempt that never answers cannot lock the player out for good.
    private val connectingPlayers = Caffeine.newBuilder()
        .expireAfterWrite(5.minutes)
        .build<UUID, Long>()

    fun connect(playerUuid: UUID, server: SurfServer) {
        val audience = LobbyPlatform.audience(playerUuid)

        if (connectingPlayers.getIfPresent(playerUuid) != null) {
            audience?.sendAlreadyConnecting()
            return
        }

        val updated = SurfCoreApi.getServerByName(server.name) ?: return

        if (updated.state != SurfServerState.RUNNING) {
            audience?.sendServerUnreachable()
            return
        }

        connectingPlayers.put(playerUuid, System.currentTimeMillis())

        LobbyPlatform.launch {
            try {
                val surfPlayer = SurfCoreApi.getPlayer(playerUuid)
                    ?: error("SurfPlayer for player $playerUuid not found")
                val result = SurfCoreApi.sendPlayerAwaiting(surfPlayer, updated)
                val velocityMessage = result.velocityMessage

                if (velocityMessage != null) {
                    audience?.sendText {
                        appendErrorPrefix()
                        append(velocityMessage)
                    }
                } else if (!result.isSuccessful()) {
                    audience?.sendText {
                        appendErrorPrefix()
                        error("Du konntest nicht mit dem Server verbunden werden: ${result.status}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to connect %s to %s", playerUuid, server.name)
                audience?.sendServerUnreachable()
            } finally {
                connectingPlayers.invalidate(playerUuid)
            }
        }
    }
}
