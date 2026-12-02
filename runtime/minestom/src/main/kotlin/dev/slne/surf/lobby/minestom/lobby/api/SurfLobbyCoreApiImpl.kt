package dev.slne.surf.lobby.minestom.lobby.api

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.lobby.api.lobby.PlayerVisibilityState
import dev.slne.surf.lobby.api.lobby.SurfLobbyCoreApi
import dev.slne.surf.lobby.core.client.lobby.visibility.PlayerVisibilityStates
import dev.slne.surf.lobby.minestom.lobby.navigator.NavigatorView
import dev.slne.surf.lobby.minestom.lobby.spawn.teleportToSpawn
import dev.slne.surf.lobby.minestom.lobby.visibility.VisibilityService
import net.kyori.adventure.util.Services
import java.util.*

/** Implemented here, since every member acts on Minestom players. */
@AutoService(SurfLobbyCoreApi::class)
class SurfLobbyCoreApiImpl : SurfLobbyCoreApi, Services.Fallback {
    override fun openNavigator(playerUuid: UUID) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let { NavigatorView.open(it) }
    }

    override fun visibilityState(playerUuid: UUID): PlayerVisibilityState = PlayerVisibilityStates.get(playerUuid)

    override fun setVisibilityState(playerUuid: UUID, state: PlayerVisibilityState) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let { VisibilityService.set(it, state) }
    }

    override fun teleportToSpawn(playerUuid: UUID) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.teleportToSpawn()
    }
}
