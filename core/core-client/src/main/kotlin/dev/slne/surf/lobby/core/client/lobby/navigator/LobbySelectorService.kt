package dev.slne.surf.lobby.core.client.lobby.navigator

import com.github.benmanes.caffeine.cache.Caffeine
import com.sksamuel.aedile.core.expireAfterWrite
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.SurfCoreApi
import dev.slne.surf.core.api.server.SurfServer
import dev.slne.surf.core.api.server.connection.SurfConnectResult
import dev.slne.surf.core.api.server.state.SurfServerState
import dev.slne.surf.lobby.core.client.i18n.sendTranslated
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendAlreadyConnecting
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendServerUnreachable
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import dev.slne.surf.lobby.core.client.lobby.util.reasonText
import dev.slne.surf.lobby.core.client.lobby.util.statusCode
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

        // null: stopped, or crashed (surf-core drops such a server from the registry after 30 s).
        val updated = SurfCoreApi.server(server.name)

        if (updated?.state != SurfServerState.RUNNING) {
            audience?.sendServerUnreachable()
            return
        }

        connectingPlayers.put(playerUuid, System.currentTimeMillis())

        LobbyPlatform.launch {
            try {
                val result = SurfCoreApi.player(playerUuid).send(updated)
                if (result == SurfConnectResult.PlayerOffline) error("Player $playerUuid is not connected to the network")

                val reason = result.reasonText
                if (reason != null) {
                    audience?.sendText {
                        appendErrorPrefix()
                        append(reason)
                    }
                } else if (!result.isSuccessful) {
                    audience?.sendTranslated("lobby.connect.failed", "status" to result.statusCode)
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
