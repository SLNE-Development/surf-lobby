package dev.slne.surf.lobby.minestom.cosmetic.render.gadget

import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.i18n.languageOf
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.api.minestom.extension.editEntityMeta
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.GadgetType
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CosmeticCooldowns
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.render.Vec3
import dev.slne.surf.lobby.core.client.cosmetic.service.ActionCheck
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticActions
import dev.slne.surf.lobby.core.client.lobby.hotbar.HotbarSlots
import dev.slne.surf.lobby.minestom.cosmetic.render.core.CosmeticVisibility
import dev.slne.surf.lobby.minestom.cosmetic.render.core.Motion
import dev.slne.surf.lobby.minestom.cosmetic.render.core.OwnedEntities
import dev.slne.surf.lobby.minestom.cosmetic.render.core.RenderClock
import dev.slne.surf.lobby.minestom.cosmetic.render.core.SlotRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.core.modelItem
import dev.slne.surf.lobby.minestom.cosmetic.render.core.playSound
import dev.slne.surf.lobby.minestom.cosmetic.render.core.sendBurst
import dev.slne.surf.lobby.minestom.cosmetic.render.core.sendParticles
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec
import dev.slne.surf.lobby.minestom.cosmetic.render.core.toVec3
import net.kyori.adventure.sound.Sound
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import net.minestom.server.ServerFlag
import net.minestom.server.color.Color
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Pos
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Entity
import net.minestom.server.entity.EntityType
import net.minestom.server.entity.Player
import net.minestom.server.entity.metadata.item.SnowballMeta
import net.minestom.server.entity.metadata.projectile.FireworkRocketMeta
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.FireworkExplosion
import net.minestom.server.item.component.FireworkList
import net.minestom.server.particle.Particle
import net.minestom.server.sound.SoundEvent
import net.minestom.server.tag.Tag
import net.minestom.server.timer.TaskSchedule
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

/**
 * GADGET: the gadget's item in hotbar slot [HotbarSlots.GADGET] (tagged with [TAG], which the
 * lobby's hotbar listener does not know and therefore ignores). Using it runs
 * [CosmeticActions.tryUseGadget] (parkour and cooldown) and shows the gadget; the running cooldown
 * is shown in the action bar while the gadget is held.
 *
 * CONFETTI, FIREWORK and SNOWBALL are visual only (no damage, no knockback); GRAPPLE pulls the
 * player towards the block they look at within [GadgetMath.grappleRange].
 */
internal object GadgetRenderer : SlotRenderer {
    override val slots = setOf(CosmeticSlot.GADGET)

    /** Marks the gadget item (value: the cosmetic id). */
    val TAG: Tag<String> = Tag.String("surf_lobby:cosmetic_gadget")

    private val CONFETTI_COLORS = listOf(0xF94144, 0xF8961E, 0xF9C74F, 0x90BE6D, 0x43AA8B, 0x577590, 0xC77DFF)

    /** The tick of each player's last use, so a click firing two events is used once. */
    private val lastUse = ConcurrentHashMap<UUID, Long>()

    /** Players whose cooldown bar is showing; cleared (with a "ready" bar) once it ran out. */
    private val showingCooldown = ConcurrentHashMap.newKeySet<UUID>()

    override fun show(player: Player, slot: CosmeticSlot, cosmetic: ResolvedCosmetic) {
        player.inventory.setItemStack(HotbarSlots.GADGET, item(player, cosmetic))
    }

    override fun hide(player: Player, slot: CosmeticSlot) {
        val current = player.inventory.getItemStack(HotbarSlots.GADGET)
        if (current.hasTag(TAG)) player.inventory.setItemStack(HotbarSlots.GADGET, ItemStack.AIR)
        showingCooldown.remove(player.uuid)
    }

    override fun remove(player: Player) {
        lastUse.remove(player.uuid)
        showingCooldown.remove(player.uuid)
    }

    override fun clear() {
        lastUse.clear()
        showingCooldown.clear()
    }

