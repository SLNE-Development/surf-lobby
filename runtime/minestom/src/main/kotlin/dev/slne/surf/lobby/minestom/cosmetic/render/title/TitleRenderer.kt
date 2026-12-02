package dev.slne.surf.lobby.minestom.cosmetic.render.title

import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.api.minestom.extension.editEntityMeta
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.color.toTextColor
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.detach
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.ensurePassenger
import dev.slne.surf.lobby.minestom.cosmetic.render.core.spawnPassenger
import dev.slne.surf.lobby.minestom.cosmetic.render.core.textDisplay
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.Player
import net.minestom.server.entity.metadata.display.TextDisplayMeta
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/** TITLE: a text display riding on the player above the name tag, hidden while sneaking. */
internal object TitleRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.TITLE)

    /** Above the name tag (which floats about half a block over the passenger seat). */
    val TRANSLATION = Vec(0.0, 0.62, 0.0)

    private const val BACKGROUND = 0x40000000

    private class State(val display: Entity, val text: Component, var hidden: Boolean = false)

    private val states = ConcurrentHashMap<UUID, State>()

    /** Whether [player] shows a title (the emote bubble goes above it then). */
    fun hasTitle(player: Player): Boolean = states.containsKey(player.uuid)

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        hide(player, slot)
        val details = cosmetic.cosmetic.title
        val color = cosmetic.color?.toTextColor() ?: details?.color?.toTextColor() ?: NamedTextColor.WHITE
        val text = Component.text(details?.text ?: cosmetic.displayName("de"), color)
        val display = textDisplay { meta ->
            meta.text = text
            meta.translation = TRANSLATION
            meta.backgroundColor = BACKGROUND
            meta.isShadow = true
        }
        OwnedEntities.bind(display, player)
        spawnPassenger(display, player)
        states[player.uuid] = State(display, text)
    }

    override fun hide(player: Player, slot: CosmeticSlot) {
        val state = states.remove(player.uuid) ?: return
        detach(state.display)
        OwnedEntities.despawn(state.display)
    }

    override fun tick(player: Player, motion: Motion, tick: Long) {
        val state = states[player.uuid] ?: return
        if (!ensurePassenger(state.display, player)) return

        val hide = player.isSneaking
        if (hide == state.hidden) return
        state.hidden = hide
        state.display.editEntityMeta<TextDisplayMeta> { meta ->
            meta.text = if (hide) Component.empty() else state.text
            meta.backgroundColor = if (hide) 0 else BACKGROUND
        }
    }

    override fun clear() {
        states.values.forEach { OwnedEntities.despawn(it.display) }
        states.clear()
    }
}
