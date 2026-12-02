package dev.slne.surf.lobby.minestom.parkour.platform

import com.google.auto.service.AutoService
import dev.slne.surf.api.minestom.coroutine.minestomScope
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.extension.getOrThrow
import dev.slne.surf.api.minestom.highlight.BlockHighlights
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.platform.BlockState
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.minestom.parkour.world.findParkourInstance
import dev.slne.surf.lobby.minestom.parkour.world.instance
import dev.slne.surf.lobby.minestom.parkour.world.lobbyWorldName
import dev.slne.surf.lobby.minestom.parkour.world.toPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.util.Services
import net.minestom.server.coordinate.Vec
import net.minestom.server.entity.Player
import net.minestom.server.instance.block.Block
import java.util.*

@AutoService(ParkourPlatform::class)
class MinestomParkourPlatform : ParkourPlatform, Services.Fallback {

    override val defaultWorld: String
        get() = lobbyWorldName

    override fun isKnownWorld(world: String) = findParkourInstance(world) != null

    override fun audience(playerUuid: UUID) = player(playerUuid)

    override fun playerName(playerUuid: UUID) = player(playerUuid)?.username

    override fun skinTexture(playerUuid: UUID) = player(playerUuid)?.skin?.textures()

    override fun yaw(playerUuid: UUID) = player(playerUuid)?.position?.yaw()

    override fun launch(block: suspend CoroutineScope.() -> Unit) =
        minestomScope.launch(block = block)

    override fun isFree(location: ParkourLocation, headroom: Int): Boolean {
        val instance = location.instance() ?: return false
        val position = location.toPos()

        if (!instance.isChunkLoaded(position)) return false

        for (y in 0..headroom) {
            if (!instance.getBlock(position.add(0.0, y.toDouble(), 0.0)).air()) return false
        }

        return true
    }

    override fun placeBlock(location: ParkourLocation, type: Key): BlockState? {
        val instance = location.instance() ?: return null
        val position = location.toPos()

        if (!instance.isChunkLoaded(position)) return null

        val previous = instance.getBlock(position)
        if (!previous.air()) return null

        instance.setBlock(position, Block.staticRegistry().getOrThrow(type))
        return BlockState(previous.state())
    }

    override fun restoreBlock(location: ParkourLocation, previous: BlockState) {
        val instance = location.instance() ?: return
        val block = Block.fromState(previous.state) ?: Block.AIR

        instance.setBlock(location.toPos(), block)
    }

    override fun teleport(playerUuid: UUID, location: ParkourLocation) {
        val player = player(playerUuid) ?: return
        val instance = location.instance() ?: return

        if (player.instance != instance) {
            player.setInstance(instance, location.toPos())
            return
        }

        player.teleport(location.toPos())
    }

    override fun resetVelocity(playerUuid: UUID) {
        player(playerUuid)?.velocity = Vec.ZERO
    }

    override fun highlightBlock(playerUuid: UUID, location: ParkourLocation, color: TextColor) {
        val player = player(playerUuid) ?: return
        val instance = location.instance() ?: return

        BlockHighlights.show(player, instance, location.toPos(), color)
    }

    override fun clearHighlight(playerUuid: UUID, location: ParkourLocation) {
        val player = player(playerUuid) ?: return
        val instance = location.instance() ?: return

        BlockHighlights.hide(player, instance, location.toPos())
    }

    private fun player(playerUuid: UUID): Player? =
        ConnectionManager.getOnlinePlayerByUuid(playerUuid)
}
