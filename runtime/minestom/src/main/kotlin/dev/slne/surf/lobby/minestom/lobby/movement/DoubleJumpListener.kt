package dev.slne.surf.lobby.minestom.lobby.movement

import dev.slne.surf.api.minestom.event.EventRegistrar
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.core.client.lobby.movement.DoubleJumpTracker
import dev.slne.surf.lobby.minestom.lobby.util.blocksPerTick
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.player.PlayerInputEvent
import net.minestom.server.network.packet.server.play.ParticlePacket
import net.minestom.server.particle.Particle

/**
 * Launches players forward and up when they press jump a second time in the air (see
 * [DoubleJumpTracker]). Not in creative, spectator or a parkour.
 */
object DoubleJumpListener : EventRegistrar {
    /**
     * Plays a player's own double jump effect instead of the default explosion particles; returns
     * whether it played one. Set by the cosmetic renderer (JUMP cosmetics).
     */
    @Volatile
    var jumpEffect: ((Player) -> Boolean)? = null

    override fun register(node: EventNode<Event>) {
        node.addListener<PlayerInputEvent> { event ->
            val player = event.player
            val uuid = player.uuid

            if (!canUseDoubleJump(player)) {
                DoubleJumpTracker.clear(uuid)
                return@addListener
            }

            val fires = DoubleJumpTracker.onJumpInput(uuid, event.isHoldingJumpKey, player.isOnGround)
            if (!fires) return@addListener

            val direction = player.position.direction()
            player.velocity = direction.mul(2.0).withY(1.0).blocksPerTick()
            if (jumpEffect?.invoke(player) != true) {
                player.sendPacketToViewersAndSelf(
                    ParticlePacket(Particle.EXPLOSION, player.position, Vec.ZERO, 0f, 10)
                )
            }
        }
    }

    private fun canUseDoubleJump(player: Player): Boolean {
        if (player.gameMode == GameMode.CREATIVE || player.gameMode == GameMode.SPECTATOR) return false
        return !LobbyHooks.isInParkour(player.uuid)
    }
}
