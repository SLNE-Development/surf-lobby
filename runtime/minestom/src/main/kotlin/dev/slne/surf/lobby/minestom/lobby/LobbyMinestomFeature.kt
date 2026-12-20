package dev.slne.surf.lobby.minestom.lobby

import dev.slne.surf.api.core.event.SurfEventBus
import dev.slne.surf.api.minestom.coroutine.minestomAsyncScope
import dev.slne.surf.api.minestom.inventory.framework.register
import dev.slne.surf.lobby.core.client.lobby.config.LobbyConfigManager
import dev.slne.surf.lobby.core.client.lobby.event.EventServerStates
import dev.slne.surf.lobby.core.client.lobby.movement.DoubleJumpTracker
import dev.slne.surf.lobby.core.client.lobby.pushback.PushbackStates
import dev.slne.surf.lobby.minestom.LobbyMinestomPlugin
import dev.slne.surf.lobby.minestom.MinestomLobbyFeature
import dev.slne.surf.lobby.minestom.lobby.command.lobbyAdminActions
import dev.slne.surf.lobby.minestom.lobby.hotbar.HotbarLanguageListener
import dev.slne.surf.lobby.minestom.lobby.hotbar.HotbarListener
import dev.slne.surf.lobby.minestom.lobby.movement.DoubleJumpListener
import dev.slne.surf.lobby.minestom.lobby.movement.ElytraBoostHandler
import dev.slne.surf.lobby.minestom.lobby.movement.MovementListener
import dev.slne.surf.lobby.minestom.lobby.navigator.NavigatorView
import dev.slne.surf.lobby.minestom.lobby.navigator.lobbySelectorView
import dev.slne.surf.lobby.minestom.lobby.npc.LobbyNpcs
import dev.slne.surf.lobby.minestom.lobby.protection.ProtectionListener
import dev.slne.surf.lobby.minestom.lobby.pushback.PushbackAttackListener
import dev.slne.surf.lobby.minestom.lobby.pushback.PushbackTask
import dev.slne.surf.lobby.minestom.lobby.spawn.SpawnListener
import dev.slne.surf.lobby.minestom.lobby.spawn.prepareJoinedPlayer
import dev.slne.surf.lobby.minestom.lobby.visibility.VisibilityService
import net.minestom.server.entity.Player

/**
 * The lobby itself: hotbar, navigator, double jump and elytra boost, pushback, player visibility,
 * NPCs, world protection and the spawn.
 */
object LobbyMinestomFeature : MinestomLobbyFeature {
    override val id = "lobby"

    override suspend fun onLoad() {
        // The config used to live directly in the plugin's data directory.
        LobbyConfigManager.load(dataDirectory, legacyPath = LobbyMinestomPlugin.dataDirectory)

        NavigatorView.register()
        lobbySelectorView.register()
    }

    override suspend fun onEnable() {
        val node = LobbyMinestomPlugin.eventNode

        SpawnListener.register(node)
        // Before the protection: hotbar items must still work where block interactions are cancelled.
        HotbarListener.register(node)
        ProtectionListener.register(node)
        DoubleJumpListener.register(node)
        MovementListener.register(node)
        PushbackAttackListener.register(node)

//        spawnCommand()

        LobbyNpcs.spawnAll(LobbyMinestomPlugin.lobbyInstance)
        LobbyNpcs.startSyncTask()
        PushbackTask.start()
        SurfEventBus.registerListeners(HotbarLanguageListener)
        EventServerStates.startEventDataRefresh(minestomAsyncScope)
    }

    override suspend fun onDisable() {
        EventServerStates.stopEventDataRefresh()
        SurfEventBus.unregisterListeners(HotbarLanguageListener)
        PushbackTask.stop()
        LobbyNpcs.stopSyncTask()
    }

    override fun onPlayerJoin(player: Player) {
        prepareJoinedPlayer(player)
    }

    override fun onPlayerQuit(player: Player) {
        val uuid = player.uuid

        PushbackStates.remove(uuid)
        VisibilityService.onQuit(uuid)
        DoubleJumpTracker.clear(uuid)
        ElytraBoostHandler.clearBoost(player)
    }

    override fun adminActions() = lobbyAdminActions()
}
