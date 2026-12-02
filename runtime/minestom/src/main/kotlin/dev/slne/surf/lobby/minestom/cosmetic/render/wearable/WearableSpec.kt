package dev.slne.surf.lobby.minestom.cosmetic.render.wearable

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic

/** The equipment slots the [WearableService] owns. */
enum class WearablePart {
    HEAD, CHEST, LEGS, FEET, OFFHAND;

    companion object {
        fun of(slot: CosmeticSlot): WearablePart? = when (slot) {
            CosmeticSlot.HEAD -> HEAD
            CosmeticSlot.CHEST -> CHEST
            CosmeticSlot.LEGS -> LEGS
            CosmeticSlot.FEET -> FEET
            CosmeticSlot.TROPHY -> OFFHAND
            else -> null
        }
    }
}

/**
 * What the item of a worn cosmetic is made of, free of Minestom types (see [WearableItems.build]).
 *
 * @property material the base material key; `paper` when a model is set (it carries no armour
 *   attributes nor an equipment asset of its own)
 * @property itemModel the `item_model` component
 * @property equipmentAsset the `equippable` asset id (CHEST/LEGS/FEET with a model)
 * @property dyeRgb the `dyed_color` component
 */
data class WearableSpec(
    val part: WearablePart,
    val material: String,
    val itemModel: String?,
    val equipmentAsset: String?,
    val dyeRgb: Int?,
)

/** Decides the [WearableSpec] of an equipped cosmetic. */
object WearableSpecs {
    const val MODEL_BASE = "minecraft:paper"

    /** The item for [slot] showing [cosmetic]; `null` for slots that are not worn. */
    fun of(slot: CosmeticSlot, cosmetic: ResolvedCosmetic): WearableSpec? {
        val part = WearablePart.of(slot) ?: return null
        val model = cosmetic.model
        val dye = cosmetic.color?.rgb
        if (model == null) {
            return WearableSpec(part, fallbackMaterial(part), itemModel = null, equipmentAsset = null, dyeRgb = dye.takeIf { part != WearablePart.OFFHAND })
        }
        val asset = when (part) {
            WearablePart.CHEST, WearablePart.LEGS, WearablePart.FEET -> model
            WearablePart.HEAD, WearablePart.OFFHAND -> null
        }
        return WearableSpec(part, MODEL_BASE, itemModel = model, equipmentAsset = asset, dyeRgb = dye)
    }

    /** Used when the cosmetic has no model: dyeable leather armour, a gold ingot for trophies. */
    fun fallbackMaterial(part: WearablePart): String = when (part) {
        WearablePart.HEAD -> "minecraft:leather_helmet"
        WearablePart.CHEST -> "minecraft:leather_chestplate"
        WearablePart.LEGS -> "minecraft:leather_leggings"
        WearablePart.FEET -> "minecraft:leather_boots"
        WearablePart.OFFHAND -> "minecraft:gold_ingot"
    }
}

/**
 * The item shown in one slot: the cosmetic ([base]) unless something lies over it, e.g. the
 * elytra of the elytra boost. The overlay pushed last is shown; removing it shows the one below.
 */
class OverlayStack<T : Any> {
    var base: T? = null
    private val overlays = LinkedHashMap<String, T>()

    /** What the slot shows now. */
    val shown: T? get() = overlays.values.lastOrNull() ?: base

    val hasOverlay: Boolean get() = overlays.isNotEmpty()

    val isEmpty: Boolean get() = base == null && overlays.isEmpty()

    /** Puts [value] over everything (again on top if [key] was already there). */
    fun push(key: String, value: T) {
        overlays.remove(key)
        overlays[key] = value
    }

    /** Removes the overlay [key]; returns whether it was there. */
    fun remove(key: String): Boolean = overlays.remove(key) != null
}
