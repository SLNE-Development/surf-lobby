package dev.slne.surf.lobby.core.client.cosmetic.cooldown

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Result of [CooldownTracker.tryUse]. */
sealed interface CooldownResult {
    /** The use was allowed; the cooldown started. */
    data object Ready : CooldownResult

    /** Still cooling down for [remaining]; nothing changed. */
    data class CoolingDown(val remaining: Duration) : CooldownResult
}

/**
 * Cooldowns per player and key (a gadget id, `emote`). Thread-safe; [clock] returns milliseconds
 * and exists for tests.
 */
class CooldownTracker(private val clock: () -> Long = System::currentTimeMillis) {
    private val readyAt = ConcurrentHashMap<UUID, ConcurrentHashMap<String, Long>>()

    /** Starts [cooldown] for [key] if it is not running; otherwise reports the remaining time. */
    fun tryUse(playerUuid: UUID, key: String, cooldown: Duration): CooldownResult {
        val now = clock()
        val keys = readyAt.computeIfAbsent(playerUuid) { ConcurrentHashMap() }
        var result: CooldownResult = CooldownResult.Ready
        keys.compute(key) { _, until ->
            if (until != null && until > now) {
                result = CooldownResult.CoolingDown((until - now).milliseconds)
                until
            } else {
                now + cooldown.inWholeMilliseconds
            }
        }
        return result
    }

    /** The remaining cooldown of [key], [Duration.ZERO] if none runs. */
    fun remaining(playerUuid: UUID, key: String): Duration {
        val until = readyAt[playerUuid]?.get(key) ?: return Duration.ZERO
        return (until - clock()).coerceAtLeast(0).milliseconds
    }

    /** Forgets every cooldown of the player (on quit). */
    fun clear(playerUuid: UUID) {
        readyAt.remove(playerUuid)
    }
}

/** The cooldowns of gadgets and emotes on this server. */
object CosmeticCooldowns {
    /** Cooldown of a gadget whose catalog entry has none (or 0). */
    val DEFAULT_GADGET_COOLDOWN: Duration = 10.seconds

    /** Cooldown between two emotes (shared by all emotes). */
    val EMOTE_COOLDOWN: Duration = 10.seconds

    /** The key all emotes share in [emotes]. */
    const val EMOTE_KEY = "emote"

    /** Keyed by gadget cosmetic id. */
    val gadgets = CooldownTracker()

    /** Keyed by [EMOTE_KEY]. */
    val emotes = CooldownTracker()

    /** The cooldown of a gadget: its catalog value, or [DEFAULT_GADGET_COOLDOWN]. */
    fun gadgetCooldown(cosmetic: Cosmetic): Duration =
        cosmetic.gadget?.cooldownSeconds?.takeIf { it > 0 }?.seconds ?: DEFAULT_GADGET_COOLDOWN

    fun tryUseGadget(playerUuid: UUID, cosmetic: Cosmetic): CooldownResult =
        gadgets.tryUse(playerUuid, cosmetic.id, gadgetCooldown(cosmetic))

    fun tryUseEmote(playerUuid: UUID): CooldownResult = emotes.tryUse(playerUuid, EMOTE_KEY, EMOTE_COOLDOWN)

    fun clear(playerUuid: UUID) {
        gadgets.clear(playerUuid)
        emotes.clear(playerUuid)
    }
}
