package dev.slne.surf.lobby.minestom.cosmetic.render

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.extension.SchedulerManager
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CatalogChange
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CooldownResult
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CooldownTracker
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.minestom.LobbyMinestomPlugin
import dev.slne.surf.lobby.minestom.cosmetic.menu.CosmeticMenus
import dev.slne.surf.lobby.minestom.cosmetic.render.back.BackRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.balloon.BalloonRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.MotionRules
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.RenderClock
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec3
import dev.slne.surf.lobby.minestom.cosmetic.render.effect.EffectRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.emote.EmoteRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.gadget.GadgetRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.pet.PetRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.title.TitleRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.wearable.WearableRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.wearable.WearableService
import dev.slne.surf.lobby.minestom.lobby.movement.DoubleJumpListener
import net.minestom.server.entity.Player
import net.minestom.server.entity.PlayerHand
import net.minestom.server.event.Event
import net.minestom.server.event.EventNode
import net.minestom.server.event.inventory.InventoryPreClickEvent
import net.minestom.server.event.player.PlayerBlockInteractEvent
import net.minestom.server.event.player.PlayerEntityInteractEvent
import net.minestom.server.event.player.PlayerInputEvent
import net.minestom.server.event.player.PlayerMoveEvent
import net.minestom.server.event.player.PlayerSwapItemEvent
import net.minestom.server.event.player.PlayerUseItemEvent
import net.minestom.server.inventory.PlayerInventory
import net.minestom.server.timer.Task
import net.minestom.server.timer.TaskSchedule
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

private val log = logger()

/**
 * The [CosmeticRenderer] of the lobby (spec 7.7): one [SlotRenderer] per slot family, driven by a
 * single tick task for all players, plus the listeners for gadgets, pets and the worn items.
 *
 * Everything runs on the main scheduler thread or the (single) tick thread, which do not run
 * concurrently.
 */
object MinestomCosmeticRenderer : CosmeticRenderer {

    private val renderers: List<SlotRenderer> = listOf(
        WearableRenderer,
        BackRenderer,
        TitleRenderer,
        BalloonRenderer,
        PetRenderer,
        EffectRenderer,
        GadgetRenderer,
    )

    private val bySlot: Map<CosmeticSlot, SlotRenderer> = renderers.flatMap { r -> r.slots.map { it to r } }.toMap()

    /** Every 20 ticks the viewable rules of all cosmetic entities are re-evaluated (visibility changes). */
    private const val VISIBILITY_REFRESH_TICKS = 20L

    /** Ticks between two clicks on a pet that count separately (a click fires several packets). */
    private const val INTERACT_DEBOUNCE_TICKS = 4L

    /** The ARRIVAL effect plays at most once a minute per player, also across reconnects. */
    private val arrivalCooldown = CooldownTracker()
    private val ARRIVAL_COOLDOWN = 60.seconds

    /** What is shown per player and slot (cosmetic id), to re-render after catalog changes. */
    private val shown = ConcurrentHashMap<UUID, EnumMap<CosmeticSlot, String>>()
    private val motions = ConcurrentHashMap<UUID, Motion>()
    private val lastInteract = ConcurrentHashMap<UUID, Long>()

    @Volatile
    private var task: Task? = null

    @Volatile
    private var node: EventNode<Event>? = null

    override fun onEnable() {
        val node = EventNode.all("surf-lobby-cosmetic-render")
        registerListeners(node)
        LobbyMinestomPlugin.eventNode.addChild(node)
        this.node = node

        DoubleJumpListener.jumpEffect = { player -> EffectRenderer.playJump(player) }

        task = SchedulerManager.scheduleTask({ tickAll() }, TaskSchedule.immediate(), TaskSchedule.tick(1))
    }

    override fun onDisable() {
        task?.cancel()
        task = null
        node?.let { LobbyMinestomPlugin.eventNode.removeChild(it) }
        node = null
        DoubleJumpListener.jumpEffect = null

        for (renderer in renderers) {
            safely("clear") { renderer.clear() }
        }
        EmoteRenderer.clear()
        WearableService.clearCosmetics(ConnectionManager.onlinePlayers)
        OwnedEntities.despawnEverything()
        shown.clear()
        motions.clear()
        lastInteract.clear()
    }

    override fun onPlayerJoin(player: Player) {
        for ((slot, cosmetic) in CosmeticAccess.resolveAllEquipped(player.uuid)) {
            render(player, slot, cosmetic)
        }
        if (arrivalCooldown.tryUse(player.uuid, "arrival", ARRIVAL_COOLDOWN) == CooldownResult.Ready) {
            if (!EffectRenderer.playArrival(player)) {
                // Nothing equipped: do not use up the cooldown.
                arrivalCooldown.clear(player.uuid)
            }
        }
    }

    override fun onPlayerQuit(player: Player) {
        for (renderer in renderers) {
            safely("quit") { renderer.remove(player) }
        }
        EmoteRenderer.remove(player)
        WearableService.forget(player)
        OwnedEntities.despawnAll(player.uuid)
        shown.remove(player.uuid)
        motions.remove(player.uuid)
        lastInteract.remove(player.uuid)
    }

    override fun onEquipChanged(player: Player, slot: CosmeticSlot, previousCosmeticId: String?, current: ResolvedCosmetic?) {
        render(player, slot, current)
    }

