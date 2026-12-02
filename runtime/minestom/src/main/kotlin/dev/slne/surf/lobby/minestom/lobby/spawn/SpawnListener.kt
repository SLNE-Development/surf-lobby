package dev.slne.surf.lobby.minestom.lobby.spawn

import dev.slne.surf.api.minestom.event.EventRegistrar
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.lobby.minestom.LobbyMinestomPlugin
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent

/**
 * Lets every player spawn at the configured spawn point when they join the lobby.
 */
object SpawnListener : EventRegistrar {
    override fun register(node: EventNode<Event>) {
        node.addListener<AsyncPlayerConfigurationEvent> { event ->
            if (!event.isFirstConfig) return@addListener

            // The server normally picks the instance itself; this only covers it not doing so.
            if (event.spawningInstance == null) {
                event.spawningInstance = LobbyMinestomPlugin.lobbyInstance
            }

            event.player.respawnPoint = spawnPos
        }
    }
}
