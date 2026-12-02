package dev.slne.surf.lobby.minestom.lobby.movement

import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.core.client.lobby.hotbar.LobbyItemContents
import dev.slne.surf.lobby.core.client.lobby.movement.ElytraBoostTracker
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.minestom.cosmetic.render.wearable.WearableService
import dev.slne.surf.lobby.minestom.lobby.util.blocksPerTick
import dev.slne.surf.lobby.minestom.lobby.util.playSpinAttackAnimation
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Point
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.EquipmentSlot
import net.minestom.server.entity.Player
import net.minestom.server.item.Material
import net.minestom.server.network.packet.server.play.ParticlePacket
import net.minestom.server.particle.Particle
import net.minestom.server.sound.SoundEvent
import net.minestom.server.utils.Unit

/**
 * The elytra boost of players with `surf.lobby.elytraboost`: the offhand key launches them with an
 * elytra, pressing it again while gliding boosts them (with a cooldown). Landing ends the flight.
 */
object ElytraBoostHandler {
    /** The elytra [player] wears, named in their language. */
    private fun elytraItem(player: Player) = buildItem(Material.ELYTRA) {
        displayName(LobbyItemContents.ElytraBoost.name(player.uuid))

        builder.set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
    }

    fun checkAndBoost(player: Player) {
        if (!player.hasPermission(LobbyPermissions.ELYTRA_BOOST)) return
        if (LobbyHooks.isInParkour(player.uuid)) return

        if (ElytraBoostTracker.isBoosting(player.uuid)) {
            boostFlight(player)
            return
        }

        if (player.isFlyingWithElytra) return

        ElytraBoostTracker.startBoosting(player.uuid)

        player.spawnCloudParticles(player.position)
        player.playSound(true) {
            type(SoundEvent.ENTITY_EGG_THROW)
        }

        ElytraBoostTracker.markBoosted(player.uuid)

        WearableService.withOverlay(player, EquipmentSlot.CHESTPLATE, elytraItem(player), WearableService.ELYTRA_BOOST)
        player.isFlyingWithElytra = true

        val direction = player.position.direction().normalize()
        player.velocity = direction.mul(2.0).blocksPerTick()
    }

    private fun boostFlight(player: Player) {
        if (ElytraBoostTracker.isOnCooldown(player.uuid)) return

        player.playSpinAttackAnimation(durationTicks = 20)
        player.spawnCloudParticles(player.position)
        player.playSound(true) {
            type(SoundEvent.ITEM_TRIDENT_RIPTIDE_1)
        }

        val direction = player.position.direction().normalize()
        player.velocity = direction.mul(2.5).blocksPerTick()

        ElytraBoostTracker.markBoosted(player.uuid)
    }

    /** Ends the flight of [player], if they are boosting, and takes the elytra away (the chest cosmetic shows again). */
    fun clearBoost(player: Player) {
        if (ElytraBoostTracker.clear(player.uuid)) {
            WearableService.clearOverlay(player, EquipmentSlot.CHESTPLATE, WearableService.ELYTRA_BOOST)
        }
    }

    private fun Player.spawnCloudParticles(position: Point) {
        sendPacketToViewersAndSelf(
            ParticlePacket(Particle.CLOUD, position, Vec(0.5, 0.0, 0.5), 0.1f, 25)
        )
    }
}
