package dev.slne.surf.lobby.minestom.lobby.hotbar

import dev.slne.surf.api.core.event.SurfEventHandler
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.core.api.i18n.event.PlayerLanguageChangeEvent
import net.minestom.server.entity.Player

/**
 * Rebuilds the hotbar of a player whose language changed, so names and lore follow the language
 * setting without a rejoin.
 */
object HotbarLanguageListener {
    /**
     * surf-core fires the event on the thread that noticed the change, so the items are rebuilt on
     * the player's next tick.
     */
    @SurfEventHandler
    fun onLanguageChange(event: PlayerLanguageChangeEvent) {
        val player = ConnectionManager.getOnlinePlayerByUuid(event.playerUuid) ?: return

        player.scheduleNextTick { HotbarItems.refreshAll(it as Player) }
    }
}
