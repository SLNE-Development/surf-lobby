package dev.slne.surf.lobby.core.client.lobby.config

import dev.slne.surf.api.core.config.manager.SpongeConfigManager
import dev.slne.surf.api.core.config.surfConfigApi
import dev.slne.surf.api.core.util.logger
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.moveTo

private val log = logger()

/**
 * Owns the `config.yml` of the lobby feature. [load] must be called once, by the platform
 * feature, before the config is read.
 */
object LobbyConfigManager {
    private const val FILE_NAME = "config.yml"

    private lateinit var configManager: SpongeConfigManager<LobbyConfig>

    val config: LobbyConfig get() = configManager.config

    /**
     * Loads the config from [dataPath], the lobby feature's data directory. A `lobby.yml` that the
     * previous plugin version kept in [legacyPath] (the plugin's data directory) is moved there
     * first, so the live configuration survives the update.
     */
    fun load(dataPath: Path, legacyPath: Path) {
        migrateLegacyConfig(dataPath.resolve(FILE_NAME), legacyPath.resolve("lobby.yml"))

        surfConfigApi.createSpongeYmlConfig(LobbyConfig::class.java, dataPath, FILE_NAME)
        configManager = surfConfigApi.getSpongeConfigManagerForConfig(LobbyConfig::class.java)
        reload()
    }

    /** Reads the `config.yml` again; used by `/surflobby lobby reload`. */
    fun reload() {
        configManager.reloadFromFile()
    }

    private fun migrateLegacyConfig(target: Path, legacy: Path) {
        if (target.exists() || !legacy.exists()) return

        legacy.moveTo(target)
        log.atInfo().log("Moved the lobby config from %s to %s", legacy, target)
    }
}

val lobbyConfig: LobbyConfig get() = LobbyConfigManager.config
