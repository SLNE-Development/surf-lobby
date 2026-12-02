package dev.slne.surf.lobby.minestom.parkour.api

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.lobby.api.parkour.SurfParkourApi
import dev.slne.surf.lobby.api.parkour.model.ParkourInfo
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourStatsService
import dev.slne.surf.lobby.minestom.parkour.menu.ParkourOverviewView
import net.kyori.adventure.util.Services
import java.util.*

/** Implemented here, since opening the menu needs Minestom players. */
@AutoService(SurfParkourApi::class)
class SurfParkourApiImpl : SurfParkourApi, Services.Fallback {
    override fun isInParkour(playerUuid: UUID): Boolean = ParkourService.isInParkour(playerUuid)

    override fun currentParkour(playerUuid: UUID): ParkourInfo? =
        ParkourService.getParkourByPlayer(playerUuid)?.toInfo()

    override fun openParkourMenu(playerUuid: UUID) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let { ParkourOverviewView.openFor(it) }
    }

    override fun parkours(): List<ParkourInfo> = ParkourService.parkours.map { it.toInfo() }

    override suspend fun stats(playerUuid: UUID): ParkourStats? = ParkourStatsService.stats(playerUuid)

    override suspend fun startParkour(playerUuid: UUID, identifier: String): ParkourStartResult {
        val parkour = ParkourService.getParkour(identifier) ?: return ParkourStartResult.UnknownParkour
        val result = ParkourService.start(playerUuid, parkour)

        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let {
            ParkourMessages.sendStartResult(it, result, viaCommand = false)
        }

        return result
    }
}
