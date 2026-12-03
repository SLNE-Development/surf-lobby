package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.catalog.unlockHint
import dev.slne.surf.lobby.core.client.cosmetic.catalog.description
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.menu.EntryState
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuFilter
import dev.slne.surf.lobby.core.client.cosmetic.menu.MenuPaging
import dev.slne.surf.lobby.core.client.cosmetic.menu.Progress
import dev.slne.surf.lobby.core.client.cosmetic.menu.VariantState
import dev.slne.surf.lobby.core.client.i18n.languageOf
import dev.slne.surf.lobby.minestom.cosmetic.command.playEmote
import me.devnatan.inventoryframework.context.RenderContext
import net.kyori.adventure.text.Component
import net.minestom.server.entity.Player
import net.minestom.server.item.Material
import java.time.Instant

private fun menuTitle(text: String): Component = CosmeticMenuTexts.literal(text, CosmeticMenuTexts.DARK_GRAY)

/** The language the menus of this player are shown in. */
internal val Player.menuLanguage: String get() = languageOf(uuid)

// ======================================================================== main menu

/** Initial data of [WardrobeView]; it has no state of its own. */
data object WardrobeData

/**
 * The wardrobe's main menu (canvas "Hauptmenü", 6 rows): the 15 categories, the current outfit
 * (click takes a part off) and the bottom bar (Funken, emote wheel, outfits, close, premium shop).
 */
object WardrobeView : CosmeticMenuView<WardrobeData>(6) {
    /** The categories by slot index: row 2 and 3 have seven each, the gadget sits in the middle of row 4. */
    private val categorySlots = mapOf(
        10 to CosmeticSlot.HEAD, 11 to CosmeticSlot.CHEST, 12 to CosmeticSlot.LEGS, 13 to CosmeticSlot.FEET,
        14 to CosmeticSlot.BACK, 15 to CosmeticSlot.TITLE, 16 to CosmeticSlot.TROPHY,
        19 to CosmeticSlot.BALLOON, 20 to CosmeticSlot.PET, 21 to CosmeticSlot.PARTICLE, 22 to CosmeticSlot.GROUND,
        23 to CosmeticSlot.TRAIL, 24 to CosmeticSlot.JUMP, 25 to CosmeticSlot.ARRIVAL,
        31 to CosmeticSlot.GADGET,
    )

    /** The current outfit row (row 5), one fixed place per worn part as in the canvas. */
    private val outfitSlots = mapOf(
        37 to CosmeticSlot.HEAD, 38 to CosmeticSlot.CHEST, 39 to CosmeticSlot.LEGS, 40 to CosmeticSlot.FEET,
        41 to CosmeticSlot.BACK, 42 to CosmeticSlot.BALLOON, 43 to CosmeticSlot.PET,
    )

    override fun defaultData(player: Player) = WardrobeData

    override fun title(player: Player, data: WardrobeData) =
        menuTitle(CosmeticMenuTexts.wardrobeTitle(player.menuLanguage, CosmeticPresenter.totalProgress(player.uuid)))

    override fun layout(data: WardrobeData) = listOf(
        "FFFFFFFFF",
        "F       F",
        "F       F",
        "F       F",
        "F       F",
        " F   FFF ",
    )

