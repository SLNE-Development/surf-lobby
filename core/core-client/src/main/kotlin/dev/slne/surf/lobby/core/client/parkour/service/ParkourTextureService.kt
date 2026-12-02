package dev.slne.surf.lobby.core.client.parkour.service

import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.core.client.parkour.rpc.parkourRpcService
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourTextureDto
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * The names and skins of parkour players, for the leaderboard and the player heads in the menus.
 * Players online here are read from the server; everyone else from the stored textures.
 */
object ParkourTextureService {
    private val textures = ConcurrentHashMap<UUID, ParkourTextureDto>()

    /** The name of [playerUuid], or `null` if it is not known. */
    fun name(playerUuid: UUID): String? =
        ParkourPlatform.playerName(playerUuid) ?: textures[playerUuid]?.playerName

    /** The encoded skin of [playerUuid], or `null` if none is known. */
    fun texture(playerUuid: UUID): String? =
        ParkourPlatform.skinTexture(playerUuid) ?: storedTexture(playerUuid)

    private fun storedTexture(playerUuid: UUID): String? =
        textures[playerUuid]?.texture?.takeIf { it.isNotBlank() }

    /** Loads the stored names and skins of [playerUuids]; returns how many were found. */
    suspend fun load(playerUuids: List<UUID>): Int {
        if (playerUuids.isEmpty()) return 0

        val loaded = parkourRpcService.findTextures(playerUuids)
        loaded.forEach { textures[it.playerUuid] = it }
        return loaded.size
    }

    /**
     * Stores the current name and skin of [playerUuid]. Without a skin, the stored skin is kept.
     */
    suspend fun save(playerUuid: UUID, playerName: String, skin: String?) {
        val texture = ParkourTextureDto(playerUuid, playerName, skin ?: storedTexture(playerUuid) ?: "")
        textures[playerUuid] = texture
        parkourRpcService.saveTexture(texture)
    }
}
