package dev.slne.surf.lobby.core.common.parkour.rpc

import dev.slne.surf.rabbitmq.api.rpc.RpcService
import java.util.*

/**
 * The parkour runs and the names and skins of parkour players, stored by the microservice in the
 * tables `parkour_runs` and `parkour_textures` (kept from surf-parkour).
 *
 * The lobby servers run the parkours themselves and only persist finished runs.
 */
@RpcService
interface ParkourRpcService {

    /** The stats of every player who has finished at least one run, aggregated in SQL. */
    suspend fun findAllStats(): List<ParkourStatsDto>

    /** The stats of [playerUuid], or `null` if they have never finished a run. */
    suspend fun findStats(playerUuid: UUID): ParkourStatsDto?

    /**
     * Stores [run] and returns the stats of its player before and after it, read in the same
     * transaction.
     */
    suspend fun saveRun(run: ParkourRunDto): SavedParkourRunDto

    /** The stored names and skins of [playerUuids]; players without a stored entry are left out. */
    suspend fun findTextures(playerUuids: List<UUID>): List<ParkourTextureDto>

    /** Stores the name and skin of a player, replacing what was stored for them before. */
    suspend fun saveTexture(texture: ParkourTextureDto)
}
