package dev.slne.surf.lobby.api

import dev.slne.surf.lobby.api.navigator.NavigatorCapability
import dev.slne.surf.lobby.api.visibility.VisibilityCapability
import dev.slne.surf.lobby.api.parkour.ParkourCapability
import dev.slne.surf.lobby.api.cosmetic.CosmeticCapability
import java.util.*

/**
 * A player on a lobby server, seen through every surf-lobby feature.
 *
 * This is a lightweight value class around the player's [uuid]; creating one is free and it is
 * never cached. Every capability delegates to the corresponding feature API.
 *
 * ```kotlin
 * val player = SurfLobbyApi.player(uuid)
 * player.openNavigator()
 * player.visibilityState
 * ```
 *
 * A new feature adds its `<Feature>Capability` to the list of implemented interfaces; capability
 * members have default implementations, so nothing else changes here.
 */
@JvmInline
value class SurfLobbyPlayer(override val uuid: UUID) :
    NavigatorCapability,
    VisibilityCapability,
    ParkourCapability,
    CosmeticCapability
