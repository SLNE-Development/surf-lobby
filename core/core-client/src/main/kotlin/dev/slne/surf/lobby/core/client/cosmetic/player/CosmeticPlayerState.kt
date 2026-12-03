package dev.slne.surf.lobby.core.client.cosmetic.player

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticPlayerData
import java.time.Instant
import java.util.*

/** Answers whether a player has a stored unlock of a cosmetic ([variantKey] `null`) or of a variant. */
fun interface UnlockLookup {
    fun hasUnlock(cosmeticId: String, variantKey: String?): Boolean

    companion object {
        val NONE = UnlockLookup { _, _ -> false }
    }
}

/** A variant of a cosmetic, used as a map key. */
data class VariantRef(val cosmeticId: String, val variantKey: String)

/**
 * The cosmetic data of one player as cached on this lobby server (see [CosmeticPlayerCache]).
 * Immutable; every change produces a copy that replaces the cached one.
 *
 * @property unlocks base unlocks by cosmetic id
 * @property variantUnlocks variant unlocks
 * @property styles non-default styles by cosmetic id
 * @property equipped what is equipped, by slot (never [CosmeticSlot.EMOTE])
 * @property outfits saved outfits by position
 */
data class CosmeticPlayerState(
    val playerUuid: UUID,
    val unlocks: Map<String, CosmeticUnlock> = emptyMap(),
    val variantUnlocks: Map<VariantRef, CosmeticUnlock> = emptyMap(),
    val styles: Map<String, CosmeticStyle> = emptyMap(),
    val petSettings: Map<String, PetSettings> = emptyMap(),
    val effectSettings: Map<String, EffectSettings> = emptyMap(),
    val equipped: Map<CosmeticSlot, EquippedCosmetic> = emptyMap(),
    val outfits: Map<Int, Outfit> = emptyMap(),
) : UnlockLookup {

    override fun hasUnlock(cosmeticId: String, variantKey: String?): Boolean =
        if (variantKey == null) cosmeticId in unlocks else VariantRef(cosmeticId, variantKey) in variantUnlocks

    /** The stored unlock of the cosmetic or variant, if any. */
    fun unlock(cosmeticId: String, variantKey: String? = null): CosmeticUnlock? =
        if (variantKey == null) unlocks[cosmeticId] else variantUnlocks[VariantRef(cosmeticId, variantKey)]

    /** The id of the cosmetic equipped in [slot], or `null`. */
    fun equippedId(slot: CosmeticSlot): String? = equipped[slot]?.cosmeticId

    /** Whether any of the player's data (unlocks, styles, settings, equipped, outfits) refers to [cosmeticId]. */
    fun references(cosmeticId: String): Boolean =
        cosmeticId in unlocks || variantUnlocks.keys.any { it.cosmeticId == cosmeticId } ||
            cosmeticId in styles || cosmeticId in petSettings || cosmeticId in effectSettings ||
            slotOf(cosmeticId) != null || outfits.values.any { outfit -> outfit.items.any { it.cosmeticId == cosmeticId } }

    /** The slot [cosmeticId] is equipped in, or `null`. */
    fun slotOf(cosmeticId: String): CosmeticSlot? = equipped.values.firstOrNull { it.cosmeticId == cosmeticId }?.slot

    fun style(cosmeticId: String): CosmeticStyle? = styles[cosmeticId]

    /** The pet settings of [cosmeticId], or the defaults. */
    fun petSettings(cosmeticId: String): PetSettings = petSettings[cosmeticId] ?: PetSettings(cosmeticId)

    /** The effect settings of [cosmeticId], or the defaults. */
    fun effectSettings(cosmeticId: String): EffectSettings = effectSettings[cosmeticId] ?: EffectSettings(cosmeticId)

    /** Outfits ordered by position. */
    val outfitList: List<Outfit> get() = outfits.values.sortedBy { it.position }

    fun withUnlocks(added: Collection<CosmeticUnlock>): CosmeticPlayerState {
        if (added.isEmpty()) return this
        val base = unlocks.toMutableMap()
        val variants = variantUnlocks.toMutableMap()
        for (unlock in added) {
            val key = unlock.variantKey
            if (key == null) base[unlock.cosmeticId] = unlock else variants[VariantRef(unlock.cosmeticId, key)] = unlock
        }
        return copy(unlocks = base, variantUnlocks = variants)
    }

    /**
     * [slot] now holds [cosmeticId] (`null` empties it). [equippedAt] is kept when the same
     * cosmetic was already equipped.
     */
    fun withEquipped(slot: CosmeticSlot, cosmeticId: String?, equippedAt: Instant = Instant.now()): CosmeticPlayerState {
        val current = equipped[slot]
        if (current?.cosmeticId == cosmeticId) return this
        val next = equipped.toMutableMap()
        if (cosmeticId == null) next.remove(slot) else next[slot] = EquippedCosmetic(slot, cosmeticId, equippedAt)
        return copy(equipped = next)
    }

    /** Stores [style]; a style without variant and colour removes the entry. */
    fun withStyle(style: CosmeticStyle): CosmeticPlayerState {
        val next = styles.toMutableMap()
        if (style.variantKey == null && style.color == null) next.remove(style.cosmeticId) else next[style.cosmeticId] = style
        return copy(styles = next)
    }

    fun withPetSettings(settings: PetSettings): CosmeticPlayerState =
        copy(petSettings = petSettings + (settings.cosmeticId to settings))

    fun withEffectSettings(settings: EffectSettings): CosmeticPlayerState =
        copy(effectSettings = effectSettings + (settings.cosmeticId to settings))

    fun withOutfit(outfit: Outfit): CosmeticPlayerState = copy(outfits = outfits + (outfit.position to outfit))

    fun withoutOutfit(position: Int): CosmeticPlayerState = copy(outfits = outfits - position)

    companion object {
        fun empty(playerUuid: UUID) = CosmeticPlayerState(playerUuid)

        fun of(data: CosmeticPlayerData): CosmeticPlayerState =
            empty(data.playerUuid)
                .withUnlocks(data.unlocks)
                .copy(
                    styles = data.styles.associateBy { it.cosmeticId },
                    petSettings = data.petSettings.associateBy { it.cosmeticId },
                    effectSettings = data.effectSettings.associateBy { it.cosmeticId },
                    equipped = data.equipped.filter { it.slot.equippable }.associateBy { it.slot },
                    outfits = data.outfits.associateBy { it.position },
                )
    }
}