    override fun render(render: RenderContext, player: Player, data: WardrobeData) {
        val uuid = player.uuid
        val language = player.menuLanguage
        for ((index, slot) in categorySlots) {
            val worn = CosmeticAccess.resolveEquipped(uuid, slot)
            val example = CosmeticPresenter.visible(slot).firstOrNull { it.model != null }
            val icon = if (worn != null) cosmeticIcon(slot, worn.model, worn.color) else cosmeticIcon(slot, example?.model)
            val item = icon.named(
                CosmeticMenuTexts.literal(CosmeticMenuTexts.slotName(language, slot), CosmeticMenuTexts.WHITE),
                CosmeticMenuTexts.categoryLore(language, slot, CosmeticPresenter.progress(uuid, slot), worn?.displayName(language)),
            )
            render.button(index, item) { it.openForPlayer(CategoryView::class.java, CategoryData(slot)) }
        }

        for ((index, slot) in outfitSlots) {
            val worn = CosmeticAccess.resolveEquipped(uuid, slot) ?: continue
            val item = cosmeticIcon(slot, worn.model, worn.color, glint = true)
                .named(CosmeticMenuTexts.entryName(worn.displayName(language), worn.cosmetic.rarity), CosmeticMenuTexts.wornItemLore(language, slot))
            render.button(index, item) { MenuActions.unequip(player, slot) }
        }

        val clickToOpen = listOf(CosmeticMenuTexts.text(language, CosmeticMenuTexts.CLICK_TO_OPEN, CosmeticMenuTexts.YELLOW))
        render.button(45, balanceItem(player)) { player.sendShopLink() }
        render.button(47, menuItem(language, Material.PAPER, CosmeticMenuTexts.EMOTE_WHEEL, lore = clickToOpen)) {
            it.openForPlayer(EmoteWheelView::class.java, EmoteData())
        }
        render.button(48, menuItem(language, Material.ARMOR_STAND, CosmeticMenuTexts.OUTFITS, lore = clickToOpen)) {
            it.openForPlayer(OutfitsView::class.java, OutfitsData)
        }
        render.button(49, closeItem(language)) { it.closeForPlayer() }
        val premiumShop = menuItem(
            language, Material.NETHER_STAR, CosmeticMenuTexts.PREMIUM_SHOP, CosmeticMenuTexts.GOLD,
            CosmeticMenuTexts.balanceLore(language).drop(2),
        )
        render.button(53, premiumShop) { player.sendShopLink() }
    }
}

// ======================================================================== category

/** Initial data of [CategoryView]: the slot, the filter and the page (0-based). */
data class CategoryData(val slot: CosmeticSlot, val filter: MenuFilter = MenuFilter.DEFAULT, val page: Int = 0)

/**
 * One category (canvas "Kategorie", 6 rows): every shown cosmetic of the slot in sort order with
 * its state, 28 per page. Left click equips / takes off / buys, right click opens the variants.
 */
object CategoryView : CosmeticMenuView<CategoryData>(6) {
    const val PAGE_SIZE = 28

    private val entrySlots: List<Int> = (1..4).flatMap { row -> (1..7).map { column -> row * 9 + column } }

    override fun defaultData(player: Player) = CategoryData(CosmeticSlot.HEAD)

    /** The entries shown with the current filter, with their states. */
    private fun entries(player: Player, data: CategoryData, now: Instant): List<Pair<Cosmetic, EntryState>> =
        CosmeticPresenter.visible(data.slot)
            .map { it to CosmeticPresenter.state(player.uuid, it, now) }
            .filter { (cosmetic, state) ->
                state != EntryState.HIDDEN && data.filter.matches(CosmeticPresenter.isUnlocked(player.uuid, cosmetic))
            }

    override fun title(player: Player, data: CategoryData): Component {
        val total = entries(player, data, Instant.now()).size
        return menuTitle(
            CosmeticMenuTexts.categoryTitle(
                player.menuLanguage, data.slot, CosmeticPresenter.progress(player.uuid, data.slot),
                MenuPaging.clamp(data.page, total, PAGE_SIZE), MenuPaging.pageCount(total, PAGE_SIZE),
            )
        )
    }

    override fun layout(data: CategoryData) = listOf(
        "FFFF FFFF",
        "F       F",
        "F       F",
        "F       F",
        "F       F",
        " F F F   ",
    )

