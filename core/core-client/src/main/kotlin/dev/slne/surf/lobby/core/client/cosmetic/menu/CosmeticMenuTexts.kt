package dev.slne.surf.lobby.core.client.cosmetic.menu

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.currency.Funken
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

/**
 * The texts of the wardrobe menus and dialogs (spec 7.8, GUI canvas) and the pure builders of their
 * tooltips, rendered in the viewer's `language` from the `cosmetic` translations. The texts carry
 * no colour tags: the colours of the menus (grey, yellow, gold, ...) are applied here. Everything
 * here is free of server state so it can be unit tested.
 */
object CosmeticMenuTexts {

    /** Link sent for "Funken" and the premium shop: `shopUrl` of the lobby config. */
    val SHOP_URL: String get() = lobbyConfig.shopUrl

    const val SPARK = "✦"

    val GRAY: TextColor = NamedTextColor.GRAY
    val DARK_GRAY: TextColor = NamedTextColor.DARK_GRAY
    val WHITE: TextColor = NamedTextColor.WHITE
    val GREEN: TextColor = NamedTextColor.GREEN
    val YELLOW: TextColor = NamedTextColor.YELLOW
    val RED: TextColor = NamedTextColor.RED
    val GOLD: TextColor = NamedTextColor.GOLD

    // ------------------------------------------------------------------ keys used by the menus

    const val BACK = "cosmetic.item.back"
    const val CLOSE = "cosmetic.item.close"
    const val NEXT_PAGE = "cosmetic.item.next-page"
    const val PREVIOUS_PAGE = "cosmetic.item.previous-page"
    const val EMOTE_WHEEL = "cosmetic.item.emote-wheel"
    const val OUTFITS = "cosmetic.item.outfits"
    const val PREMIUM_SHOP = "cosmetic.item.premium-shop"
    const val COLOR = "cosmetic.item.color"
    const val SETTINGS = "cosmetic.item.settings"
    const val EQUIP = "cosmetic.item.equip"
    const val UNEQUIP = "cosmetic.item.unequip"
    const val NEW_OUTFIT = "cosmetic.item.new-outfit"
    const val PREMIUM_SLOT = "cosmetic.item.premium-slot"
    const val VARIANTS_AND_COLOR = "cosmetic.item.variants-and-color"
    const val EMOTES_TITLE = "cosmetic.menu.emotes-title"

    const val CLICK_TO_OPEN = "cosmetic.lore.click-to-open"
    const val CLICK_SHOP_LINK = "cosmetic.lore.click-shop-link"
    const val CLICK_TO_SWITCH = "cosmetic.lore.click-to-switch"
    const val CLICK_TO_COLOR = "cosmetic.lore.click-to-color"
    const val NOTHING_WORN_HERE = "cosmetic.lore.nothing-worn-here"
    const val WORN = "cosmetic.lore.worn"
    const val PREMIUM_AVAILABLE = "cosmetic.lore.premium-available"
    const val BASE = "cosmetic.lore.base"
    const val GADGET_USE = "cosmetic.lore.gadget-use"

