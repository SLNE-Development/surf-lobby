package dev.slne.surf.lobby.core.client.cosmetic.menu

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.currency.Funken
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The German texts of the wardrobe menus and dialogs (spec 7.8, GUI canvas) and the pure builders
 * of their tooltips. Everything here is free of server state so it can be unit tested.
 */
object CosmeticMenuTexts {

    /**
     * Link sent for "Funken" and the premium shop. PLACEHOLDER: there is no shop URL in the lobby
     * config yet; replace this constant (or move it into `LobbyConfig`) before going live.
     */
    const val SHOP_URL = "https://shop.example.com"

    const val SPARK = "✦"
    const val NOTHING = "nichts"

    val GRAY: TextColor = NamedTextColor.GRAY
    val DARK_GRAY: TextColor = NamedTextColor.DARK_GRAY
    val WHITE: TextColor = NamedTextColor.WHITE
    val GREEN: TextColor = NamedTextColor.GREEN
    val YELLOW: TextColor = NamedTextColor.YELLOW
    val RED: TextColor = NamedTextColor.RED
    val GOLD: TextColor = NamedTextColor.GOLD

    private val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Berlin"))

    // ------------------------------------------------------------------ slots

    /** The German name of [slot] (category names of the main menu). */
    fun slotName(slot: CosmeticSlot): String = when (slot) {
        CosmeticSlot.HEAD -> "Kopf"
        CosmeticSlot.CHEST -> "Brust"
        CosmeticSlot.LEGS -> "Beine"
        CosmeticSlot.FEET -> "Füße"
        CosmeticSlot.BACK -> "Rücken"
        CosmeticSlot.TITLE -> "Titel"
        CosmeticSlot.TROPHY -> "Trophäen"
        CosmeticSlot.BALLOON -> "Ballon"
        CosmeticSlot.PET -> "Haustier"
        CosmeticSlot.PARTICLE -> "Partikel"
        CosmeticSlot.GROUND -> "Boden"
        CosmeticSlot.TRAIL -> "Spur"
        CosmeticSlot.JUMP -> "Sprung"
        CosmeticSlot.ARRIVAL -> "Ankunft"
        CosmeticSlot.GADGET -> "Gadget"
        CosmeticSlot.EMOTE -> "Emotes"
    }

    /** The short description under a category's name. */
    fun slotDescription(slot: CosmeticSlot): String = when (slot) {
        CosmeticSlot.HEAD -> "Hüte, Mützen, Kronen"
        CosmeticSlot.CHEST -> "Jacken, Hoodies, Shirts"
        CosmeticSlot.LEGS -> "Hosen und Röcke"
        CosmeticSlot.FEET -> "Schuhe und Stiefel"
        CosmeticSlot.BACK -> "Flügel, Rucksäcke, Umhänge"
        CosmeticSlot.TITLE -> "Text über deinem Namen"
        CosmeticSlot.TROPHY -> "Deine Auszeichnungen"
        CosmeticSlot.BALLOON -> "Schwebt an einer Leine über dir"
        CosmeticSlot.PET -> "Begleiter, die dir folgen"
        CosmeticSlot.PARTICLE -> "Effekte um dich herum"
        CosmeticSlot.GROUND -> "Effekte unter deinen Füßen"
        CosmeticSlot.TRAIL -> "Effekte hinter dir beim Laufen"
        CosmeticSlot.JUMP -> "Effekte beim Springen"
        CosmeticSlot.ARRIVAL -> "Effekt, wenn du die Lobby betrittst"
        CosmeticSlot.GADGET -> "Spielzeug für deine Hotbar"
        CosmeticSlot.EMOTE -> "Sprechblasen über deinem Kopf"
    }