    /** The gadget item of [cosmetic] in the hotbar of [player] (lore in their language). */
    fun item(player: Player, cosmetic: ResolvedCosmetic): ItemStack {
        val type = cosmetic.cosmetic.gadget?.type
        val fallback = when (type) {
            GadgetType.CONFETTI -> Material.FIREWORK_STAR
            GadgetType.FIREWORK -> Material.FIREWORK_ROCKET
            GadgetType.SNOWBALL -> Material.SNOWBALL
            GadgetType.GRAPPLE -> Material.FISHING_ROD
            null -> Material.BLAZE_ROD
        }
        val name = Component.text(cosmetic.displayName(languageOf(player.uuid)), CosmeticMessages.rarityColor(cosmetic.cosmetic.rarity))
            .decoration(TextDecoration.ITALIC, false)
        return modelItem(cosmetic.model, cosmetic.color, fallback)
            .with(DataComponents.CUSTOM_NAME, name)
            .with(DataComponents.LORE, listOf(CosmeticMenuTexts.text(languageOf(player.uuid), CosmeticMenuTexts.GADGET_USE, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)))
            .without(DataComponents.TOOLTIP_DISPLAY)
            .withTag(TAG, cosmetic.cosmeticId)
    }

    fun isGadget(item: ItemStack): Boolean = item.hasTag(TAG)

    /** [player] right-clicked with the gadget. */
    fun use(player: Player) {
        val tick = RenderClock.tick
        if (lastUse.put(player.uuid, tick) == tick) return

        // A grapple without a block in reach does nothing, so it must not use up the cooldown either.
        val held = player.inventory.getItemStack(HotbarSlots.GADGET).getTag(TAG)?.let { CosmeticCatalog[it] }
        val grapple = held?.gadget?.takeIf { it.type == GadgetType.GRAPPLE }
        if (grapple != null && CosmeticCooldowns.gadgets.remaining(player.uuid, held.id) <= Duration.ZERO) {
            val range = GadgetMath.grappleRange(grapple.maxRange)
            if (player.getTargetBlockPosition(range) == null) {
                player.sendActionBar(player.translate("cosmetic.gadget.no-target", "range" to range))
                return
            }
        }

        when (val check = CosmeticActions.tryUseGadget(player.uuid)) {
            is ActionCheck.Ready -> {
                perform(player, check.cosmetic)
                showingCooldown += player.uuid
            }

            is ActionCheck.CoolingDown -> player.sendActionBar(CosmeticMessages.cooldown(player, check.remaining))
            else -> check.message(player)?.let(player::sendMessage)
        }
    }

    override fun tick(player: Player, motion: Motion, tick: Long) {
        if (tick % 5 != 0L || player.uuid !in showingCooldown) return
        val cosmetic = player.inventory.getItemStack(HotbarSlots.GADGET).getTag(TAG)?.let { CosmeticCatalog[it] } ?: return
        val remaining = CosmeticCooldowns.gadgets.remaining(player.uuid, cosmetic.id)
        if (remaining <= Duration.ZERO) {
            showingCooldown -= player.uuid
            if (player.heldSlot.toInt() == HotbarSlots.GADGET) {
                player.sendActionBar(player.translate("cosmetic.gadget.ready", "name" to cosmetic.displayName(languageOf(player.uuid))))
            }
            return
        }
        if (player.heldSlot.toInt() != HotbarSlots.GADGET) return
        player.sendActionBar(cooldownBar(languageOf(player.uuid), cosmetic, remaining))
    }

    private fun cooldownBar(language: String, cosmetic: Cosmetic, remaining: Duration): Component {
        val (filled, empty) = GadgetMath.cooldownBar(remaining, CosmeticCooldowns.gadgetCooldown(cosmetic))
        return Component.text()
            .append(Component.text(cosmetic.displayName(language) + " ", NamedTextColor.GRAY))
            .append(Component.text("|".repeat(filled), NamedTextColor.GREEN))
            .append(Component.text("|".repeat(empty), NamedTextColor.DARK_GRAY))
            .append(Component.text(" " + GadgetMath.cooldownText(remaining), NamedTextColor.GRAY))
            .build()
    }

    private fun perform(player: Player, cosmetic: Cosmetic) {
        when (cosmetic.gadget?.type) {
            GadgetType.CONFETTI -> confetti(player)
            GadgetType.FIREWORK -> firework(player)
            GadgetType.SNOWBALL -> snowball(player)
            GadgetType.GRAPPLE -> grapple(player, GadgetMath.grappleRange(cosmetic.gadget?.maxRange))
            null -> Unit
        }
    }

    private fun eye(player: Player): Pos = player.position.add(0.0, player.eyeHeight, 0.0)

    private fun confetti(player: Player) {
        val at = eye(player).add(player.position.direction().mul(1.5))
        val viewers = CosmeticVisibility.viewersNear(player, at)
        for (rgb in CONFETTI_COLORS) {
            sendBurst(viewers, Particle.DUST.withColor(TextColor.color(rgb)).withScale(1.2f), at, 0.6, 0.1f, 8)
        }
        playSound(viewers, Sound.sound(SoundEvent.ENTITY_FIREWORK_ROCKET_TWINKLE, Sound.Source.PLAYER, 0.8f, 1.4f), at)
    }

