package dev.slne.surf.lobby.minestom.cosmetic.platform

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.coroutine.minestomAsyncScope
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import net.kyori.adventure.util.Services
import java.util.*

@AutoService(CosmeticPlatform::class)
class MinestomCosmeticPlatform : CosmeticPlatform, Services.Fallback {
    override fun hasPermission(playerUuid: UUID, permission: String) =
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.hasPermission(permission) == true

    override fun isOnline(playerUuid: UUID) = ConnectionManager.getOnlinePlayerByUuid(playerUuid) != null

    override fun audience(playerUuid: UUID) = ConnectionManager.getOnlinePlayerByUuid(playerUuid)

    override fun playerName(playerUuid: UUID) = ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.username

    override fun onlinePlayers(): Collection<UUID> = ConnectionManager.onlinePlayers.map { it.uuid }

    override fun launch(block: suspend CoroutineScope.() -> Unit) = minestomAsyncScope.launch(block = block)
}
