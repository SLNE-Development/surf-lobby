package dev.slne.surf.lobby.minestom.lobby.hotbar

import dev.slne.surf.api.minestom.permission.hasPermission
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack
import net.minestom.server.tag.Tag

/**
 * One item of the lobby hotbar, always in [slot]. Its stack may depend on the player and their
 * state (e.g. the current visibility); [refresh] puts the current one into the hotbar.
 */
abstract class HotbarItem(val slot: Int, val id: String) {
    /** The permission needed to get the item; `null` if every player gets it. */
    open val permission: String? = null

    /** The stack [player] gets now; tagged by [itemFor]. */
    protected abstract fun buildFor(player: Player): ItemStack

    /** Called when [player] uses the item. */
    abstract fun onInteract(player: Player)

    fun isAvailableTo(player: Player): Boolean = permission?.let { player.hasPermission(it) } ?: true

    /** The stack [player] gets now, tagged so a click on it can be traced back to this item. */
    fun itemFor(player: Player): ItemStack = buildFor(player).withTag(TAG, id)

    /** Puts the current stack into the hotbar of [player], if they may have the item. */
    fun refresh(player: Player) {
        if (!isAvailableTo(player)) return

        player.inventory.setItemStack(slot, itemFor(player))
    }

    companion object {
        val TAG: Tag<String> = Tag.String("surf_lobby:hotbar_item")
    }
}
