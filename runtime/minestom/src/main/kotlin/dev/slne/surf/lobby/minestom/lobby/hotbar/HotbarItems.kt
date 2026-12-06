package dev.slne.surf.lobby.minestom.lobby.hotbar

import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.core.api.profile.SurfProfileApi
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.client.feature.withCoreFeature
import dev.slne.surf.lobby.core.client.i18n.languageOf
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.core.client.lobby.hotbar.HotbarSlots
import dev.slne.surf.lobby.core.client.lobby.hotbar.LobbyItemContents
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendParkourUnavailable
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendProfileUnavailable
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendPushbackChanged
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendWardrobeUnavailable
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.pushback.PushbackStates
import dev.slne.surf.lobby.core.client.lobby.visibility.PlayerVisibilityStates
import dev.slne.surf.lobby.minestom.lobby.navigator.NavigatorView
import dev.slne.surf.lobby.minestom.lobby.visibility.VisibilityService
import net.kyori.adventure.text.format.TextColor
import net.minestom.server.component.DataComponents
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.TooltipDisplay
import net.minestom.server.network.player.ResolvableProfile
import net.minestom.server.sound.SoundEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Every item of the lobby hotbar. The layout is [HotbarSlots]; slot [HotbarSlots.GADGET] belongs
 * to the cosmetic feature. Each stack is built for its player, in their language.
 */
object HotbarItems {
    val all: List<HotbarItem> = listOf(
        VisibilityHotbarItem,
        ParkourHotbarItem,
        PushbackHotbarItem,
        NavigatorHotbarItem,
        WardrobeHotbarItem,
        ProfileHotbarItem,
    )

    private val byId = all.associateBy { it.id }

    /** The item in each slot. */
    val bySlot: Map<Int, HotbarItem> = all.associateBy { it.slot }.also {
        require(it.size == all.size) { "Two hotbar items share a slot" }
    }

    /** The hotbar item [stack] was created from, if any. */
    fun byItem(stack: ItemStack): HotbarItem? = stack.getTag(HotbarItem.TAG)?.let(byId::get)

    /** The language each player's hotbar was last rendered in. */
    private val renderedLanguages = ConcurrentHashMap<UUID, String>()

    /** Forgets the rendered language of [uuid] once they leave. */
    fun forget(uuid: UUID) {
        renderedLanguages.remove(uuid)
    }

    /**
     * Rebuilds the items of [player] if their language changed since the hotbar was last rendered,
     * so names and lore follow the language setting without a rejoin.
     */
    fun refreshIfLanguageChanged(player: Player) {
        if (renderedLanguages[player.uuid] == languageOf(player.uuid)) return

        refreshAll(player)
    }

    /** Puts the current stack of every item [player] may have into their hotbar. */
    private fun refreshAll(player: Player) {
        renderedLanguages[player.uuid] = languageOf(player.uuid)

        for (item in all) {
            item.refresh(player)
        }
    }

    /** Clears the hotbar of [player] and puts every item they may have into it. */
    fun fill(player: Player) {
        val inventory = player.inventory
        for (slot in 0..8) {
            inventory.setItemStack(slot, ItemStack.AIR)
        }

        refreshAll(player)

        player.setHeldItemSlot(HotbarSlots.HELD_ON_JOIN.toByte())
    }
}

/** Cycles through the [PlayerVisibilityState]s. */
object VisibilityHotbarItem : HotbarItem(HotbarSlots.VISIBILITY, "visibility") {
    override val permission = LobbyPermissions.PLAYER_VISIBILITY_ITEM

    private fun material(state: PlayerVisibilityState) = when (state) {
        PlayerVisibilityState.ALL -> Material.LIME_CANDLE
        PlayerVisibilityState.TEAM -> Material.YELLOW_CANDLE
        PlayerVisibilityState.FRIENDS -> Material.PINK_CANDLE
        PlayerVisibilityState.NONE -> Material.RED_CANDLE
    }

    override fun buildFor(player: Player): ItemStack {
        val state = PlayerVisibilityStates.get(player.uuid)
        return buildItem(material(state)) {
            displayName(LobbyItemContents.Visibility.name(player.uuid))
            lore(*LobbyItemContents.Visibility.lore(player.uuid, state))
        }
    }

