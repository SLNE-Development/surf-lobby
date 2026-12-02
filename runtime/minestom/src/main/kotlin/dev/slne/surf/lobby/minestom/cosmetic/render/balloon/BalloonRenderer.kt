package dev.slne.surf.lobby.minestom.cosmetic.render.balloon

import dev.slne.surf.api.minestom.extension.editEntityMeta
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.render.BalloonPhysics
import dev.slne.surf.lobby.core.client.cosmetic.render.BalloonState
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.RenderClock
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.itemDisplay
import dev.slne.surf.lobby.minestom.cosmetic.render.core.modelItem
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toPos
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec3
import net.minestom.server.entity.Entity
import net.minestom.server.entity.EntityType
import net.minestom.server.entity.Player
import net.minestom.server.entity.metadata.MobMeta
import net.minestom.server.item.Material
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * BALLOON: an item display flying behind the player with [BalloonPhysics], held by a lead. Displays
 * cannot be leashed, so the lead ends at an invisible, silent mob without AI just below the
 * balloon. Snaps after teleports, instance changes and beyond 8 blocks.
 */
internal object BalloonRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.BALLOON)

    /** The lead's end sits this far below the balloon's centre. */
    private const val ANCHOR_BELOW = 0.6

    private class State(val display: Entity, val anchor: Entity, var physics: BalloonState, var world: UUID?)

    private val states = ConcurrentHashMap<UUID, State>()

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        hide(player, slot)
        val instance = player.instance ?: return
        val physics = BalloonPhysics.spawn(player.position.toVec3(), player.position.yaw(), RenderClock.tick)

        val display = itemDisplay(modelItem(cosmetic.model, cosmetic.color, Material.RED_WOOL)) { meta ->
            meta.posRotInterpolationDuration = BalloonPhysics.INTERPOLATION_TICKS
        }
        val anchor = Entity(EntityType.CHICKEN)
        anchor.setNoGravity(true)
        anchor.editEntityMeta<MobMeta> { meta ->
            meta.isNoAi = true
            meta.isInvisible = true
            meta.isSilent = true
            meta.isHasNoGravity = true
        }

        OwnedEntities.bind(display, player)
        OwnedEntities.bind(anchor, player)
        display.setInstance(instance, physics.position.toPos())
        anchor.setInstance(instance, anchorPos(physics.position)).thenRun {
            if (!anchor.isRemoved && player.isOnline && anchor.instance == player.instance) anchor.setLeashHolder(player)
        }
        states[player.uuid] = State(display, anchor, physics, instance.uuid)
    }

    private fun anchorPos(balloon: Vec3) = Vec3(balloon.x, balloon.y - ANCHOR_BELOW, balloon.z).toPos()

    override fun hide(player: Player, slot: CosmeticSlot) {
        val state = states.remove(player.uuid) ?: return
        OwnedEntities.despawn(state.anchor)
        OwnedEntities.despawn(state.display)
    }

    override fun tick(player: Player, motion: Motion, tick: Long) {
        val state = states[player.uuid] ?: return
        val instance = player.instance ?: return
        val worldChanged = state.world != instance.uuid || state.display.instance != instance

        state.physics = BalloonPhysics.step(state.physics, motion.feet, motion.bodyYaw, tick, motion.teleported, worldChanged)
        val position = state.physics.position

        if (worldChanged) {
            state.world = instance.uuid
            state.display.setInstance(instance, position.toPos())
            state.anchor.setInstance(instance, anchorPos(position)).thenRun {
                if (!state.anchor.isRemoved && player.isOnline) state.anchor.setLeashHolder(player)
            }
            return
        }
        state.display.teleport(position.toPos())
        state.anchor.teleport(anchorPos(position))
        if (state.anchor.leashHolder !== player && state.anchor.instance == instance) state.anchor.setLeashHolder(player)
    }

    override fun clear() {
        states.values.forEach {
            OwnedEntities.despawn(it.anchor)
            OwnedEntities.despawn(it.display)
        }
        states.clear()
    }
}
