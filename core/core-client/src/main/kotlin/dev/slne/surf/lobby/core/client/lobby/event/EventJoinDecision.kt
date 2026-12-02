package dev.slne.surf.lobby.core.client.lobby.event

import dev.slne.surf.event.state.EventServerState
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.config.usesExternalEvent
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.platform.LobbyPlatform
import java.util.*

/**
 * What happens when a player tries to join the event through the event NPC.
 */
enum class EventJoinAction {
    /** An external event replaces the default one, so the player is teleported to its location. */
    EXTERNAL_TELEPORT,

    /** The player is queued to the event server. */
    QUEUE,

    /** The event server is closed and the player may not bypass that. */
    CLOSED_MESSAGE,
}

/**
 * Decides what happens when a player tries to join the event: [usesExternalEvent] is the lobby
 * config's external event switch, [state] the event server's state and [mayBypassClosed] whether
 * the player holds `surf.lobby.event.bypass`.
 */
fun decideEventJoin(
    usesExternalEvent: Boolean,
    state: EventServerState,
    mayBypassClosed: Boolean,
): EventJoinAction = when {
    usesExternalEvent -> EventJoinAction.EXTERNAL_TELEPORT
    state == EventServerState.OPEN -> EventJoinAction.QUEUE
    mayBypassClosed -> EventJoinAction.QUEUE
    else -> EventJoinAction.CLOSED_MESSAGE
}

/**
 * Decides what happens when the player identified by [playerUuid] tries to join the event, from
 * the current config and event server state.
 */
fun decideEventJoin(playerUuid: UUID): EventJoinAction = decideEventJoin(
    usesExternalEvent = lobbyConfig.usesExternalEvent,
    state = EventServerStates.state,
    mayBypassClosed = LobbyPlatform.hasPermission(playerUuid, LobbyPermissions.EVENT_BYPASS),
)
