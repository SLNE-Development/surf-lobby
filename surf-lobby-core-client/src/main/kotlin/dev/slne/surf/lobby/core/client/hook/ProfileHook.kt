package dev.slne.surf.lobby.core.client.hook

import dev.slne.surf.core.api.profile.SurfProfileApi
import dev.slne.surf.lobby.core.client.platform.LobbyPlatform
import java.util.*

object ProfileHook {
    val available get() = LobbyPlatform.profileAvailable

    fun openMenu(playerUuid: UUID) {
        SurfProfileApi.openOwnProfileMenu(playerUuid)
    }
}
