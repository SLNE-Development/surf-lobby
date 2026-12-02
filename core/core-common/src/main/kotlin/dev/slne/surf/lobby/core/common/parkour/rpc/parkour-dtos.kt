package dev.slne.surf.lobby.core.common.parkour.rpc

import dev.slne.surf.api.core.serializer.java.uuid.SerializableUUID
import kotlinx.serialization.Serializable

/**
 * The aggregated stats of [playerUuid] over all rows of `parkour_runs`.
 *
 * @property averageTimeMillis the SQL average of `run_time`, rounded down
 */
@Serializable
data class ParkourStatsDto(
    val playerUuid: SerializableUUID,
    val totalRuns: Int,
    val totalJumps: Int,
    val highscore: Int,
    val averageTimeMillis: Long,
)

/** One finished run, a row of `parkour_runs`. */
@Serializable
data class ParkourRunDto(
    val parkourUuid: SerializableUUID,
    val playerUuid: SerializableUUID,
    val jumps: Int,
    val timeMillis: Long,
)

/**
 * The answer to [ParkourRpcService.saveRun]: the stats of the run's player before the run was
 * stored ([previous], `null` for their first run) and afterwards ([current]).
 */
@Serializable
data class SavedParkourRunDto(
    val previous: ParkourStatsDto?,
    val current: ParkourStatsDto,
)

/**
 * The name and skin of a parkour player, a row of `parkour_textures`.
 *
 * @property texture the encoded skin textures (the `textures` property value); may be empty for
 * rows written without a skin
 */
@Serializable
data class ParkourTextureDto(
    val playerUuid: SerializableUUID,
    val playerName: String,
    val texture: String,
)