    override fun render(render: RenderContext, player: Player, data: CategoryData) {
        val now = Instant.now()
        val entries = entries(player, data, now)
        val page = MenuPaging.clamp(data.page, entries.size, PAGE_SIZE)
        val slot = data.slot
        val language = player.menuLanguage

        render.slot(
            4, cosmeticIcon(slot, CosmeticPresenter.visible(slot).firstOrNull { it.model != null }?.model).named(
                CosmeticMenuTexts.literal(CosmeticMenuTexts.slotName(language, slot), CosmeticMenuTexts.WHITE),
                listOf(CosmeticMenuTexts.literal(CosmeticMenuTexts.slotDescription(language, slot), CosmeticMenuTexts.GRAY)),
            )
        )

        MenuPaging.page(entries, page, PAGE_SIZE).forEachIndexed { index, (cosmetic, state) ->
            render.button(entrySlots[index], CosmeticPresenter.entryItem(player, cosmetic, state, now)) { click ->
                if (click.isRightClick) {
                    if (CosmeticPresenter.rightClickHint(cosmetic) != null) {
                        click.openForPlayer(VariantsView::class.java, VariantsData(cosmetic.id, data.copy(page = page)))
                    }
                    return@button
                }
                onEntryClick(player, cosmetic, state, data.copy(page = page))
            }
        }

        render.button(45, backItem(language)) { it.openForPlayer(WardrobeView::class.java, WardrobeData) }
        render.button(47, filterItem(language, data.filter)) {
            it.openForPlayer(CategoryView::class.java, data.copy(filter = data.filter.next(), page = 0))
        }

        if (slot.equippable) {
            val worn = CosmeticAccess.resolveEquipped(player.uuid, slot)
            val lore = listOf(
                if (worn != null) CosmeticMenuTexts.text(language, CosmeticMenuTexts.WORN, CosmeticMenuTexts.GRAY, "name" to worn.displayName(language))
                else CosmeticMenuTexts.text(language, CosmeticMenuTexts.NOTHING_WORN_HERE, CosmeticMenuTexts.GRAY)
            )
            val name = CosmeticMenuTexts.literal(CosmeticMenuTexts.unequipLabel(language, slot), CosmeticMenuTexts.WHITE)
            render.button(49, menuItem(Material.SHEARS, name, lore)) {
                if (worn != null) MenuActions.unequip(player, slot) else player.playFailure()
            }
        } else {
            render.slot(49, FILLER)
        }

        render.button(51, balanceItem(player)) { player.sendShopLink() }
        if (MenuPaging.hasPrevious(page)) {
            render.button(52, previousItem(language)) { it.openForPlayer(CategoryView::class.java, data.copy(page = page - 1)) }
        } else {
            render.slot(52, FILLER)
        }
        if (MenuPaging.hasNext(page, entries.size, PAGE_SIZE)) {
            render.button(53, nextItem(language)) { it.openForPlayer(CategoryView::class.java, data.copy(page = page + 1)) }
        } else {
            render.slot(53, FILLER)
        }
    }

    private fun filterItem(language: String, filter: MenuFilter) = menuItem(
        Material.HOPPER,
        CosmeticMenuTexts.text(language, "cosmetic.item.filter", CosmeticMenuTexts.WHITE, "filter" to CosmeticMenuTexts.filterName(language, filter)),
        lore = MenuFilter.entries.map { entry ->
            val name = CosmeticMenuTexts.filterName(language, entry)
            if (entry == filter) CosmeticMenuTexts.literal("▶ $name", CosmeticMenuTexts.GREEN)
            else CosmeticMenuTexts.literal("  $name", CosmeticMenuTexts.GRAY)
        } + listOf(Component.empty(), CosmeticMenuTexts.text(language, CosmeticMenuTexts.CLICK_TO_SWITCH, CosmeticMenuTexts.YELLOW)),
    )

    /** The left click on an entry, by its state. */
    private fun onEntryClick(player: Player, cosmetic: Cosmetic, state: EntryState, data: CategoryData) {
        when (state) {
            EntryState.WORN -> MenuActions.unequip(player, cosmetic.slot)
            EntryState.OWNED -> MenuActions.equip(player, cosmetic)
            EntryState.PURCHASABLE ->
                if (CosmeticPresenter.cannotAfford(player, cosmetic.price)) player.sendShopLink()
                else PurchaseDialog.open(player, cosmetic, null) { show(it, data) }

            EntryState.PREMIUM -> player.sendShopLink()
            else -> player.playFailure()
        }
    }
}

// ======================================================================== variants

/** Initial data of [VariantsView]: the cosmetic, where "Zurück" leads, and the page. */
data class VariantsData(val cosmeticId: String, val back: CategoryData? = null, val page: Int = 0)

/**
 * The variants of a cosmetic (canvas "Varianten", 3 rows): base and variants with their states,
 * selecting and buying; the bottom bar has colour (when the shown variant is tintable), take off /
 * put on, settings for pets and effects, and the balance.
 */
object VariantsView : CosmeticMenuView<VariantsData>(3) {
    private const val PAGE_SIZE = 7

    override fun defaultData(player: Player) = VariantsData("")

    private fun options(cosmetic: Cosmetic): List<CosmeticVariant?> = listOf<CosmeticVariant?>(null) + CosmeticPresenter.visibleVariants(cosmetic)

