package dev.slne.surf.lobby.minestom.lobby.api

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.lobby.api.navigator.SurfNavigatorApi
import dev.slne.surf.lobby.minestom.lobby.navigator.NavigatorView
import dev.slne.surf.lobby.minestom.lobby.spawn.teleportToSpawn
import net.kyori.adventure.util.Services
import java.util.*

/** Implemented here, since every member acts on Minestom players. */
@AutoService(SurfNavigatorApi::class)
class SurfNavigatorApiImpl : SurfNavigatorApi, Services.Fallback {
    override fun openNavigator(playerUuid: UUID) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let { NavigatorView.open(it) }
    }

    override fun teleportToSpawn(playerUuid: UUID) {
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.teleportToSpawn()
    }
}
