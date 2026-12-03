package dev.slne.surf.lobby.minestom.cosmetic.render.pet

import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.extension.editEntityMeta
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.PetAbility
import dev.slne.surf.lobby.api.cosmetic.model.PetBehavior
import dev.slne.surf.lobby.api.cosmetic.model.PetSettings
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.render.PetFollow
import dev.slne.surf.lobby.core.client.cosmetic.render.PetMovement
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.minestom.cosmetic.render.core.CosmeticVisibility
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.MotionRules
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.detach
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.itemDisplay
import dev.slne.surf.lobby.minestom.cosmetic.render.core.modelItem
import dev.slne.surf.lobby.minestom.cosmetic.render.core.sendBurst
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toPos
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec3
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.ServerFlag
import net.minestom.server.coordinate.Pos
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.EntityCreature
import net.minestom.server.entity.EntityType
import net.minestom.server.entity.Player
import net.minestom.server.entity.metadata.AgeableMobMeta
import net.minestom.server.entity.metadata.EntityMeta
import net.minestom.server.entity.metadata.animal.FoxMeta
import net.minestom.server.entity.metadata.animal.tameable.CatMeta
import net.minestom.server.entity.metadata.animal.tameable.ParrotMeta
import net.minestom.server.entity.metadata.animal.tameable.TameableAnimalMeta
import net.minestom.server.entity.metadata.animal.tameable.WolfMeta
import net.minestom.server.item.Material
import net.minestom.server.particle.Particle
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val log = logger()

/**
 * PET: a vanilla mob ([dev.slne.surf.lobby.api.cosmetic.model.PetDetails.entityType]) or, for
 * custom models, an item display riding an invisible wolf. Invulnerable, follows its owner with
 * the navigator ([PetFollow]), teleports when far away or in another instance, sits with
 * [PetBehavior.SIT] or while the owner is away ([MotionRules.AFK_TICKS]).
 *
 * Abilities: RIDE (right-click the own pet, steer with the movement keys, sneak to get off; never
 * in a parkour), SHOULDER (parrots: right-click puts it on the shoulder, sneaking takes it down),
 * TRICK ([trick], for the pet menu). Right-clicking someone else's pet shows hearts.
 */
