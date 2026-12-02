package dev.slne.surf.lobby.core.client.lobby.event

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.core.util.runAtFixedRate
import dev.slne.surf.event.data.EventDataSource
import dev.slne.surf.event.state.EventServerState
import dev.slne.surf.event.state.EventServerStateAccess
import dev.slne.surf.redis.RedisApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlin.time.Duration.Companion.minutes

private val log = logger()

/**
 * What the lobby knows about the event server: whether it is open (a Redis sync value the event
 * server writes) and the events announced on the website ([EventDataSource]).
 */
object EventServerStates {
    @Volatile
    private var access: EventServerStateAccess? = null

    @Volatile
    private var refreshJob: Job? = null

    /** Whether the event server lets players in right now. */
    val state: EventServerState
        get() = checkNotNull(access) { "EventServerStates.register has not been called yet" }.get()

    /** Creates the sync value on [redisApi]; must run before it is frozen. */
    fun register(redisApi: RedisApi) {
        access = EventServerStateAccess(redisApi)
    }

    /** Refreshes the cached website events every five minutes on [scope]. */
    fun startEventDataRefresh(scope: CoroutineScope) {
        refreshJob?.cancel()
        refreshJob = scope.runAtFixedRate(5.minutes) {
            try {
                EventDataSource.refreshCache()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to refresh the event data")
            }
        }
    }

    fun stopEventDataRefresh() {
        refreshJob?.cancel()
        refreshJob = null
    }
}
