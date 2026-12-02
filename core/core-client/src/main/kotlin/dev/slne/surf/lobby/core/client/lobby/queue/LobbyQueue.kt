package dev.slne.surf.lobby.core.client.lobby.queue

import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.common.SurfCoreApi
import dev.slne.surf.core.api.common.server.SurfServer
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import dev.slne.surf.player.api.queue.SurfQueueApi
import kotlinx.coroutines.CancellationException
import java.util.*

private val log = logger()

/**
 * Sends players from the lobby to the event and survival server: through the surf-player queue,
 * or directly with `surf.lobby.queue.bypass`.
 */
object LobbyQueue {
    fun queueToEventServer(playerUuid: UUID) {
        queueToServer(playerUuid, lobbyConfig.eventServerName, "Event Server", includeVelocityMessage = false)
    }

    fun queueToSurvivalServer(playerUuid: UUID) {
        if (!lobbyConfig.survivalOpen && !LobbyPlatform.hasPermission(playerUuid, LobbyPermissions.SURVIVAL_BYPASS)) {
            LobbyPlatform.audience(playerUuid)?.sendText {
                spacer("[")
                note("Nepomuk")
                spacer("]")
                appendSpace()
                error("Der Survival Server startet bald, sei bereit!")
            }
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
        val server = SurfCoreApi.getServerByName(serverName) ?: return

        LobbyPlatform.launch {
            try {
                if (LobbyPlatform.hasPermission(playerUuid, LobbyPermissions.QUEUE_BYPASS)) {
                    sendDirectly(playerUuid, server, serverLabel, includeVelocityMessage)
                } else {
                    enqueue(playerUuid, server, serverLabel)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to send %s to %s", playerUuid, serverName)
                LobbyPlatform.audience(playerUuid)?.sendText {
                    appendErrorPrefix()
                    error("Du konntest nicht mit dem $serverLabel verbunden werden.")
                }
            }
        }
    }

    private suspend fun sendDirectly(
        playerUuid: UUID,
        server: SurfServer,
        serverLabel: String,
        includeVelocityMessage: Boolean,
    ) {
        LobbyPlatform.audience(playerUuid)?.sendText {
            appendInfoPrefix()
            info("Du hast die Warteschlange umgangen und wirst nun mit dem $serverLabel verbunden...")
        }

        val surfPlayer = SurfCoreApi.getPlayer(playerUuid) ?: error("SurfPlayer for player $playerUuid not found")
        val status = SurfCoreApi.sendPlayerAwaiting(surfPlayer, server)

        LobbyPlatform.audience(playerUuid)?.sendText {
            if (status.isSuccessful()) {
                appendSuccessPrefix()
                success("Du wurdest erfolgreich zum $serverLabel teleportiert.")
            } else {
                appendErrorPrefix()
                error("Es gab ein Problem beim Teleportieren zum $serverLabel: ${status.status}")
                if (includeVelocityMessage) {
                    status.velocityMessage?.let {
                        error(": ")
                        append(it)
                    }
                }
            }
        }
    }

    private suspend fun enqueue(playerUuid: UUID, server: SurfServer, serverLabel: String) {
        val queued = SurfQueueApi.queue(server).enqueue(playerUuid)

        LobbyPlatform.audience(playerUuid)?.sendText {
            if (queued) {
                appendSuccessPrefix()
                success("Du wurdest in die Warteschlange für den $serverLabel eingereiht.")
            } else {
                appendErrorPrefix()
                error("Du bist bereits in einer Warteschlange!")
            }
        }
    }
}
