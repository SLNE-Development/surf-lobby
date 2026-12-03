package dev.slne.surf.lobby.minestom.cosmetic.render.effect

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.EffectDetails
import dev.slne.surf.lobby.api.cosmetic.model.EffectMode
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.color.toTextColor
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.render.EffectFrame
import dev.slne.surf.lobby.core.client.cosmetic.render.EffectRules
import dev.slne.surf.lobby.core.client.cosmetic.render.EffectShapes
import dev.slne.surf.lobby.core.client.cosmetic.render.TrailRules
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import dev.slne.surf.lobby.minestom.cosmetic.render.back.BackMotion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.CosmeticVisibility
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.RenderClock
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.itemDisplay
import dev.slne.surf.lobby.minestom.cosmetic.render.core.modelItem
import dev.slne.surf.lobby.minestom.cosmetic.render.core.playSound
import dev.slne.surf.lobby.minestom.cosmetic.render.core.sendParticles
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toPos
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec3
import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.Player
import net.minestom.server.item.Material
import net.minestom.server.particle.Particle
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val log = logger()

/**
 * PARTICLE, GROUND, TRAIL, JUMP and ARRIVAL: points from [EffectShapes] sent as particle packets
 * to the viewers within 32 blocks who see the owner, at most [ParticleBudget.MAX_PER_TICK] per
 * player and tick. Tintable effects use DUST in the chosen colour.
 *
 * - PARTICLE/GROUND: every [EffectRules.CONTINUOUS_INTERVAL_TICKS] ticks while [EffectRules.isShown]
 *   for the owner's [EffectMode], animated at [EffectRules.animationTick]; GROUND with a model
 *   additionally lies as a flat item display under the feet.
 * - TRAIL: a frame every [TrailRules.SPACING] blocks walked; with a model also flat displays that
 *   vanish after [TRAIL_DISPLAY_TICKS] (at most [MAX_TRAIL_DISPLAYS]).
 * - JUMP/ARRIVAL: one-shot effects for [EffectShapes.BURST_TICKS] ticks, a frame every
 *   [EffectRules.ONE_SHOT_INTERVAL_TICKS] ([playJump], [playArrival]).
 */
