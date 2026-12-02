package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.catalog.unlockHint
import dev.slne.surf.lobby.core.client.cosmetic.catalog.description
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.coroutine.minestomScope
import dev.slne.surf.core.api.playtime.SurfPlaytimeApi
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuStates
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.menu.EntryState
import dev.slne.surf.lobby.core.client.cosmetic.menu.Progress
import dev.slne.surf.lobby.core.client.cosmetic.menu.SaleWindow
import dev.slne.surf.lobby.core.client.cosmetic.menu.VariantState
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.purchase.CosmeticPurchaseService
import dev.slne.surf.lobby.core.client.cosmetic.service.PlaytimeClaims
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.client.i18n.languageOf
import kotlinx.coroutines.launch
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val log = logger()

/** Reads the player's cosmetic data and turns it into states, icons and tooltips for the menus. */
internal object CosmeticPresenter {

    /** The entries of [slot] that are shown (no drafts), in catalog order. */
    fun visible(slot: CosmeticSlot): List<Cosmetic> = CosmeticCatalog.bySlot(slot).filter { it.published }

    /** The published variants of [cosmetic]. */
    fun visibleVariants(cosmetic: Cosmetic): List<CosmeticVariant> = cosmetic.variants.filter { it.published }

    fun isUnlocked(playerUuid: UUID, cosmetic: Cosmetic): Boolean = CosmeticAccess.isUnlocked(playerUuid, cosmetic)

    fun progress(playerUuid: UUID, slot: CosmeticSlot): Progress = Progress.of(visible(slot)) { isUnlocked(playerUuid, it) }

    /** Everything shown in the wardrobe, trophies and emotes included. */
    fun totalProgress(playerUuid: UUID): Progress =
        CosmeticSlot.entries.fold(Progress.NONE) { total, slot -> total + progress(playerUuid, slot) }

    fun equippedId(playerUuid: UUID, slot: CosmeticSlot): String? = CosmeticPlayerCache[playerUuid]?.equippedId(slot)

    fun state(playerUuid: UUID, cosmetic: Cosmetic, now: Instant = Instant.now()): EntryState = CosmeticMenuStates.entry(
        cosmetic,
        CosmeticAccess.usability(playerUuid, cosmetic),
        equipped = equippedId(playerUuid, cosmetic.slot) == cosmetic.id,
        now = now,
    )

    /** The cosmetic with the player's style applied (variant falling back to the base). */
    fun resolve(playerUuid: UUID, cosmetic: Cosmetic): ResolvedCosmetic =
        ResolvedCosmetic.resolve(cosmetic, CosmeticPlayerCache[playerUuid]?.style(cosmetic.id)) {
            CosmeticAccess.canUse(playerUuid, cosmetic, it)
        }

    /** Base plus published variants and how many of them are unlocked. */
    fun variantProgress(playerUuid: UUID, cosmetic: Cosmetic): Progress {
        val variants = visibleVariants(cosmetic)
        val unlocked = (if (isUnlocked(playerUuid, cosmetic)) 1 else 0) + variants.count { CosmeticAccess.isUnlocked(playerUuid, it) }
        return Progress(unlocked, variants.size + 1)
    }

    fun hasSettings(cosmetic: Cosmetic): Boolean = cosmetic.slot == CosmeticSlot.PET || cosmetic.slot.isEffect

    /** The key of what a right click in the category opens, `null` if there is nothing to see. */
    fun rightClickHint(cosmetic: Cosmetic): String? = when {
        visibleVariants(cosmetic).isNotEmpty() || cosmetic.tintable || cosmetic.variants.any { it.tintable } -> CosmeticMenuTexts.VARIANTS_AND_COLOR
        hasSettings(cosmetic) -> CosmeticMenuTexts.SETTINGS
        else -> null
    }

    fun balance(player: Player): Long? = CosmeticPurchaseService.cachedBalance(player.uuid)

    /** Whether the known balance cannot pay [price] (unknown balances can: the dialog checks again). */
    fun cannotAfford(player: Player, price: Long?): Boolean {
        val balance = balance(player) ?: return false
        return price != null && balance < price
    }

    /** The icon of [cosmetic] as the player would wear it (base model when they do not own it). */
    fun icon(playerUuid: UUID, cosmetic: Cosmetic, state: EntryState): ItemStack {
        if (!state.usable) {
            return cosmeticIcon(cosmetic.slot, cosmetic.model, cosmetic.defaultColor.takeIf { cosmetic.tintable })
        }
        val resolved = resolve(playerUuid, cosmetic)
        return cosmeticIcon(cosmetic.slot, resolved.model, resolved.color, glint = state == EntryState.WORN)
    }

    /** A cosmetic as listed in its category. */
    fun entryItem(player: Player, cosmetic: Cosmetic, state: EntryState, now: Instant = Instant.now()): ItemStack {
        val uuid = player.uuid
        val resolved = if (state.usable) resolve(uuid, cosmetic) else null
        val hasVariants = visibleVariants(cosmetic).isNotEmpty()
        val variants = if (hasVariants) variantProgress(uuid, cosmetic) else Progress.NONE
        if (state == EntryState.PLAYTIME) PlaytimeHours.request(player)
        val language = languageOf(uuid)

        val lore = CosmeticMenuTexts.entryLore(
            language,
            CosmeticMenuTexts.EntryLore(
                rarity = cosmetic.rarity,
                description = cosmetic.description(language),
                unlockType = cosmetic.unlockType,
                state = state,
                price = cosmetic.price,
                balance = balance(player),
                requiredHours = cosmetic.playtimeHours,
                currentHours = PlaytimeHours.cached(uuid),
                unlockHint = cosmetic.unlockHint(language),
                color = resolved?.color,
                variantCount = variants.total,
                unlockedVariants = variants.collected,
                wornVariantName = if (hasVariants && state == EntryState.WORN) {
                    resolved?.variant?.displayName(language) ?: CosmeticMenuTexts.plain(language, CosmeticMenuTexts.BASE)
                } else {
                    null
                },
                saleWindow = SaleWindow.of(cosmetic, now),
                availableFrom = cosmetic.availableFrom,
                availableUntil = cosmetic.availableUntil,
                owned = CosmeticAccess.owns(uuid, cosmetic.id),
                rightClickHint = rightClickHint(cosmetic),
                trophy = cosmetic.slot == CosmeticSlot.TROPHY,
            )
        )
        return icon(uuid, cosmetic, state).named(CosmeticMenuTexts.entryName(cosmetic.displayName(language), cosmetic.rarity), lore)
    }

