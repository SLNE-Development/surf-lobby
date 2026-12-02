package dev.slne.surf.lobby.core.client.cosmetic.message

import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticRarity
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.client.currency.Funken
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticSettingsResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.StyleResult
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import kotlin.time.Duration

/**
 * Every player-facing text of the cosmetic feature (German), so the wardrobe, commands and the
 * background services word the same situation the same way.
 */
object CosmeticMessages {
    const val WARDROBE_UNAVAILABLE = "Die Garderobe ist gerade nicht verfügbar."
    const val TROPHIES_UNAVAILABLE = "Die Trophäen sind gerade nicht verfügbar."
    const val CATALOG_NOT_LOADED = "Die Garderobe wird gerade noch geladen. Bitte versuche es gleich erneut."
    const val DISABLED_IN_PARKOUR = "Das kannst du während eines Parkours nicht benutzen."

    /** The name of [cosmetic], or of its [variant] as `Cosmetic (Variant)`. */
    fun displayName(cosmetic: Cosmetic, variant: CosmeticVariant? = null): String =
        if (variant == null) cosmetic.name else "${cosmetic.name} (${variant.name})"

    /** German name of [rarity]. */
    fun rarityName(rarity: CosmeticRarity): String = when (rarity) {
        CosmeticRarity.COMMON -> "Gewöhnlich"
        CosmeticRarity.RARE -> "Selten"
        CosmeticRarity.EPIC -> "Episch"
        CosmeticRarity.LEGENDARY -> "Legendär"
    }

    /** The colour names of [rarity] are shown in. */
    fun rarityColor(rarity: CosmeticRarity): TextColor = when (rarity) {
        CosmeticRarity.COMMON -> NamedTextColor.GRAY
        CosmeticRarity.RARE -> TextColor.color(0x55AAFF)
        CosmeticRarity.EPIC -> TextColor.color(0xAA55FF)
        CosmeticRarity.LEGENDARY -> TextColor.color(0xFFAA00)
    }

    /** "Dein <Name> wurde abgelegt, weil er gerade nicht verfügbar ist." */
    fun unequippedUnavailable(name: String): Component = buildText {
        appendInfoPrefix()
        info("Dein ")
        variableValue(name)
        info(" wurde abgelegt, weil er gerade nicht verfügbar ist.")
    }

    /** "Freigeschaltet: <Name> für <n> Stunden Spielzeit!" */
    fun unlockedByPlaytime(name: String, hours: Int): Component = buildText {
        appendSuccessPrefix()
        success("Freigeschaltet: ")
        variableValue(name)
        success(" für ")
        variableValue(hours.toString())
        success(if (hours == 1) " Stunde Spielzeit!" else " Stunden Spielzeit!")
    }

    /** "Freigeschaltet: <Name>!" (grants by admins, events, other plugins). */
    fun unlocked(name: String): Component = buildText {
        appendSuccessPrefix()
        success("Freigeschaltet: ")
        variableValue(name)
        success("!")
    }

    /** A trophy was given to the player. */
    fun trophyReceived(name: String): Component = buildText {
        appendSuccessPrefix()
        success("Du hast die Trophäe ")
        variableValue(name)
        success(" erhalten!")
    }

    /** A successful purchase. */
    fun purchased(name: String, price: Long): Component = buildText {
        appendSuccessPrefix()
        success("Du hast ")
        variableValue(name)
        success(" für ")
        variableValue(Funken.format(price))
        success(" gekauft!")
    }

