package dev.slne.surf.lobby.minestom.lobby.spawn

import dev.slne.surf.lobby.core.client.lobby.config.LobbyConfig
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.location.LobbyLocations
import dev.slne.surf.lobby.core.client.lobby.util.yearProgress
import dev.slne.surf.lobby.minestom.lobby.hotbar.HotbarItems
import dev.slne.surf.lobby.minestom.lobby.visibility.VisibilityService
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.EquipmentSlot
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack
import java.time.LocalDate
import java.util.concurrent.CompletableFuture

fun LobbyLocations.toPos() = Pos(x, y, z, yaw, pitch)

fun LobbyConfig.LocationConfig.toPos() = Pos(x, y, z, yaw, pitch)

/** The spawn point from the lobby config. */
val spawnPos: Pos get() = lobbyConfig.spawnPoint.toPos()

/** Teleports the player to the lobby spawn. */
fun Player.teleportToSpawn(): CompletableFuture<Void> = teleport(spawnPos)

/**
 * Puts a player who just joined the lobby into its default state: adventure mode, full food bar,
 * the year as their level, a fresh hotbar and their visibility rule.
 */
fun prepareJoinedPlayer(player: Player) {
    player.gameMode = GameMode.ADVENTURE
    // Minestom has no hunger of its own, but another plugin may have left the bar lower.
    player.food = 20
    player.foodSaturation = 20f
    showYearProgress(player)

    player.setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.AIR)
    HotbarItems.fill(player)

    VisibilityService.onJoin(player)
}

/** The experience bar shows how far the year has progressed, the level shows the year. */
private fun showYearProgress(player: Player) {
    val today = LocalDate.now()

    player.exp = yearProgress(today)
    player.level = today.year
}
