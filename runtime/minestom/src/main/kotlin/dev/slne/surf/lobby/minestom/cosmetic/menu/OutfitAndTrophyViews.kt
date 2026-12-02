package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.api.minestom.dialog.base
import dev.slne.surf.api.minestom.dialog.dialog
import dev.slne.surf.api.minestom.dialog.type
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.Outfit
import dev.slne.surf.lobby.api.cosmetic.model.OwnedTrophy
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuInputs
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuPaging
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticOutfitService
import dev.slne.surf.lobby.core.client.cosmetic.service.OutfitApplication
import dev.slne.surf.lobby.core.client.cosmetic.service.OutfitApplyResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import me.devnatan.inventoryframework.context.RenderContext
import net.kyori.adventure.text.Component
import net.minestom.server.entity.Player
import net.minestom.server.item.Material
import java.util.*

private fun menuTitle(text: String): Component = CosmeticMenuTexts.text(text, CosmeticMenuTexts.DARK_GRAY)

// ======================================================================== outfits

/** Initial data of [OutfitsView]. */
data object OutfitsData

/**
 * The outfits (canvas "Outfits", 3 rows): the saved outfits, "+" to save what is worn, and the
 * places only premium players get (up to 9). Left click puts an outfit on, right click offers
 * overwrite, rename and delete.
 */
object OutfitsView : CosmeticMenuView<OutfitsData>(3) {
    /** Position `p` of an outfit sits at slot `9 + p` (the whole second row holds all 9 places). */
    private const val FIRST_SLOT = 9

    override fun defaultData(player: Player) = OutfitsData

    override fun title(player: Player, data: OutfitsData) = menuTitle(
        CosmeticMenuTexts.outfitsTitle(CosmeticOutfitService.outfits(player.uuid).size, CosmeticOutfitService.maxOutfits(player.uuid))
    )

    override fun layout(data: OutfitsData) = listOf(
        "FFFFFFFFF",
        "         ",
        " FFF FFFF",
    )

    override fun render(render: RenderContext, player: Player, data: OutfitsData) {
        val uuid = player.uuid
        val max = CosmeticOutfitService.maxOutfits(uuid)
        val state = CosmeticPlayerCache[uuid]
        val outfits = state?.outfits.orEmpty()
        val current = state?.let { OutfitApplication.itemsOf(it).toSet() }

        for (position in 0 until CosmeticRules.PREMIUM_OUTFIT_LIMIT) {
            val slot = FIRST_SLOT + position
            val outfit = outfits[position]
            when {
                position >= max -> render.button(
                    slot, menuItem(Material.GRAY_DYE, CosmeticMenuTexts.text("Premium-Platz", CosmeticMenuTexts.GRAY), CosmeticMenuTexts.lockedOutfitLore())
                ) { player.sendShopLink() }

                outfit == null -> render.button(
                    slot, menuItem(Material.LIME_DYE, CosmeticMenuTexts.text("+ ${CosmeticMenuTexts.NEW_OUTFIT}", CosmeticMenuTexts.GREEN), CosmeticMenuTexts.newOutfitLore())
                ) { OutfitDialogs.save(player, position, "Outfit ${position + 1}") }

                else -> {
                    var item = menuItem(Material.ARMOR_STAND, CosmeticMenuTexts.text(outfit.name, CosmeticMenuTexts.WHITE), CosmeticMenuTexts.outfitLore(lines(outfit)))
                    if (current != null && outfit.items.isNotEmpty() && outfit.items.toSet() == current) {
                        item = item.with(net.minestom.server.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
                    }
                    render.button(slot, item) { click ->
                        if (click.isRightClick) OutfitDialogs.manage(player, outfit) else apply(player, outfit)
                    }
                }
            }
        }

        render.button(18, BACK_ITEM) { it.openForPlayer(WardrobeView::class.java, WardrobeData) }
        render.button(22, CLOSE_ITEM) { it.closeForPlayer() }
    }

    private fun lines(outfit: Outfit): List<CosmeticMenuTexts.OutfitLine> = outfit.items.map { item ->
        val cosmetic = CosmeticCatalog[item.cosmeticId]
        CosmeticMenuTexts.OutfitLine(
            slot = item.slot,
            name = cosmetic?.name ?: item.cosmeticId,
            variantName = item.variantKey?.let { key -> cosmetic?.variant(key)?.name ?: key },
            color = item.color,
        )
    }

    private fun apply(player: Player, outfit: Outfit) {
        player.launchAction {
            when (val result = CosmeticOutfitService.apply(player.uuid, outfit.position)) {
                is OutfitApplyResult.Applied -> player.sendMessage(
                    CosmeticMenuTexts.outfitApplied(result.outfit.name, result.skipped.map { CosmeticCatalog[it.cosmeticId]?.name ?: it.cosmeticId })
                )

                is OutfitApplyResult.UnknownOutfit -> {
                    player.sendMessage(CosmeticMessages.error("Dieses Outfit gibt es nicht mehr."))
                    player.playFailure()
                }
            }
        }
    }
}

/** The dialogs of the outfits view: save (name), the right click menu, rename and delete. */
internal object OutfitDialogs {
    private const val NAME_KEY = "name"

