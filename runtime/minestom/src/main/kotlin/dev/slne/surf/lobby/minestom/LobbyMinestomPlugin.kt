package dev.slne.surf.lobby.minestom

import dev.slne.surf.api.minestom.extension.InstanceManager
import dev.slne.surf.api.minestom.extension.addListener
import dev.slne.surf.api.minestom.plugin.SurfMinestomPlugin
import dev.slne.surf.lobby.core.client.LobbyClient
import dev.slne.surf.lobby.core.client.i18n.LobbyTranslations
import dev.slne.surf.lobby.minestom.command.MinestomAdminCommand
import dev.slne.surf.lobby.minestom.cosmetic.CosmeticMinestomFeature
import dev.slne.surf.lobby.minestom.cosmetic.TrophyMinestomFeature
import dev.slne.surf.lobby.minestom.lobby.LobbyMinestomFeature
import dev.slne.surf.lobby.minestom.parkour.ParkourMinestomFeature
import kotlinx.coroutines.CancellationException
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.instance.Instance
import net.minestom.server.tag.Tag

/**
 * The single Minestom plugin of surf-lobby. It hosts every lobby feature and drives their
 * lifecycle in the order of [features] (disabled in reverse order).
 */
object LobbyMinestomPlugin : SurfMinestomPlugin() {
    /**
     * Every feature of the plugin. The lobby comes first: it fills the hotbar of joining players,
     * which later features (e.g. the cosmetic gadget) add to.
     */
    private val features: List<MinestomLobbyFeature> = listOf(
        LobbyMinestomFeature,
        ParkourMinestomFeature,
        CosmeticMinestomFeature,
        TrophyMinestomFeature,
    )

    /**
     * Set by surf-minestom-lobby on the lobby instance: `surf:<database key>` (default
     * `surf:lobby`). A contract shared with surf-jumppad and surf-teleporter.
     */
    val LOBBY_WORLD_KEY_TAG: Tag<String> = Tag.String("surf_lobby_world_key")

    /**
     * The lobby world: the instance carrying [LOBBY_WORLD_KEY_TAG].
     *
     * The server creates it before it loads the plugins and registers no other instance, so the
     * only instance is used if the tag is missing.
     */
    val lobbyInstance: Instance
        get() {
            val instances = InstanceManager.instances
            return checkNotNull(instances.firstOrNull { it.hasTag(LOBBY_WORLD_KEY_TAG) } ?: instances.firstOrNull()) {
                "The lobby world has not been created yet"
            }
        }

    override suspend fun onLoad() {
        // The player texts (i18n/lobby, i18n/parkour, i18n/cosmetic) before anything can send one.
        LobbyTranslations.register(javaClass.classLoader)

        // One shared RabbitMQ/Redis connection for every feature, see LobbyClient.
        LobbyClient.load(dataDirectory)
        LobbyClient.connectRabbit()

        // Features register everything Redis needs here, before Redis is frozen.
        for (feature in features) {
            feature.onLoad()
        }
    }

    override suspend fun onEnable() {
        LobbyClient.connectRedis()

        for (feature in features) {
            feature.onEnable()
        }

        MinestomAdminCommand.register(features)
        registerPlayerConnectionListeners()
    }

    override suspend fun onDisable() {
        for (feature in features.asReversed()) {
            try {
                feature.onDisable()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Failed to disable feature '${feature.id}'", e)
            }
        }

        LobbyClient.disable()
    }

    private fun registerPlayerConnectionListeners() {
        eventNode.addListener<PlayerSpawnEvent> { event ->
            if (!event.isFirstSpawn) return@addListener

            forEachFeature("join") { it.onPlayerJoin(event.player) }
        }

        eventNode.addListener<PlayerDisconnectEvent> { event ->
            forEachFeature("quit") { it.onPlayerQuit(event.player) }
        }
    }

    /**
     * Runs [action] for every feature; a failing feature does not keep the others from running.
     */
    private inline fun forEachFeature(event: String, action: (MinestomLobbyFeature) -> Unit) {
        for (feature in features) {
            try {
                action(feature)
            } catch (e: Exception) {
                logger.error("Feature '${feature.id}' failed to handle a player $event", e)
            }
        }
    }
}