    /** The message for [result] of buying [name]. */
    fun purchaseResult(result: PurchaseResult, name: String): Component = when (result) {
        is PurchaseResult.Purchased -> purchased(name, result.price)
        is PurchaseResult.UnknownCosmetic, is PurchaseResult.UnknownVariant -> error("Diesen Gegenstand gibt es nicht.")
        is PurchaseResult.NotForSale -> error("$name kann nicht gekauft werden.")
        is PurchaseResult.OutsideSaleWindow -> error("$name ist gerade nicht erhältlich.")
        is PurchaseResult.AlreadyOwned -> error("Du besitzt $name bereits.")
        is PurchaseResult.BaseNotOwned -> error("Dafür musst du zuerst ${CosmeticMessagesNames.base(name)} besitzen.")
        is PurchaseResult.AlreadyPending -> error("Dein Kauf von $name wird noch bearbeitet.")
        is PurchaseResult.NoPermission -> error("Du darfst $name nicht benutzen.")
        is PurchaseResult.InsufficientFunds -> buildText {
            appendErrorPrefix()
            error("Du hast nicht genug Funken. ")
            variableValue(name)
            error(" kostet ")
            variableValue(Funken.format(result.price))
            error(".")
        }

        PurchaseResult.CurrencyUnavailable -> error("Funken sind auf diesem Server gerade nicht verfügbar. Bitte versuche es später erneut.")
        is PurchaseResult.Failed -> error("Der Kauf von $name ist fehlgeschlagen. Dir wurde nichts abgebucht.")
    }

    /** The message for a failed equip (`null` for [EquipResult.Equipped] / [EquipResult.Unequipped]). */
    fun equipFailure(result: EquipResult, name: String): Component? = when (result) {
        is EquipResult.Equipped, is EquipResult.Unequipped -> null
        is EquipResult.UnknownCosmetic -> error("Diesen Gegenstand gibt es nicht.")
        is EquipResult.NotEquippable -> error("$name kann nicht angelegt werden.")
        is EquipResult.WrongSlot -> error("$name gehört nicht in diesen Platz.")
        is EquipResult.Inactive -> error("$name ist gerade nicht verfügbar.")
        is EquipResult.NotOwned -> error("Du besitzt $name noch nicht.")
        is EquipResult.NoPermission -> error("Du darfst $name nicht benutzen.")
    }

    /** The message for a failed style change (`null` for [StyleResult.Saved]). */
    fun styleFailure(result: StyleResult): Component? = when (result) {
        is StyleResult.Saved -> null
        is StyleResult.UnknownCosmetic, is StyleResult.UnknownVariant -> error("Diese Variante gibt es nicht.")
        is StyleResult.Inactive -> error("Diese Variante ist gerade nicht verfügbar.")
        is StyleResult.NotOwned -> error("Du besitzt diese Variante noch nicht.")
        is StyleResult.NotTintable -> error("Dieser Gegenstand kann nicht gefärbt werden.")
    }

    /** The message for failed pet or effect settings (`null` for [CosmeticSettingsResult.Saved]). */
    fun settingsFailure(result: CosmeticSettingsResult): Component? = when (result) {
        CosmeticSettingsResult.Saved -> null
        is CosmeticSettingsResult.UnknownCosmetic, is CosmeticSettingsResult.WrongSlot -> error("Diese Einstellung gibt es nicht.")
        is CosmeticSettingsResult.NotOwned -> error("Du besitzt diesen Gegenstand noch nicht.")
        is CosmeticSettingsResult.InvalidName -> error("Der Name muss 1 bis 16 Zeichen lang sein.")
        is CosmeticSettingsResult.BabyNotSupported -> error("Dieses Haustier gibt es nicht als Baby.")
    }

    /** The message for a saved or rejected outfit. */
    fun outfitSaveResult(result: OutfitSaveResult): Component = when (result) {
        is OutfitSaveResult.Saved -> buildText {
            appendSuccessPrefix()
            success("Das Outfit ")
            variableValue(result.outfit.name)
            success(" wurde gespeichert.")
        }

        is OutfitSaveResult.PositionOutOfRange -> error("Du hast keinen freien Outfit-Platz mehr.")
        is OutfitSaveResult.InvalidName -> error("Der Name muss 1 bis 24 Zeichen lang sein.")
        is OutfitSaveResult.DuplicateSlot, is OutfitSaveResult.NotEquippable,
        is OutfitSaveResult.UnknownCosmetic, is OutfitSaveResult.WrongSlot,
            -> error("Das Outfit konnte nicht gespeichert werden.")
    }

