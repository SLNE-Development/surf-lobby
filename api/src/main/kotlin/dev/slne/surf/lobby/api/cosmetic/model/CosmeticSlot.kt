package dev.slne.surf.lobby.api.cosmetic.model

/**
 * Where a cosmetic is worn or shown. Every cosmetic belongs to exactly one slot; a player has at
 * most one cosmetic equipped per slot.
 *
 * The names are stored in the database (`cosmetic.slot`, `cosmetic_equipped.slot`, ...); renaming
 * an entry is a breaking change for surf-web.
 */
enum class CosmeticSlot {
    /** Helmet item with an `item_model` and an optional dye colour. */
    HEAD,

    /** Chestplate item with an `equippable` asset. */
    CHEST,

    /** Leggings item with an `equippable` asset. */
    LEGS,

    /** Boots item with an `equippable` asset. */
    FEET,

    /** Item display carried on the back. */
    BACK,

    /** Text above the player's name. Carries [TitleDetails]. */
    TITLE,

    /** Trophy in the offhand. Trophies are always [UnlockType.GRANT]. */
    TROPHY,

    /** Balloon on a leash. */
    BALLOON,

    /** Companion entity. Carries [PetDetails]. */
    PET,

    /** Particles around the player. Carries [EffectDetails]. */
    PARTICLE,

    /** Particles on the ground below the player. Carries [EffectDetails]. */
    GROUND,

    /** Particles behind a walking player. Carries [EffectDetails]. */
    TRAIL,

    /** Particles on a (double) jump. Carries [EffectDetails]. */
    JUMP,

    /** Particles when the player arrives on the lobby. Carries [EffectDetails]. */
    ARRIVAL,

    /** Hotbar gadget. Carries [GadgetDetails]. */
    GADGET,

    /**
     * Emote played on demand (`/emote <name>`, emote wheel). Emotes are owned but **never
     * equipped**: they are neither stored in `cosmetic_equipped` nor in outfits. Carries
     * [EmoteDetails].
     */
    EMOTE;

    /** Whether a cosmetic of this slot can be equipped (and stored in an outfit). Only [EMOTE] cannot. */
    val equippable: Boolean
        get() = this != EMOTE

    /** Whether cosmetics of this slot are particle effects and carry [EffectDetails]. */
    val isEffect: Boolean
        get() = this in EFFECT_SLOTS

    companion object {
        /** The slots whose cosmetics are particle effects. */
        val EFFECT_SLOTS: Set<CosmeticSlot> = setOf(PARTICLE, GROUND, TRAIL, JUMP, ARRIVAL)

        /** Every slot a cosmetic can be equipped in, in declaration order. */
        val EQUIPPABLE: List<CosmeticSlot> = entries.filter { it != EMOTE }
    }
}
