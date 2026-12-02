package dev.slne.surf.lobby.api

import dev.slne.surf.lobby.api.navigator.SurfNavigatorApi
import dev.slne.surf.lobby.api.visibility.SurfVisibilityApi
import dev.slne.surf.lobby.api.parkour.SurfParkourApi
import dev.slne.surf.lobby.api.cosmetic.SurfCosmeticApi
import java.util.*

/**
 * Single entry point to every feature of surf-lobby.
 *
 * Each accessor resolves its service lazily, so a platform only needs to provide the services of
 * the features it actually uses (the microservice, for example, has no lobby menus).
 *
 * The feature specific entry points (e.g. [SurfNavigatorApi.Companion]) remain available and
 * resolve to the same instances.
 */
object SurfLobbyApi {

    /** The player with the given [uuid], with access to every feature. See [SurfLobbyPlayer]. */
    fun player(uuid: UUID): SurfLobbyPlayer = SurfLobbyPlayer(uuid)

    /** The navigator menu and the spawn (lobby servers only). */
    val navigator: SurfNavigatorApi get() = SurfNavigatorApi.INSTANCE

    /** Which other players a player sees (lobby servers only). */
    val visibility: SurfVisibilityApi get() = SurfVisibilityApi.INSTANCE

    /** The parkours of the lobby: runs, stats and the parkour menu (lobby servers only). */
    val parkour: SurfParkourApi get() = SurfParkourApi.INSTANCE

    /** Cosmetics and trophies (lobby servers only). */
    val cosmetics: SurfCosmeticApi get() = SurfCosmeticApi.INSTANCE
}
