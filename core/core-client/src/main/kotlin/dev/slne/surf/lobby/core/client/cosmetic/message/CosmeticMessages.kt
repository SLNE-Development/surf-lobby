package dev.slne.surf.lobby.core.client.cosmetic.message

import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticRarity
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticSettingsResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.StyleResult
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import kotlin.time.Duration

/**
 * Every chat message of the cosmetic feature (keys of the `cosmetic` translations), rendered in
 * the language of the receiver, so the wardrobe, commands and the background services word the
 * same situation the same way.
 */
object CosmeticMessages {
    const val WARDROBE_UNAVAILABLE = "cosmetic.error.wardrobe-unavailable"
    const val TROPHIES_UNAVAILABLE = "cosmetic.error.trophies-unavailable"
    const val CATALOG_NOT_LOADED = "cosmetic.error.catalog-not-loaded"
    const val DISABLED_IN_PARKOUR = "cosmetic.error.disabled-in-parkour"
    const val EMOTES_UNAVAILABLE = "cosmetic.error.emotes-unavailable"
    const val OUTFIT_GONE = "cosmetic.error.outfit-gone"
    private const val UNKNOWN_ITEM = "cosmetic.error.unknown-item"

    /** The name of [cosmetic] in [language], or of its [variant] as `Cosmetic (Variant)`. */
    fun displayName(language: String, cosmetic: Cosmetic, variant: CosmeticVariant? = null): String =
        if (variant == null) cosmetic.displayName(language)
        else "${cosmetic.displayName(language)} (${variant.displayName(language)})"

    /** The colour names of [rarity] are shown in. */
    fun rarityColor(rarity: CosmeticRarity): TextColor = when (rarity) {
        CosmeticRarity.COMMON -> NamedTextColor.GRAY
        CosmeticRarity.RARE -> TextColor.color(0x55AAFF)
        CosmeticRarity.EPIC -> TextColor.color(0xAA55FF)
        CosmeticRarity.LEGENDARY -> TextColor.color(0xFFAA00)
    }

    /** "Dein <Name> wurde abgelegt, weil er gerade nicht verfügbar ist." */
    fun unequippedUnavailable(receiver: Audience, name: String): Component =
        receiver.translate("cosmetic.unlock.unequipped-unavailable", "name" to name)

    /** "Freigeschaltet: <Name> für <n> Stunden Spielzeit!" */
    fun unlockedByPlaytime(receiver: Audience, name: String, hours: Int): Component =
        receiver.translate("cosmetic.unlock.playtime", "name" to name, "hours" to hours)

    /** "Freigeschaltet: <Name>!" (grants by admins, events, other plugins). */
    fun unlocked(receiver: Audience, name: String): Component = receiver.translate("cosmetic.unlock.unlocked", "name" to name)

    /** A trophy was given to the player. */
    fun trophyReceived(receiver: Audience, name: String): Component = receiver.translate("cosmetic.unlock.trophy", "name" to name)

    /** The message for [result] of buying [name]. */
    fun purchaseResult(receiver: Audience, result: PurchaseResult, name: String): Component = when (result) {
        is PurchaseResult.Purchased -> receiver.translate("cosmetic.purchase.purchased", "name" to name, "price" to result.price)
        is PurchaseResult.UnknownCosmetic, is PurchaseResult.UnknownVariant -> receiver.translate(UNKNOWN_ITEM)
        is PurchaseResult.NotForSale -> receiver.translate("cosmetic.purchase.not-for-sale", "name" to name)
        is PurchaseResult.OutsideSaleWindow -> receiver.translate("cosmetic.purchase.outside-sale-window", "name" to name)
        is PurchaseResult.AlreadyOwned -> receiver.translate("cosmetic.purchase.already-owned", "name" to name)
        is PurchaseResult.BaseNotOwned -> receiver.translate("cosmetic.purchase.base-not-owned", "base" to CosmeticMessagesNames.base(name))
        is PurchaseResult.AlreadyPending -> receiver.translate("cosmetic.purchase.pending", "name" to name)
        is PurchaseResult.NoPermission -> receiver.translate("cosmetic.error.no-permission", "name" to name)
        is PurchaseResult.InsufficientFunds -> receiver.translate("cosmetic.purchase.insufficient-funds", "name" to name, "price" to result.price)
        PurchaseResult.CurrencyUnavailable -> receiver.translate("cosmetic.purchase.currency-unavailable")
        is PurchaseResult.Failed -> receiver.translate("cosmetic.purchase.failed", "name" to name)
    }

    /** The message for a failed equip (`null` for [EquipResult.Equipped] / [EquipResult.Unequipped]). */
    fun equipFailure(receiver: Audience, result: EquipResult, name: String): Component? = when (result) {
        is EquipResult.Equipped, is EquipResult.Unequipped -> null
        is EquipResult.UnknownCosmetic -> receiver.translate(UNKNOWN_ITEM)
        is EquipResult.NotEquippable -> receiver.translate("cosmetic.equip.not-equippable", "name" to name)
        is EquipResult.WrongSlot -> receiver.translate("cosmetic.equip.wrong-slot", "name" to name)
        is EquipResult.Inactive -> receiver.translate("cosmetic.equip.inactive", "name" to name)
        is EquipResult.NotOwned -> receiver.translate("cosmetic.equip.not-owned", "name" to name)
        is EquipResult.NoPermission -> receiver.translate("cosmetic.error.no-permission", "name" to name)
    }