    private fun back(player: Player) = OutfitsView.show(player, OutfitsData)

    private fun txt(text: String, color: net.kyori.adventure.text.format.TextColor = CosmeticMenuTexts.WHITE) = CosmeticMenuTexts.text(text, color)

    /** "Outfit speichern": saves what is worn at [position] under the typed name. */
    fun save(player: Player, position: Int, initialName: String, error: String? = null) {
        nameDialog(
            player, CosmeticMenuTexts.OUTFIT_SAVE_TITLE, CosmeticMenuTexts.OUTFIT_SAVE_BODY, initialName, error,
            onInvalid = { p, raw, message -> save(p, position, raw, message) },
        ) { p, name ->
            p.launchAction(andThen = { back(p) }) {
                val result = CosmeticOutfitService.saveCurrent(p.uuid, position, name)
                p.sendMessage(CosmeticMessages.outfitSaveResult(result))
                if (result !is OutfitSaveResult.Saved) p.playFailure()
            }
        }
    }

    /** The right click on an outfit: overwrite, rename, delete. */
    fun manage(player: Player, outfit: Outfit) {
        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(txt(outfit.name))
                body { plainMessage(txt("Was möchtest du mit diesem Outfit tun?", CosmeticMenuTexts.GRAY)) }
            }
            type {
                multiAction {
                    columns(1)
                    action {
                        label(txt(CosmeticMenuTexts.OVERWRITE))
                        tooltip(txt("Ersetzt es durch das, was du gerade trägst.", CosmeticMenuTexts.GRAY))
                        action { playerCallback { p -> onMain { overwrite(p, outfit) } } }
                    }
                    action {
                        label(txt(CosmeticMenuTexts.RENAME))
                        action { playerCallback { p -> onMain { rename(p, outfit, outfit.name) } } }
                    }
                    action {
                        label(txt(CosmeticMenuTexts.DELETE, CosmeticMenuTexts.RED))
                        action { playerCallback { p -> onMain { confirmDelete(p, outfit) } } }
                    }
                    exitAction {
                        label(txt(CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun overwrite(player: Player, outfit: Outfit) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticOutfitService.saveCurrent(player.uuid, outfit.position, outfit.name)
            player.sendMessage(CosmeticMessages.outfitSaveResult(result))
            if (result !is OutfitSaveResult.Saved) player.playFailure()
        }
    }

    /** Renames the outfit and keeps its items (the outfit service only saves what is worn). */
    private fun rename(player: Player, outfit: Outfit, initialName: String, error: String? = null) {
        nameDialog(
            player, CosmeticMenuTexts.renameOutfitTitle(outfit.name), null, initialName, error,
            onInvalid = { p, raw, message -> rename(p, outfit, raw, message) },
        ) { p, name ->
            p.launchAction(andThen = { back(p) }) {
                val uuid = p.uuid
                val result = cosmeticRpcService.saveOutfit(uuid, outfit.position, name, outfit.items, CosmeticOutfitService.maxOutfits(uuid))
                if (result is OutfitSaveResult.Saved) {
                    CosmeticPlayerCache.update(uuid) { it.withOutfit(result.outfit) }
                    CosmeticListeners.fire { it.onOutfitsChanged(uuid) }
                } else {
                    p.playFailure()
                }
                p.sendMessage(CosmeticMessages.outfitSaveResult(result))
            }
        }
    }

    private fun confirmDelete(player: Player, outfit: Outfit) {
        player.showDialog(dialog {
            base { title(txt(CosmeticMenuTexts.deleteOutfitQuestion(outfit.name))) }
            type {
                confirmation {
                    yes {
                        label(txt(CosmeticMenuTexts.DELETE, CosmeticMenuTexts.RED))
                        action {
                            playerCallback { p ->
                                p.launchAction(andThen = { back(p) }) {
                                    if (CosmeticOutfitService.delete(p.uuid, outfit.position)) {
                                        p.sendMessage(CosmeticMessages.outfitDeleted(outfit.name))
                                    } else {
                                        p.sendMessage(CosmeticMessages.error("Dieses Outfit gibt es nicht mehr."))
                                    }
                                }
                            }
                        }
                    }
                    no {
                        label(txt(CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    /**
     * Shows a dialog with one name field (up to 24 characters). A valid name goes to [onValid],
     * a rejected one to [onInvalid] (typed text and the reason) to show the dialog again.
     */
    private fun nameDialog(
        player: Player,
        dialogTitle: String,
        bodyText: String?,
        initialName: String,
        error: String?,
        onInvalid: (Player, String, String) -> Unit,
        onValid: (Player, String) -> Unit,
    ) {
        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(txt(dialogTitle))
                body {
                    bodyText?.let { plainMessage(txt(it, CosmeticMenuTexts.GRAY)) }
                    error?.let { plainMessage(txt(it, CosmeticMenuTexts.RED)) }
                }
                input {
                    text(NAME_KEY) {
                        label(txt(CosmeticMenuTexts.OUTFIT_NAME_LABEL))
                        initial(initialName)
                        maxLength(CosmeticRules.OUTFIT_NAME_MAX_LENGTH)
                    }
                }
            }
            type {
                confirmation {
                    yes {
                        label(txt(CosmeticMenuTexts.SAVE, CosmeticMenuTexts.GREEN))
                        action {
                            customPlayerClick { view, p ->
                                val raw = view.getText(NAME_KEY).orEmpty()
                                onMain {
                                    when (val checked = MenuInputs.outfitName(raw)) {
                                        is MenuInputs.NameInput.Valid -> onValid(p, checked.name.orEmpty())
                                        is MenuInputs.NameInput.Invalid -> onInvalid(p, raw, checked.message)
                                    }
                                }
                            }
                        }
                    }
                    no {
                        label(txt(CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }
}

// ======================================================================== trophies

/** Initial data of [TrophiesView]: whose trophies (loaded before opening) and the page. */
data class TrophiesData(
    val targetUuid: UUID,
    val targetName: String,
    val own: Boolean,
    val trophies: List<OwnedTrophy>,
    val page: Int = 0,
)

/**
 * The trophies of a player (canvas "Trophäen", 4 rows), view only: newest first, the one shown
 * in the offhand highlighted; "<Name> hat noch keine Trophäen" when there are none.
 */
object TrophiesView : CosmeticMenuView<TrophiesData>(4) {
    private const val PAGE_SIZE = 14
    private val trophySlots: List<Int> = (1..2).flatMap { row -> (1..7).map { column -> row * 9 + column } }

    override fun defaultData(player: Player) = TrophiesData(player.uuid, player.username, true, emptyList())

    override fun title(player: Player, data: TrophiesData) =
        menuTitle(CosmeticMenuTexts.trophiesTitle(data.targetName, data.own, data.trophies.size))

    override fun layout(data: TrophiesData) = listOf(
        "FFFFFFFFF",
        "F       F",
        "F       F",
        " FFF FF  ",
    )

    override fun render(render: RenderContext, player: Player, data: TrophiesData) {
        val trophies = data.trophies.sortedByDescending { it.unlockedAt }
        val page = MenuPaging.clamp(data.page, trophies.size, PAGE_SIZE)

        if (trophies.isEmpty()) {
            render.slot(
                22, menuItem(Material.GLASS, CosmeticMenuTexts.text(CosmeticMenuTexts.noTrophies(data.targetName, data.own), CosmeticMenuTexts.GRAY))
            )
        }

        MenuPaging.page(trophies, page, PAGE_SIZE).forEachIndexed { index, trophy ->
            val cosmetic = CosmeticCatalog[trophy.cosmeticId]
            val icon = cosmeticIcon(CosmeticSlot.TROPHY, cosmetic?.model, glint = trophy.equipped)
            val name = cosmetic?.name ?: trophy.cosmeticId
            val lore = CosmeticMenuTexts.trophyLore(
                cosmetic?.rarity ?: dev.slne.surf.lobby.api.cosmetic.model.CosmeticRarity.COMMON,
                cosmetic?.description.orEmpty(),
                trophy.unlockedAt,
                selectedBy = if (!trophy.equipped) null else if (data.own) "dir" else data.targetName,
            )
            render.slot(trophySlots[index], icon.named(CosmeticMenuTexts.entryName(name, cosmetic?.rarity ?: dev.slne.surf.lobby.api.cosmetic.model.CosmeticRarity.COMMON), lore))
        }

        render.button(27, BACK_ITEM) { MinestomCosmeticMenuProvider.openWardrobe(player) }
        render.button(31, CLOSE_ITEM) { it.closeForPlayer() }
        if (MenuPaging.hasPrevious(page)) render.button(34, PREVIOUS_ITEM) { show(player, data.copy(page = page - 1)) }
        else render.slot(34, FILLER)
        if (MenuPaging.hasNext(page, trophies.size, PAGE_SIZE)) render.button(35, NEXT_ITEM) { show(player, data.copy(page = page + 1)) }
        else render.slot(35, FILLER)
    }
}
