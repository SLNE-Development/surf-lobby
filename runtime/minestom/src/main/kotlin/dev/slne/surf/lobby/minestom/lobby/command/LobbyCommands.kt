package dev.slne.surf.lobby.minestom.lobby.command

import dev.slne.surf.api.minestom.command.dsl.anyExecutor
import dev.slne.surf.api.minestom.command.dsl.commandAPICommand
import dev.slne.surf.api.minestom.command.dsl.playerExecutor
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.lobby.config.LobbyConfigManager
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendSpawnTeleported
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.minestom.command.MinestomAdminAction
import dev.slne.surf.lobby.minestom.lobby.spawn.teleportToSpawn
import kotlin.system.measureTimeMillis

/** `/spawn` teleports the player to the lobby spawn. */
fun spawnCommand() = commandAPICommand("spawn") {
    withPermission(LobbyPermissions.COMMAND_SPAWN)

    playerExecutor { player, _ ->
        player.teleportToSpawn().thenRun {
            player.sendSpawnTeleported()
        }
    }
}

/** The actions of `/surflobby lobby`. */
fun lobbyAdminActions() = listOf(
    MinestomAdminAction("reload", LobbyPermissions.ADMIN_RELOAD, "Lädt die Lobby-Konfiguration neu") {
        anyExecutor { sender, _ ->
            val millis = measureTimeMillis { LobbyConfigManager.reload() }
            sender.sendMessage(CommandMessages.configReloaded(sender, "lobby", millis))
        }
    },
)
