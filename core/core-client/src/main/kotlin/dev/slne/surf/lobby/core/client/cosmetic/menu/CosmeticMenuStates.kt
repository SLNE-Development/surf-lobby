package dev.slne.surf.lobby.core.client.cosmetic.menu

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.access.Usability
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import java.time.Instant

/** How a cosmetic is shown in a category of the wardrobe (and in the emote wheel). */
enum class EntryState {
    /** Owned and equipped. */
    WORN,

    /** Owned (usable), not equipped. */
    OWNED,

    /** Can be bought with Funken now. */
    PURCHASABLE,

    /** Unlocked automatically after enough playtime. */
    PLAYTIME,

    /** Usable with the premium rank. */
    PREMIUM,

    /** Only granted (events, admins); shows the unlock hint. */
    GRANT_ONLY,

    /** Published but switched off ("temporarily disabled"). */
    DISABLED,

    /** Neither usable nor obtainable now (outside the sale window, no use permission). */
    NOT_AVAILABLE,

    /** A draft: not shown at all. */
    HIDDEN;

    /** Whether the player may use the entry now. */
    val usable: Boolean get() = this == WORN || this == OWNED
}

/** How a variant (or the base) is shown in the variants view. */
enum class VariantState {
    /** Unlocked and the one that is shown. */
    SELECTED,

    /** Unlocked, can be selected. */
    UNLOCKED,
    PURCHASABLE,
    PLAYTIME,
    PREMIUM,
    GRANT_ONLY,
    DISABLED,

    /** The base cosmetic is not unlocked yet, so no variant can be used. */
    BASE_LOCKED,
    NOT_AVAILABLE,
    HIDDEN,
}

/** Where a cosmetic stands relative to its sale window. */
enum class SaleWindow {
    /** No window or inside it. */
    OPEN,

    /** `availableFrom` lies in the future. */
    NOT_YET,

    /** `availableUntil` has passed. */
    OVER;

    companion object {
        fun of(cosmetic: Cosmetic, now: Instant): SaleWindow = when {
            cosmetic.availableFrom != null && now.isBefore(cosmetic.availableFrom) -> NOT_YET
            cosmetic.availableUntil != null && !now.isBefore(cosmetic.availableUntil) -> OVER
            else -> OPEN
        }
    }
}

/** Pure classification of catalog entries for the menus. */
object CosmeticMenuStates {

    /**
     * The state of [cosmetic] for a player whose [usability] of the base cosmetic is known;
     * [equipped] tells whether it is equipped right now.
     */
    fun entry(cosmetic: Cosmetic, usability: Usability, equipped: Boolean, now: Instant): EntryState {
        if (!cosmetic.published) return EntryState.HIDDEN
        if (!cosmetic.enabled) return EntryState.DISABLED
        return when (usability) {
            Usability.USABLE, Usability.VARIANT_INACTIVE, Usability.VARIANT_LOCKED ->
                if (equipped) EntryState.WORN else EntryState.OWNED

            Usability.INACTIVE -> EntryState.DISABLED
            Usability.NO_PERMISSION -> EntryState.NOT_AVAILABLE
            Usability.PREMIUM_REQUIRED -> EntryState.PREMIUM
            Usability.LOCKED -> locked(cosmetic.unlockType, SaleWindow.of(cosmetic, now) == SaleWindow.OPEN)
        }
    }

    /** The state of an entry of [type] that is not unlocked; [saleOpen] for PURCHASE entries. */
    fun locked(type: UnlockType, saleOpen: Boolean): EntryState = when (type) {
        UnlockType.PURCHASE -> if (saleOpen) EntryState.PURCHASABLE else EntryState.NOT_AVAILABLE
        UnlockType.PLAYTIME -> EntryState.PLAYTIME
        UnlockType.GRANT -> EntryState.GRANT_ONLY
        UnlockType.PREMIUM -> EntryState.PREMIUM
        UnlockType.FREE -> EntryState.OWNED
    }

    /**
     * The state of [variant] of [cosmetic]: [baseUnlocked] whether the base is unlocked,
     * [variantUnlocked] whether the variant is, [selected] whether it is the variant shown.
     */
    fun variant(
        cosmetic: Cosmetic,
        variant: CosmeticVariant,
        baseUnlocked: Boolean,
        variantUnlocked: Boolean,
        selected: Boolean,
        now: Instant,
    ): VariantState {
        if (!variant.published) return VariantState.HIDDEN
        if (!variant.enabled || !cosmetic.enabled) return VariantState.DISABLED
        if (!baseUnlocked) return VariantState.BASE_LOCKED
        if (variantUnlocked) return if (selected) VariantState.SELECTED else VariantState.UNLOCKED
        return when (variant.unlockType) {
            UnlockType.PURCHASE ->
                if (SaleWindow.of(cosmetic, now) == SaleWindow.OPEN) VariantState.PURCHASABLE else VariantState.NOT_AVAILABLE

            UnlockType.PLAYTIME -> VariantState.PLAYTIME
            UnlockType.GRANT -> VariantState.GRANT_ONLY
            UnlockType.PREMIUM -> VariantState.PREMIUM
            UnlockType.FREE -> if (selected) VariantState.SELECTED else VariantState.UNLOCKED
        }
    }

