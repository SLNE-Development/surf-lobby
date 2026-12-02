package dev.slne.surf.lobby.minestom.lobby.movement

import dev.slne.surf.api.minestom.event.EventRegistrar
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.movement.DoubleJumpTracker
import dev.slne.surf.lobby.minestom.lobby.spawn.teleportToSpawn
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.player.PlayerMoveEvent

/**
 * Catches players falling out of the world (below the configured minimum height) and resets the
 * double jump and elytra boost when they land.
 */
object MovementListener : EventRegistrar {
    override fun register(node: EventNode<Event>) {
        node.addListener<PlayerMoveEvent> { event ->
            val player = event.player

            if (event.newPosition.y < lobbyConfig.minHeight) {
                player.teleportToSpawn().thenRun {
                    player.velocity = player.velocity.withY(0.0)
                }
                return@addListener
            }

            if (player.isOnGround) {
                DoubleJumpTracker.onGrounded(player.uuid)
                ElytraBoostHandler.clearBoost(player)
            }
        }
    }
}