    const val BUY = "cosmetic.dialog.buy"
    const val CANCEL = "cosmetic.dialog.cancel"
    const val SAVE = "cosmetic.dialog.save"
    const val TO_SHOP = "cosmetic.dialog.to-shop"
    const val EQUIP_NOW = "cosmetic.dialog.equip-now"
    const val NOT_ENOUGH_FUNKEN = "cosmetic.dialog.not-enough-funken"
    const val SHOP_RATE_HINT = "cosmetic.dialog.shop-rate-hint"
    const val HEX_LABEL = "cosmetic.dialog.hex-label"
    const val QUICK_PICK = "cosmetic.dialog.quick-pick"
    const val QUICK_PICK_RECENT = "cosmetic.dialog.quick-pick-recent"
    const val APPLY = "cosmetic.dialog.apply"
    const val DEFAULT_COLOR = "cosmetic.dialog.default-color"
    const val BEFORE = "cosmetic.dialog.before"
    const val PREVIEW = "cosmetic.dialog.preview"
    const val INVALID_COLOR = "cosmetic.dialog.invalid-color"
    const val PET_NAME_LABEL = "cosmetic.dialog.pet-name-label"
    const val SHOW_NAME = "cosmetic.dialog.show-name"
    const val BABY = "cosmetic.dialog.baby"
    const val BEHAVIOR = "cosmetic.dialog.behavior"
    const val VARIANTS_BUTTON = "cosmetic.dialog.variants-button"
    const val ABILITY_MISSING = "cosmetic.dialog.ability-missing"
    const val ABILITY_UNAVAILABLE = "cosmetic.dialog.ability-unavailable"
    const val EFFECT_MODE = "cosmetic.dialog.effect-mode"
    const val CHANGE_COLOR = "cosmetic.dialog.change-color"
    const val OUTFIT_SAVE_TITLE = "cosmetic.dialog.outfit-save-title"
    const val OUTFIT_SAVE_BODY = "cosmetic.dialog.outfit-save-body"
    const val OUTFIT_NAME_LABEL = "cosmetic.dialog.outfit-name-label"
    const val OUTFIT_MANAGE_BODY = "cosmetic.dialog.outfit-manage-body"
    const val OVERWRITE = "cosmetic.dialog.overwrite"
    const val OVERWRITE_TOOLTIP = "cosmetic.dialog.overwrite-tooltip"
    const val RENAME = "cosmetic.dialog.rename"
    const val DELETE = "cosmetic.dialog.delete"

    const val COLOR_SAVED = "cosmetic.chat.color-saved"
    const val COLOR_RESET = "cosmetic.chat.color-reset"
    const val SETTINGS_SAVED = "cosmetic.chat.settings-saved"

    // ------------------------------------------------------------------ rendering

    private val plainText = PlainTextComponentSerializer.plainText()

    /** [key] in [language] coloured [color] (parts the text colours itself keep their colour). */
    fun text(language: String, key: String, color: TextColor, vararg placeholders: Pair<String, Any?>): Component =
        translate(language, key, *placeholders).colorIfAbsent(color)

    /** [key] in [language] as plain text, for short names put into other texts (slots, rarities). */
    fun plain(language: String, key: String, vararg placeholders: Pair<String, Any?>): String =
        plainText.serialize(translate(language, key, *placeholders))

    /** A literal (data such as names from the catalog, symbols) in [color]. */
    fun literal(text: String, color: TextColor): TextComponent = Component.text(text, color)

    // ------------------------------------------------------------------ slots

    private fun slotKey(slot: CosmeticSlot) = slot.name.lowercase()

    /** The name of [slot] (category names of the main menu). */
    fun slotName(language: String, slot: CosmeticSlot): String = plain(language, "cosmetic.slot.${slotKey(slot)}")

    /** The short description under a category's name. */
    fun slotDescription(language: String, slot: CosmeticSlot): String = plain(language, "cosmetic.slot-description.${slotKey(slot)}")

    /** The keys of the names of [CosmeticColors.SWATCHES][dev.slne.surf.lobby.core.client.cosmetic.color.CosmeticColors.SWATCHES] by hex. */
    private val colorNames = mapOf(
        "#FFFFFF" to "white", "#9D9D97" to "light-gray", "#1D1D21" to "black", "#B02E26" to "red",
        "#F9801D" to "orange", "#FED83D" to "yellow", "#80C71F" to "lime", "#5E7C16" to "green",
        "#3AB3DA" to "light-blue", "#3C44AA" to "blue", "#8932B8" to "purple", "#F38BAA" to "pink",
    )

    /** The name of a swatch, or its hex code. */
    fun colorName(language: String, color: CosmeticColor): String =
        colorNames[color.toHex()]?.let { plain(language, "cosmetic.color.$it") } ?: color.toHex()

