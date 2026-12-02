package dev.slne.surf.lobby.minestom.lobby.visibility

import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.api.minestom.visibility.PlayerVisibility
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendVisibilityChanged
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.visibility.LobbyFriends
import dev.slne.surf.lobby.core.client.lobby.visibility.PlayerVisibilityStates
import dev.slne.surf.lobby.core.client.lobby.visibility.next
import dev.slne.surf.lobby.core.client.lobby.visibility.shows
import dev.slne.surf.lobby.minestom.lobby.hotbar.VisibilityHotbarItem
import dev.slne.surf.lobby.minestom.lobby.hotbar.playClickSound
import net.minestom.server.entity.Player
import java.util.*

/**
 * Applies the [PlayerVisibilityState] of players through surf-api's [PlayerVisibility], which
 * every other plugin (vanish, cosmetics) shares.
 */
object VisibilityService {

    /** Switches [player] to [state] and updates their visibility item. */
    fun set(player: Player, state: PlayerVisibilityState) {
        PlayerVisibilityStates.set(player.uuid, state)
        applyRule(player)
        VisibilityHotbarItem.refresh(player)
    }

    /** Switches [player] to the next state, as the visibility item does. */
    fun cycle(player: Player) {
        val state = PlayerVisibilityStates.get(player.uuid).next()

        set(player, state)
        player.playClickSound()
        player.sendVisibilityChanged(state)
    }

    fun onJoin(player: Player) {
        applyRule(player)
    }

    fun onQuit(uuid: UUID) {
        PlayerVisibilityStates.remove(uuid)
    }

    private fun applyRule(player: Player) {
        // The rule reads the state on every check, so it follows later changes of team and friends.
        PlayerVisibility.updateViewerRule(player) { entity ->
            entity !is Player || PlayerVisibilityStates.get(player.uuid).shows(
                isTeamMember = { entity.hasPermission(LobbyPermissions.PLAYER_VISIBILITY_TEAM) },
                isFriend = { LobbyFriends.isOnlineFriend(player.uuid, entity.uuid) },
            )
        }
    }
}
