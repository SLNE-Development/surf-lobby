package dev.slne.surf.lobby.minestom.cosmetic.render.core

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.extension.editEntityMeta
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.core.api.SurfCoreApi
import dev.slne.surf.core.api.minestom.util.asPlayerViewer
import dev.slne.surf.core.api.minestom.util.surfPlayer
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.color.toTextColor
import dev.slne.surf.lobby.core.client.cosmetic.render.EffectRules
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.visibility.LobbyFriends
import dev.slne.surf.lobby.core.client.lobby.visibility.PlayerVisibilityStates
import dev.slne.surf.lobby.core.client.lobby.visibility.shows
import net.kyori.adventure.sound.Sound
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Point
import net.minestom.server.coordinate.Pos
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.EntityType
import net.minestom.server.entity.Player
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta
import net.minestom.server.entity.metadata.display.ItemDisplayMeta
import net.minestom.server.entity.metadata.display.TextDisplayMeta
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.TooltipDisplay
import net.minestom.server.network.packet.server.play.ParticlePacket
import net.minestom.server.particle.Particle
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val log = logger()

/** The ticks since the renderer started; advanced by its shared tick task. */
internal object RenderClock {
    @Volatile
    var tick: Long = 0L
}

/** One renderer per slot family, driven by [dev.slne.surf.lobby.minestom.cosmetic.render.MinestomCosmeticRenderer]. */
internal interface SlotRenderer {
    val slots: Set<CosmeticSlot>

    /** Shows [cosmetic] in [slot], replacing what was shown there. */
    fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic)

    /** Removes what is shown in [slot]. */
    fun hide(player: Player, slot: CosmeticSlot)

    /** Called every tick for every online player with cosmetic data. */
    fun tick(player: Player, motion: Motion, tick: Long) = Unit

    /** [player] leaves: remove everything of theirs. */
    fun remove(player: Player) {
        for (slot in slots) hide(player, slot)
    }

    /** The renderer stops: remove everything. */
    fun clear()
}

/**
 * Who sees a player's cosmetics: exactly those who see the player (the lobby's
 * [PlayerVisibilityStates], the same rule `VisibilityService` gives surf-api's `PlayerVisibility`,
 * and surf-core's vanish through [SurfCoreApi.canSee]). Cosmetic entities are not players, so
 * neither the lobby's viewer rule nor vanish hides them; they carry their own viewable rule instead.
 */
internal object CosmeticVisibility {

    fun canSee(viewer: Player, owner: Player): Boolean {
        if (viewer === owner || viewer.uuid == owner.uuid) return true
        return PlayerVisibilityStates.get(viewer.uuid).shows(
            isTeamMember = { owner.hasPermission(LobbyPermissions.PLAYER_VISIBILITY_TEAM) },
            isFriend = { LobbyFriends.isOnlineFriend(viewer.uuid, owner.uuid) },
        ) && SurfCoreApi.canSee(viewer.asPlayerViewer(), owner.surfPlayer)
    }

    /** The viewers of a particle or sound of [owner] at [at]: within 32 blocks and allowed to see [owner]. */
    fun viewersNear(owner: Player, at: Point): List<Player> {
        val instance = owner.instance ?: return emptyList()
        val range = EffectRules.VIEW_DISTANCE * EffectRules.VIEW_DISTANCE
        return instance.players.filter { it.position.distanceSquared(at) <= range && canSee(it, owner) }
    }
}

/** Every entity spawned for a cosmetic, by owner; used to re-evaluate visibility and to clean up. */
internal object OwnedEntities {
    private val byOwner = ConcurrentHashMap<UUID, MutableSet<Entity>>()
    private val ownerOf = ConcurrentHashMap<Entity, UUID>()

    /** Gives [entity] the owner's visibility and remembers it. Call before spawning. */
    fun bind(entity: Entity, owner: Player): Entity {
        val ownerUuid = owner.uuid
        entity.updateViewableRule { viewer -> owner.isOnline && CosmeticVisibility.canSee(viewer, owner) }
        byOwner.computeIfAbsent(ownerUuid) { ConcurrentHashMap.newKeySet() } += entity
        ownerOf[entity] = ownerUuid
        return entity
    }

    fun owner(entity: Entity): UUID? = ownerOf[entity]

    /** Removes [entity] from the world and forgets it. */
    fun despawn(entity: Entity?) {
        entity ?: return
        ownerOf.remove(entity)?.let { byOwner[it]?.remove(entity) }
        try {
            if (!entity.isRemoved) entity.remove()
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("Failed to remove a cosmetic entity")
        }
    }

