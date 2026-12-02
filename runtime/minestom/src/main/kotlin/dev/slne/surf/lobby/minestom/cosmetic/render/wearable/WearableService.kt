package dev.slne.surf.lobby.minestom.cosmetic.render.wearable

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import net.minestom.server.component.DataComponents
import net.minestom.server.entity.EquipmentSlot
import net.minestom.server.entity.Player
import net.kyori.adventure.text.format.TextColor
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.AttributeList
import net.minestom.server.item.component.Equippable
import net.minestom.server.item.component.TooltipDisplay
import net.minestom.server.tag.Tag
import net.minestom.server.utils.inventory.PlayerInventoryUtils
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/** Builds the Minestom items of [WearableSpec]s. */
object WearableItems {
    /** Marks items placed by the cosmetic feature (value: the cosmetic id). */
    val TAG: Tag<String> = Tag.String("surf_lobby:cosmetic_wearable")

    fun equipmentSlot(part: WearablePart): EquipmentSlot = when (part) {
        WearablePart.HEAD -> EquipmentSlot.HELMET
        WearablePart.CHEST -> EquipmentSlot.CHESTPLATE
        WearablePart.LEGS -> EquipmentSlot.LEGGINGS
        WearablePart.FEET -> EquipmentSlot.BOOTS
        WearablePart.OFFHAND -> EquipmentSlot.OFF_HAND
    }

    fun build(spec: WearableSpec, cosmetic: ResolvedCosmetic): ItemStack {
        val material = Material.fromKey(spec.material) ?: Material.PAPER
        var item = ItemStack.of(material)
            .with(DataComponents.ATTRIBUTE_MODIFIERS, AttributeList.EMPTY)
            .with(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay(true, setOf()))
            .withTag(TAG, cosmetic.cosmeticId)
        if (spec.itemModel != null) item = item.with(DataComponents.ITEM_MODEL, spec.itemModel)
        if (spec.dyeRgb != null) item = item.with(DataComponents.DYED_COLOR, TextColor.color(spec.dyeRgb))
        if (spec.equipmentAsset != null) {
            item = item.with(
                DataComponents.EQUIPPABLE,
                Equippable(
                    equipmentSlot(spec.part), Equippable.DEFAULT_EQUIP_SOUND, spec.equipmentAsset, null, null,
                    false, false, false, false, false, Equippable.DEFAULT_SHEARING_SOUND,
                ),
            )
        }
        return item
    }
}

/**
 * Owns the helmet, chestplate, leggings, boots and offhand of every player: the cosmetic worn there
 * is the base, other features put temporary items over it ([withOverlay]) and take them away again
 * ([clearOverlay]), which shows the cosmetic again. The elytra boost uses this for its elytra.
 *
 * Works without the cosmetic renderer as well (then only overlays exist). Main thread only.
 */
object WearableService {
    /** The overlay key of the lobby's elytra boost. */
    const val ELYTRA_BOOST = "elytra_boost"

    private const val DEFAULT_OVERLAY = "default"

    private val slots = ConcurrentHashMap<UUID, EnumMap<EquipmentSlot, OverlayStack<ItemStack>>>()

    /** The player inventory slots of the owned equipment (blocked for clicks while filled). */
    val INVENTORY_SLOTS: Set<Int> = setOf(
        PlayerInventoryUtils.HELMET_SLOT,
        PlayerInventoryUtils.CHESTPLATE_SLOT,
        PlayerInventoryUtils.LEGGINGS_SLOT,
        PlayerInventoryUtils.BOOTS_SLOT,
        PlayerInventoryUtils.OFFHAND_SLOT,
    )

    private fun stack(player: Player, slot: EquipmentSlot): OverlayStack<ItemStack> =
        slots.computeIfAbsent(player.uuid) { EnumMap(EquipmentSlot::class.java) }.getOrPut(slot) { OverlayStack() }

    private fun existing(player: Player, slot: EquipmentSlot): OverlayStack<ItemStack>? = slots[player.uuid]?.get(slot)

    private fun apply(player: Player, slot: EquipmentSlot, stack: OverlayStack<ItemStack>?) {
        player.setEquipment(slot, stack?.shown ?: ItemStack.AIR)
    }

    /** Sets the cosmetic shown in [slot] (`null` removes it); overlays stay on top. */
    fun setCosmetic(player: Player, slot: EquipmentSlot, item: ItemStack?) {
        val stack = stack(player, slot)
        stack.base = item
        apply(player, slot, stack)
    }

    /** Shows [item] in [slot] over the cosmetic until [clearOverlay] with the same [key]. */
    fun withOverlay(player: Player, slot: EquipmentSlot, item: ItemStack, key: String = DEFAULT_OVERLAY) {
        val stack = stack(player, slot)
        stack.push(key, item)
        apply(player, slot, stack)
    }

    /** Removes the overlay [key] from [slot] and shows what lies below (the cosmetic or nothing). */
    fun clearOverlay(player: Player, slot: EquipmentSlot, key: String = DEFAULT_OVERLAY) {
        val stack = existing(player, slot)
        stack?.remove(key)
        apply(player, slot, stack)
    }

    /** Whether [inventorySlot] of [player] holds something this service placed. */
    fun isOwned(player: Player, inventorySlot: Int): Boolean {
        if (inventorySlot !in INVENTORY_SLOTS) return false
        val slot = when (inventorySlot) {
            PlayerInventoryUtils.HELMET_SLOT -> EquipmentSlot.HELMET
            PlayerInventoryUtils.CHESTPLATE_SLOT -> EquipmentSlot.CHESTPLATE
            PlayerInventoryUtils.LEGGINGS_SLOT -> EquipmentSlot.LEGGINGS
            PlayerInventoryUtils.BOOTS_SLOT -> EquipmentSlot.BOOTS
            else -> EquipmentSlot.OFF_HAND
        }
        return existing(player, slot)?.shown != null
    }

    /** Whether something of this service is in the offhand of [player]. */
    fun ownsOffhand(player: Player): Boolean = existing(player, EquipmentSlot.OFF_HAND)?.shown != null

    /** Forgets [player] (on quit) without touching their equipment. */
    fun forget(player: Player) {
        slots.remove(player.uuid)
    }

    /** Removes the cosmetics (not the overlays) of every player, e.g. when the renderer stops. */
    fun clearCosmetics(players: Collection<Player>) {
        for (player in players) {
            val stacks = slots[player.uuid] ?: continue
            for ((slot, stack) in stacks) {
                if (stack.base == null) continue
                stack.base = null
                apply(player, slot, stack)
            }
        }
    }
}

/** HEAD, CHEST, LEGS, FEET and TROPHY: items in the armour slots and the offhand. */
internal object WearableRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.HEAD, CosmeticSlot.CHEST, CosmeticSlot.LEGS, CosmeticSlot.FEET, CosmeticSlot.TROPHY)

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        val spec = WearableSpecs.of(slot, cosmetic) ?: return
        WearableService.setCosmetic(player, WearableItems.equipmentSlot(spec.part), WearableItems.build(spec, cosmetic))
    }

    override fun hide(player: Player, slot: CosmeticSlot) {
        val part = WearablePart.of(slot) ?: return
        WearableService.setCosmetic(player, WearableItems.equipmentSlot(part), null)
    }

    override fun remove(player: Player) {
        WearableService.forget(player)
    }

    override fun clear() = Unit
}
