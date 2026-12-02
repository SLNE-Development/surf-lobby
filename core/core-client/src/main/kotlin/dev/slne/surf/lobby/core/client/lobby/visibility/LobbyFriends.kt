package dev.slne.surf.lobby.core.client.lobby.visibility

import dev.slne.surf.core.api.friends.SurfFriendsApi
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.client.feature.withCoreFeature
import java.util.*

/** Friendships for the visibility rules, from surf-core's `friends` feature. */
object LobbyFriends {

    /**
     * Whether [otherUuid] is an online friend of [playerUuid]; `false` while the `friends` feature
     * of surf-core is off on this server (the "friends only" state then shows only the team).
     */
    fun isOnlineFriend(playerUuid: UUID, otherUuid: UUID): Boolean =
        withCoreFeature(CoreFeature.FRIENDS, fallback = { false }) {
            otherUuid in SurfFriendsApi.onlineFriendUuids(playerUuid)
        }
}