internal object EffectRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.PARTICLE, CosmeticSlot.GROUND, CosmeticSlot.TRAIL, CosmeticSlot.JUMP, CosmeticSlot.ARRIVAL)

    const val TRAIL_DISPLAY_TICKS = 60L
    const val MAX_TRAIL_DISPLAYS = 12
    const val ONE_SHOT_TICKS = EffectShapes.BURST_TICKS.toLong()

    /** Size of tinted (DUST) particles; 1 hid the player behind them. */
    const val DUST_SCALE = 0.6f

    private class OneShot(val cosmetic: ResolvedCosmetic, val details: EffectDetails, val origin: Vec3, val yaw: Float, val start: Long)

    private class State(val seed: Int) {
        val equipped = EnumMap<CosmeticSlot, ResolvedCosmetic>(CosmeticSlot::class.java)
        var groundDisplay: Entity? = null
        var trailLast: Vec3? = null
        val trailDisplays = ArrayDeque<Pair<Entity, Long>>()
        val oneShots = ArrayList<OneShot>()
    }

    private val states = ConcurrentHashMap<UUID, State>()
    private val particles = ConcurrentHashMap<String, Particle>()

    private fun state(player: Player) = states.computeIfAbsent(player.uuid) { State(player.uuid.hashCode()) }

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        val state = state(player)
        hideParts(state, slot)
        if (cosmetic.cosmetic.effect == null) return
        state.equipped[slot] = cosmetic
        if (slot == CosmeticSlot.GROUND && cosmetic.model != null) spawnGround(player, state, cosmetic)
    }

    override fun hide(player: Player, slot: CosmeticSlot) {
        val state = states[player.uuid] ?: return
        hideParts(state, slot)
    }

    private fun hideParts(state: State, slot: CosmeticSlot) {
        state.equipped.remove(slot)
        state.oneShots.removeIf { it.cosmetic.cosmetic.slot == slot }
        when (slot) {
            CosmeticSlot.GROUND -> {
                OwnedEntities.despawn(state.groundDisplay)
                state.groundDisplay = null
            }

            CosmeticSlot.TRAIL -> {
                state.trailDisplays.forEach { OwnedEntities.despawn(it.first) }
                state.trailDisplays.clear()
                state.trailLast = null
            }

            else -> Unit
        }
    }

    override fun remove(player: Player) {
        val state = states.remove(player.uuid) ?: return
        for (slot in slots) hideParts(state, slot)
    }

    override fun clear() {
        for (state in states.values) for (slot in slots) hideParts(state, slot)
        states.clear()
    }

    /** Plays the JUMP effect of [player]; returns whether one is equipped (the default particles are skipped then). */
    fun playJump(player: Player): Boolean = playOneShot(player, CosmeticSlot.JUMP)

    /** Plays the ARRIVAL effect of [player]; returns whether one is equipped. */
    fun playArrival(player: Player): Boolean = playOneShot(player, CosmeticSlot.ARRIVAL)

    private fun playOneShot(player: Player, slot: CosmeticSlot): Boolean {
        val state = states[player.uuid] ?: return false
        val cosmetic = state.equipped[slot] ?: return false
        val details = cosmetic.cosmetic.effect ?: return false
        val origin = player.position.toVec3()
        state.oneShots += OneShot(cosmetic, details, origin, player.position.yaw(), RenderClock.tick)
        details.sound?.let { playEffectSound(player, it, origin) }
        return true
    }

    private fun playEffectSound(owner: Player, key: String, at: Vec3) {
        try {
            val sound = Sound.sound(Key.key(key), Sound.Source.PLAYER, 1f, 1f)
            playSound(CosmeticVisibility.viewersNear(owner, at.toVec()), sound, at.toVec())
        } catch (e: Exception) {
            log.atFine().withCause(e).log("Invalid effect sound %s", key)
        }
    }

    /** The particle to draw [details] with: DUST in [color] when the effect is tinted. */
    fun particle(details: EffectDetails, color: CosmeticColor?): Particle {
        val cacheKey = if (color != null) "dust|${color.rgb}" else details.particle
        return particles.computeIfAbsent(cacheKey) {
            if (color != null) {
                Particle.DUST.withColor(color.toTextColor()).withScale(DUST_SCALE)
            } else {
                runCatching { Particle.fromKey(details.particle) }.getOrNull() ?: Particle.END_ROD
            }
        }
    }

    private fun mode(player: Player, cosmetic: ResolvedCosmetic): EffectMode =
        CosmeticPlayerCache[player.uuid]?.effectSettings(cosmetic.cosmeticId)?.mode ?: EffectMode.ALWAYS

    override fun tick(player: Player, motion: Motion, tick: Long) {
        val state = states[player.uuid] ?: return
        if (state.equipped.isEmpty() && state.oneShots.isEmpty() && state.trailDisplays.isEmpty()) return
        val groups = ArrayList<Pair<Particle, List<Vec3>>>(4)

        // One-shots first: they are rare and would be noticed missing.
        val iterator = state.oneShots.iterator()
        while (iterator.hasNext()) {
            val shot = iterator.next()
            val age = tick - shot.start
            if (age >= ONE_SHOT_TICKS) {
                iterator.remove()
                continue
            }
            if (age % EffectRules.ONE_SHOT_INTERVAL_TICKS != 0L) continue
            val points = EffectShapes.points(shot.details, EffectFrame(age, shot.yaw, state.seed)).map { shot.origin + it }
            groups += particle(shot.details, shot.cosmetic.color) to points
        }

        val drawContinuous = EffectRules.drawsContinuous(tick, state.seed)
        for (slot in CONTINUOUS) {
            if (!drawContinuous) break
            val cosmetic = state.equipped[slot] ?: continue
            val details = cosmetic.cosmetic.effect ?: continue
            if (!EffectRules.isShown(mode(player, cosmetic), motion.moving, motion.ticksStanding)) continue
            val frame = EffectFrame(EffectRules.animationTick(tick), motion.yaw, state.seed)
            groups += particle(details, cosmetic.color) to EffectShapes.points(details, frame).map { motion.feet + it }
        }

        state.equipped[CosmeticSlot.TRAIL]?.let { cosmetic ->
            val details = cosmetic.cosmetic.effect ?: return@let
            if (motion.teleported || motion.worldChanged) state.trailLast = null
            if (!motion.moving) return@let
            if (!TrailRules.shouldEmit(details.shape, state.trailLast, motion.feet, motion.onGround)) return@let
            state.trailLast = motion.feet
            val origin = TrailRules.origin(motion.feet, motion.yaw)
            groups += particle(details, cosmetic.color) to EffectShapes.points(details, EffectFrame(tick, motion.yaw, state.seed)).map { origin + it }
            if (cosmetic.model != null) spawnTrailDisplay(player, state, cosmetic, origin, tick)
        }
        expireTrail(state, tick)
        state.groundDisplay?.let { display ->
            if (display.instance != player.instance) {
                player.instance?.let { display.setInstance(it, groundPos(motion.feet)) }
            } else if (motion.moving || motion.teleported) {
                display.teleport(groundPos(motion.feet))
            }
        }

        if (groups.isEmpty()) return
        val viewers = CosmeticVisibility.viewersNear(player, player.position)
        if (viewers.isEmpty()) return
        for ((particle, points) in ParticleBudget.take(groups)) {
            sendParticles(viewers, particle, points.map { it.toVec() })
        }
    }

    private val CONTINUOUS = listOf(CosmeticSlot.PARTICLE, CosmeticSlot.GROUND)

    private fun groundPos(feet: Vec3) = Vec3(feet.x, feet.y + EffectShapes.GROUND_OFFSET, feet.z).toPos()

    private fun flatDisplay(cosmetic: ResolvedCosmetic, size: Double): Entity =
        itemDisplay(modelItem(cosmetic.model, cosmetic.color, Material.PAPER)) { meta ->
            meta.leftRotation = BackMotion.xRotation(-90.0)
            meta.scale = Vec(size, size, size)
            meta.posRotInterpolationDuration = 2
        }

    private fun spawnGround(player: Player, state: State, cosmetic: ResolvedCosmetic) {
        val instance = player.instance ?: return
        val radius = cosmetic.cosmetic.effect?.radius?.toDouble() ?: 1.0
        val display = flatDisplay(cosmetic, (radius * 2).coerceIn(0.5, 6.0))
        OwnedEntities.bind(display, player)
        display.setInstance(instance, groundPos(player.position.toVec3()))
        state.groundDisplay = display
    }

    private fun spawnTrailDisplay(player: Player, state: State, cosmetic: ResolvedCosmetic, origin: Vec3, tick: Long) {
        val instance = player.instance ?: return
        while (state.trailDisplays.size >= MAX_TRAIL_DISPLAYS) OwnedEntities.despawn(state.trailDisplays.removeFirst().first)
        val display = flatDisplay(cosmetic, 0.6)
        OwnedEntities.bind(display, player)
        display.setInstance(instance, groundPos(origin))
        state.trailDisplays.addLast(display to tick)
    }

    private fun expireTrail(state: State, tick: Long) {
        while (true) {
            val (display, spawned) = state.trailDisplays.firstOrNull() ?: return
            if (tick - spawned < TRAIL_DISPLAY_TICKS) return
            state.trailDisplays.removeFirst()
            OwnedEntities.despawn(display)
        }
    }
}