    fun rarityName(language: String, rarity: CosmeticRarity): String = plain(language, "cosmetic.rarity.${rarity.name.lowercase()}")

    fun filterName(language: String, filter: MenuFilter): String = plain(language, filter.key)

    fun petBehaviorName(language: String, behavior: PetBehavior): String = plain(language, "cosmetic.pet.behavior.${behavior.name.lowercase()}")

    fun petAbilityName(language: String, ability: PetAbility): String = plain(language, "cosmetic.pet.ability.${ability.name.lowercase()}")

    fun effectModeName(language: String, mode: EffectMode): String = plain(language, "cosmetic.effect-mode.${mode.name.lowercase()}")

    // ------------------------------------------------------------------ formatting

    /** `✦ 1.250` */
    fun sparks(language: String, funken: Long): String = "$SPARK ${Funken.formatNumber(funken, language)}"

    /** `(≈ 2,50 €)` */
    fun euroHint(language: String, funken: Long): String = plain(language, "cosmetic.lore.euro-hint", "euro" to Funken.formatEuro(funken, language))

    /** `734 / 1.000 h` */
    fun hours(language: String, progress: PlaytimeProgress): String = plain(
        language, "cosmetic.lore.hours",
        "current" to Funken.formatNumber(progress.currentHours.toLong(), language),
        "required" to Funken.formatNumber(progress.requiredHours.toLong(), language),
    )

