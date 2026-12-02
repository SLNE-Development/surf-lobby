package dev.slne.surf.lobby.api.cosmetic.model

/** Why a player owns a cosmetic or a variant, stored with every unlock. */
enum class UnlockSource {
    /** Bought; the unlock carries the purchase id. */
    PURCHASE,

    /** Reached the required playtime. */
    PLAYTIME,

    /** Granted by an admin, an event or another plugin. */
    GRANT,
}
