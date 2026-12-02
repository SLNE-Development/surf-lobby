package dev.slne.surf.lobby.api.cosmetic.model

/** What a gadget does when used. Gadgets are disabled while the player is in a parkour. */
enum class GadgetType {
    /** Confetti burst (visual only). */
    CONFETTI,

    /** Firework (visual only). */
    FIREWORK,

    /** Snowball throw (visual only, no knockback). */
    SNOWBALL,

    /** Grappling hook that pulls the player towards the hit point (at most 20 blocks). */
    GRAPPLE,
}