    /** The German names of [CosmeticColors.SWATCHES][dev.slne.surf.lobby.core.client.cosmetic.color.CosmeticColors.SWATCHES] by hex. */
    private val colorNames = mapOf(
        "#FFFFFF" to "Weiß", "#9D9D97" to "Hellgrau", "#1D1D21" to "Schwarz", "#B02E26" to "Rot",
        "#F9801D" to "Orange", "#FED83D" to "Gelb", "#80C71F" to "Hellgrün", "#5E7C16" to "Grün",
        "#3AB3DA" to "Hellblau", "#3C44AA" to "Blau", "#8932B8" to "Violett", "#F38BAA" to "Rosa",
    )

    /** The name of a swatch, or its hex code. */
    fun colorName(color: CosmeticColor): String = colorNames[color.toHex()] ?: color.toHex()

    // ------------------------------------------------------------------ formatting

    /** `✦ 1.250` */
    fun sparks(funken: Long): String = "$SPARK ${Funken.formatNumber(funken)}"

    /** `(≈ 2,50 €)` */
    fun euroHint(funken: Long): String = "(≈ ${Funken.formatEuro(funken)})"

    /** `734 / 1.000 h` */
    fun hours(progress: PlaytimeProgress): String =
        "${Funken.formatNumber(progress.currentHours.toLong())} / ${Funken.formatNumber(progress.requiredHours.toLong())} h"

    fun date(instant: Instant): String = dateFormat.format(instant)

    /** `Garderobe · 87/160 gesammelt` */
    fun wardrobeTitle(progress: Progress): String = "Garderobe · ${progress.collected}/${progress.total} gesammelt"

    /** `Kopf · 7/18 · Seite 1/2` */
    fun categoryTitle(slot: CosmeticSlot, progress: Progress, page: Int, pages: Int): String =
        "${slotName(slot)} · ${progress.collected}/${progress.total} · Seite ${page + 1}/$pages"

    /** `Kochmütze › Varianten (2/4)` */
    fun variantsTitle(name: String, progress: Progress): String = "$name › Varianten (${progress.collected}/${progress.total})"

    /** `Outfits (2/3)` */
    fun outfitsTitle(saved: Int, max: Int): String = "Outfits ($saved/$max)"

    /** `Trophäen von Steffi (5)` / `Deine Trophäen (5)` */
    fun trophiesTitle(targetName: String, own: Boolean, count: Int): String =
        if (own) "Deine Trophäen ($count)" else "Trophäen von $targetName ($count)"

    fun noTrophies(targetName: String, own: Boolean): String =
        if (own) "Du hast noch keine Trophäen" else "$targetName hat noch keine Trophäen"

    const val EMOTES_TITLE = "Emotes"

    // ------------------------------------------------------------------ labels

    const val CLICK_TO_OPEN = "Klicken zum Öffnen"
    const val CLICK_SHOP_LINK = "Klicken: Link zum Shop im Chat"
    const val BACK = "Zurück"
    const val CLOSE = "Schließen"
    const val NEXT_PAGE = "Nächste Seite"
    const val PREVIOUS_PAGE = "Vorherige Seite"
    const val EMOTE_WHEEL = "Emote-Rad"
    const val OUTFITS = "Outfits"
    const val PREMIUM_SHOP = "Premium-Shop"
    const val COLOR = "Färben"
    const val SETTINGS = "Einstellungen"
    const val EQUIP = "Anlegen"
    const val NEW_OUTFIT = "Neues Outfit speichern"
    const val INVALID_COLOR = "Das ist kein gültiger Farbcode. Beispiel: #FF8800"
    const val PREMIUM_AVAILABLE = "★ Mit Premium verfügbar"

    fun unequipLabel(slot: CosmeticSlot) = "${slotName(slot)} ablegen"

    fun text(text: String, color: TextColor): TextComponent = Component.text(text, color)

    private fun keyValue(key: String, value: String, valueColor: TextColor = WHITE): Component =
        Component.text().append(text(key, GRAY)).append(text(value, valueColor)).build()

    /** `Farbe: ■ #2AA198` with the square in the colour. */
    fun colorLine(color: CosmeticColor): Component = Component.text()
        .append(text("Farbe: ", GRAY))
        .append(text("■ ${color.toHex()}", TextColor.color(color.rgb)))
        .build()

