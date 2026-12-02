package dev.slne.surf.lobby.core.common.cosmetic.purchase

/**
 * State of a cosmetic purchase (`cosmetic_purchase.state`). Only [PENDING] purchases change;
 * [COMPLETED] and [FAILED] are final. See [PurchaseTransitions].
 */
enum class PurchaseState {
    /** Created; the Funken reservation may or may not be attached yet. */
    PENDING,

    /** Paid; the player owns the cosmetic. */
    COMPLETED,

    /** Not paid (rolled back, expired, insufficient funds); ownership granted by it was removed. */
    FAILED,
}
