package dev.slne.surf.lobby.core.client.lobby.platform

import dev.slne.surf.api.core.util.requiredService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import net.kyori.adventure.audience.Audience
import java.util.*

private val platform = requiredService<LobbyPlatform>()

/**
 * The platform operations the shared lobby logic relies on, implemented once by the runtime
 * module.
 */
interface LobbyPlatform {

    /** Whether the player identified by [playerUuid] is online here and has [permission]. */
    fun hasPermission(playerUuid: UUID, permission: String): Boolean

    /** The player identified by [playerUuid], or `null` while they are not on this server. */
    fun audience(playerUuid: UUID): Audience?

    /** Launches [block] off the tick thread; failures are logged by the platform's scope. */
    fun launch(block: suspend CoroutineScope.() -> Unit): Job

    companion object : LobbyPlatform by platform
}
