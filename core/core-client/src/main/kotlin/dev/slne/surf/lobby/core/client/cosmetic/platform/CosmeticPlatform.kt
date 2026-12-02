package dev.slne.surf.lobby.core.client.cosmetic.platform

import dev.slne.surf.api.core.util.requiredService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import net.kyori.adventure.audience.Audience
import java.util.*

private val platform = requiredService<CosmeticPlatform>()

/**
 * The platform operations the shared cosmetic logic relies on, implemented once by the runtime
 * module (`MinestomCosmeticPlatform`).
 */
interface CosmeticPlatform {

    /** Whether the player is online on this server and has [permission]; `false` while they are not here. */
    fun hasPermission(playerUuid: UUID, permission: String): Boolean

    /** Whether the player is online on this server. */
    fun isOnline(playerUuid: UUID): Boolean

    /** The player identified by [playerUuid], or `null` while they are not on this server. */
    fun audience(playerUuid: UUID): Audience?

    /** The name of the player, or `null` while they are not on this server. */
    fun playerName(playerUuid: UUID): String?

    /** Every player online on this server. */
    fun onlinePlayers(): Collection<UUID>

    /** Launches [block] off the tick thread; failures are logged by the platform's scope. */
    fun launch(block: suspend CoroutineScope.() -> Unit): Job

    companion object : CosmeticPlatform by platform {
        val INSTANCE: CosmeticPlatform get() = platform
    }
}
