package dev.slne.surf.lobby.minestom.cosmetic.render.emote

import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.detach
import dev.slne.surf.lobby.minestom.cosmetic.render.core.ensurePassenger
import dev.slne.surf.lobby.minestom.cosmetic.render.core.spawnPassenger
import dev.slne.surf.lobby.minestom.cosmetic.render.core.textDisplay
import dev.slne.surf.lobby.minestom.cosmetic.render.title.TitleRenderer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.Player
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/** EMOTE: a speech bubble (text display with the emote's glyph) over the player for [DURATION_TICKS]. */
internal object EmoteRenderer {
    const val DURATION_TICKS = 60L

    private class Bubble(val display: Entity, val until: Long)

    private val bubbles = ConcurrentHashMap<UUID, Bubble>()

    fun play(player: Player, emote: Cosmetic, tick: Long) {
        remove(player)
        val glyph = emote.emote?.glyph?.takeIf { it.isNotBlank() } ?: emote.displayName("de")
        val height = if (TitleRenderer.hasTitle(player)) 0.95 else 0.62
        val display = textDisplay { meta ->
            meta.text = Component.text(glyph, NamedTextColor.WHITE)
            meta.translation = Vec(0.0, height, 0.0)
            meta.scale = Vec(1.6, 1.6, 1.6)
            meta.backgroundColor = 0xA0FFFFFF.toInt()
        }
        OwnedEntities.bind(display, player)
        spawnPassenger(display, player)
        bubbles[player.uuid] = Bubble(display, tick + DURATION_TICKS)
    }

    fun tick(player: Player, @Suppress("UNUSED_PARAMETER") motion: Motion, tick: Long) {
        val bubble = bubbles[player.uuid] ?: return
        if (tick >= bubble.until) {
            remove(player)
            return
        }
        ensurePassenger(bubble.display, player)
    }

    fun remove(player: Player) {
        val bubble = bubbles.remove(player.uuid) ?: return
        detach(bubble.display)
        OwnedEntities.despawn(bubble.display)
    }

    fun clear() {
        bubbles.values.forEach { OwnedEntities.despawn(it.display) }
        bubbles.clear()
    }
}
