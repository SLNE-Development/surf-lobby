package dev.slne.surf.lobby.api.cosmetic.model

/** Optional abilities of a pet, configured per pet in the catalog. */
enum class PetAbility {
    /** The owner can ride the pet. */
    RIDE,

    /** The pet can sit on the owner's shoulder. */
    SHOULDER,

    /** The pet can perform a trick on demand. */
    TRICK,
}