    /** `▮▮▮▮▮▮▮▮▮▮ 73 %` */
    fun progressBar(progress: PlaytimeProgress): Component {
        val filled = progress.filledSegments()
        return Component.text()
            .append(text("▮".repeat(filled), GREEN))
            .append(text("▮".repeat(PlaytimeProgress.BAR_SEGMENTS - filled), DARK_GRAY))
            .append(text(" ${progress.percent} %", GREEN))
            .build()
    }

    /** The coloured name of a catalog entry. */
    fun entryName(name: String, rarity: CosmeticRarity): Component = text(name, CosmeticMessages.rarityColor(rarity))

    // ------------------------------------------------------------------ main menu

    /** Lore of a category in the main menu. */
    fun categoryLore(slot: CosmeticSlot, progress: Progress, wornName: String?): List<Component> = buildList {
        add(text(slotDescription(slot), GRAY))
        add(Component.empty())
        add(text("${progress.collected} von ${progress.total} gesammelt", GREEN))
        if (slot.equippable) add(keyValue(if (slot == CosmeticSlot.TROPHY) "Ausgewählt: " else "Getragen: ", wornName ?: NOTHING))
        add(Component.empty())
        add(text(CLICK_TO_OPEN, YELLOW))
    }

    /** Name of the balance button: `✦ 1.250 Funken`, or a placeholder while it is loading. */
    fun balanceName(balance: Long?): Component =
        if (balance == null) text("$SPARK … Funken", GOLD) else text("$SPARK ${Funken.format(balance)}", GOLD)

    fun balanceLore(): List<Component> = listOf(
        text("1 € = ${Funken.PER_EURO} Funken", GRAY),
        Component.empty(),
        text(CLICK_SHOP_LINK, YELLOW),
    )

    /** Lore of an item of the current outfit row. */
    fun wornItemLore(slot: CosmeticSlot): List<Component> = listOf(
        keyValue("Platz: ", slotName(slot)),
        Component.empty(),
        text("Klicken zum Ablegen", YELLOW),
    )

    /** The chat line with the shop link. */
    fun shopLinkMessage(): Component = Component.text()
        .append(text("$SPARK Garderobe ", GOLD))
        .append(text("| ", DARK_GRAY))
        .append(text("Funken und Premium gibt es im Shop: ", GRAY))
        .append(text(SHOP_URL, YELLOW).clickEvent(ClickEvent.openUrl(SHOP_URL)))
        .build()

    // ------------------------------------------------------------------ entries

    /**
     * Everything the tooltip of a catalog entry needs.
     *
     * @property color the colour shown (only for tintable entries the player owns)
     * @property variantCount base plus published variants; `0` or `1` hides the line
     * @property unlockedVariants how many of those are unlocked
     * @property wornVariantName "Basis" or the variant's name, shown when the entry has variants
     * @property rightClickHint what a right click does, `null` for nothing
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
        val leftClickHint: String? = null,
        val trophy: Boolean = false,
    )

    /** The rarity line: `Selten`, `Episch · Premium`, `Trophäe · Legendär`. */
    fun rarityLine(rarity: CosmeticRarity, unlockType: UnlockType, trophy: Boolean): Component {
        val name = CosmeticMessages.rarityName(rarity)
        val label = when {
            trophy -> "Trophäe · $name"
            unlockType == UnlockType.PREMIUM -> "$name · Premium"
            else -> name
        }
        return text(label, CosmeticMessages.rarityColor(rarity))
    }

