package dev.slne.surf.lobby.core.client.cosmetic.access

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.core.client.cosmetic.permission.CosmeticPermissions
import dev.slne.surf.lobby.core.client.cosmetic.player.UnlockLookup
import java.time.Instant

/** Why a cosmetic (and variant) is or is not usable for a player, see [CosmeticUsability.check]. */
enum class Usability {
    USABLE,

    /** The cosmetic is disabled or unpublished. */
    INACTIVE,

    /** The player lacks `surf.lobby.cosmetic.use.<id>`. */
    NO_PERMISSION,

    /** A [UnlockType.PREMIUM] cosmetic without the premium permission (and without an unlock). */
    PREMIUM_REQUIRED,

    /** Not unlocked (bought, playtime, granted). */
    LOCKED,

    /** The selected variant is unknown, disabled or unpublished. */
    VARIANT_INACTIVE,

    /** The selected variant is not unlocked (premium variants: without the premium permission). */
    VARIANT_LOCKED;

    val usable: Boolean get() = this == USABLE
}

/** What to do with an equipped cosmetic that is checked again ([CosmeticUsability.equipCheck]). */
enum class EquipCheck {
    /** Usable as selected. */
    KEEP,

    /** The cosmetic is usable, but the selected variant is not: show the base cosmetic. */
    BASE_VARIANT,

    /** The cosmetic is not usable (or no longer exists): unequip it. */
    UNEQUIP,
}

/**
 * The usability rule of the spec (section 7.3), free of any state:
 *
 * ```
 * usable(cosmetic, variant?) =
 *   cosmetic.enabled && cosmetic.published && hasPermission("surf.lobby.cosmetic.use.<id>")
 *   && cosmeticUnlocked && (variant == null || variant.enabled && variant.published && variantUnlocked)
 * cosmeticUnlocked = FREE || owned || (PREMIUM && hasPermission("surf.lobby.cosmetic.premium.<id>"))
 * variantUnlocked  = FREE || owned || (PREMIUM && hasPermission("surf.lobby.cosmetic.premium.<id>.<key>"))
 * ```
 */
object CosmeticUsability {

    /** Whether the base cosmetic is unlocked: FREE, owned through an unlock, or PREMIUM with its permission. */
    fun isCosmeticUnlocked(cosmetic: Cosmetic, unlocks: UnlockLookup, hasPermission: (String) -> Boolean): Boolean =
        cosmetic.unlockType == UnlockType.FREE ||
                unlocks.hasUnlock(cosmetic.id, null) ||
                (cosmetic.unlockType == UnlockType.PREMIUM && hasPermission(CosmeticPermissions.premium(cosmetic)))

    /** Whether the variant is unlocked: FREE, owned through an unlock, or PREMIUM with its permission. */
    fun isVariantUnlocked(variant: CosmeticVariant, unlocks: UnlockLookup, hasPermission: (String) -> Boolean): Boolean =
        variant.unlockType == UnlockType.FREE ||
                unlocks.hasUnlock(variant.cosmeticId, variant.key) ||
                (variant.unlockType == UnlockType.PREMIUM && hasPermission(CosmeticPermissions.premium(variant)))

    /** Checks [cosmetic] and, if given, its [variant] in the order of the rule. */
    fun check(
        cosmetic: Cosmetic,
        variant: CosmeticVariant?,
        unlocks: UnlockLookup,
        hasPermission: (String) -> Boolean,
    ): Usability {
        if (!cosmetic.active) return Usability.INACTIVE
        if (!hasPermission(CosmeticPermissions.use(cosmetic))) return Usability.NO_PERMISSION
        if (!isCosmeticUnlocked(cosmetic, unlocks, hasPermission)) {
            return if (cosmetic.unlockType == UnlockType.PREMIUM) Usability.PREMIUM_REQUIRED else Usability.LOCKED
        }
        if (variant != null) {
            if (variant.cosmeticId != cosmetic.id || !variant.active) return Usability.VARIANT_INACTIVE
            if (!isVariantUnlocked(variant, unlocks, hasPermission)) return Usability.VARIANT_LOCKED
        }
        return Usability.USABLE
    }

    /** [check] with the variant [variantKey] of [cosmetic]; an unknown key is [Usability.VARIANT_INACTIVE]. */
    fun checkVariantKey(
        cosmetic: Cosmetic,
        variantKey: String?,
        unlocks: UnlockLookup,
        hasPermission: (String) -> Boolean,
    ): Usability {
        if (variantKey == null) return check(cosmetic, null, unlocks, hasPermission)
        val variant = cosmetic.variant(variantKey)
        val base = check(cosmetic, null, unlocks, hasPermission)
        if (!base.usable) return base
        return if (variant == null) Usability.VARIANT_INACTIVE else check(cosmetic, variant, unlocks, hasPermission)
    }

    fun isUsable(
        cosmetic: Cosmetic,
        variant: CosmeticVariant?,
        unlocks: UnlockLookup,
        hasPermission: (String) -> Boolean,
    ): Boolean = check(cosmetic, variant, unlocks, hasPermission).usable

    /**
     * What to do with the equipped [cosmetic] (`null`: no longer in the catalog) whose style selects
     * [selectedVariantKey]: keep it, fall back to the base, or unequip it.
     */
    fun equipCheck(
        cosmetic: Cosmetic?,
        selectedVariantKey: String?,
        unlocks: UnlockLookup,
        hasPermission: (String) -> Boolean,
    ): EquipCheck {
        if (cosmetic == null || !cosmetic.slot.equippable) return EquipCheck.UNEQUIP
        if (!check(cosmetic, null, unlocks, hasPermission).usable) return EquipCheck.UNEQUIP
        if (selectedVariantKey == null) return EquipCheck.KEEP
        return if (checkVariantKey(cosmetic, selectedVariantKey, unlocks, hasPermission).usable) EquipCheck.KEEP else EquipCheck.BASE_VARIANT
    }

    /**
     * Whether the player could buy [cosmetic] (or its [variant]) at [now]: the entry is active and
     * PURCHASE, the player has the use permission, it is in the cosmetic's sale window and not
     * unlocked yet; a variant additionally needs the base unlocked.
     */
    fun isAvailableForPurchase(
        cosmetic: Cosmetic,
        variant: CosmeticVariant?,
        now: Instant,
        unlocks: UnlockLookup,
        hasPermission: (String) -> Boolean,
    ): Boolean {
        if (!cosmetic.active || !cosmetic.isInSaleWindow(now)) return false
        if (!hasPermission(CosmeticPermissions.use(cosmetic))) return false
        val baseUnlocked = isCosmeticUnlocked(cosmetic, unlocks, hasPermission)
        if (variant == null) return cosmetic.unlockType == UnlockType.PURCHASE && !baseUnlocked
        return variant.active && variant.unlockType == UnlockType.PURCHASE && baseUnlocked &&
                !isVariantUnlocked(variant, unlocks, hasPermission)
    }

    /** The [EquipResult] for a cosmetic that is not usable, or `null` if [usability] is [Usability.USABLE]. */
    fun toEquipRejection(cosmeticId: String, usability: Usability): EquipResult? = when (usability) {
        Usability.USABLE -> null
        Usability.INACTIVE -> EquipResult.Inactive(cosmeticId)
        Usability.NO_PERMISSION, Usability.PREMIUM_REQUIRED -> EquipResult.NoPermission(cosmeticId)
        Usability.LOCKED -> EquipResult.NotOwned(cosmeticId)
        // Only the base cosmetic is equipped; a variant is part of the style.
        Usability.VARIANT_INACTIVE, Usability.VARIANT_LOCKED -> null
    }
}
