package dev.slne.surf.lobby.minestom.lobby.hotbar

import dev.slne.surf.api.minestom.event.EventRegistrar
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.core.api.settings.SurfSettingsApi
import dev.slne.surf.core.api.settings.setting.SettingKeys
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.client.feature.withCoreFeature
import dev.slne.surf.lobby.minestom.lobby.movement.ElytraBoostHandler
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.entity.PlayerHand
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.inventory.InventoryPreClickEvent
import net.minestom.server.event.item.ItemDropEvent
import net.minestom.server.event.player.PlayerBlockInteractEvent
import net.minestom.server.event.player.PlayerChangeHeldSlotEvent
import net.minestom.server.event.player.PlayerSwapItemEvent
import net.minestom.server.event.player.PlayerUseItemEvent
import net.minestom.server.inventory.PlayerInventory
import net.minestom.server.item.ItemStack

/**
 * Uses the hotbar items and keeps players (outside creative) from moving or dropping them. The
 * offhand key starts the elytra boost instead of swapping items.
 */
object HotbarListener : EventRegistrar {
    override fun register(node: EventNode<Event>) {
        node.addListener<PlayerUseItemEvent> { event ->
            if (event.hand != PlayerHand.MAIN) return@addListener

            if (interact(event.player, event.itemStack)) {
                event.isCancelled = true
            }
        }

        // Right-clicking while looking at a block fires this instead of the item use.
        node.addListener<PlayerBlockInteractEvent> { event ->
            if (event.hand != PlayerHand.MAIN) return@addListener

            if (interact(event.player, event.player.getItemInHand(PlayerHand.MAIN))) {
                event.isCancelled = true
            }
        }

        node.addListener<InventoryPreClickEvent> { event ->
            if (event.player.gameMode == GameMode.CREATIVE) return@addListener

            if (event.inventory is PlayerInventory) {
                event.isCancelled = true
            }
        }

        node.addListener<ItemDropEvent> { event ->
            if (event.player.gameMode == GameMode.CREATIVE) return@addListener

            event.isCancelled = true
        }

        node.addListener<PlayerSwapItemEvent> { event ->
            if (event.player.gameMode == GameMode.CREATIVE) return@addListener

            ElytraBoostHandler.checkAndBoost(event.player)
            event.isCancelled = true
        }

        node.addListener<PlayerChangeHeldSlotEvent> { event ->
            val player = event.player
            val scrollSound = withCoreFeature(CoreFeature.SETTINGS, fallback = { SettingKeys.LOBBY_SCROLL_SOUND.defaultValue }) {
                SurfSettingsApi.getSettingValue(player.uuid, SettingKeys.LOBBY_SCROLL_SOUND)
            }
            if (!scrollSound) return@addListener

            val item = HotbarItems.bySlot[event.newSlot.toInt()] ?: return@addListener
            if (!item.isAvailableTo(player)) return@addListener

            player.playClickSound()
        }
    }

    private fun interact(player: Player, stack: ItemStack): Boolean {
        val item = HotbarItems.byItem(stack) ?: return false
        item.onInteract(player)
        return true
    }
}
