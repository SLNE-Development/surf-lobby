package dev.slne.surf.lobby.api

import dev.slne.surf.lobby.api.lobby.SurfLobbyCoreApi
import dev.slne.surf.lobby.api.parkour.SurfParkourApi
import java.util.*

/**
 * Single entry point to every feature of surf-lobby.
 *
 * Each accessor resolves its service lazily, so a platform only needs to provide the services of
 * the features it actually uses (the microservice, for example, has no lobby menus).
 *
 * The feature specific entry points (e.g. [SurfLobbyCoreApi.Companion]) remain available and
 * resolve to the same instances.
 */
object SurfLobbyApi {

    /** The player with the given [uuid], with access to every feature. See [SurfLobbyPlayer]. */
    fun player(uuid: UUID): SurfLobbyPlayer = SurfLobbyPlayer(uuid)

    /** The lobby itself: navigator, player visibility and spawn (lobby servers only). */
    val lobby: SurfLobbyCoreApi get() = SurfLobbyCoreApi.INSTANCE

    /** The parkours of the lobby: runs, stats and the parkour menu (lobby servers only). */
    val parkour: SurfParkourApi get() = SurfParkourApi.INSTANCE
}