    /** The state of [variant] (`null`: the base) of [cosmetic] in the variants view. */
    fun variantState(playerUuid: UUID, cosmetic: Cosmetic, variant: CosmeticVariant?, now: Instant = Instant.now()): VariantState {
        val selectedKey = if (CosmeticAccess.canUse(playerUuid, cosmetic)) resolve(playerUuid, cosmetic).variant?.key else null
        if (variant == null) return CosmeticMenuStates.base(state(playerUuid, cosmetic, now), selected = selectedKey == null)
        return CosmeticMenuStates.variant(
            cosmetic, variant,
            baseUnlocked = isUnlocked(playerUuid, cosmetic),
            variantUnlocked = CosmeticAccess.isUnlocked(playerUuid, variant),
            selected = selectedKey == variant.key,
            now = now,
        )
    }

    /** The base or a variant as listed in the variants view. */
    fun variantItem(player: Player, cosmetic: Cosmetic, variant: CosmeticVariant?, state: VariantState, now: Instant = Instant.now()): ItemStack {
        val uuid = player.uuid
        val style = CosmeticPlayerCache[uuid]?.style(cosmetic.id)
        val tintable = variant?.tintable ?: cosmetic.tintable
        val selected = state == VariantState.SELECTED
        val shownColor = if (tintable) (if (selected) style?.color else null) ?: variant?.defaultColor ?: cosmetic.defaultColor else null
        if (state == VariantState.PLAYTIME) PlaytimeHours.request(player)
        val language = languageOf(uuid)

        val lore = CosmeticMenuTexts.variantLore(
            language,
            CosmeticMenuTexts.VariantLore(
                base = variant == null,
                baseName = cosmetic.displayName(language),
                tintable = tintable,
                description = variant?.description(language) ?: cosmetic.description(language),
                state = state,
                color = if (selected && tintable) style?.color ?: shownColor else null,
                keepsColor = tintable && style?.color != null,
                price = variant?.price ?: cosmetic.price,
                balance = balance(player),
                requiredHours = variant?.playtimeHours ?: cosmetic.playtimeHours,
                currentHours = PlaytimeHours.cached(uuid),
                unlockHint = variant?.unlockHint(language) ?: cosmetic.unlockHint(language),
                saleWindow = SaleWindow.of(cosmetic, now),
                availableFrom = cosmetic.availableFrom,
                availableUntil = cosmetic.availableUntil,
            )
        )
        val name = if (variant == null) {
            CosmeticMenuTexts.entryName(cosmetic.displayName(language), cosmetic.rarity)
        } else {
            CosmeticMenuTexts.literal(variant.displayName(language), CosmeticMenuTexts.WHITE)
        }
        return cosmeticIcon(cosmetic.slot, variant?.model ?: cosmetic.model, shownColor, glint = selected).named(name, lore)
    }

    /** A cosmetic whose base is bought (variant `null`) or one of its variants: the price, if for sale. */
    fun price(cosmetic: Cosmetic, variant: CosmeticVariant?): Long? =
        if (variant == null) cosmetic.price.takeIf { cosmetic.unlockType == UnlockType.PURCHASE }
        else variant.price.takeIf { variant.unlockType == UnlockType.PURCHASE }
}

/**
 * The players' total playtime in whole hours (as `CosmeticPlaytimeService` reads it: surf-core's
 * `SurfPlaytimeApi.getTotalPlaytime`), cached for a minute for the playtime progress bars.
 */
internal object PlaytimeHours {
    private const val MAX_AGE_MILLIS = 60_000L

    private data class Entry(val hours: Int?, val loadedAt: Long)

    private val cache = ConcurrentHashMap<UUID, Entry>()
    private val loading = ConcurrentHashMap.newKeySet<UUID>()

    fun cached(playerUuid: UUID): Int? = cache[playerUuid]?.hours

    /** Loads the hours in the background unless they are fresh; refreshes the open menu afterwards. */
    fun request(player: Player) {
        val uuid = player.uuid
        val entry = cache[uuid]
        if (entry != null && System.currentTimeMillis() - entry.loadedAt < MAX_AGE_MILLIS) return
        if (!loading.add(uuid)) return
        minestomScope.launch {
            try {
                val hours = try {
                    // Unknown (no progress bars) while surf-core's playtime feature is off here.
                    if (!CoreFeature.PLAYTIME.isEnabled) null
                    else PlaytimeClaims.hours(SurfPlaytimeApi.getTotalPlaytime(uuid))
                } catch (e: Exception) {
                    log.atFine().withCause(e).log("Failed to read the playtime of %s", uuid)
                    entry?.hours
                }
                cache[uuid] = Entry(hours, System.currentTimeMillis())
                OpenMenus.refresh(uuid)
            } finally {
                loading.remove(uuid)
            }
        }
    }
}
