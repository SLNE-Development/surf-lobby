package dev.slne.surf.lobby.minestom.parkour

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.coroutine.minestomAsyncScope
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.inventory.framework.register
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.core.client.lobby.hook.ParkourHook
import dev.slne.surf.lobby.core.client.parkour.config.ParkourConfigManager
import dev.slne.surf.lobby.core.client.parkour.service.ParkourConnectionService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourStatsService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourTextureService
import dev.slne.surf.lobby.minestom.LobbyMinestomPlugin
import dev.slne.surf.lobby.minestom.MinestomLobbyFeature
import dev.slne.surf.lobby.minestom.parkour.command.parkourAdminActions
import dev.slne.surf.lobby.minestom.parkour.command.parkourCommand
import dev.slne.surf.lobby.minestom.parkour.listener.ParkourListener
import dev.slne.surf.lobby.minestom.parkour.menu.ParkourActivePlayersView
import dev.slne.surf.lobby.minestom.parkour.menu.ParkourLeaderboardView
import dev.slne.surf.lobby.minestom.parkour.menu.ParkourOverviewView
import dev.slne.surf.lobby.minestom.parkour.task.ParkourActionBarTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import net.minestom.server.entity.Player
import java.util.*

private val log = logger()

/**
 * The parkours of the lobby (merged from surf-parkour): endless generated jump and runs with
 * highscores, the parkour menu and `/parkour`.
 */
object ParkourMinestomFeature : MinestomLobbyFeature {
    override val id = "parkour"

    /** What the lobby's hotbar item and movement need from the parkour. */
    private object Hook : ParkourHook {
        override fun isInParkour(playerUuid: UUID) = ParkourService.isInParkour(playerUuid)

        override fun openParkourMenu(playerUuid: UUID) {
            ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let { ParkourOverviewView.openFor(it) }
        }
    }

    override suspend fun onLoad() {
        // The retired surf-parkour plugin kept its parkours in its own data directory.
        val legacyConfig = LobbyMinestomPlugin.dataDirectory.parent
            ?.resolve("surf-parkour-minestom")
            ?.resolve("config.yml")

        ParkourConfigManager.load(dataDirectory, legacyConfig)
        ParkourService.loadParkours()

        ParkourOverviewView.register()
        ParkourLeaderboardView.register()
        ParkourActivePlayersView.register()

        LobbyHooks.parkour = Hook
    }

    override suspend fun onEnable() {
        ParkourListener.register(LobbyMinestomPlugin.eventNode)
        parkourCommand()
        ParkourActionBarTask.start()

        // In the background, so an unreachable microservice does not hold up the start.
        minestomAsyncScope.launch {
            try {
                val players = ParkourStatsService.loadAll()
                val textures = ParkourTextureService.load(ParkourStatsService.all.map { it.playerUuid })
                log.atInfo().log("Loaded the parkour stats of %d players (%d textures)", players, textures)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to load the parkour stats")
            }
        }
    }

    override suspend fun onDisable() {
        ParkourActionBarTask.stop()
        ParkourService.abortAllRuns()

        if (LobbyHooks.parkour === Hook) {
            LobbyHooks.parkour = null
        }
    }

    override fun onPlayerJoin(player: Player) {
        ParkourConnectionService.onJoin(player.uuid)
    }

    override fun onPlayerQuit(player: Player) {
        ParkourConnectionService.onQuit(player.uuid)
    }

    override fun adminActions() = parkourAdminActions()
}
