package dev.slne.surf.lobby.minestom.cosmetic.render.back

import dev.slne.surf.api.minestom.extension.editEntityMeta
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.detach
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.ensurePassenger
import dev.slne.surf.lobby.minestom.cosmetic.render.core.itemDisplay
import dev.slne.surf.lobby.minestom.cosmetic.render.core.modelItem
import dev.slne.surf.lobby.minestom.cosmetic.render.core.spawnPassenger
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.Player
import net.minestom.server.entity.metadata.display.ItemDisplayMeta
import net.minestom.server.item.Material
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * BACK: an item display riding on the player, turned to the body yaw every tick; models named
 * like wings flap ([BackMotion]).
 */
internal object BackRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.BACK)

    /** From the passenger seat (top of the player) down to the middle of the back, then behind it. */
    private val TRANSLATION = Vec(0.0, -0.6, -0.28)

    private class State(val display: Entity, val flaps: Boolean, var lastYaw: Float = Float.NaN)

    private val states = ConcurrentHashMap<UUID, State>()

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        hide(player, slot)
        val display = itemDisplay(modelItem(cosmetic.model, cosmetic.color, Material.ELYTRA)) { meta ->
            meta.translation = TRANSLATION
            meta.transformationInterpolationDuration = 2
        }
        OwnedEntities.bind(display, player)
        spawnPassenger(display, player)
        states[player.uuid] = State(display, BackMotion.flaps(cosmetic.model))
    }

    override fun hide(player: Player, slot: CosmeticSlot) {
        val state = states.remove(player.uuid) ?: return
        detach(state.display)
        OwnedEntities.despawn(state.display)
    }

    override fun tick(player: Player, motion: Motion, tick: Long) {
        val state = states[player.uuid] ?: return
        if (!ensurePassenger(state.display, player)) return

        if (state.lastYaw.isNaN() || abs(state.lastYaw - motion.bodyYaw) > 0.5f) {
            state.display.setView(motion.bodyYaw, 0f)
            state.lastYaw = motion.bodyYaw
        }
        if (state.flaps && tick % 2 == 0L) {
            val angle = BackMotion.flapAngle(tick, airborne = !motion.onGround)
            state.display.editEntityMeta<ItemDisplayMeta> { meta ->
                meta.transformationInterpolationStartDelta = 0
                meta.leftRotation = BackMotion.xRotation(angle)
            }
        }
    }

    override fun clear() {
        states.values.forEach { OwnedEntities.despawn(it.display) }
        states.clear()
    }
}
