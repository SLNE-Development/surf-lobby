package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.coroutine.minestomScope
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.api.minestom.inventory.framework.viewFrame
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.command.INTERACTIVE_RPC_TIMEOUT
import dev.slne.surf.lobby.core.client.command.runServiceAction
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CatalogChange
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticChangeListener
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticSounds
import dev.slne.surf.lobby.core.client.cosmetic.purchase.CosmeticPurchaseService
import dev.slne.surf.lobby.core.client.i18n.languageOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import net.minestom.server.component.DataComponents
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.TooltipDisplay
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.context.CloseContext
import me.devnatan.inventoryframework.context.IFContext
import me.devnatan.inventoryframework.context.OpenContext
import me.devnatan.inventoryframework.context.RenderContext
import me.devnatan.inventoryframework.context.SlotClickContext
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

private val log = logger()

// ---------------------------------------------------------------------- items

private fun Component.noItalic(): Component = decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

/** Hides what vanilla adds to a tooltip (dye colour, attributes, enchantments). */
private val HIDDEN_TOOLTIP_PARTS = setOf(
    DataComponents.DYED_COLOR,
    DataComponents.ATTRIBUTE_MODIFIERS,
    DataComponents.ENCHANTMENTS,
    DataComponents.UNBREAKABLE,
)

/** [this] with [name] and [lore] (not italic) and without vanilla tooltip lines. */
internal fun ItemStack.named(name: Component, lore: List<Component> = emptyList()): ItemStack =
    with(DataComponents.CUSTOM_NAME, name.noItalic())
        .with(DataComponents.LORE, lore.map { it.noItalic() })
        .with(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay(false, HIDDEN_TOOLTIP_PARTS))

internal fun menuItem(material: Material, name: Component, lore: List<Component> = emptyList()): ItemStack =
    ItemStack.of(material).named(name, lore)

/** An item named with the text of [key] in [language]. */
internal fun menuItem(language: String, material: Material, key: String, color: TextColor = CosmeticMenuTexts.WHITE, lore: List<Component> = emptyList()) =
    menuItem(material, CosmeticMenuTexts.text(language, key, color), lore)

/** The grey glass frame; no tooltip. */
internal val FILLER: ItemStack = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE)
    .with(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay(true, emptySet()))

internal fun backItem(language: String) = menuItem(language, Material.ARROW, CosmeticMenuTexts.BACK)
internal fun closeItem(language: String) = menuItem(language, Material.BARRIER, CosmeticMenuTexts.CLOSE, CosmeticMenuTexts.RED)
internal fun nextItem(language: String) = menuItem(language, Material.SPECTRAL_ARROW, CosmeticMenuTexts.NEXT_PAGE)
internal fun previousItem(language: String) = menuItem(language, Material.SPECTRAL_ARROW, CosmeticMenuTexts.PREVIOUS_PAGE)

/** The vanilla item shown for cosmetics of [slot] without a model (and under the model otherwise). */
internal fun fallbackMaterial(slot: CosmeticSlot): Material = when (slot) {
    CosmeticSlot.HEAD -> Material.LEATHER_HELMET
    CosmeticSlot.CHEST -> Material.LEATHER_CHESTPLATE
    CosmeticSlot.LEGS -> Material.LEATHER_LEGGINGS
    CosmeticSlot.FEET -> Material.LEATHER_BOOTS
    CosmeticSlot.BACK -> Material.ELYTRA
    CosmeticSlot.TITLE -> Material.NAME_TAG
    CosmeticSlot.TROPHY -> Material.TOTEM_OF_UNDYING
    CosmeticSlot.BALLOON -> Material.LEAD
    CosmeticSlot.PET -> Material.BONE
    CosmeticSlot.PARTICLE -> Material.BLAZE_POWDER
    CosmeticSlot.GROUND -> Material.GLOWSTONE_DUST
    CosmeticSlot.TRAIL -> Material.SUGAR
    CosmeticSlot.JUMP -> Material.FEATHER
    CosmeticSlot.ARRIVAL -> Material.ENDER_PEARL
    CosmeticSlot.GADGET -> Material.FIREWORK_ROCKET
    CosmeticSlot.EMOTE -> Material.PAPER
}

/**
 * The icon of a cosmetic: the fallback item of its slot showing [model] as `item_model`, dyed with
 * [color], with an enchantment glint when [glint] (worn / selected).
 */