    /** An outfit was applied; [skipped] items were not usable. */
    fun outfitApplied(name: String, skipped: Int): Component = buildText {
        appendSuccessPrefix()
        success("Das Outfit ")
        variableValue(name)
        success(" wurde angelegt.")
        if (skipped > 0) {
            appendSpace()
            info(if (skipped == 1) "1 Gegenstand ist gerade nicht verfügbar." else "$skipped Gegenstände sind gerade nicht verfügbar.")
        }
    }

    fun outfitDeleted(name: String): Component = buildText {
        appendSuccessPrefix()
        success("Das Outfit ")
        variableValue(name)
        success(" wurde gelöscht.")
    }

    /** A gadget or emote is still cooling down. */
    fun cooldown(remaining: Duration): Component = buildText {
        appendErrorPrefix()
        error("Bitte warte noch ")
        variableValue(formatSeconds(remaining))
        error(".")
    }

    fun unknownEmote(input: String): Component = buildText {
        appendErrorPrefix()
        error("Das Emote ")
        variableValue(input)
        error(" gibt es nicht.")
    }

    // ------------------------------------------------------------------ admin

    fun grantResult(result: GrantResult, playerName: String, name: String): Component = when (result) {
        is GrantResult.Granted -> buildText {
            appendSuccessPrefix()
            variableValue(playerName)
            success(" hat ")
            variableValue(name)
            success(" erhalten.")
        }

        is GrantResult.AlreadyOwned -> error("$playerName besitzt $name bereits.")
        is GrantResult.UnknownCosmetic -> error("Den Gegenstand ${result.cosmeticId} gibt es nicht.")
        is GrantResult.UnknownVariant -> error("Die Variante ${result.variantKey} von ${result.cosmeticId} gibt es nicht.")
        is GrantResult.WrongSlot ->
            if (result.requiredSlot == CosmeticSlot.TROPHY) notATrophy(result.cosmeticId)
            else error("$name gehört nicht in diesen Platz.")
        is GrantResult.NotGrantable -> error("$name ist ${if (result.unlockType.name == "FREE") "kostenlos" else "ein Premium-Gegenstand"} und kann nicht vergeben werden.")
    }

    fun revokeResult(removed: Boolean, playerName: String, name: String): Component =
        if (removed) {
            buildText {
                appendSuccessPrefix()
                variableValue(playerName)
                success(" besitzt ")
                variableValue(name)
                success(" nicht mehr.")
            }
        } else {
            error("$playerName besitzt $name nicht.")
        }

    fun notATrophy(cosmeticId: String): Component = error("$cosmeticId ist keine Trophäe.")

    fun unknownCosmetic(cosmeticId: String): Component = error("Den Gegenstand $cosmeticId gibt es nicht.")

    /** `/surflobby cosmetic reload` announced the change to [servers] lobby servers. */
    fun catalogReloadRequested(cosmeticId: String?, servers: Long): Component = buildText {
        appendSuccessPrefix()
        if (cosmeticId == null) success("Der Katalog") else {
            success("Der Eintrag ")
            variableValue(cosmeticId)
        }
        success(" wird auf ")
        variableValue(servers.toString())
        success(if (servers == 1L) " Server neu geladen." else " Servern neu geladen.")
    }

    /** The catalog channel was not reachable; only this server reloaded. */
    fun catalogReloadedLocally(cosmeticId: String?): Component = buildText {
        appendInfoPrefix()
        info(if (cosmeticId == null) "Der Katalog" else "Der Eintrag $cosmeticId")
        info(" wurde nur auf diesem Server neu geladen (Redis nicht erreichbar).")
    }

    /** `5s`, `1m 05s`. */
    fun formatSeconds(duration: Duration): String {
        val seconds = duration.inWholeMilliseconds.let { (it + 999) / 1000 }
        return if (seconds < 60) "${seconds}s" else "${seconds / 60}m ${(seconds % 60).toString().padStart(2, '0')}s"
    }

    fun error(text: String): Component = buildText {
        appendErrorPrefix()
        error(text)
    }
}

/** Helpers for texts that refer to the base of a `Cosmetic (Variant)` name. */
internal object CosmeticMessagesNames {
    /** `Kochmütze (Gold)` -> `Kochmütze`. */
    fun base(name: String): String = name.substringBefore(" (").ifBlank { name }
}