    override fun title(player: Player, data: VariantsData): Component {
        val language = player.menuLanguage
        val cosmetic = CosmeticCatalog[data.cosmeticId] ?: return menuTitle(CosmeticMenuTexts.plain(language, CosmeticMenuTexts.SETTINGS))
        return menuTitle(CosmeticMenuTexts.variantsTitle(language, cosmetic.displayName(language), CosmeticPresenter.variantProgress(player.uuid, cosmetic)))
    }

    override fun layout(data: VariantsData) = listOf(
        "FFFF FFFF",
        "         ",
        " F F F F ",
    )

    override fun render(render: RenderContext, player: Player, data: VariantsData) {
        val cosmetic = CosmeticCatalog[data.cosmeticId]
        if (cosmetic == null) {
            onMain { WardrobeView.show(player, WardrobeData) }
            return
        }
        val now = Instant.now()
        val uuid = player.uuid
        val language = player.menuLanguage
        val usable = CosmeticAccess.canUse(uuid, cosmetic)
        val resolved = CosmeticPresenter.resolve(uuid, cosmetic)
        val back: (Player) -> Unit = { show(it, data) }

        render.slot(
            4, cosmeticIcon(cosmetic.slot, resolved.model, resolved.color)
                .named(
                    CosmeticMenuTexts.entryName(cosmetic.displayName(language), cosmetic.rarity),
                    listOf(CosmeticMenuTexts.literal(cosmetic.description(language), CosmeticMenuTexts.GRAY)).filter { cosmetic.description(language).isNotBlank() },
                )
        )

        val options = options(cosmetic).map { it to CosmeticPresenter.variantState(uuid, cosmetic, it, now) }
            .filter { it.second != VariantState.HIDDEN }
        val page = MenuPaging.clamp(data.page, options.size, PAGE_SIZE)
        MenuPaging.page(options, page, PAGE_SIZE).forEachIndexed { index, (variant, state) ->
            render.button(10 + index, CosmeticPresenter.variantItem(player, cosmetic, variant, state, now)) {
                onVariantClick(player, cosmetic, variant, state, back)
            }
        }

        if (MenuPaging.hasPrevious(page)) render.button(9, previousItem(language)) { show(player, data.copy(page = page - 1)) }
        else render.slot(9, FILLER)
        if (MenuPaging.hasNext(page, options.size, PAGE_SIZE)) render.button(17, nextItem(language)) { show(player, data.copy(page = page + 1)) }
        else render.slot(17, FILLER)

        render.button(18, backItem(language)) {
            if (data.back != null) it.openForPlayer(CategoryView::class.java, data.back)
            else it.openForPlayer(CategoryView::class.java, CategoryData(cosmetic.slot))
        }

        val tintable = resolved.variant?.tintable ?: cosmetic.tintable
        if (usable && tintable) {
            val lore = listOfNotNull(
                resolved.color?.let { CosmeticMenuTexts.colorLine(language, it) },
                CosmeticMenuTexts.text(language, CosmeticMenuTexts.CLICK_TO_COLOR, CosmeticMenuTexts.YELLOW),
            )
            render.button(20, menuItem(language, Material.MAGENTA_DYE, CosmeticMenuTexts.COLOR, lore = lore)) {
                ColorDialog.open(player, cosmetic, back)
            }
        } else {
            render.slot(20, FILLER)
        }

        val equipped = CosmeticPresenter.equippedId(uuid, cosmetic.slot) == cosmetic.id
        when {
            !usable || !cosmetic.slot.equippable -> render.slot(22, FILLER)
            equipped -> render.button(22, menuItem(language, Material.SHEARS, CosmeticMenuTexts.UNEQUIP)) {
                MenuActions.unequip(player, cosmetic.slot)
            }

            else -> render.button(22, menuItem(language, Material.LIME_DYE, CosmeticMenuTexts.EQUIP, CosmeticMenuTexts.GREEN)) {
                MenuActions.equip(player, cosmetic)
            }
        }

        if (usable && CosmeticPresenter.hasSettings(cosmetic)) {
            render.button(24, menuItem(language, Material.COMPARATOR, CosmeticMenuTexts.SETTINGS)) {
                if (cosmetic.slot == CosmeticSlot.PET) PetDialog.open(player, cosmetic, back) else EffectDialog.open(player, cosmetic, back)
            }
        } else {
            render.slot(24, FILLER)
        }

        render.button(26, balanceItem(player)) { player.sendShopLink() }
    }

