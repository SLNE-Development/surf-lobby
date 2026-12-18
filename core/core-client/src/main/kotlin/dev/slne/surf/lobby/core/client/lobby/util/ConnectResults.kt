package dev.slne.surf.lobby.core.client.lobby.util

import dev.slne.surf.core.api.server.connection.SurfConnectResult
import net.kyori.adventure.text.Component

/** The text the proxy or the target server gave for refusing the player, `null` if there is none. */
val SurfConnectResult.reasonText: Component?
    get() = when (this) {
        is SurfConnectResult.Denied -> reason
        is SurfConnectResult.Kicked -> reason
        is SurfConnectResult.Failed -> reason
        else -> null
    }

/**
 * The status code players see as `{status}` in the messages about failed connections. These are
 * the codes of surf-core 3.x; the `toString()` of a result is not meant for players.
 */
val SurfConnectResult.statusCode: String
    get() = when (this) {
        SurfConnectResult.Connected -> "SUCCESS"
        SurfConnectResult.AlreadyConnected -> "ALREADY_CONNECTED"
        SurfConnectResult.InProgress -> "CONNECTION_IN_PROGRESS"
        SurfConnectResult.ServerNotFound -> "SERVER_NOT_FOUND"
        SurfConnectResult.NoProxy -> "NO_PROXY"
        is SurfConnectResult.Denied -> "CONNECTION_CANCELLED"
        is SurfConnectResult.Kicked -> "SERVER_DISCONNECTED"
        // Failed, PlayerOffline (3.x had no own status for it) and results added by later versions.
        else -> "UNKNOWN_ERROR"
    }