    override fun onStyleChanged(player: Player, cosmeticId: String) {
        val slot = CosmeticPlayerCache[player.uuid]?.slotOf(cosmeticId) ?: return
        render(player, slot, CosmeticAccess.resolveEquipped(player.uuid, slot))
    }

    override fun onPetSettingsChanged(player: Player, cosmeticId: String) {
        if (shown[player.uuid]?.get(CosmeticSlot.PET) == cosmeticId) PetRenderer.settingsChanged(player)
    }

    // Effect modes are read from the cache every tick.
    override fun onEffectSettingsChanged(player: Player, cosmeticId: String) = Unit

    override fun onCatalogChanged(change: CatalogChange) {
        for (player in ConnectionManager.onlinePlayers) {
            if (!CosmeticPlayerCache.isCached(player.uuid)) continue
            val slots = shown[player.uuid]?.filterValues(change::affects)?.keys.orEmpty()
            for (slot in slots) {
                render(player, slot, CosmeticAccess.resolveEquipped(player.uuid, slot))
            }
        }
    }

    override fun playEmote(player: Player, emote: Cosmetic): Boolean {
        // Called from command threads as well: spawn on the main scheduler.
        SchedulerManager.scheduleNextTick {
            if (player.isOnline) safely("emote") { EmoteRenderer.play(player, emote, RenderClock.tick) }
        }
        return true
    }

    /** Shows [cosmetic] in [slot] (or removes what is there for `null`). */
    private fun render(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic?) {
        val renderer = bySlot[slot] ?: return
        val slots = shown.computeIfAbsent(player.uuid) { EnumMap(CosmeticSlot::class.java) }
        safely("render $slot") {
            if (cosmetic == null) {
                slots.remove(slot)
                renderer.hide(player, slot)
            } else {
                slots[slot] = cosmetic.cosmeticId
                renderer.show(player, slot, cosmetic)
            }
        }
    }

    private fun tickAll() {
        val tick = ++RenderClock.tick
        for (player in ConnectionManager.onlinePlayers) {
            if (!shown.containsKey(player.uuid)) continue
            val motion = MotionRules.next(
                motions[player.uuid],
                player.position.toVec3(),
                player.position.yaw(),
                player.instance?.uuid,
                player.isOnGround,
            )
            motions[player.uuid] = motion
            for (renderer in renderers) {
                safely("tick") { renderer.tick(player, motion, tick) }
            }
            safely("tick") { EmoteRenderer.tick(player, motion, tick) }
        }
        if (tick % VISIBILITY_REFRESH_TICKS == 0L) safely("visibility") { OwnedEntities.refreshVisibility() }
    }

    private fun registerListeners(node: EventNode<Event>) {
        node.addListener<PlayerUseItemEvent> { event ->
            if (event.hand != PlayerHand.MAIN || !GadgetRenderer.isGadget(event.itemStack)) return@addListener
            event.isCancelled = true
            GadgetRenderer.use(event.player)
        }

        // Right-clicking while looking at a block fires this instead of the item use.
        node.addListener<PlayerBlockInteractEvent> { event ->
            if (event.hand != PlayerHand.MAIN) return@addListener
            if (!GadgetRenderer.isGadget(event.player.getItemInHand(PlayerHand.MAIN))) return@addListener
            GadgetRenderer.use(event.player)
        }

        node.addListener<PlayerEntityInteractEvent> { event ->
            if (event.hand != PlayerHand.MAIN) return@addListener
            val owner = PetRenderer.ownerOf(event.target) ?: return@addListener
            val player = event.player
            val tick = RenderClock.tick
            val last = lastInteract.put(player.uuid, tick)
            if (last != null && tick - last < INTERACT_DEBOUNCE_TICKS) return@addListener

            if (owner != player.uuid) {
                ConnectionManager.getOnlinePlayerByUuid(owner)?.let { PetRenderer.hearts(it, event.target) }
                return@addListener
            }
            when {
                player.isSneaking -> CosmeticMenus.openPetSettings(player)
                PetRenderer.ride(player) -> Unit
                PetRenderer.toggleShoulder(player) -> Unit
                else -> PetRenderer.hearts(player, event.target)
            }
        }

        // Riding: the pet turns where its rider looks.
        node.addListener<PlayerMoveEvent> { event ->
            if (event.player.vehicle != null) PetRenderer.riderLook(event.player, event.newPosition.yaw())
        }

        node.addListener<PlayerInputEvent> { event ->
            if (!event.hasPressedShiftKey()) return@addListener
            val player = event.player
            if (!PetRenderer.dismount(player)) PetRenderer.takeOffShoulder(player)
        }

        // The worn cosmetics cannot be taken out (the lobby already blocks this outside creative).
        node.addListener<InventoryPreClickEvent> { event ->
            if (event.inventory !is PlayerInventory) return@addListener
            if (WearableService.isOwned(event.player, event.slot)) event.isCancelled = true
        }

        node.addListener<PlayerSwapItemEvent> { event ->
            if (WearableService.ownsOffhand(event.player)) event.isCancelled = true
        }
    }

    private inline fun safely(what: String, action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("The cosmetic renderer failed to %s", what)
        }
    }
}
