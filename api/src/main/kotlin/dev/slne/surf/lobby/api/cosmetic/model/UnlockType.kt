package dev.slne.surf.lobby.api.cosmetic.model

/**
 * How a cosmetic (or a variant) is unlocked. Configured per catalog entry.
 *
 * Only [PURCHASE] entries have a price and only [PLAYTIME] entries have required playtime hours
 * (enforced by the database).
 */
enum class UnlockType {
    /** Bought with Funken; the entry has a `price`. */
    PURCHASE,

    /** Unlocked automatically once the player reached the entry's `playtimeHours`. */
    PLAYTIME,

    /**
     * Usable with the permission `surf.lobby.cosmetic.premium.<id>` (variants:
     * `surf.lobby.cosmetic.premium.<id>.<key>`), typically granted by a rank. Never stored as an
     * unlock.
     */
    PREMIUM,

    /** Usable by everyone without an unlock. */
    FREE,

    /** Only obtainable when granted (admin command, events, other plugins). Every trophy is GRANT. */
    GRANT;

    /**
     * Whether an entry of this type counts as owned without an unlock row, as far as the
     * microservice can tell: [FREE] always, [PREMIUM] because the permission is checked by the lobby.
     */
    val ownedWithoutUnlock: Boolean
        get() = this == FREE || this == PREMIUM
}
