package dev.slne.surf.lobby.minestom.lobby.api

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import dev.slne.surf.lobby.api.visibility.SurfVisibilityApi
import dev.slne.surf.lobby.core.client.lobby.visibility.PlayerVisibilityStates
import dev.slne.surf.lobby.minestom.lobby.visibility.VisibilityService
import net.kyori.adventure.util.Services
import java.util.*

/** Implemented here, since changing the visibility acts on Minestom players. */
@AutoService(SurfVisibilityApi::class)
class SurfVisibilityApiImpl : SurfVisibilityApi, Services.Fallback {
    override fun visibilityState(playerUuid: UUID): PlayerVisibilityState = PlayerVisibilityStates.get(playerUuid)

    override fun setVisibilityState(playerUuid: UUID, state: PlayerVisibilityState) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let { VisibilityService.set(it, state) }
    }
}
