package dev.slne.surf.lobby.minestom

import dev.slne.surf.lobby.minestom.command.MinestomAdminAction
import net.minestom.server.entity.Player
import java.nio.file.Path
import kotlin.io.path.createDirectories

/**
 * One feature (lobby, parkour, cosmetic, ...) bundled into [LobbyMinestomPlugin].
 *
 * The plugin forwards its own lifecycle and the players joining and leaving to every feature:
 * [onLoad], [onEnable], [onPlayerJoin] and [onPlayerQuit] in the order the features are
 * registered, [onDisable] in reverse order.
 */
interface MinestomLobbyFeature {
    /**
     * Short identifier of the feature; also the name of its subfolder in the plugin's data
     * directory and of its subcommand below `/surflobby`.
     */
    val id: String

    /**
     * The data directory of this feature: `plugins/<plugin id>/<feature id>`. Each feature gets its
     * own subfolder since several of them use the same file names (e.g. `config.yml`).
     */
    val dataDirectory: Path
        get() = LobbyMinestomPlugin.dataDirectory.resolve(id).createDirectories()

    /**
     * Creates and loads every config file of the feature first (so they exist right after
     * startup, not only after a reload), then sets up whatever must exist before enabling:
     * Redis registrations and inventory views (the view frame initializes the views before the
     * plugins are enabled).
     */
    suspend fun onLoad() = Unit

    suspend fun onEnable() = Unit

    suspend fun onDisable() = Unit

    /**
     * Called when [player] has spawned on this server for the first time.
     */
    fun onPlayerJoin(player: Player) = Unit

    /**
     * Called when [player] disconnects from this server.
     */
    fun onPlayerQuit(player: Player) = Unit

    /**
     * The actions this feature adds below `/surflobby <id>`. Read once, after every feature was
     * enabled.
     */
    fun adminActions(): List<MinestomAdminAction> = emptyList()
}