    /** The state of the base entry in the variants view, from its [entry] state. */
    fun base(entry: EntryState, selected: Boolean): VariantState = when (entry) {
        EntryState.WORN, EntryState.OWNED -> if (selected) VariantState.SELECTED else VariantState.UNLOCKED
        EntryState.PURCHASABLE -> VariantState.PURCHASABLE
        EntryState.PLAYTIME -> VariantState.PLAYTIME
        EntryState.PREMIUM -> VariantState.PREMIUM
        EntryState.GRANT_ONLY -> VariantState.GRANT_ONLY
        EntryState.DISABLED -> VariantState.DISABLED
        EntryState.NOT_AVAILABLE -> VariantState.NOT_AVAILABLE
        EntryState.HIDDEN -> VariantState.HIDDEN
    }
}

/**
 * The filter of a category: only owned entries ([DEFAULT], what a category opens with), every
 * entry or only missing ones; [key] of its name. The button cycles in declaration order.
 */
enum class MenuFilter(val key: String) {
    OWNED("cosmetic.filter.owned"),
    ALL("cosmetic.filter.all"),
    MISSING("cosmetic.filter.missing");

    /** The filter after this one when the button is clicked (cycles). */
    fun next(): MenuFilter = entries[(ordinal + 1) % entries.size]

    fun matches(owned: Boolean): Boolean = when (this) {
        ALL -> true
        OWNED -> owned
        MISSING -> !owned
    }

    companion object {
        /** The filter a category opens with: only what the player owns. */
        val DEFAULT = OWNED
    }
}

/** Page arithmetic of the paged views (pages are 0-based). */
object MenuPaging {
    /** How many pages [total] entries need with [pageSize] per page; at least 1. */
    fun pageCount(total: Int, pageSize: Int): Int {
        require(pageSize > 0) { "pageSize must be positive" }
        return if (total <= 0) 1 else (total + pageSize - 1) / pageSize
    }

    /** [page] limited to the existing pages. */
    fun clamp(page: Int, total: Int, pageSize: Int): Int = page.coerceIn(0, pageCount(total, pageSize) - 1)

    /** The entries of [page] (clamped). */
    fun <T> page(entries: List<T>, page: Int, pageSize: Int): List<T> {
        val current = clamp(page, entries.size, pageSize)
        val from = current * pageSize
        return entries.subList(from.coerceAtMost(entries.size), (from + pageSize).coerceAtMost(entries.size))
    }

    fun hasPrevious(page: Int): Boolean = page > 0

    fun hasNext(page: Int, total: Int, pageSize: Int): Boolean = page < pageCount(total, pageSize) - 1
}

/** Collection progress: [collected] of [total]. */
data class Progress(val collected: Int, val total: Int) {
    operator fun plus(other: Progress) = Progress(collected + other.collected, total + other.total)

    companion object {
        val NONE = Progress(0, 0)

        /** Counts the [entries] that are shown and how many of them [owned] accepts. */
        fun <T> of(entries: Collection<T>, owned: (T) -> Boolean): Progress =
            Progress(entries.count(owned), entries.size)
    }
}

/** The progress towards a playtime unlock. */
data class PlaytimeProgress(val currentHours: Int, val requiredHours: Int) {
    /** 0 to 100, rounded down. */
    val percent: Int
        get() = if (requiredHours <= 0) 100 else ((currentHours.coerceAtLeast(0).toLong() * 100) / requiredHours).coerceAtMost(100).toInt()

    /** Filled segments of a bar with [segments] segments. */
    fun filledSegments(segments: Int = BAR_SEGMENTS): Int = (percent * segments) / 100

    companion object {
        const val BAR_SEGMENTS = 10
    }
}

/** Checks of what players type into the dialogs. */
object MenuInputs {
    /** Result of a name typed into a dialog. */
    sealed interface NameInput {
        /** Accepted; [name] is normalised (`null` for a pet: use the cosmetic's name). */
        data class Valid(val name: String?) : NameInput

        /** Rejected; the text of [messageKey] tells the player why. */
        data class Invalid(val messageKey: String) : NameInput
    }

    const val PET_NAME_RULE = "cosmetic.dialog.pet-name-rule"
    const val OUTFIT_NAME_RULE = "cosmetic.dialog.outfit-name-rule"

    /**
     * A pet name: blank means the cosmetic's name. Only length and characters are checked; there
     * is no word filter API to run the name through.
     */
    fun petName(raw: String?): NameInput {
        val name = CosmeticRules.normalizePetName(raw) ?: return NameInput.Valid(null)
        return if (CosmeticRules.isValidPetName(name)) NameInput.Valid(name) else NameInput.Invalid(PET_NAME_RULE)
    }

    fun outfitName(raw: String?): NameInput {
        val name = raw?.trim().orEmpty()
        return if (CosmeticRules.isValidOutfitName(name)) NameInput.Valid(name) else NameInput.Invalid(OUTFIT_NAME_RULE)
    }
}
