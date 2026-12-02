package dev.slne.surf.lobby.minestom.lobby.protection

import dev.slne.surf.api.minestom.event.EventRegistrar
import dev.slne.surf.api.minestom.extension.addListener
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.entity.EntityDamageEvent
import net.minestom.server.event.player.PlayerBlockBreakEvent
import net.minestom.server.event.player.PlayerBlockInteractEvent
import net.minestom.server.event.player.PlayerBlockPlaceEvent

/**
 * Keeps the lobby world as it is: outside creative nobody breaks, places or uses blocks, and
 * players take no damage.
 *
 * Minestom itself has no hunger, mob spawning or entity interactions, which the Paper lobby had to
 * turn off; the food bar is filled on join.
 */
object ProtectionListener : EventRegistrar {
    override fun register(node: EventNode<Event>) {
        node.addListener<PlayerBlockPlaceEvent> { event ->
            if (event.player.gameMode == GameMode.CREATIVE) return@addListener

            event.isCancelled = true
        }

        node.addListener<PlayerBlockBreakEvent> { event ->
            if (event.player.gameMode == GameMode.CREATIVE) return@addListener

            event.isCancelled = true
        }

        // Doors, trapdoors, buttons and the like.
        node.addListener<PlayerBlockInteractEvent> { event ->
            if (event.player.gameMode == GameMode.CREATIVE) return@addListener

            event.isCancelled = true
        }

        node.addListener<EntityDamageEvent> { event ->
            if (event.entity is Player) {
                event.isCancelled = true
            }
        }
    }
}
