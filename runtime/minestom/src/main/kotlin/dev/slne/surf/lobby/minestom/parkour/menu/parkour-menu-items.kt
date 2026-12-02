package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTextures
import dev.slne.surf.lobby.core.client.parkour.service.ParkourTextureService
import me.devnatan.inventoryframework.context.SlotClickContext
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.minestom.server.component.DataComponents
import net.minestom.server.entity.PlayerSkin
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.TooltipDisplay
import net.minestom.server.network.player.ResolvableProfile
import java.util.*

private val buttonClick = Key.key("ui.button.click")
private val chickenEgg = Key.key("entity.chicken.egg")

private val plainHead: ItemStack = buildItem(Material.PLAYER_HEAD) {}

/**
 * The head of the player identified by [playerUuid] with their skin: the live skin while they are
 * online, the stored one otherwise, a plain head if none is known.
 */
fun playerHead(playerUuid: UUID): ItemStack =
    ParkourTextureService.texture(playerUuid)?.let(::playerHeadOf) ?: plainHead

/**
 * A player head wearing the skin [textures] encodes.
 */
fun playerHeadOf(textures: String): ItemStack = buildItem(Material.PLAYER_HEAD) {
    builder.set(DataComponents.PROFILE, ResolvableProfile(PlayerSkin(textures, null)))
    builder.set(
        DataComponents.TOOLTIP_DISPLAY,
        TooltipDisplay(false, setOf(DataComponents.PROFILE))
    )
}

/**
 * This item with [name] and [lore], neither of them italic.
 */
fun ItemStack.named(name: Component, lore: List<Component> = emptyList()): ItemStack =
    with(DataComponents.CUSTOM_NAME, name.withoutItalics())
        .with(DataComponents.LORE, lore.map { it.withoutItalics() })

private fun Component.withoutItalics() =
    decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

fun SlotClickContext.playGeneralClickSound() {
    player.playSound(true) { type(buttonClick) }
}

fun SlotClickContext.playNewPageSound() {
    player.playSound(true) { type(chickenEgg) }
}

val outlineItem: ItemStack = buildItem(Material.GRAY_STAINED_GLASS_PANE) {
    displayName {
        spacer("")
    }
}

fun previousItem(viewer: UUID): ItemStack = playerHeadOf(ParkourMenuTextures.ARROW_LEFT)
    .named(ParkourMenuContent.previousPageName(viewer))

fun nextItem(viewer: UUID): ItemStack = playerHeadOf(ParkourMenuTextures.ARROW_RIGHT)
    .named(ParkourMenuContent.nextPageName(viewer))

fun backItem(viewer: UUID): ItemStack = playerHeadOf(ParkourMenuTextures.CROSS)
    .named(ParkourMenuContent.backName(viewer))
