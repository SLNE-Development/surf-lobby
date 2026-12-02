package dev.slne.surf.lobby.minestom.lobby.platform

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.coroutine.minestomAsyncScope
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import net.kyori.adventure.util.Services
import java.util.*

@AutoService(LobbyPlatform::class)
class MinestomLobbyPlatform : LobbyPlatform, Services.Fallback {
    override fun hasPermission(playerUuid: UUID, permission: String) =
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.hasPermission(permission) == true

    override fun audience(playerUuid: UUID) = ConnectionManager.getOnlinePlayerByUuid(playerUuid)

    override fun launch(block: suspend CoroutineScope.() -> Unit) = minestomAsyncScope.launch(block = block)
}
