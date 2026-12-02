package dev.slne.surf.lobby.api.cosmetic.model

/** When a particle effect is shown, chosen by its owner. */
enum class EffectMode {
    /** Only while the player stands still. */
    STANDING,

    /** Only while the player moves. */
    WALKING,

    /** Always. */
    ALWAYS,
}
