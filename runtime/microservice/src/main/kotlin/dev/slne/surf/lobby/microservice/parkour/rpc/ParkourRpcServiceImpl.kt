package dev.slne.surf.lobby.microservice.parkour.rpc

import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourRpcService
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourRunDto
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourStatsDto
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourTextureDto
import dev.slne.surf.lobby.core.common.parkour.rpc.SavedParkourRunDto
import dev.slne.surf.lobby.microservice.parkour.db.repository.ParkourRunRepository
import dev.slne.surf.lobby.microservice.parkour.db.repository.ParkourTextureRepository
import java.util.*

object ParkourRpcServiceImpl : ParkourRpcService {
    override suspend fun findAllStats(): List<ParkourStatsDto> = ParkourRunRepository.findAllStats()

    override suspend fun findStats(playerUuid: UUID): ParkourStatsDto? = ParkourRunRepository.findStats(playerUuid)

    override suspend fun saveRun(run: ParkourRunDto): SavedParkourRunDto = ParkourRunRepository.saveRun(run)

    override suspend fun findTextures(playerUuids: List<UUID>): List<ParkourTextureDto> =
        ParkourTextureRepository.findTextures(playerUuids)

    override suspend fun saveTexture(texture: ParkourTextureDto) = ParkourTextureRepository.saveTexture(texture)
}