    override fun onInteract(player: Player) {
        VisibilityService.cycle(player)
    }
}

/** Opens the parkour menu of the parkour feature. */
object ParkourHotbarItem : HotbarItem(HotbarSlots.PARKOUR, "parkour") {
    override fun buildFor(player: Player) = buildItem(Material.LEATHER_BOOTS) {
        builder.set(DataComponents.DYED_COLOR, TextColor.color(3, 252, 198))
        builder.set(
            DataComponents.TOOLTIP_DISPLAY,
            TooltipDisplay(false, setOf(DataComponents.DYED_COLOR, DataComponents.ATTRIBUTE_MODIFIERS))
        )

        displayName(LobbyItemContents.Parkour.name(player.uuid))
        lore(*LobbyItemContents.Parkour.lore(player.uuid))
    }

    override fun onInteract(player: Player) {
        val parkour = LobbyHooks.parkour
        if (parkour == null) {
            player.sendParkourUnavailable()
            return
        }

        parkour.openParkourMenu(player.uuid)
    }
}

/** Turns the player's pushback on and off. */
object PushbackHotbarItem : HotbarItem(HotbarSlots.PUSHBACK, "pushback") {
    override val permission = LobbyPermissions.PUSHBACK_ITEM

    override fun buildFor(player: Player) = buildItem(Material.ENDER_EYE) {
        displayName(LobbyItemContents.Pushback.name(player.uuid))
        lore(*LobbyItemContents.Pushback.lore(player.uuid, PushbackStates.isEnabled(player.uuid)))
    }

    override fun onInteract(player: Player) {
        val enabled = PushbackStates.toggle(player.uuid)
        refresh(player)
        player.sendPushbackChanged(enabled)
    }
}

/** Opens the navigator. */
object NavigatorHotbarItem : HotbarItem(HotbarSlots.NAVIGATOR, "navigator") {
    override fun buildFor(player: Player) = buildItem(Material.COMPASS) {
        displayName(LobbyItemContents.Navigator.name(player.uuid))
        lore(*LobbyItemContents.Navigator.lore(player.uuid))
    }

    override fun onInteract(player: Player) {
        NavigatorView.open(player)
    }
}

/** Opens the wardrobe of the cosmetic feature. */
object WardrobeHotbarItem : HotbarItem(HotbarSlots.WARDROBE, "wardrobe") {
    override fun buildFor(player: Player) = buildItem(Material.ARMOR_STAND) {
        displayName(LobbyItemContents.Wardrobe.name(player.uuid))
        lore(*LobbyItemContents.Wardrobe.lore(player.uuid))
    }

    override fun onInteract(player: Player) {
        openWardrobe(player)
    }
}

/** Opens surf-core's profile menu (if its `profile` feature runs here); shows the player's own head. */
object ProfileHotbarItem : HotbarItem(HotbarSlots.PROFILE, "profile") {
    override fun buildFor(player: Player) = buildItem(Material.PLAYER_HEAD) {
        player.skin?.let { builder.set(DataComponents.PROFILE, ResolvableProfile(it)) }
        displayName(LobbyItemContents.Profile.name(player.uuid))
        lore(*LobbyItemContents.Profile.lore(player.uuid))
    }

    override fun onInteract(player: Player) {
        withCoreFeature(CoreFeature.PROFILE, fallback = { player.sendProfileUnavailable() }) {
            SurfProfileApi.openOwnProfileMenu(player.uuid)
        }
    }
}

/** Opens the wardrobe through the cosmetic feature, or tells the player it is not there. */
fun openWardrobe(player: Player) {
    val wardrobe = LobbyHooks.wardrobe
    if (wardrobe == null) {
        player.sendWardrobeUnavailable()
        return
    }

    wardrobe.openWardrobe(player.uuid)
}

/** The click every hotbar interaction that changes a state plays. */
fun Player.playClickSound() = playSound(true) {
    type(SoundEvent.UI_BUTTON_CLICK)
}
