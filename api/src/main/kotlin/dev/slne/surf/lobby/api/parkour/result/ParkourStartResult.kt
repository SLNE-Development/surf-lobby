package dev.slne.surf.lobby.api.parkour.result

import dev.slne.surf.lobby.api.parkour.model.ParkourInfo

/** The outcome of [dev.slne.surf.lobby.api.parkour.SurfParkourApi.startParkour]. */
sealed interface ParkourStartResult {
    /** The run has begun; the player stands on the first block of [parkour]. */
    data class Started(val parkour: ParkourInfo) : ParkourStartResult

    /** The player is already running [parkour]. */
    data class AlreadyInParkour(val parkour: ParkourInfo) : ParkourStartResult

    /** The blocks of the player's last run are still being removed; they may start again shortly. */
    data object StillResetting : ParkourStartResult

    /** No parkour has the given identifier. */
    data object UnknownParkour : ParkourStartResult

    /** The player is not connected to this server. */
    data object PlayerNotOnline : ParkourStartResult

    /** No free spot for the first block was found in the parkour's area. */
    data object NoFreeSpot : ParkourStartResult
}