    /** Re-evaluates the viewable rule of every cosmetic entity (visibility states may have changed). */
    fun refreshVisibility() {
        for (entity in ownerOf.keys) {
            if (!entity.isRemoved && entity.instance != null) entity.updateViewableRule()
        }
    }

    /** Removes whatever is still left of [owner] (safety net after the renderers cleaned up). */
    fun despawnAll(owner: UUID) {
        byOwner.remove(owner)?.forEach(::despawn)
    }

    fun despawnEverything() {
        for (owner in byOwner.keys.toList()) despawnAll(owner)
        ownerOf.clear()
    }
}

fun Vec3.toVec(): Vec = Vec(x, y, z)

fun Vec3.toPos(yaw: Float = 0f, pitch: Float = 0f): Pos = Pos(x, y, z, yaw, pitch)

fun Point.toVec3(): Vec3 = Vec3(x(), y(), z())

/** An item showing [model] (dyed with [color]), or [fallback] without a model. Tooltip hidden. */
fun modelItem(model: String?, color: CosmeticColor?, fallback: Material): ItemStack {
    var item = ItemStack.of(if (model != null) Material.PAPER else fallback)
    if (model != null) item = item.with(DataComponents.ITEM_MODEL, model)
    if (color != null) item = item.with(DataComponents.DYED_COLOR, color.toTextColor())
    return item.with(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay(true, setOf()))
}

/** A new item display showing [item]; [configure] runs inside one metadata edit. */
fun itemDisplay(item: ItemStack, configure: (ItemDisplayMeta) -> Unit = {}): Entity {
    val entity = Entity(EntityType.ITEM_DISPLAY)
    entity.setNoGravity(true)
    entity.editEntityMeta<ItemDisplayMeta> { meta ->
        meta.itemStack = item
        meta.displayContext = ItemDisplayMeta.DisplayContext.FIXED
        configure(meta)
    }
    return entity
}

/** A new text display; [configure] runs inside one metadata edit. */
fun textDisplay(configure: (TextDisplayMeta) -> Unit): Entity {
    val entity = Entity(EntityType.TEXT_DISPLAY)
    entity.setNoGravity(true)
    entity.editEntityMeta<TextDisplayMeta> { meta ->
        meta.billboardRenderConstraints = AbstractDisplayMeta.BillboardConstraints.CENTER
        configure(meta)
    }
    return entity
}

/** Spawns [entity] at [pos] in the owner's instance and then rides it on [vehicle]. */
fun spawnPassenger(entity: Entity, vehicle: Player, pos: Pos = vehicle.position) {
    val instance = vehicle.instance ?: return
    entity.setInstance(instance, pos).thenRun {
        if (!entity.isRemoved && entity.instance == vehicle.instance && vehicle.isOnline) vehicle.addPassenger(entity)
    }
}

/**
 * Keeps a passenger display on [vehicle] after instance changes (passengers do not follow).
 * Returns whether it is attached now.
 */
fun ensurePassenger(entity: Entity, vehicle: Player): Boolean {
    if (entity.isRemoved) return false
    val instance = vehicle.instance ?: return false
    if (entity.instance != instance) {
        entity.vehicle?.removePassenger(entity)
        entity.setInstance(instance, vehicle.position).thenRun {
            if (!entity.isRemoved && entity.instance == vehicle.instance) vehicle.addPassenger(entity)
        }
        return false
    }
    if (entity.vehicle !== vehicle) {
        vehicle.addPassenger(entity)
    }
    return true
}

/** Sends one particle per point to [viewers]. */
fun sendParticles(viewers: Collection<Player>, particle: Particle, points: List<Point>) {
    if (viewers.isEmpty() || points.isEmpty()) return
    for (point in points) {
        val packet = ParticlePacket(particle, point, Vec.ZERO, 0f, 1)
        for (viewer in viewers) viewer.sendPacket(packet)
    }
}

/** Sends a spread-out burst of [count] particles at [at] to [viewers]. */
fun sendBurst(viewers: Collection<Player>, particle: Particle, at: Point, spread: Double, speed: Float, count: Int) {
    val packet = ParticlePacket(particle, at, Vec(spread, spread, spread), speed, count)
    for (viewer in viewers) viewer.sendPacket(packet)
}

/** Plays [sound] at [at] for [viewers]. */
fun playSound(viewers: Collection<Player>, sound: Sound, at: Point) {
    for (viewer in viewers) viewer.playSound(sound, at)
}

/** Takes [passenger] off its vehicle, if it has one that is still in an instance. */
fun detach(passenger: Entity) {
    val vehicle = passenger.vehicle ?: return
    if (vehicle.instance != null) vehicle.removePassenger(passenger)
}