    private val germanDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Berlin"))
    private val englishDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK).withZone(ZoneId.of("Europe/Berlin"))

    fun date(language: String, instant: Instant): String = (if (language == "en") englishDate else germanDate).format(instant)

    /** `Garderobe · 87/160 gesammelt` */
    fun wardrobeTitle(language: String, progress: Progress): String =
        plain(language, "cosmetic.menu.wardrobe-title", "collected" to progress.collected, "total" to progress.total)

    /** `Kopf · 7/18 · Seite 1/2` */
    fun categoryTitle(language: String, slot: CosmeticSlot, progress: Progress, page: Int, pages: Int): String = plain(
        language, "cosmetic.menu.category-title",
        "slot" to slotName(language, slot), "collected" to progress.collected, "total" to progress.total,
        "page" to page + 1, "pages" to pages,
    )

    /** `Kochmütze › Varianten (2/4)` */
    fun variantsTitle(language: String, name: String, progress: Progress): String =
        plain(language, "cosmetic.menu.variants-title", "name" to name, "collected" to progress.collected, "total" to progress.total)

    /** `Outfits (2/3)` */
    fun outfitsTitle(language: String, saved: Int, max: Int): String =
        plain(language, "cosmetic.menu.outfits-title", "saved" to saved, "max" to max)

    /** `Trophäen von Steffi (5)` / `Deine Trophäen (5)` */
    fun trophiesTitle(language: String, targetName: String, own: Boolean, count: Int): String =
        if (own) plain(language, "cosmetic.menu.trophies-title-own", "count" to count)
        else plain(language, "cosmetic.menu.trophies-title-other", "player" to targetName, "count" to count)

    fun noTrophies(language: String, targetName: String, own: Boolean): String =
        if (own) plain(language, "cosmetic.menu.no-trophies-own")
        else plain(language, "cosmetic.menu.no-trophies-other", "player" to targetName)

    // ------------------------------------------------------------------ labels

    fun unequipLabel(language: String, slot: CosmeticSlot): String = plain(language, "cosmetic.item.unequip-slot", "slot" to slotName(language, slot))

    /** `Getragen: ` grey and [value] white. */
    private fun keyValue(language: String, key: String, name: String, value: String): Component =
        text(language, key, GRAY, name to literal(value, WHITE))

    /** `Farbe: ■ #2AA198` with the square in the colour. */
    fun colorLine(language: String, color: CosmeticColor): Component =
        text(language, "cosmetic.lore.color", GRAY, "swatch" to literal("■ ${color.toHex()}", TextColor.color(color.rgb)))

    /** `▮▮▮▮▮▮▮▮▮▮ 73 %` */
    fun progressBar(progress: PlaytimeProgress): Component {
        val filled = progress.filledSegments()
        return Component.text()
            .append(literal("▮".repeat(filled), GREEN))
            .append(literal("▮".repeat(PlaytimeProgress.BAR_SEGMENTS - filled), DARK_GRAY))
            .append(literal(" ${progress.percent} %", GREEN))
            .build()
    }

    /** The coloured name of a catalog entry. */
    fun entryName(name: String, rarity: CosmeticRarity): Component = literal(name, CosmeticMessages.rarityColor(rarity))

    // ------------------------------------------------------------------ main menu

    /** Lore of a category in the main menu. */
    fun categoryLore(language: String, slot: CosmeticSlot, progress: Progress, wornName: String?): List<Component> = buildList {
        add(literal(slotDescription(language, slot), GRAY))
        add(Component.empty())
        add(text(language, "cosmetic.lore.collected", GREEN, "collected" to progress.collected, "total" to progress.total))
        if (slot.equippable) {
            val key = if (slot == CosmeticSlot.TROPHY) "cosmetic.lore.selected" else WORN
            add(keyValue(language, key, "name", wornName ?: plain(language, "cosmetic.lore.nothing")))
        }
        add(Component.empty())
        add(text(language, CLICK_TO_OPEN, YELLOW))
    }

    /** Name of the balance button: `✦ 1.250 Funken`, or a placeholder while it is loading. */
    fun balanceName(language: String, balance: Long?): Component =
        if (balance == null) text(language, "cosmetic.item.balance-loading", GOLD)
        else text(language, "cosmetic.item.balance", GOLD, "amount" to balance)

    fun balanceLore(language: String): List<Component> = listOf(
        text(language, "cosmetic.lore.exchange-rate", GRAY, "rate" to Funken.PER_EURO),
        Component.empty(),
        text(language, CLICK_SHOP_LINK, YELLOW),
    )

    /** Lore of an item of the current outfit row. */
    fun wornItemLore(language: String, slot: CosmeticSlot): List<Component> = listOf(
        keyValue(language, "cosmetic.lore.slot", "slot", slotName(language, slot)),
        Component.empty(),
        text(language, "cosmetic.lore.click-to-unequip", YELLOW),
    )

    /** `✦ Garderobe | ` in front of the wardrobe's chat lines. */
    private fun chatPrefix(language: String): Component = Component.text()
        .append(literal("$SPARK ", GOLD))
        .append(text(language, "cosmetic.chat.wardrobe", GOLD))
        .append(literal(" ", GOLD))
        .append(literal("| ", DARK_GRAY))
        .build()

    /** The chat line with the shop link. */
    fun shopLinkMessage(language: String): Component = Component.text()
        .append(chatPrefix(language))
        .append(text(language, "cosmetic.chat.shop-link", GRAY, "link" to literal(SHOP_URL, YELLOW).clickEvent(ClickEvent.openUrl(SHOP_URL))))
        .build()

    // ------------------------------------------------------------------ entries

    /**
     * Everything the tooltip of a catalog entry needs.
     *
     * @property color the colour shown (only for tintable entries the player owns)
     * @property variantCount base plus published variants; `0` or `1` hides the line
     * @property unlockedVariants how many of those are unlocked
     * @property wornVariantName "Basis" or the variant's name, shown when the entry has variants
     * @property rightClickHint the key of what a right click does, `null` for nothing
     * @property trophy whether the entry is a trophy ("Trophäe · Legendär")
     */
    data class EntryLore(
        val rarity: CosmeticRarity,
        val description: String,
        val unlockType: UnlockType,
        val state: EntryState,
        val price: Long? = null,
        val balance: Long? = null,
        val requiredHours: Int? = null,
        val currentHours: Int? = null,
        val unlockHint: String? = null,
        val color: CosmeticColor? = null,
        val variantCount: Int = 0,
        val unlockedVariants: Int = 0,
        val wornVariantName: String? = null,
        val saleWindow: SaleWindow = SaleWindow.OPEN,
        val availableFrom: Instant? = null,
        val availableUntil: Instant? = null,
        val owned: Boolean = false,
        val rightClickHint: String? = null,
        val trophy: Boolean = false,
    )

    /** The rarity line: `Selten`, `Episch · Premium`, `Trophäe · Legendär`. */
    fun rarityLine(language: String, rarity: CosmeticRarity, unlockType: UnlockType, trophy: Boolean): Component {
        val name = rarityName(language, rarity)
        val label = when {
            trophy -> plain(language, "cosmetic.lore.rarity-trophy", "rarity" to name)
            unlockType == UnlockType.PREMIUM -> plain(language, "cosmetic.lore.rarity-premium", "rarity" to name)
            else -> name
        }
        return literal(label, CosmeticMessages.rarityColor(rarity))
    }

    /** The lore of a catalog entry in a category. */
    fun entryLore(language: String, entry: EntryLore): List<Component> = buildList {
        add(rarityLine(language, entry.rarity, entry.unlockType, entry.trophy))
        if (entry.description.isNotBlank()) add(literal(entry.description, GRAY))
        entry.color?.let { add(colorLine(language, it)) }
        if (entry.variantCount > 1) {
            add(text(language, "cosmetic.lore.variants", GRAY, "count" to entry.variantCount, "unlocked" to entry.unlockedVariants))
        }
        add(Component.empty())

        when (entry.state) {
            EntryState.WORN -> {
                add(
                    if (entry.wornVariantName != null) text(language, "cosmetic.lore.worn-variant", GREEN, "variant" to entry.wornVariantName)
                    else text(language, "cosmetic.lore.worn-mark", GREEN)
                )
                add(text(language, "cosmetic.lore.left-click-unequip", YELLOW))
                entry.rightClickHint?.let { add(rightClick(language, it)) }
            }

            EntryState.OWNED -> {
                add(text(language, "cosmetic.lore.left-click-equip", YELLOW))
                entry.rightClickHint?.let { add(rightClick(language, it)) }
            }

            else -> addAll(lockedLines(language, entry.state, entry.price, entry.balance, entry.requiredHours, entry.currentHours,
                entry.unlockHint, entry.saleWindow, entry.availableFrom, entry.availableUntil, entry.owned, entry.trophy))
        }
    }

    private fun rightClick(language: String, actionKey: String): Component =
        text(language, "cosmetic.lore.right-click", YELLOW, "action" to plain(language, actionKey))

    /**
     * The lines of an entry (or variant) the player cannot use yet; shared by the category, the
     * variants view and the emote wheel.
     */
    fun lockedLines(
        language: String,
        state: EntryState,
        price: Long?,
        balance: Long?,
        requiredHours: Int?,
        currentHours: Int?,
        unlockHint: String?,
        saleWindow: SaleWindow = SaleWindow.OPEN,
        availableFrom: Instant? = null,
        availableUntil: Instant? = null,
        owned: Boolean = false,
        trophy: Boolean = false,
    ): List<Component> = buildList {
        when (state) {
            EntryState.PURCHASABLE -> {
                val cost = price ?: 0
                availableUntil?.let { add(text(language, "cosmetic.lore.available-until", GOLD, "date" to date(language, it))) }
                val missing = if (balance != null && balance < cost) cost - balance else 0
                val priceColor = if (missing > 0) RED else GOLD
                add(
                    text(
                        language, "cosmetic.lore.price", priceColor,
                        "price" to Funken.formatNumber(cost, language), "euro" to literal(euroHint(language, cost), GRAY),
                    )
                )
                if (missing > 0) {
                    add(text(language, "cosmetic.lore.missing", RED, "missing" to Funken.formatNumber(missing, language)))
                    add(text(language, CLICK_SHOP_LINK, YELLOW))
                } else {
                    add(text(language, "cosmetic.lore.click-to-buy", YELLOW))
                }
            }

            EntryState.PLAYTIME -> {
                val required = requiredHours ?: 0
                if (currentHours != null) {
                    val progress = PlaytimeProgress(currentHours, required)
                    add(keyValue(language, "cosmetic.lore.progress", "progress", hours(language, progress)))
                    add(progressBar(progress))
                } else {
                    val hours = plain(language, "cosmetic.lore.required-hours", "hours" to Funken.formatNumber(required.toLong(), language))
                    add(keyValue(language, "cosmetic.lore.required", "hours", hours))
                }
                add(text(language, "cosmetic.lore.auto-unlock", GRAY))
            }

            EntryState.PREMIUM -> {
                add(text(language, PREMIUM_AVAILABLE, GOLD))
                add(text(language, CLICK_SHOP_LINK, YELLOW))
            }

            EntryState.GRANT_ONLY -> add(
                unlockHint?.takeIf { it.isNotBlank() }?.let { literal(it, GRAY) }
                    ?: text(language, if (trophy) "cosmetic.lore.granted-at-events" else "cosmetic.lore.not-purchasable", GRAY)
            )

            EntryState.DISABLED -> {
                add(text(language, "cosmetic.lore.disabled", RED))
                if (owned) add(text(language, "cosmetic.lore.still-owned", GRAY))
            }

            EntryState.NOT_AVAILABLE -> when (saleWindow) {
                SaleWindow.NOT_YET -> add(
                    availableFrom?.let { text(language, "cosmetic.lore.available-from", RED, "date" to date(language, it)) }
                        ?: text(language, "cosmetic.lore.not-yet-available", RED)
                )

                SaleWindow.OVER -> add(text(language, "cosmetic.lore.no-longer-available", RED))
                SaleWindow.OPEN -> add(text(language, "cosmetic.lore.not-available-for-you", RED))
            }

            EntryState.WORN, EntryState.OWNED, EntryState.HIDDEN -> Unit
        }
    }

    // ------------------------------------------------------------------ variants

    /**
     * Everything the tooltip of the base or a variant in the variants view needs.
     *
     * @property keepsColor whether selecting it keeps the player's chosen colour
     */
    data class VariantLore(
        val base: Boolean,
        val baseName: String,
        val tintable: Boolean,
        val description: String,
        val state: VariantState,
        val color: CosmeticColor? = null,
        val keepsColor: Boolean = false,
        val price: Long? = null,
        val balance: Long? = null,
        val requiredHours: Int? = null,
        val currentHours: Int? = null,
        val unlockHint: String? = null,
        val saleWindow: SaleWindow = SaleWindow.OPEN,
        val availableFrom: Instant? = null,
        val availableUntil: Instant? = null,
    )

    fun variantLore(language: String, variant: VariantLore): List<Component> = buildList {
        val kind = when {
            variant.base && variant.tintable -> "cosmetic.lore.base-tintable"
            variant.base -> BASE
            variant.tintable -> "cosmetic.lore.variant-tintable"
            else -> "cosmetic.lore.variant-not-tintable"
        }
        add(text(language, kind, GRAY))
        if (variant.description.isNotBlank()) add(literal(variant.description, GRAY))
        variant.color?.let { add(colorLine(language, it)) }
        if (variant.keepsColor && variant.state == VariantState.UNLOCKED) add(text(language, "cosmetic.lore.keeps-color", GRAY))
        add(Component.empty())

        when (variant.state) {
            VariantState.SELECTED -> {
                add(text(language, "cosmetic.lore.selected-mark", GREEN))
                if (variant.tintable) add(text(language, "cosmetic.lore.dye-below", YELLOW))
            }

            VariantState.UNLOCKED -> add(text(language, "cosmetic.lore.click-to-select", YELLOW))
            VariantState.BASE_LOCKED -> add(text(language, "cosmetic.lore.unlock-base-first", RED, "name" to variant.baseName))
            else -> addAll(
                lockedLines(language, variant.state.toEntryState(), variant.price, variant.balance, variant.requiredHours,
                    variant.currentHours, variant.unlockHint, variant.saleWindow, variant.availableFrom, variant.availableUntil)
            )
        }
    }

    private fun VariantState.toEntryState(): EntryState = when (this) {
        VariantState.SELECTED -> EntryState.WORN
        VariantState.UNLOCKED -> EntryState.OWNED
        VariantState.PURCHASABLE -> EntryState.PURCHASABLE
        VariantState.PLAYTIME -> EntryState.PLAYTIME
        VariantState.PREMIUM -> EntryState.PREMIUM
        VariantState.GRANT_ONLY -> EntryState.GRANT_ONLY
        VariantState.DISABLED -> EntryState.DISABLED
        VariantState.BASE_LOCKED, VariantState.NOT_AVAILABLE -> EntryState.NOT_AVAILABLE
        VariantState.HIDDEN -> EntryState.HIDDEN
    }

    // ------------------------------------------------------------------ trophies

    /**
     * Lore of a trophy in the trophies view; [selected] whether it is shown, by the viewer
     * themselves ([selectedBy] `null`) or by the player [selectedBy].
     */
    fun trophyLore(
        language: String,
        rarity: CosmeticRarity,
        description: String,
        unlockedAt: Instant,
        selected: Boolean,
        selectedBy: String?,
    ): List<Component> = buildList {
        add(rarityLine(language, rarity, UnlockType.GRANT, trophy = true))
        if (description.isNotBlank()) add(literal(description, GRAY))
        add(Component.empty())
        add(keyValue(language, "cosmetic.lore.received-at", "date", date(language, unlockedAt)))
        if (selected) {
            add(
                if (selectedBy == null) text(language, "cosmetic.lore.selected-by-you", GREEN)
                else text(language, "cosmetic.lore.selected-by", GREEN, "player" to selectedBy)
            )
        }
    }

    // ------------------------------------------------------------------ outfits

    /** One item of an outfit as its tooltip lists it. */
    data class OutfitLine(val slot: CosmeticSlot, val name: String, val variantName: String? = null, val color: CosmeticColor? = null)

    /** `Kopf: Kochmütze · Hoch ■` */
    fun outfitLine(language: String, line: OutfitLine): Component {
        val item = literal(if (line.variantName != null) "${line.name} · ${line.variantName}" else line.name, WHITE)
        val builder = Component.text().append(text(language, "cosmetic.lore.outfit-line", GRAY, "slot" to slotName(language, line.slot), "item" to item))
        line.color?.let { builder.append(literal(" ■", TextColor.color(it.rgb))) }
        return builder.build()
    }

    fun outfitLore(language: String, lines: List<OutfitLine>): List<Component> = buildList {
        if (lines.isEmpty()) add(text(language, "cosmetic.lore.empty", GRAY)) else lines.forEach { add(outfitLine(language, it)) }
        add(Component.empty())
        add(text(language, "cosmetic.lore.outfit-left-click", YELLOW))
        add(text(language, "cosmetic.lore.outfit-right-click", YELLOW))
    }

    fun newOutfitLore(language: String): List<Component> = listOf(
        text(language, "cosmetic.lore.new-outfit-1", GRAY),
        text(language, "cosmetic.lore.new-outfit-2", GRAY),
    )

    fun lockedOutfitLore(language: String): List<Component> = listOf(text(language, PREMIUM_AVAILABLE, GOLD), text(language, CLICK_SHOP_LINK, YELLOW))

    /** The name a new outfit at [position] (0-based) is offered with. */
    fun defaultOutfitName(language: String, position: Int): String = plain(language, "cosmetic.dialog.outfit-default-name", "number" to position + 1)

    /** "Outfit angezogen." or "Outfit angezogen. Übersprungen: A, B (nicht verfügbar)." */
    fun outfitApplied(language: String, outfitName: String, skippedNames: List<String>): Component {
        val builder = Component.text()
            .append(chatPrefix(language))
            .append(text(language, "cosmetic.chat.outfit-applied", GREEN, "name" to literal(outfitName, WHITE)))
        if (skippedNames.isNotEmpty()) {
            builder.append(literal(" ", GRAY))
                .append(text(language, "cosmetic.chat.outfit-skipped", GRAY, "names" to literal(skippedNames.joinToString(", "), WHITE)))
        }
        return builder.build()
    }

    // ------------------------------------------------------------------ emotes

    fun emoteLore(
        language: String,
        description: String,
        rarity: CosmeticRarity,
        unlockType: UnlockType,
        lockedLines: List<Component>,
        usable: Boolean,
    ): List<Component> = buildList {
        add(rarityLine(language, rarity, unlockType, trophy = false))
        if (description.isNotBlank()) add(literal(description, GRAY))
        add(Component.empty())
        if (usable) add(text(language, "cosmetic.lore.click-to-play", YELLOW)) else addAll(lockedLines)
    }

    // ------------------------------------------------------------------ dialogs

    fun purchaseTitle(language: String, name: String) = plain(language, "cosmetic.dialog.purchase-title", "name" to name)

    fun colorTitle(language: String, name: String) = plain(language, "cosmetic.dialog.color-title", "name" to name)

    fun petTitle(language: String, name: String) = plain(language, "cosmetic.dialog.pet-title", "name" to name)

    fun deleteOutfitQuestion(language: String, name: String) = plain(language, "cosmetic.dialog.delete-outfit-question", "name" to name)

    fun renameOutfitTitle(language: String, name: String) = plain(language, "cosmetic.dialog.rename-outfit-title", "name" to name)

    /** `Gewöhnlich · Kopf` and the description below. */
    fun purchaseSubtitle(language: String, rarity: CosmeticRarity, slot: CosmeticSlot, description: String): Component {
        val builder = Component.text().append(literal("${rarityName(language, rarity)} · ${slotName(language, slot)}", GRAY))
        if (description.isNotBlank()) builder.appendNewline().append(literal(description, WHITE))
        return builder.build()
    }

    private fun tableLine(language: String, key: String, value: Component) = text(language, key, GRAY, "value" to value)

    /** Price, balance and the balance afterwards. */
    fun purchaseTable(language: String, price: Long, balance: Long): Component = Component.text()
        .append(tableLine(language, "cosmetic.dialog.price", literal("${sparks(language, price)} ${euroHint(language, price)}", GOLD))).appendNewline()
        .append(tableLine(language, "cosmetic.dialog.balance", literal(sparks(language, balance), WHITE))).appendNewline()
        .append(tableLine(language, "cosmetic.dialog.after", literal(sparks(language, balance - price), WHITE)))
        .build()

    /** Price, balance and what is missing. */
    fun insufficientTable(language: String, price: Long, balance: Long): Component = Component.text()
        .append(tableLine(language, "cosmetic.dialog.price", literal(sparks(language, price), GOLD))).appendNewline()
        .append(tableLine(language, "cosmetic.dialog.balance", literal(sparks(language, balance), WHITE))).appendNewline()
        .append(tableLine(language, "cosmetic.dialog.missing", literal(sparks(language, (price - balance).coerceAtLeast(0)), RED)))
        .build()

    // ------------------------------------------------------------------ chat

    /** A short success line in the wardrobe's style ([key], e.g. "Farbe gespeichert."). */
    fun success(language: String, key: String): Component = Component.text()
        .append(chatPrefix(language))
        .append(text(language, key, GREEN))
        .build()
}
