package dev.slne.surf.lobby.core.client.parkour.config

import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourRegion
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.core.client.parkour.model.geometry.deserializeLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.deserializeRegion
import dev.slne.surf.lobby.core.client.parkour.model.geometry.serializeLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.serializeRegion
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import java.util.*

/**
 * The `parkour/parkours.yml` of the parkour feature; the same fields as the `config.yml` of
 * surf-parkour.
 *
 * @property betaMode kept for the config format; not read
 */
@ConfigSerializable
data class ParkourConfig(
    val betaMode: Boolean = false,
    val parkours: List<ConfigParkour> = listOf(defaultParkour()),
) {
    /**
     * One parkour. [boundingBox] is written as `minX,minY,minZ;maxX,maxY,maxZ`, [respawnLocation]
     * as `world,x,y,z,yaw,pitch`; [world] is the name or the full key of the lobby world.
     */
    @ConfigSerializable
    data class ConfigParkour(
        val uuid: UUID = UUID.randomUUID(),
        val identifier: String = "",
        val displayName: String = "",
        val boundingBox: String = "",
        val world: String = "",
        val respawnLocation: String = "",
    ) {
        /**
         * The parkour this entry describes.
         *
         * @throws IllegalStateException if the world is not loaded here or a field is malformed
         */
        fun toParkour(): Parkour {
            check(ParkourPlatform.isKnownWorld(world)) { "World $world not found" }

            return Parkour(
                uuid = uuid,
                identifier = identifier,
                displayName = displayName,
                boundingBox = deserializeRegion(boundingBox),
                world = world,
                respawnLocation = deserializeLocation(respawnLocation)
            )
        }

        companion object {
            fun of(parkour: Parkour) = ConfigParkour(
                uuid = parkour.uuid,
                identifier = parkour.identifier,
                displayName = parkour.displayName,
                boundingBox = serializeRegion(parkour.boundingBox),
                world = parkour.world,
                respawnLocation = serializeLocation(parkour.respawnLocation)
            )
        }
    }
}

/** The parkour of the lobby every new config starts with (the one surf-parkour shipped). */
private fun defaultParkour(): ParkourConfig.ConfigParkour {
    val world = ParkourPlatform.defaultWorld

    return ParkourConfig.ConfigParkour(
        UUID.fromString("3f9c2e1a-7b84-4d6e-a9f2-1c5b8e73d4a1"),
        "lobby",
        "Lobby",
        serializeRegion(ParkourRegion.of(ParkourVector(9, 315, 189), ParkourVector(328, 215, 391))),
        world,
        serializeLocation(ParkourLocation(world, 111.5, 149.0, 315.5, 90f, 0f))
    )
}