internal object PetRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.PET)

    private const val CUSTOM_MODEL_BASE = "minecraft:wolf"
    private const val PATH_REFRESH_TICKS = 10L
    private const val RIDE_SPEED = 0.28
    private const val RIDE_SPRINT_SPEED = 0.42
    private const val RIDE_JUMP = 0.5

    class State(val owner: UUID, var cosmetic: ResolvedCosmetic) {
        var entity: EntityCreature? = null
        var model: Entity? = null
        var following = false
        var sitting = false
        var onShoulder = false
        var lastPathTick = 0L

        /** Progress of a running TRICK ([PetTrick]) in ticks, `-1` without one. */
        var trickTick = -1
        var trickBase: Pos? = null

        /** Where the rider looks ([riderLook]); Minestom overwrites a passenger's yaw with the vehicle's. */
        var riderYaw: Float? = null
    }

    private val states = ConcurrentHashMap<UUID, State>()

    fun state(player: Player): State? = states[player.uuid]

    /** The owner of the pet [entity] (the mob or its model display), if it is a pet. */
    fun ownerOf(entity: Entity): UUID? {
        val owner = OwnedEntities.owner(entity) ?: return null
        val state = states[owner] ?: return null
        return owner.takeIf { state.entity === entity || state.model === entity }
    }

    private fun settings(player: Player, cosmetic: ResolvedCosmetic): PetSettings =
        CosmeticPlayerCache[player.uuid]?.petSettings(cosmetic.cosmeticId) ?: PetSettings(cosmetic.cosmeticId)

    private fun abilities(state: State): Set<PetAbility> = state.cosmetic.cosmetic.pet?.abilities.orEmpty()

    private fun vanillaType(cosmetic: ResolvedCosmetic): EntityType? =
        cosmetic.cosmetic.pet?.entityType?.let { runCatching { EntityType.fromKey(it) }.getOrNull() }

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        hide(player, slot)
        val state = State(player.uuid, cosmetic)
        states[player.uuid] = state
        spawnEntity(player, state, PetFollow.teleportTarget(player.position.toVec3(), player.position.yaw()))
    }

    private fun spawnEntity(player: Player, state: State, at: Vec3) {
        val instance = player.instance ?: return
        val cosmetic = state.cosmetic
        val vanilla = vanillaType(cosmetic)
        val creature = PetEntity(vanilla ?: EntityType.fromKey(CUSTOM_MODEL_BASE) ?: EntityType.WOLF)
        creature.isInvulnerable = true
        if (vanilla == null) creature.editEntityMeta<EntityMeta> { it.isInvisible = true; it.isSilent = true }
        state.entity = creature
        applyLook(player, state)
        OwnedEntities.bind(creature, player)

        val pos = at.toPos(player.position.yaw())
        creature.setInstance(instance, pos).thenRun {
            if (vanilla != null || creature.isRemoved) return@thenRun
            val model = itemDisplay(modelItem(cosmetic.model, cosmetic.color, Material.BONE)) { meta ->
                meta.translation = Vec(0.0, 0.5, 0.0)
                meta.posRotInterpolationDuration = 2
            }
            OwnedEntities.bind(model, player)
            state.model = model
            model.setInstance(instance, pos).thenRun { if (!creature.isRemoved) creature.addPassenger(model) }
        }
    }

    private fun despawnEntity(state: State) {
        endTrick(state)
        state.model?.let(OwnedEntities::despawn)
        state.entity?.let(OwnedEntities::despawn)
        state.model = null
        state.entity = null
        state.following = false
    }

    /** Name, baby form, variant and sitting from the cosmetic and the owner's [PetSettings]. */
    private fun applyLook(player: Player, state: State) {
        val creature = state.entity ?: return
        val settings = settings(player, state.cosmetic)
        val details = state.cosmetic.cosmetic.pet
        val variant = state.cosmetic.petVariant
        state.sitting = settings.behavior == PetBehavior.SIT

        creature.editEntityMeta<EntityMeta> { meta ->
            meta.customName = Component.text(settings.name ?: state.cosmetic.displayName("de"))
            meta.isCustomNameVisible = settings.showName
            if (meta is AgeableMobMeta) meta.isBaby = settings.baby && details?.canBeBaby == true
            if (meta is TameableAnimalMeta) {
                meta.isTamed = true
                meta.owner = player.uuid
                meta.isSitting = state.sitting
            }
            if (meta is FoxMeta) meta.isSitting = state.sitting
            try {
                when (meta) {
                    is FoxMeta -> PetVariants.foxVariant(variant)?.let { meta.variant = FoxMeta.Variant.entries[it] }
                    is ParrotMeta -> PetVariants.parrotColor(variant)?.let { meta.color = ParrotMeta.Color.entries[it] }
                    is CatMeta -> PetVariants.registryKey(variant)?.let { key ->
                        MinecraftServer.getCatVariantRegistry().getKey(Key.key(key))?.let { meta.variant = it }
                    }

                    is WolfMeta -> PetVariants.registryKey(variant)?.let { key ->
                        MinecraftServer.getWolfVariantRegistry().getKey(Key.key(key))?.let { meta.variant = it }
                    }
                }
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Invalid pet variant '%s' of %s", variant, state.cosmetic.cosmeticId)
            }
        }
    }

    private fun setSitting(state: State, sitting: Boolean) {
        val creature = state.entity ?: return
        if (state.sitting == sitting) return
        state.sitting = sitting
        creature.editEntityMeta<EntityMeta> { meta ->
            if (meta is TameableAnimalMeta) meta.isSitting = sitting
            if (meta is FoxMeta) meta.isSitting = sitting
        }
    }

    /** The settings of the pet changed: name, baby form and behaviour are updated in place. */
    fun settingsChanged(player: Player) {
        val state = states[player.uuid] ?: return
        applyLook(player, state)
    }

    override fun hide(player: Player, slot: CosmeticSlot) {
        if (player.isOnline) dismount(player)
        val state = states.remove(player.uuid) ?: return
        if (state.onShoulder) clearShoulder(player)
        state.entity?.passengers?.filterIsInstance<Player>()?.forEach(::detach)
        despawnEntity(state)
    }

    override fun tick(player: Player, motion: Motion, tick: Long) {
        val state = states[player.uuid] ?: return
        if (state.onShoulder) {
            if (LobbyHooks.isInParkour(player.uuid)) takeOffShoulder(player)
            return
        }
        val creature = state.entity ?: run {
            spawnEntity(player, state, PetFollow.teleportTarget(motion.feet, motion.yaw))
            return
        }
        if (creature.isRemoved || creature.instance == null) return

        state.model?.let { model -> if (model.vehicle == null && model.instance == creature.instance) creature.addPassenger(model) }

        if (state.trickTick >= 0) {
            trickStep(state, creature)
            return
        }

        if (player.vehicle === creature) {
            steer(player, state, creature)
            return
        }

        val behavior = settings(player, state.cosmetic).behavior
        val away = MotionRules.isAway(motion)
        val effective = if (away) PetBehavior.SIT else behavior
        setSitting(state, effective == PetBehavior.SIT)

        val sameWorld = creature.instance == player.instance
        val distance = if (sameWorld) creature.position.distance(player.position) else Double.MAX_VALUE
        when (PetFollow.decide(distance, state.following, effective, sameWorld)) {
            PetMovement.STAY -> {
                if (state.following) creature.navigator.reset()
                state.following = false
                if (tick % 20 == 0L && !state.sitting) creature.lookAt(player)
            }

            PetMovement.FOLLOW -> {
                if (!state.following || tick - state.lastPathTick >= PATH_REFRESH_TICKS) {
                    creature.navigator.setPathTo(player.position, PetFollow.STOP_DISTANCE, null)
                    state.lastPathTick = tick
                }
                state.following = true
            }

            PetMovement.TELEPORT -> {
                val target = PetFollow.teleportTarget(motion.feet, motion.yaw).toPos(motion.yaw)
                creature.navigator.reset()
                state.following = false
                if (!sameWorld) {
                    // A fresh entity is simpler than moving the mob together with its model.
                    despawnEntity(state)
                    spawnEntity(player, state, target.toVec3())
                } else {
                    creature.teleport(target)
                }
            }
        }
    }

    // ------------------------------------------------------------------ abilities

    private fun steer(player: Player, state: State, creature: EntityCreature) {
        if (LobbyHooks.isInParkour(player.uuid)) {
            dismount(player)
            return
        }
        val inputs = player.inputs()
        val forward = (if (inputs.forward()) 1.0 else 0.0) - (if (inputs.backward()) 1.0 else 0.0)
        val strafe = (if (inputs.right()) 1.0 else 0.0) - (if (inputs.left()) 1.0 else 0.0)
        val yaw = state.riderYaw ?: player.position.yaw()
        var direction = Vec3.facing(yaw) * forward + Vec3.right(yaw) * strafe
        val length = direction.length()
        if (length > 1e-6) direction = direction * (1.0 / length)
        val speed = if (inputs.sprint()) RIDE_SPRINT_SPEED else RIDE_SPEED
        val perSecond = ServerFlag.SERVER_TICKS_PER_SECOND.toDouble()
        val y = if (inputs.jump() && creature.isOnGround) RIDE_JUMP * perSecond else creature.velocity.y()
        creature.velocity = Vec(direction.x * speed * perSecond, y, direction.z * speed * perSecond)
        creature.setView(yaw, 0f)
        creature.navigator.reset()
        state.following = false
    }

    /** RIDE: [player] gets on their pet. Returns whether they did. */
    fun ride(player: Player): Boolean {
        val state = states[player.uuid] ?: return false
        val creature = state.entity ?: return false
        if (PetAbility.RIDE !in abilities(state) || LobbyHooks.isInParkour(player.uuid)) return false
        if (player.vehicle != null || creature.instance != player.instance) return false
        endTrick(state)
        setSitting(state, false)
        creature.navigator.reset()
        state.riderYaw = player.position.yaw()
        creature.addPassenger(player)
        return true
    }

    /** The rider [player] looks towards [yaw] (from their movement packets). */
    fun riderLook(player: Player, yaw: Float) {
        val state = states[player.uuid] ?: return
        if (player.vehicle === state.entity) state.riderYaw = yaw
    }

    /**
     * Gets [player] off their pet; returns whether they were riding it. They are put on the pet's
     * spot (on the ground) looking where they looked; Minestom would leave them at the seat, which
     * for small pets is inside the ground.
     */
    fun dismount(player: Player): Boolean {
        val state = states[player.uuid] ?: return false
        val creature = state.entity ?: return false
        if (player.vehicle !== creature) return false
        val look = state.riderYaw ?: player.position.yaw()
        state.riderYaw = null
        creature.removePassenger(player)
        creature.velocity = Vec(0.0, creature.velocity.y(), 0.0)
        player.teleport(creature.position.withView(look, player.position.pitch()))
        return true
    }

    private fun isParrot(state: State): Boolean = state.entity?.entityType == EntityType.PARROT ||
        vanillaType(state.cosmetic) == EntityType.PARROT

    /** SHOULDER: puts the parrot on [player]'s shoulder or takes it down. Returns whether something changed. */
    fun toggleShoulder(player: Player): Boolean {
        val state = states[player.uuid] ?: return false
        if (state.onShoulder) return takeOffShoulder(player)
        if (PetAbility.SHOULDER !in abilities(state) || !isParrot(state)) return false
        if (LobbyHooks.isInParkour(player.uuid)) return false
        val color = PetVariants.parrotColor(state.cosmetic.petVariant) ?: 0
        despawnEntity(state)
        state.onShoulder = true
        player.playerMeta.leftShoulderEntityData = color
        return true
    }

    /** Takes the parrot down from the shoulder (sneaking does too). */
    fun takeOffShoulder(player: Player): Boolean {
        val state = states[player.uuid] ?: return false
        if (!state.onShoulder) return false
        state.onShoulder = false
        clearShoulder(player)
        spawnEntity(player, state, PetFollow.teleportTarget(player.position.toVec3(), player.position.yaw()))
        return true
    }

    private fun clearShoulder(player: Player) {
        if (player.playerMeta.leftShoulderEntityData != null) player.playerMeta.leftShoulderEntityData = null
    }

    /**
     * TRICK: the pet hops once while spinning around and shows hearts ([PetTrick]). Returns whether
     * the pet can do tricks and started one.
     *
     * The hop is moved by the server tick by tick with gravity off. A velocity would reach the
     * clients only once (Minestom sends it when set and at the periodic synchronisation), and
     * clients kept lifting the pet with it after it had landed on the server.
     */
    fun trick(player: Player): Boolean {
        val state = states[player.uuid] ?: return false
        if (PetAbility.TRICK !in abilities(state)) return false
        val creature = state.entity ?: return false
        if (player.vehicle === creature || creature.isRemoved || creature.instance == null) return false
        if (state.trickTick >= 0) return true
        setSitting(state, false)
        creature.navigator.reset()
        state.following = false
        creature.setNoGravity(true)
        creature.velocity = Vec.ZERO
        state.trickBase = creature.position
        state.trickTick = 0
        hearts(player, creature)
        return true
    }

    private fun trickStep(state: State, creature: EntityCreature) {
        val base = state.trickBase ?: return endTrick(state)
        state.trickTick++
        if (state.trickTick >= PetTrick.DURATION_TICKS) {
            creature.refreshPosition(base)
            endTrick(state)
            return
        }
        creature.refreshPosition(
            base.withY(base.y() + PetTrick.height(state.trickTick)).withYaw(base.yaw() + PetTrick.spin(state.trickTick))
        )
    }

    /** Stops a running trick (also when the pet despawns or is ridden): gravity back on. */
    private fun endTrick(state: State) {
        if (state.trickTick < 0) return
        state.trickTick = -1
        state.trickBase = null
        state.entity?.let { creature ->
            creature.setNoGravity(false)
            creature.velocity = Vec.ZERO
        }
    }

    /** Heart particles over [pet], seen by everyone who sees its owner. */
    fun hearts(owner: Player, pet: Entity) {
        val at = pet.position.add(0.0, pet.boundingBox.height() + 0.3, 0.0)
        sendBurst(CosmeticVisibility.viewersNear(owner, at), Particle.HEART, at, 0.3, 0f, 5)
    }

    override fun remove(player: Player) {
        hide(player, CosmeticSlot.PET)
    }

    override fun clear() {
        for (state in states.values) {
            state.entity?.passengers?.filterIsInstance<Player>()?.forEach(::detach)
            if (state.onShoulder) {
                MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(state.owner)?.let(::clearShoulder)
            }
            despawnEntity(state)
        }
        states.clear()
    }
}

