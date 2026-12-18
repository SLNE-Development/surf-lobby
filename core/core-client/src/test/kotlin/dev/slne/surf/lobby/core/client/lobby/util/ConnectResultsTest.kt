package dev.slne.surf.lobby.core.client.lobby.util

import dev.slne.surf.core.api.server.connection.SurfConnectResult
import net.kyori.adventure.text.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ConnectResultsTest {
    private val reason = Component.text("Der Server ist voll")

    @Test
    fun `players keep seeing the status codes of surf-core 3`() {
        val codes = mapOf(
            SurfConnectResult.Connected to "SUCCESS",
            SurfConnectResult.AlreadyConnected to "ALREADY_CONNECTED",
            SurfConnectResult.InProgress to "CONNECTION_IN_PROGRESS",
            SurfConnectResult.ServerNotFound to "SERVER_NOT_FOUND",
            SurfConnectResult.NoProxy to "NO_PROXY",
            SurfConnectResult.Denied("max-players", reason) to "CONNECTION_CANCELLED",
            SurfConnectResult.Kicked(reason) to "SERVER_DISCONNECTED",
            SurfConnectResult.Failed(reason) to "UNKNOWN_ERROR",
            SurfConnectResult.PlayerOffline to "UNKNOWN_ERROR",
        )

        for ((result, code) in codes) assertEquals(code, result.statusCode, result.toString())
    }

    @Test
    fun `refusals carry the reason of the proxy or server`() {
        assertEquals(reason, SurfConnectResult.Denied(null, reason).reasonText)
        assertEquals(reason, SurfConnectResult.Kicked(reason).reasonText)
        assertEquals(reason, SurfConnectResult.Failed(reason).reasonText)
    }

    @Test
    fun `other results have no reason`() {
        assertNull(SurfConnectResult.Denied("max-players", null).reasonText)
        assertNull(SurfConnectResult.ServerNotFound.reasonText)
        assertNull(SurfConnectResult.PlayerOffline.reasonText)
    }
}
