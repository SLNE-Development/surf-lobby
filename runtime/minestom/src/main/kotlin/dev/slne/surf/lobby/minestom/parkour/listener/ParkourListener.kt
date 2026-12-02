package dev.slne.surf.lobby.minestom.parkour.listener

import dev.slne.surf.api.minestom.event.EventRegistrar
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.lobby.core.client.parkour.service.ParkourMoveService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.player.PlayerMoveEvent

/**
 * Feeds the moves of running players that crossed a block boundary into [ParkourMoveService].
 * Joining and leaving reach the parkour through the feature's join and quit hooks.
 */
object ParkourListener : EventRegistrar {
    override fun register(node: EventNode<Event>) {
        node.addListener<PlayerMoveEvent> { event ->
            val player = event.player
            if (!ParkourService.isInParkour(player.uuid)) return@addListener

            val from = player.position
            val to = event.newPosition

            if (!ParkourMoveService.hasChangedBlock(
                    from.blockX(), from.blockY(), from.blockZ(),
                    to.blockX(), to.blockY(), to.blockZ()
                )
            ) return@addListener

            ParkourMoveService.processMove(player.uuid, to.x(), to.y(), to.z())
        }
    }
}