/**
 * A pet mob. Its velocity is never sent to clients: they would keep moving the pet with it between
 * the server's position updates (and after it stopped), so jumps from the path finder, riding and
 * landings looked broken. Clients only follow the positions the server sends every tick.
 */
internal class PetEntity(type: EntityType) : EntityCreature(type) {
    override fun getVelocityForPacket(): Vec = Vec.ZERO
}

/** The TRICK animation: one hop of [HEIGHT] blocks with a full turn over [DURATION_TICKS]. */
internal object PetTrick {
    const val DURATION_TICKS = 14
    const val HEIGHT = 1.0

    /** Height above the start after [tick] ticks: a parabola that is 0 at the start and the end. */
    fun height(tick: Int): Double {
        val progress = tick.coerceIn(0, DURATION_TICKS).toDouble() / DURATION_TICKS
        return 4 * HEIGHT * progress * (1 - progress)
    }

    /** Turn in degrees after [tick] ticks (one full turn over the hop). */
    fun spin(tick: Int): Float = 360f * tick.coerceIn(0, DURATION_TICKS) / DURATION_TICKS
}

/**
 * What the pet menu (menu agent, `CosmeticMenus`) can trigger on the player's pet. All functions
 * return whether something happened; call them on the main thread.
 */
object PetActions {
    /** Whether [player]'s current pet has [ability]. */
    fun hasAbility(player: Player, ability: PetAbility): Boolean =
        PetRenderer.state(player)?.cosmetic?.cosmetic?.pet?.abilities?.contains(ability) == true

    fun trick(player: Player): Boolean = PetRenderer.trick(player)

    fun ride(player: Player): Boolean = PetRenderer.ride(player)

    fun toggleShoulder(player: Player): Boolean = PetRenderer.toggleShoulder(player)
}