internal fun cosmeticIcon(slot: CosmeticSlot, model: String?, color: CosmeticColor? = null, glint: Boolean = false): ItemStack {
    var stack = ItemStack.of(fallbackMaterial(slot))
    if (model != null) stack = stack.with(DataComponents.ITEM_MODEL, model)
    if (color != null) stack = stack.with(DataComponents.DYED_COLOR, TextColor.color(color.rgb))
    if (glint) stack = stack.with(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
    return stack
}

/** The balance button (bottom bars): Funken with the exchange rate; click sends the shop link. */
internal fun balanceItem(player: Player): ItemStack {
    val balance = CosmeticPurchaseService.cachedBalance(player.uuid)
    if (balance == null) BalanceLoader.load(player)
    val language = languageOf(player.uuid)
    return menuItem(Material.GOLD_NUGGET, CosmeticMenuTexts.balanceName(language, balance), CosmeticMenuTexts.balanceLore(language))
}

// ---------------------------------------------------------------------- feedback

private val clickSound = Key.key("ui.button.click")

internal fun Player.playClick() = playSound(true) { type(clickSound) }

internal fun Player.playFailure() = CosmeticSounds.playFailure(this)

internal fun Player.sendShopLink() {
    playClick()
    sendMessage(CosmeticMenuTexts.shopLinkMessage(languageOf(uuid)))
}

// ---------------------------------------------------------------------- threading

/**
 * Runs [block] (which calls the microservice) for [this] player in a coroutine on the main
 * thread; an unreachable microservice is reported to the player. Purchases pass `timeout = null`.
 * [andThen] runs afterwards on the main thread in any case (e.g. re-open the menu).
 */
internal fun Player.launchAction(
    timeout: Duration? = INTERACTIVE_RPC_TIMEOUT,
    andThen: (() -> Unit)? = null,
    block: suspend CoroutineScope.() -> Unit,
): Job = minestomScope.launch {
    try {
        runServiceAction(this@launchAction, timeout, block)
    } finally {
        if (andThen != null && isOnline) {
            try {
                andThen()
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("A wardrobe menu follow-up failed")
            }
        }
    }
}

/** Runs [block] on the main thread (dialog callbacks may arrive elsewhere). */
internal fun onMain(block: () -> Unit): Job = minestomScope.launch {
    try {
        block()
    } catch (e: Exception) {
        log.atWarning().withCause(e).log("A wardrobe menu action failed")
    }
}

/**
 * Loads the Funken balance in the background (at most once a minute per player, so a balance that
 * stays unknown cannot cause a refresh loop) and refreshes the open menu when it arrives.
 */
private object BalanceLoader {
    private const val RETRY_MILLIS = 60_000L
    private val lastAttempt = ConcurrentHashMap<UUID, Long>()

    fun load(player: Player) {
        if (CosmeticPurchaseService.currency() == null) return
        val now = System.currentTimeMillis()
        val previous = lastAttempt[player.uuid]
        if (previous != null && now - previous < RETRY_MILLIS) return
        lastAttempt[player.uuid] = now
        minestomScope.launch {
            try {
                if (CosmeticPurchaseService.balance(player.uuid) != null) OpenMenus.refresh(player.uuid)
            } catch (e: Exception) {
                log.atFine().withCause(e).log("Failed to load the Funken balance of %s", player.uuid)
            }
        }
    }
}

// ---------------------------------------------------------------------- views

/**
 * Base of every wardrobe menu: a [View] of [rows] rows whose content depends on initial data of
 * type [D]. Every change re-opens the view with new data ([show]; the inventory framework does not
 * refresh reliably otherwise), and [OpenMenus] remembers what is open for the live refresh.
 *
 * surf-api's `surfView` / `paginatedSurfView` produce one class for all their views, so every menu
 * is its own subclass instead.
 */
abstract class CosmeticMenuView<D : Any>(private val rows: Int) : View() {

    /** The data used when the view is opened without any. */
    protected abstract fun defaultData(player: Player): D

    protected abstract fun title(player: Player, data: D): Component

    /**
     * The frame: one string of 9 characters per row; `F` is a glass pane, everything else is left
     * to [render].
     */
    protected abstract fun layout(data: D): List<String>

    protected abstract fun render(render: RenderContext, player: Player, data: D)

    override fun onInit(config: ViewConfigBuilder) {
        config.size(rows).cancelInteractions().title(Component.empty())
    }

    @Suppress("UNCHECKED_CAST")
    private fun dataOf(context: IFContext, player: Player): D = (context.initialData as? D) ?: defaultData(player)

    override fun onOpen(open: OpenContext) {
        open.modifyConfig().title(title(open.player, dataOf(open, open.player)))
    }

    override fun onFirstRender(render: RenderContext) {
        val player = render.player
        val data = dataOf(render, player)
        layout(data).forEachIndexed { row, line ->
            line.forEachIndexed { column, char -> if (char == 'F') render.slot(row * 9 + column, FILLER) }
        }
        render(render, player, data)
        OpenMenus.opened(player.uuid, this, data, render.id)
    }

    override fun onClose(close: CloseContext) {
        OpenMenus.closed(close.player.uuid, close.parent?.id)
    }

    /**
     * Opens this view for [player] with [data] (on the main thread), also when they already have a
     * menu open (paging, "Zurück" after a dialog, the live refresh).
     */
    fun show(player: Player, data: D) = openView(player, data)

    internal fun showUnchecked(player: Player, data: Any) = openView(player, data)

    /**
     * The frame's `open` does nothing for a player who already has a view open, so an open menu is
     * replaced by navigating from its context (as the buttons do with `openForPlayer`).
     */
    private fun openView(player: Player, data: Any) {
        val active = viewFrame.getViewer(player)?.let { viewer -> runCatching { viewer.activeContext }.getOrNull() }
        if (active != null) active.openForPlayer(javaClass, data) else open(player, data)
    }

    /** Places [item] at [slot]; [onClick] runs with a click sound. */
    protected fun RenderContext.button(slot: Int, item: ItemStack, onClick: (SlotClickContext) -> Unit) {
        this.slot(slot, item).onClick { context ->
            context.player.playClick()
            onClick(context)
        }
    }
}

/** What is open for whom, so changes can re-open it ([refresh]). */
internal object OpenMenus {
    private class Entry(val view: CosmeticMenuView<*>, val data: Any, val contextId: UUID)

    private val menus = ConcurrentHashMap<UUID, Entry>()
    private val pending = ConcurrentHashMap.newKeySet<UUID>()

    fun opened(playerUuid: UUID, view: CosmeticMenuView<*>, data: Any, contextId: UUID) {
        menus[playerUuid] = Entry(view, data, contextId)
    }

    fun closed(playerUuid: UUID, contextId: UUID?) {
        menus.computeIfPresent(playerUuid) { _, entry -> if (contextId == null || entry.contextId == contextId) null else entry }
    }

    fun forget(playerUuid: UUID) {
        menus.remove(playerUuid)
        pending.remove(playerUuid)
    }

    fun clear() {
        menus.clear()
        pending.clear()
    }

    /**
     * Re-opens the menu [playerUuid] has open with the same data, once per tick at most. Does
     * nothing if they closed it meanwhile.
     */
    fun refresh(playerUuid: UUID) {
        if (!menus.containsKey(playerUuid) || !pending.add(playerUuid)) return
        minestomScope.launch {
            pending.remove(playerUuid)
            val entry = menus[playerUuid] ?: return@launch
            val player = ConnectionManager.getOnlinePlayerByUuid(playerUuid)
            if (player == null || player.openInventory == null) {
                menus.remove(playerUuid, entry)
                return@launch
            }
            try {
                entry.view.showUnchecked(player, entry.data)
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to refresh the wardrobe of %s", playerUuid)
            }
        }
    }

    fun refreshAll() {
        menus.keys.forEach(::refresh)
    }
}

/** Live refresh: re-opens a player's wardrobe menu when their cosmetics or the catalog change. */
internal object MenuRefreshListener : CosmeticChangeListener {
    override fun onEquipChanged(playerUuid: UUID, slot: CosmeticSlot, previousCosmeticId: String?, cosmeticId: String?) =
        OpenMenus.refresh(playerUuid)

    override fun onStyleChanged(playerUuid: UUID, cosmeticId: String) = OpenMenus.refresh(playerUuid)

    override fun onUnlocksChanged(playerUuid: UUID) = OpenMenus.refresh(playerUuid)

    override fun onOutfitsChanged(playerUuid: UUID) = OpenMenus.refresh(playerUuid)

    override fun onPlayerLoaded(playerUuid: UUID) = OpenMenus.refresh(playerUuid)

    override fun onCatalogChanged(change: CatalogChange) = OpenMenus.refreshAll()
}