    private fun firework(player: Player) {
        val instance = player.instance ?: return
        val colors = CONFETTI_COLORS.shuffled().take(3).map { Color(it) }
        val info = ItemStack.of(Material.FIREWORK_ROCKET).with(
            DataComponents.FIREWORKS,
            FireworkList(1, listOf(FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL, colors, listOf(Color(0xFFFFFF)), true, true))),
        )
        val rocket = Entity(EntityType.FIREWORK_ROCKET)
        rocket.setNoGravity(true)
        rocket.editEntityMeta<FireworkRocketMeta> { it.fireworkInfo = info }
        OwnedEntities.bind(rocket, player)
        val start = player.position.add(0.0, 0.5, 0.0)
        rocket.setInstance(instance, start).thenRun {
            rocket.velocity = Vec(0.0, 0.9 * ServerFlag.SERVER_TICKS_PER_SECOND, 0.0)
        }
        playSound(CosmeticVisibility.viewersNear(player, start), Sound.sound(SoundEvent.ENTITY_FIREWORK_ROCKET_LAUNCH, Sound.Source.PLAYER, 1f, 1f), start)
        // Entity event 17: the client plays the explosion of the rocket's firework item.
        rocket.scheduler().buildTask {
            rocket.triggerStatus(17)
            rocket.scheduler().buildTask { OwnedEntities.despawn(rocket) }.delay(TaskSchedule.tick(2)).schedule()
        }.delay(TaskSchedule.tick(18)).schedule()
    }

    private fun snowball(player: Player) {
        val instance = player.instance ?: return
        val ball = Entity(EntityType.SNOWBALL)
        ball.editEntityMeta<SnowballMeta> { it.item = ItemStack.of(Material.SNOWBALL) }
        OwnedEntities.bind(ball, player)
        val start = eye(player).add(player.position.direction().mul(0.5))
        val velocity = player.position.direction().mul(1.6 * ServerFlag.SERVER_TICKS_PER_SECOND)
        ball.setInstance(instance, start).thenRun { ball.velocity = velocity }
        playSound(CosmeticVisibility.viewersNear(player, start), Sound.sound(SoundEvent.ENTITY_SNOWBALL_THROW, Sound.Source.PLAYER, 0.6f, 0.8f), start)

        var previous = start
        ball.scheduler().buildTask {
            if (ball.isRemoved) return@buildTask
            val position = ball.position
            val hitBlock = ball.aliveTicks > 2 && position.distance(previous) < 0.05
            val solid = ball.instance?.getBlock(position)?.solid() == true
            val hitPlayer = ball.instance?.players?.any { it !== player && it.position.add(0.0, 0.9, 0.0).distanceSquared(position) < 1.0 } == true
            previous = position
            if (hitBlock || solid || hitPlayer || ball.aliveTicks > 60) {
                val viewers = CosmeticVisibility.viewersNear(player, position)
                sendBurst(viewers, Particle.ITEM_SNOWBALL, position, 0.2, 0.1f, 10)
                sendBurst(viewers, Particle.SNOWFLAKE, position, 0.3, 0.02f, 6)
                OwnedEntities.despawn(ball)
            }
        }.repeat(TaskSchedule.tick(1)).schedule()
    }

    private fun grapple(player: Player, range: Int) {
        val target = player.getTargetBlockPosition(range)
        if (target == null) {
            player.sendActionBar(player.translate("cosmetic.gadget.no-target", "range" to range))
            return
        }
        val to = Vec3(target.blockX() + 0.5, target.blockY() + 1.0, target.blockZ() + 0.5)
        val from = player.position.toVec3()
        val velocity = GadgetMath.grappleVelocity(from, to)
        player.velocity = velocity.toVec().mul(ServerFlag.SERVER_TICKS_PER_SECOND.toDouble())

        val viewers = CosmeticVisibility.viewersNear(player, player.position)
        sendParticles(viewers, Particle.CRIT, GadgetMath.line(eye(player).toVec3(), to, 12).map { it.toVec() })
        playSound(viewers, Sound.sound(SoundEvent.ENTITY_FISHING_BOBBER_RETRIEVE, Sound.Source.PLAYER, 1f, 1f), player.position)
    }
}
