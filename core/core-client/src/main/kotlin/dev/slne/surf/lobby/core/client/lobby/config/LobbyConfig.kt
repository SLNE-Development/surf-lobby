package dev.slne.surf.lobby.core.client.lobby.config

import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * The `config.yml` of the lobby feature.
 *
 * @property survivalOpen whether every player may join the survival server; with `false` only
 * players with `surf.lobby.survival.bypass` may
 * @property minHeight players falling below this height are teleported back to the spawn
 * @property lobbyCategory the surf-core server category the lobby selector lists
 * @property externalEventEnabled whether an event outside the event server (somewhere in the lobby)
 * is running
 * @property externalEventReplacesDefault whether the event NPCs and the navigator lead to
 * [externalEventTeleportLocation] instead of the event server while [externalEventEnabled]
 * @property shopUrl the store (Tebex) players are sent to for Funken and premium; replace the
 * placeholder default before going live
 */
@ConfigSerializable
data class LobbyConfig(
    val survivalOpen: Boolean = false,
    val minHeight: Int = 0,
    val eventServerName: String = "event",
    val survivalServerName: String = "survival",
    val lobbyCategory: String = "lobby",
    val spawnPoint: LocationConfig = LocationConfig(),
    val externalEventEnabled: Boolean = false,
    val externalEventReplacesDefault: Boolean = false,
    val externalEventTeleportLocation: LocationConfig = LocationConfig(),
    val shopUrl: String = "https://shop.example.com",
) {
    /**
     * A position in the lobby world. [world] is kept for the config format; the lobby server has a
     * single world, so it is not read.
     */
    @ConfigSerializable
    data class LocationConfig(
        val world: String = "lobby",
        val x: Double = 0.5,
        val y: Double = 100.0,
        val z: Double = 0.5,
        val yaw: Float = 0.0f,
        val pitch: Float = 0.0f,
    )
}

/** Whether the event NPCs and the navigator lead to the external event instead of the event server. */
val LobbyConfig.usesExternalEvent: Boolean
    get() = externalEventEnabled && externalEventReplacesDefault