    /** The lore of a catalog entry in a category. */
    fun entryLore(entry: EntryLore): List<Component> = buildList {
        add(rarityLine(entry.rarity, entry.unlockType, entry.trophy))
        if (entry.description.isNotBlank()) add(text(entry.description, GRAY))
        entry.color?.let { add(colorLine(it)) }
        if (entry.variantCount > 1) add(text("${entry.variantCount} Varianten · ${entry.unlockedVariants} freigeschaltet", GRAY))
        add(Component.empty())

        when (entry.state) {
            EntryState.WORN -> {
                add(text(if (entry.wornVariantName != null) "✔ Getragen: ${entry.wornVariantName}" else "✔ Getragen", GREEN))
                add(text(entry.leftClickHint ?: "Linksklick: Ablegen", YELLOW))
                entry.rightClickHint?.let { add(text("Rechtsklick: $it", YELLOW)) }
            }

            EntryState.OWNED -> {
                add(text(entry.leftClickHint ?: "Linksklick: Anlegen", YELLOW))
                entry.rightClickHint?.let { add(text("Rechtsklick: $it", YELLOW)) }
            }

            else -> addAll(lockedLines(entry.state, entry.price, entry.balance, entry.requiredHours, entry.currentHours,
                entry.unlockHint, entry.saleWindow, entry.availableFrom, entry.availableUntil, entry.owned, entry.trophy))
        }
    }

    /**
     * The lines of an entry (or variant) the player cannot use yet; shared by the category, the
     * variants view and the emote wheel.
     */
    fun lockedLines(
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
                availableUntil?.let { add(text("Nur bis ${date(it)} erhältlich", GOLD)) }
                val missing = if (balance != null && balance < cost) cost - balance else 0
                val priceColor = if (missing > 0) RED else GOLD
                add(Component.text().append(text("Preis: ${sparks(cost)} ", priceColor)).append(text(euroHint(cost), GRAY)).build())
                if (missing > 0) {
                    add(text("Dir fehlen ${sparks(missing)}", RED))
                    add(text(CLICK_SHOP_LINK, YELLOW))
                } else {
                    add(text("Klicken zum Kaufen", YELLOW))
                }
            }

            EntryState.PLAYTIME -> {
                val required = requiredHours ?: 0
                if (currentHours != null) {
                    val progress = PlaytimeProgress(currentHours, required)
                    add(keyValue("Fortschritt: ", hours(progress)))
                    add(progressBar(progress))
                } else {
                    add(keyValue("Benötigt: ", "${Funken.formatNumber(required.toLong())} h Spielzeit"))
                }
                add(text("Wird automatisch freigeschaltet.", GRAY))
            }

            EntryState.PREMIUM -> {
                add(text(PREMIUM_AVAILABLE, GOLD))
                add(text(CLICK_SHOP_LINK, YELLOW))
            }

            EntryState.GRANT_ONLY ->
                add(text(unlockHint?.takeIf { it.isNotBlank() } ?: if (trophy) "Wird bei Events vergeben." else "Kann nicht gekauft werden.", GRAY))

            EntryState.DISABLED -> {
                add(text("Vorübergehend deaktiviert", RED))
                if (owned) add(text("Du besitzt es weiterhin.", GRAY))
            }

