package dev.slne.surf.lobby.core.client.lobby.queue

import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.SurfCoreApi
import dev.slne.surf.core.api.queue.SurfQueueApi
import dev.slne.surf.core.api.server.SurfServer
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import kotlinx.coroutines.CancellationException
import java.util.*

private val log = logger()

/**
 * Sends players from the lobby to the event and survival server: through the surf-core queue,
 * or directly with `surf.lobby.queue.bypass` (and when the `queue` feature of surf-core is off on
 * this server).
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
        bypassed: Boolean,
    ) {
        LobbyPlatform.audience(playerUuid)?.sendText {
            appendInfoPrefix()
            if (bypassed) {
                info("Du hast die Warteschlange umgangen und wirst nun mit dem $serverLabel verbunden...")
            } else {
                info("Du wirst nun mit dem $serverLabel verbunden...")
            }
        }

        val surfPlayer = SurfCoreApi.player(playerUuid).takeIf { it.isOnline }
            ?: error("SurfPlayer for player $playerUuid not found")
        val status = surfPlayer.send(server)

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