    private fun onVariantClick(player: Player, cosmetic: Cosmetic, variant: CosmeticVariant?, state: VariantState, back: (Player) -> Unit) {
        when (state) {
            VariantState.UNLOCKED -> MenuActions.selectVariant(player, cosmetic, variant)
            VariantState.SELECTED -> Unit
            VariantState.PURCHASABLE -> {
                val price = CosmeticPresenter.price(cosmetic, variant)
                if (CosmeticPresenter.cannotAfford(player, price)) player.sendShopLink()
                else PurchaseDialog.open(player, cosmetic, variant, back)
            }

            VariantState.PREMIUM -> player.sendShopLink()
            VariantState.BASE_LOCKED -> {
                // Buying the base is the way to the variants.
                if (CosmeticPresenter.state(player.uuid, cosmetic) == EntryState.PURCHASABLE) PurchaseDialog.open(player, cosmetic, null, back)
                else player.playFailure()
            }

            else -> player.playFailure()
        }
    }
}

// ======================================================================== emote wheel

/** Initial data of [EmoteWheelView]. */
data class EmoteData(val page: Int = 0)

/**
 * The emote wheel (canvas "Emote-Rad", 3 rows): every shown emote; usable ones play on click
 * (the inventory closes), locked ones show how to get them and can be bought directly.
 */
object EmoteWheelView : CosmeticMenuView<EmoteData>(3) {
    private val emoteSlots = listOf(10, 11, 12, 13, 14, 15, 16, 22)

    override fun defaultData(player: Player) = EmoteData()

    private fun emotes(player: Player, now: Instant) = CosmeticPresenter.visible(CosmeticSlot.EMOTE)
        .map { it to CosmeticPresenter.state(player.uuid, it, now) }
        .filter { it.second != EntryState.HIDDEN }

    override fun title(player: Player, data: EmoteData) =
        menuTitle(CosmeticMenuTexts.plain(player.menuLanguage, CosmeticMenuTexts.EMOTES_TITLE))

    override fun layout(data: EmoteData) = listOf(
        "FFFFFFFFF",
        "F       F",
        "  FF FF  ",
    )

    override fun render(render: RenderContext, player: Player, data: EmoteData) {
        val now = Instant.now()
        val language = player.menuLanguage
        val emotes = emotes(player, now)
        val page = MenuPaging.clamp(data.page, emotes.size, emoteSlots.size)
        val shown = MenuPaging.page(emotes, page, emoteSlots.size)

        emoteSlots.forEachIndexed { index, slot ->
            val (emote, state) = shown.getOrNull(index) ?: run {
                if (slot == 22) render.slot(slot, FILLER)
                return@forEachIndexed
            }
            if (state == EntryState.PLAYTIME) PlaytimeHours.request(player)
            val locked = CosmeticMenuTexts.lockedLines(
                language, state, emote.price, CosmeticPresenter.balance(player), emote.playtimeHours, PlaytimeHours.cached(player.uuid),
                emote.unlockHint(language), owned = CosmeticAccess.owns(player.uuid, emote.id),
            )
            val item = cosmeticIcon(CosmeticSlot.EMOTE, emote.model).named(
                CosmeticMenuTexts.entryName(emote.displayName(language), emote.rarity),
                CosmeticMenuTexts.emoteLore(language, emote.description(language), emote.rarity, emote.unlockType, locked, state.usable),
            )
            render.button(slot, item) { click ->
                when (state) {
                    EntryState.OWNED, EntryState.WORN -> {
                        click.closeForPlayer()
                        playEmote(player, emote.id)
                    }

                    EntryState.PURCHASABLE ->
                        if (CosmeticPresenter.cannotAfford(player, emote.price)) player.sendShopLink()
                        else PurchaseDialog.open(player, emote, null) { show(it, data.copy(page = page)) }

                    EntryState.PREMIUM -> player.sendShopLink()
                    else -> player.playFailure()
                }
            }
        }

        render.button(18, backItem(language)) { it.openForPlayer(WardrobeView::class.java, WardrobeData) }
        render.button(26, closeItem(language)) { it.closeForPlayer() }
        if (MenuPaging.hasPrevious(page)) render.button(19, previousItem(language)) { show(player, data.copy(page = page - 1)) }
        else render.slot(19, FILLER)
        if (MenuPaging.hasNext(page, emotes.size, emoteSlots.size)) render.button(25, nextItem(language)) { show(player, data.copy(page = page + 1)) }
        else render.slot(25, FILLER)
    }
}