            EntryState.NOT_AVAILABLE -> when (saleWindow) {
                SaleWindow.NOT_YET -> add(text(availableFrom?.let { "Erhältlich ab ${date(it)}" } ?: "Noch nicht erhältlich", RED))
                SaleWindow.OVER -> add(text("Nicht mehr erhältlich", RED))
                SaleWindow.OPEN -> add(text("Für dich gerade nicht verfügbar", RED))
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

    fun variantLore(variant: VariantLore): List<Component> = buildList {
        val kind = if (variant.base) "Basis" else "Variante"
        val tint = when {
            variant.tintable -> " · einfärbbar"
            variant.base -> ""
            else -> " · nicht einfärbbar"
        }
        add(text(kind + tint, GRAY))
        if (variant.description.isNotBlank()) add(text(variant.description, GRAY))
        variant.color?.let { add(colorLine(it)) }
        if (variant.keepsColor && variant.state == VariantState.UNLOCKED) add(text("Deine Farbe bleibt erhalten.", GRAY))
        add(Component.empty())

        when (variant.state) {
            VariantState.SELECTED -> {
                add(text("✔ Ausgewählt", GREEN))
                if (variant.tintable) add(text("Färben: Farbstoff unten", YELLOW))
            }

            VariantState.UNLOCKED -> add(text("Klicken zum Auswählen", YELLOW))
            VariantState.BASE_LOCKED -> add(text("Schalte zuerst ${variant.baseName} frei.", RED))
            else -> addAll(
                lockedLines(variant.state.toEntryState(), variant.price, variant.balance, variant.requiredHours,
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

    /** Lore of a trophy in the trophies view; [selectedBy] names who shows it, `null` if not shown. */
    fun trophyLore(rarity: CosmeticRarity, description: String, unlockedAt: Instant, selectedBy: String?): List<Component> = buildList {
        add(rarityLine(rarity, UnlockType.GRANT, trophy = true))
        if (description.isNotBlank()) add(text(description, GRAY))
        add(Component.empty())
        add(keyValue("Erhalten am ", date(unlockedAt)))
        selectedBy?.let { add(text("✔ Von $it ausgewählt", GREEN)) }
    }

    // ------------------------------------------------------------------ outfits

    /** One item of an outfit as its tooltip lists it. */
    data class OutfitLine(val slot: CosmeticSlot, val name: String, val variantName: String? = null, val color: CosmeticColor? = null)

    /** `Kopf: Kochmütze · Hoch ■` */
    fun outfitLine(line: OutfitLine): Component {
        val builder = Component.text()
            .append(text("${slotName(line.slot)}: ", GRAY))
            .append(text(if (line.variantName != null) "${line.name} · ${line.variantName}" else line.name, WHITE))
        line.color?.let { builder.append(text(" ■", TextColor.color(it.rgb))) }
        return builder.build()
    }

    fun outfitLore(lines: List<OutfitLine>): List<Component> = buildList {
        if (lines.isEmpty()) add(text("Leer", GRAY)) else lines.forEach { add(outfitLine(it)) }
        add(Component.empty())
        add(text("Linksklick: Anziehen", YELLOW))
        add(text("Rechtsklick: Überschreiben, Umbenennen, Löschen", YELLOW))
    }

    fun newOutfitLore(): List<Component> = listOf(
        text("Speichert alles, was du gerade trägst,", GRAY),
        text("mit Variante und Farbe.", GRAY),
    )

    fun lockedOutfitLore(): List<Component> = listOf(text(PREMIUM_AVAILABLE, GOLD), text(CLICK_SHOP_LINK, YELLOW))

    /** "Outfit angezogen." or "Outfit angezogen. Übersprungen: A, B (nicht verfügbar)." */
    fun outfitApplied(outfitName: String, skippedNames: List<String>): Component {
        val builder = Component.text()
            .append(text("$SPARK Garderobe ", GOLD))
            .append(text("| ", DARK_GRAY))
            .append(text("Outfit ", GREEN))
            .append(text(outfitName, WHITE))
            .append(text(" angezogen.", GREEN))
        if (skippedNames.isNotEmpty()) {
            builder.append(text(" Übersprungen: ", GRAY))
                .append(text(skippedNames.joinToString(", "), WHITE))
                .append(text(" (nicht verfügbar).", GRAY))
        }
        return builder.build()
    }

    // ------------------------------------------------------------------ emotes

    fun emoteLore(description: String, rarity: CosmeticRarity, unlockType: UnlockType, lockedLines: List<Component>, usable: Boolean): List<Component> = buildList {
        add(rarityLine(rarity, unlockType, trophy = false))
        if (description.isNotBlank()) add(text(description, GRAY))
        add(Component.empty())
        if (usable) add(text("Klicken zum Abspielen", YELLOW)) else addAll(lockedLines)
    }

    // ------------------------------------------------------------------ dialogs

    const val BUY = "Kaufen"
    const val CANCEL = "Abbrechen"
    const val SAVE = "Speichern"
    const val TO_SHOP = "Zum Shop"
    const val EQUIP_NOW = "Direkt ausrüsten"
    const val NOT_ENOUGH_FUNKEN = "Nicht genug Funken"
    const val SHOP_RATE_HINT = "Funken gibt es im Shop zum festen Kurs von 1 € = 100 Funken."
    const val HEX_LABEL = "Hex-Farbcode"
    const val QUICK_PICK = "Schnellauswahl"
    const val RECENT = "Zuletzt benutzt"
    const val APPLY = "Übernehmen"
    const val DEFAULT_COLOR = "Standardfarbe"
    const val BEFORE = "Vorher"
    const val PREVIEW = "Vorschau"
    const val PET_NAME_LABEL = "Name (bis 16 Zeichen)"
    const val SHOW_NAME = "Name anzeigen"
    const val BABY = "Baby"
    const val BEHAVIOR = "Verhalten"
    const val VARIANTS_BUTTON = "Varianten …"
    const val ABILITY_MISSING = "Dieses Haustier hat die Fähigkeit nicht."
    const val ABILITY_UNAVAILABLE = "Gerade nicht verfügbar."
    const val EFFECT_MODE = "Wann sichtbar"
    const val CHANGE_COLOR = "Farbe ändern …"
    const val OUTFIT_SAVE_TITLE = "Outfit speichern"
    const val OUTFIT_SAVE_BODY = "Speichert alles, was du gerade trägst, mit Variante und Farbe."
    const val OUTFIT_NAME_LABEL = "Name (bis 24 Zeichen)"
    const val OVERWRITE = "Überschreiben"
    const val RENAME = "Umbenennen"
    const val DELETE = "Löschen"

    fun purchaseTitle(name: String) = "$name kaufen?"

    fun colorTitle(name: String) = "$name färben"

    fun petTitle(name: String) = "Dein $name"

    fun deleteOutfitQuestion(name: String) = "Outfit „$name“ wirklich löschen?"

    fun renameOutfitTitle(name: String) = "Outfit „$name“ umbenennen"

    fun petBehaviorName(behavior: PetBehavior) = when (behavior) {
        PetBehavior.FOLLOW -> "Folgen"
        PetBehavior.SIT -> "Sitzen"
    }

    fun petAbilityName(ability: PetAbility) = when (ability) {
        PetAbility.TRICK -> "Trick"
        PetAbility.RIDE -> "Reiten"
        PetAbility.SHOULDER -> "Schulter"
    }

    fun effectModeName(mode: EffectMode) = when (mode) {
        EffectMode.STANDING -> "Im Stehen"
        EffectMode.WALKING -> "Beim Laufen"
        EffectMode.ALWAYS -> "Immer"
    }

    /** `Gewöhnlich · Kopf` and the description below. */
    fun purchaseSubtitle(rarity: CosmeticRarity, slot: CosmeticSlot, description: String): Component {
        val builder = Component.text().append(text("${CosmeticMessages.rarityName(rarity)} · ${slotName(slot)}", GRAY))
        if (description.isNotBlank()) builder.appendNewline().append(text(description, WHITE))
        return builder.build()
    }

    /** Price, balance and the balance afterwards. */
    fun purchaseTable(price: Long, balance: Long): Component = Component.text()
        .append(text("Preis: ", GRAY)).append(text("${sparks(price)} ${euroHint(price)}", GOLD)).appendNewline()
        .append(text("Dein Guthaben: ", GRAY)).append(text(sparks(balance), WHITE)).appendNewline()
        .append(text("Danach: ", GRAY)).append(text(sparks(balance - price), WHITE))
        .build()

    /** Price, balance and what is missing. */
    fun insufficientTable(price: Long, balance: Long): Component = Component.text()
        .append(text("Preis: ", GRAY)).append(text(sparks(price), GOLD)).appendNewline()
        .append(text("Dein Guthaben: ", GRAY)).append(text(sparks(balance), WHITE)).appendNewline()
        .append(text("Es fehlen: ", GRAY)).append(text(sparks((price - balance).coerceAtLeast(0)), RED))
        .build()

    // ------------------------------------------------------------------ chat

    /** A short success line in the wardrobe's style ("Farbe gespeichert."). */
    fun success(message: String): Component = Component.text()
        .append(text("$SPARK Garderobe ", GOLD))
        .append(text("| ", DARK_GRAY))
        .append(text(message, GREEN))
        .build()
}
