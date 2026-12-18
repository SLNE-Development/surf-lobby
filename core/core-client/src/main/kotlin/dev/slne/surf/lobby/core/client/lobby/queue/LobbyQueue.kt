package dev.slne.surf.lobby.core.client.lobby.queue

import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.SurfCoreApi
import dev.slne.surf.core.api.queue.SurfQueueApi
import dev.slne.surf.core.api.server.SurfServer
import dev.slne.surf.core.api.server.connection.SurfConnectResult
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.client.i18n.sendTranslated
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import dev.slne.surf.lobby.core.client.lobby.util.reasonText
import dev.slne.surf.lobby.core.client.lobby.util.statusCode
import kotlinx.coroutines.CancellationException
import java.util.*

private val log = logger()

/**
 * Sends players from the lobby to the event and survival server: through the surf-core queue,
 * or directly with `surf.lobby.queue.bypass` (and when the `queue` feature of surf-core is off on
 * this server). The server labels "Event Server" and "Survival Server" are names and stay as they are
 * in every language.
 */
object LobbyQueue {
    fun queueToEventServer(playerUuid: UUID) {
        queueToServer(playerUuid, lobbyConfig.eventServerName, "Event Server", includeVelocityMessage = false)
    }

    fun queueToSurvivalServer(playerUuid: UUID) {
        if (!lobbyConfig.survivalOpen && !LobbyPlatform.hasPermission(playerUuid, LobbyPermissions.SURVIVAL_BYPASS)) {
            LobbyPlatform.audience(playerUuid)?.sendTranslated("lobby.queue.survival-starting-soon")
            return
        }

        queueToServer(playerUuid, lobbyConfig.survivalServerName, "Survival Server", includeVelocityMessage = true)
    }

    private fun queueToServer(
        playerUuid: UUID,
        serverName: String,
        serverLabel: String,
        includeVelocityMessage: Boolean,
    ) {
        val server = SurfCoreApi.server(serverName)
        if (server == null) {
            // Stopped, or crashed (surf-core drops such a server from the registry after 30 s).
            LobbyPlatform.audience(playerUuid)?.sendTranslated("lobby.queue.connect-failed", "server" to serverLabel)
            return
        }

        LobbyPlatform.launch {
            try {
                if (!CoreFeature.QUEUE.isEnabled) {
                    sendDirectly(playerUuid, server, serverLabel, includeVelocityMessage, bypassed = false)
                } else if (LobbyPlatform.hasPermission(playerUuid, LobbyPermissions.QUEUE_BYPASS)) {
                    sendDirectly(playerUuid, server, serverLabel, includeVelocityMessage, bypassed = true)
                } else {
                    enqueue(playerUuid, server, serverLabel)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to send %s to %s", playerUuid, serverName)
                LobbyPlatform.audience(playerUuid)?.sendTranslated("lobby.queue.connect-failed", "server" to serverLabel)
            }
        }
    }

    private suspend fun sendDirectly(
        playerUuid: UUID,
        server: SurfServer,
        serverLabel: String,
        includeVelocityMessage: Boolean,
        bypassed: Boolean,
    ) {
        LobbyPlatform.audience(playerUuid)?.sendTranslated(
            if (bypassed) "lobby.queue.bypassed" else "lobby.queue.connecting",
            "server" to serverLabel
        )

        val result = SurfCoreApi.player(playerUuid).send(server)
        if (result == SurfConnectResult.PlayerOffline) error("Player $playerUuid is not connected to the network")

        val audience = LobbyPlatform.audience(playerUuid) ?: return
        if (result.isSuccessful) {
            audience.sendTranslated("lobby.queue.teleported", "server" to serverLabel)
        } else {
            audience.sendText {
                append(audience.translate("lobby.queue.teleport-failed", "server" to serverLabel, "status" to result.statusCode))
                if (includeVelocityMessage) {
                    result.reasonText?.let {
                        error(": ")
                        append(it)
                    }
                }
            }
        }
    }

    private suspend fun enqueue(playerUuid: UUID, server: SurfServer, serverLabel: String) {
        val queued = SurfQueueApi.queue(server).enqueue(playerUuid)

        LobbyPlatform.audience(playerUuid)?.let { audience ->
            if (queued) {
                audience.sendTranslated("lobby.queue.enqueued", "server" to serverLabel)
            } else {
                audience.sendTranslated("lobby.queue.already-queued")
            }
        }
    }
}
