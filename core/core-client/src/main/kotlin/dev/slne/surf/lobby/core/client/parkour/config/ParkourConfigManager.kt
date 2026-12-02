package dev.slne.surf.lobby.core.client.parkour.config

import dev.slne.surf.api.core.config.manager.SpongeConfigManager
import dev.slne.surf.api.core.config.surfConfigApi
import dev.slne.surf.api.core.util.logger
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.exists

private val log = logger()

/**
 * Owns the `parkours.yml` of the parkour feature. [load] must be called once, by the platform
 * feature, before the config is read.
 */
object ParkourConfigManager {
    const val FILE_NAME = "parkours.yml"

    private lateinit var configManager: SpongeConfigManager<ParkourConfig>

    val config: ParkourConfig get() = configManager.config

    /**
     * Loads the config from [dataPath], the parkour feature's data directory. If there is none yet
     * but [legacyConfig] (the `config.yml` of the retired surf-parkour plugin) exists, it is copied
     * first, so the live parkours survive the merge.
     */
    fun load(dataPath: Path, legacyConfig: Path?) {
        val target = dataPath.resolve(FILE_NAME)
        if (legacyConfig != null && !target.exists() && legacyConfig.exists()) {
            legacyConfig.copyTo(target)
            log.atInfo().log("Copied the surf-parkour config from %s to %s", legacyConfig, target)
        }

        surfConfigApi.createSpongeYmlConfig(ParkourConfig::class.java, dataPath, FILE_NAME)
        configManager = surfConfigApi.getSpongeConfigManagerForConfig(ParkourConfig::class.java)
        reload()
    }

    /** Reads the `parkours.yml` again. */
    fun reload() {
        configManager.reloadFromFile()
    }

    /** Adds [parkour] to the config and writes it to disk. */
    @Synchronized
    fun addParkour(parkour: ParkourConfig.ConfigParkour) {
        configManager.config = config.copy(parkours = config.parkours + parkour)
        configManager.save()
    }
}