    /** The message for a failed style change (`null` for [StyleResult.Saved]). */
    fun styleFailure(receiver: Audience, result: StyleResult): Component? = when (result) {
        is StyleResult.Saved -> null
        is StyleResult.UnknownCosmetic, is StyleResult.UnknownVariant -> receiver.translate("cosmetic.style.unknown-variant")
        is StyleResult.Inactive -> receiver.translate("cosmetic.style.inactive")
        is StyleResult.NotOwned -> receiver.translate("cosmetic.style.not-owned")
        is StyleResult.NotTintable -> receiver.translate("cosmetic.style.not-tintable")
    }

    /** The message for failed pet or effect settings (`null` for [CosmeticSettingsResult.Saved]). */
    fun settingsFailure(receiver: Audience, result: CosmeticSettingsResult): Component? = when (result) {
        CosmeticSettingsResult.Saved -> null
        is CosmeticSettingsResult.UnknownCosmetic, is CosmeticSettingsResult.WrongSlot -> receiver.translate("cosmetic.settings.unknown")
        is CosmeticSettingsResult.NotOwned -> receiver.translate("cosmetic.settings.not-owned")
        is CosmeticSettingsResult.InvalidName -> receiver.translate("cosmetic.settings.invalid-name")
        is CosmeticSettingsResult.BabyNotSupported -> receiver.translate("cosmetic.settings.baby-not-supported")
    }

    /** The message for a saved or rejected outfit. */
    fun outfitSaveResult(receiver: Audience, result: OutfitSaveResult): Component = when (result) {
        is OutfitSaveResult.Saved -> receiver.translate("cosmetic.outfit.saved", "name" to result.outfit.name)
        is OutfitSaveResult.PositionOutOfRange -> receiver.translate("cosmetic.outfit.no-free-slot")
        is OutfitSaveResult.InvalidName -> receiver.translate("cosmetic.outfit.invalid-name")
        is OutfitSaveResult.DuplicateSlot, is OutfitSaveResult.NotEquippable,
        is OutfitSaveResult.UnknownCosmetic, is OutfitSaveResult.WrongSlot,
            -> receiver.translate("cosmetic.outfit.not-saved")
    }

    fun outfitDeleted(receiver: Audience, name: String): Component = receiver.translate("cosmetic.outfit.deleted", "name" to name)

    /** A gadget or emote is still cooling down. */
    fun cooldown(receiver: Audience, remaining: Duration): Component =
        receiver.translate("cosmetic.error.cooldown", "time" to formatSeconds(remaining))

    fun unknownEmote(receiver: Audience, input: String): Component = receiver.translate("cosmetic.error.unknown-emote", "emote" to input)

    // ------------------------------------------------------------------ admin

    fun grantResult(receiver: Audience, result: GrantResult, playerName: String, name: String): Component = when (result) {
        is GrantResult.Granted -> receiver.translate("cosmetic.admin.granted", "player" to playerName, "name" to name)
        is GrantResult.AlreadyOwned -> receiver.translate("cosmetic.admin.already-owned", "player" to playerName, "name" to name)
        is GrantResult.UnknownCosmetic -> unknownCosmetic(receiver, result.cosmeticId)
        is GrantResult.UnknownVariant ->
            receiver.translate("cosmetic.admin.unknown-variant", "variant" to result.variantKey, "id" to result.cosmeticId)

        is GrantResult.WrongSlot ->
            if (result.requiredSlot == CosmeticSlot.TROPHY) notATrophy(receiver, result.cosmeticId)
            else receiver.translate("cosmetic.equip.wrong-slot", "name" to name)

        is GrantResult.NotGrantable -> receiver.translate(
            if (result.unlockType == UnlockType.FREE) "cosmetic.admin.not-grantable-free" else "cosmetic.admin.not-grantable-premium",
            "name" to name,
        )
    }

    fun revokeResult(receiver: Audience, removed: Boolean, playerName: String, name: String): Component =
        receiver.translate(if (removed) "cosmetic.admin.revoked" else "cosmetic.admin.not-owned", "player" to playerName, "name" to name)

    fun notATrophy(receiver: Audience, cosmeticId: String): Component = receiver.translate("cosmetic.admin.not-a-trophy", "id" to cosmeticId)

    fun unknownCosmetic(receiver: Audience, cosmeticId: String): Component =
        receiver.translate("cosmetic.admin.unknown-cosmetic", "id" to cosmeticId)

    /** `/surflobby cosmetic reload` announced the change to [servers] lobby servers. */
    fun catalogReloadRequested(receiver: Audience, cosmeticId: String?, servers: Long): Component =
        if (cosmeticId == null) receiver.translate("cosmetic.admin.reload-requested-all", "servers" to servers)
        else receiver.translate("cosmetic.admin.reload-requested-entry", "id" to cosmeticId, "servers" to servers)

    /** The catalog channel was not reachable; only this server reloaded. */
    fun catalogReloadedLocally(receiver: Audience, cosmeticId: String?): Component =
        if (cosmeticId == null) receiver.translate("cosmetic.admin.reloaded-locally-all")
        else receiver.translate("cosmetic.admin.reloaded-locally-entry", "id" to cosmeticId)

    /** `5s`, `1m 05s`. */
    fun formatSeconds(duration: Duration): String {
        val seconds = duration.inWholeMilliseconds.let { (it + 999) / 1000 }
        return if (seconds < 60) "${seconds}s" else "${seconds / 60}m ${(seconds % 60).toString().padStart(2, '0')}s"
    }
}

/** Helpers for texts that refer to the base of a `Cosmetic (Variant)` name. */
internal object CosmeticMessagesNames {
    /** `Kochmütze (Gold)` -> `Kochmütze`. */
    fun base(name: String): String = name.substringBefore(" (").ifBlank { name }
}
