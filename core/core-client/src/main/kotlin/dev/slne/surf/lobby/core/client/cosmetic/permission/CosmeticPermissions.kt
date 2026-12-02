package dev.slne.surf.lobby.core.client.cosmetic.permission

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.core.client.command.AdminPermissions

/**
 * Every permission node of the cosmetic feature (including trophies).
 *
 * See docs/command-conventions.md for the scheme.
 */
object CosmeticPermissions {
    private const val PREFIX = "surf.lobby.cosmetic"
    private const val COMMAND = "surf.lobby.command"
    private const val ADMIN_COSMETIC = "${AdminPermissions.ADMIN}.cosmetic"
    private const val ADMIN_TROPHY = "${AdminPermissions.ADMIN}.trophy"

    // Player commands
    /** `/wardrobe` (`/garderobe`). */
    const val COMMAND_WARDROBE = "$COMMAND.wardrobe"

    /** `/emote <name>`. */
    const val COMMAND_EMOTE = "$COMMAND.emote"

    /** `/trophies [spieler]`. */
    const val COMMAND_TROPHIES = "$COMMAND.trophies"

    // Admin actions (/surflobby cosmetic ..., /surflobby trophy ...)
    const val ADMIN_COSMETIC_GRANT = "$ADMIN_COSMETIC.grant"
    const val ADMIN_COSMETIC_REVOKE = "$ADMIN_COSMETIC.revoke"
    const val ADMIN_COSMETIC_RELOAD = "$ADMIN_COSMETIC.reload"
    const val ADMIN_TROPHY_GIVE = "$ADMIN_TROPHY.give"
    const val ADMIN_TROPHY_TAKE = "$ADMIN_TROPHY.take"

    /** 9 instead of 3 outfit slots. */
    const val OUTFITS_PREMIUM = "$PREFIX.outfits.premium"

    /** Needed to use [cosmeticId] at all (kill switch per cosmetic; granted to everyone by default). */
    fun use(cosmeticId: String) = "$PREFIX.use.$cosmeticId"

    /** Unlocks the [UnlockType.PREMIUM][dev.slne.surf.lobby.api.cosmetic.model.UnlockType.PREMIUM] cosmetic [cosmeticId]. */
    fun premium(cosmeticId: String) = "$PREFIX.premium.$cosmeticId"

    /** Unlocks the premium variant [variantKey] of [cosmeticId]. */
    fun premium(cosmeticId: String, variantKey: String) = "$PREFIX.premium.$cosmeticId.$variantKey"

    fun use(cosmetic: Cosmetic) = use(cosmetic.id)
    fun premium(cosmetic: Cosmetic) = premium(cosmetic.id)
    fun premium(variant: CosmeticVariant) = premium(variant.cosmeticId, variant.key)
}
