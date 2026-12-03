package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.catalog.description
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.api.minestom.dialog.base
import dev.slne.surf.api.minestom.dialog.dialog
import dev.slne.surf.api.minestom.dialog.type
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticRarity
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.Outfit
import dev.slne.surf.lobby.api.cosmetic.model.OwnedTrophy
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuInputs
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuPaging
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticOutfitService
import dev.slne.surf.lobby.core.client.cosmetic.service.OutfitApplication
import dev.slne.surf.lobby.core.client.cosmetic.service.OutfitApplyResult
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import me.devnatan.inventoryframework.context.RenderContext
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextColor
import net.minestom.server.component.DataComponents
import net.minestom.server.entity.Player
import net.minestom.server.item.Material
import java.util.*

private fun menuTitle(text: String): Component = CosmeticMenuTexts.literal(text, CosmeticMenuTexts.DARK_GRAY)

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
        CosmeticMenuTexts.outfitsTitle(
            player.menuLanguage, CosmeticOutfitService.outfits(player.uuid).size, CosmeticOutfitService.maxOutfits(player.uuid),
        )
    )

    override fun layout(data: OutfitsData) = listOf(
        "FFFFFFFFF",
        "         ",
        " FFF FFFF",
    )

    override fun render(render: RenderContext, player: Player, data: OutfitsData) {
        val uuid = player.uuid
        val language = player.menuLanguage
        val max = CosmeticOutfitService.maxOutfits(uuid)
        val state = CosmeticPlayerCache[uuid]
        val outfits = state?.outfits.orEmpty()
        val current = state?.let { OutfitApplication.itemsOf(it).toSet() }

        for (position in 0 until CosmeticRules.PREMIUM_OUTFIT_LIMIT) {
            val slot = FIRST_SLOT + position
            val outfit = outfits[position]
            when {
                position >= max -> render.button(
                    slot,
                    menuItem(language, Material.GRAY_DYE, CosmeticMenuTexts.PREMIUM_SLOT, CosmeticMenuTexts.GRAY, CosmeticMenuTexts.lockedOutfitLore(language)),
                ) { player.sendShopLink() }

                outfit == null -> render.button(
                    slot,
                    menuItem(language, Material.LIME_DYE, CosmeticMenuTexts.NEW_OUTFIT, CosmeticMenuTexts.GREEN, CosmeticMenuTexts.newOutfitLore(language)),
                ) { OutfitDialogs.save(player, position, CosmeticMenuTexts.defaultOutfitName(language, position)) }

                else -> {
                    var item = menuItem(
                        Material.ARMOR_STAND,
                        CosmeticMenuTexts.literal(outfit.name, CosmeticMenuTexts.WHITE),
                        CosmeticMenuTexts.outfitLore(language, lines(language, outfit)),
                    )
                    if (current != null && outfit.items.isNotEmpty() && outfit.items.toSet() == current) {
                        item = item.with(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
                    }
                    render.button(slot, item) { click ->
                        if (click.isRightClick) OutfitDialogs.manage(player, outfit) else apply(player, outfit)
                    }
                }
            }
        }

        render.button(18, backItem(language)) { it.openForPlayer(WardrobeView::class.java, WardrobeData) }
        render.button(22, closeItem(language)) { it.closeForPlayer() }
    }

    private fun lines(language: String, outfit: Outfit): List<CosmeticMenuTexts.OutfitLine> = outfit.items.map { item ->
        val cosmetic = CosmeticCatalog[item.cosmeticId]
        CosmeticMenuTexts.OutfitLine(
            slot = item.slot,
            name = cosmetic?.displayName(language) ?: item.cosmeticId,
            variantName = item.variantKey?.let { key -> cosmetic?.variant(key)?.displayName(language) ?: key },
            color = item.color,
        )
    }

    private fun apply(player: Player, outfit: Outfit) {
        player.launchAction {
            when (val result = CosmeticOutfitService.apply(player.uuid, outfit.position)) {
                is OutfitApplyResult.Applied -> player.sendMessage(
                    CosmeticMenuTexts.outfitApplied(
                        player.menuLanguage, result.outfit.name, result.skipped.map { CosmeticCatalog[it.cosmeticId]?.displayName(player.menuLanguage) ?: it.cosmeticId },
                    )
                )

                is OutfitApplyResult.UnknownOutfit -> {
                    player.sendMessage(player.translate(CosmeticMessages.OUTFIT_GONE))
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

    /** The text of [key] in the language of [player]. */
    private fun txt(player: Player, key: String, color: TextColor = CosmeticMenuTexts.WHITE) =
        CosmeticMenuTexts.text(player.menuLanguage, key, color)

    /** "Outfit speichern": saves what is worn at [position] under the typed name; [errorKey] says why the last name was rejected. */
    fun save(player: Player, position: Int, initialName: String, errorKey: String? = null) {
        nameDialog(
            player, CosmeticMenuTexts.plain(player.menuLanguage, CosmeticMenuTexts.OUTFIT_SAVE_TITLE), CosmeticMenuTexts.OUTFIT_SAVE_BODY,
            initialName, errorKey,
            onInvalid = { p, raw, message -> save(p, position, raw, message) },
        ) { p, name ->
            p.launchAction(andThen = { back(p) }) {
                val result = CosmeticOutfitService.saveCurrent(p.uuid, position, name)
                p.sendMessage(CosmeticMessages.outfitSaveResult(p, result))
                if (result !is OutfitSaveResult.Saved) p.playFailure()
            }
        }
    }

    /** The right click on an outfit: overwrite, rename, delete. */
    fun manage(player: Player, outfit: Outfit) {
        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(CosmeticMenuTexts.literal(outfit.name, CosmeticMenuTexts.WHITE))
                body { plainMessage(txt(player, CosmeticMenuTexts.OUTFIT_MANAGE_BODY, CosmeticMenuTexts.GRAY)) }
            }
            type {
                multiAction {
                    columns(1)
                    action {
                        label(txt(player, CosmeticMenuTexts.OVERWRITE))
                        tooltip(txt(player, CosmeticMenuTexts.OVERWRITE_TOOLTIP, CosmeticMenuTexts.GRAY))
                        action { playerCallback { p -> onMain { overwrite(p, outfit) } } }
                    }
                    action {
                        label(txt(player, CosmeticMenuTexts.RENAME))
                        action { playerCallback { p -> onMain { rename(p, outfit, outfit.name) } } }
                    }
                    action {
                        label(txt(player, CosmeticMenuTexts.DELETE, CosmeticMenuTexts.RED))
                        action { playerCallback { p -> onMain { confirmDelete(p, outfit) } } }
                    }
                    exitAction {
                        label(txt(player, CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    private fun overwrite(player: Player, outfit: Outfit) {
        player.launchAction(andThen = { back(player) }) {
            val result = CosmeticOutfitService.saveCurrent(player.uuid, outfit.position, outfit.name)
            player.sendMessage(CosmeticMessages.outfitSaveResult(player, result))
            if (result !is OutfitSaveResult.Saved) player.playFailure()
        }
    }

    /** Renames the outfit and keeps its items. */
    private fun rename(player: Player, outfit: Outfit, initialName: String, errorKey: String? = null) {
        nameDialog(
            player, CosmeticMenuTexts.renameOutfitTitle(player.menuLanguage, outfit.name), null, initialName, errorKey,
            onInvalid = { p, raw, message -> rename(p, outfit, raw, message) },
        ) { p, name ->
            p.launchAction(andThen = { back(p) }) {
                val result = CosmeticOutfitService.rename(p.uuid, outfit, name)
                if (result !is OutfitSaveResult.Saved) p.playFailure()
                p.sendMessage(CosmeticMessages.outfitSaveResult(p, result))
            }
        }
    }

    private fun confirmDelete(player: Player, outfit: Outfit) {
        player.showDialog(dialog {
            base {
                title(CosmeticMenuTexts.literal(CosmeticMenuTexts.deleteOutfitQuestion(player.menuLanguage, outfit.name), CosmeticMenuTexts.WHITE))
            }
            type {
                confirmation {
                    yes {
                        label(txt(player, CosmeticMenuTexts.DELETE, CosmeticMenuTexts.RED))
                        action {
                            playerCallback { p ->
                                p.launchAction(andThen = { back(p) }) {
                                    if (CosmeticOutfitService.delete(p.uuid, outfit.position)) {
                                        p.sendMessage(CosmeticMessages.outfitDeleted(p, outfit.name))
                                    } else {
                                        p.sendMessage(p.translate(CosmeticMessages.OUTFIT_GONE))
                                    }
                                }
                            }
                        }
                    }
                    no {
                        label(txt(player, CosmeticMenuTexts.CANCEL))
                        action { playerCallback { p -> onMain { back(p) } } }
                    }
                }
            }
        })
    }

    /**
     * Shows a dialog with one name field (up to 24 characters), titled [dialogTitle], with the text
     * of [bodyKey] and of [errorKey] (why the last name was rejected). A valid name goes to
     * [onValid], a rejected one to [onInvalid] (typed text and the key of the reason) to show the
     * dialog again.
     */
    private fun nameDialog(
        player: Player,
        dialogTitle: String,
        bodyKey: String?,
        initialName: String,
        errorKey: String?,
        onInvalid: (Player, String, String) -> Unit,
        onValid: (Player, String) -> Unit,
    ) {
        player.closeInventory()
        player.showDialog(dialog {
            base {
                title(CosmeticMenuTexts.literal(dialogTitle, CosmeticMenuTexts.WHITE))
                body {
                    bodyKey?.let { plainMessage(txt(player, it, CosmeticMenuTexts.GRAY)) }
                    errorKey?.let { plainMessage(txt(player, it, CosmeticMenuTexts.RED)) }
                }
                input {
                    text(NAME_KEY) {
                        label(txt(player, CosmeticMenuTexts.OUTFIT_NAME_LABEL))
                        initial(initialName)
                        maxLength(CosmeticRules.OUTFIT_NAME_MAX_LENGTH)
                    }
                }
            }
            type {
                confirmation {
                    yes {
                        label(txt(player, CosmeticMenuTexts.SAVE, CosmeticMenuTexts.GREEN))
                        action {
                            customPlayerClick { view, p ->
                                val raw = view.getText(NAME_KEY).orEmpty()
                                onMain {
                                    when (val checked = MenuInputs.outfitName(raw)) {
                                        is MenuInputs.NameInput.Valid -> onValid(p, checked.name.orEmpty())
                                        is MenuInputs.NameInput.Invalid -> onInvalid(p, raw, checked.messageKey)
                                    }
                                }
                            }
                        }
                    }
                    no {
                        label(txt(player, CosmeticMenuTexts.CANCEL))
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
        menuTitle(CosmeticMenuTexts.trophiesTitle(player.menuLanguage, data.targetName, data.own, data.trophies.size))

    override fun layout(data: TrophiesData) = listOf(
        "FFFFFFFFF",
        "F       F",
        "F       F",
        " FFF FF  ",
    )

    override fun render(render: RenderContext, player: Player, data: TrophiesData) {
        val language = player.menuLanguage
        // The own shown trophy comes from the cache, so the live refresh shows a change made meanwhile.
        val shownId = if (data.own) CosmeticPlayerCache[player.uuid]?.equippedId(CosmeticSlot.TROPHY) else null
        val trophies = data.trophies
            .map { if (data.own) it.copy(equipped = it.cosmeticId == shownId) else it }
            .sortedByDescending { it.unlockedAt }
        val page = MenuPaging.clamp(data.page, trophies.size, PAGE_SIZE)

        if (trophies.isEmpty()) {
            render.slot(
                22,
                menuItem(Material.GLASS, CosmeticMenuTexts.literal(CosmeticMenuTexts.noTrophies(language, data.targetName, data.own), CosmeticMenuTexts.GRAY)),
            )
        }

        MenuPaging.page(trophies, page, PAGE_SIZE).forEachIndexed { index, trophy ->
            val cosmetic = CosmeticCatalog[trophy.cosmeticId]
            val icon = cosmeticIcon(CosmeticSlot.TROPHY, cosmetic?.model, glint = trophy.equipped)
            val name = cosmetic?.displayName(language) ?: trophy.cosmeticId
            val rarity = cosmetic?.rarity ?: CosmeticRarity.COMMON
            val lore = CosmeticMenuTexts.trophyLore(
                language,
                rarity,
                cosmetic?.description(language).orEmpty(),
                trophy.unlockedAt,
                selected = trophy.equipped,
                selectedBy = if (data.own) null else data.targetName,
            )
            render.slot(trophySlots[index], icon.named(CosmeticMenuTexts.entryName(name, rarity), lore))
        }

        render.button(27, backItem(language)) { MinestomCosmeticMenuProvider.openWardrobe(player) }
        render.button(31, closeItem(language)) { it.closeForPlayer() }
        if (MenuPaging.hasPrevious(page)) render.button(34, previousItem(language)) { show(player, data.copy(page = page - 1)) }
        else render.slot(34, FILLER)
        if (MenuPaging.hasNext(page, trophies.size, PAGE_SIZE)) render.button(35, nextItem(language)) { show(player, data.copy(page = page + 1)) }
        else render.slot(35, FILLER)
    }
}
