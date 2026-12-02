package dev.slne.surf.lobby.microservice

import com.google.auto.service.AutoService
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.database.DatabaseApi
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.lobby.core.common.LOBBY_CONNECTION_NAME
import dev.slne.surf.lobby.core.common.LobbySerializerModule
import dev.slne.surf.lobby.microservice.parkour.ParkourMicroserviceModule
import dev.slne.surf.lobby.microservice.cosmetic.CosmeticMicroserviceModule
import dev.slne.surf.microservice.api.microservice.Microservice
import dev.slne.surf.rabbitmq.api.ServerRabbitMQApi
import java.nio.file.Path
import kotlin.io.path.Path

private val log = logger()

/**
 * The single surf-lobby microservice. Hosts the persistent data of every lobby feature on one
 * database connection and one RabbitMQ connection named [LOBBY_CONNECTION_NAME].
 */
@AutoService(Microservice::class)
class LobbyMicroservice : Microservice() {
    override val dataPath: Path = Path("config")
    private val databaseApi = DatabaseApi.create(dataPath)
    private val rabbitApi = ServerRabbitMQApi.create(
        LOBBY_CONNECTION_NAME,
        dataPath,
        LobbySerializerModule.module
    )

    /** Every feature hosted here, in bootstrap order. A new feature adds its module object. */
    private val modules: List<LobbyMicroserviceModule> = listOf(
        ParkourMicroserviceModule,
        CosmeticMicroserviceModule,
    )

    override suspend fun onBootstrap(args: List<String>) {
        // Reading the schemas validates their environment variables before anything is created.
        log.atInfo().log("Schemas: parkour=%s, cosmetics=%s", LobbySchemas.parkour, LobbySchemas.cosmetics)

        modules.forEach { it.loadConfig(dataPath) }

        suspendTransaction {
            modules.forEach { it.createTables() }
        }

        modules.forEach { it.registerRpcServices(rabbitApi) }
        rabbitApi.freezeAndConnect()
    }

    override suspend fun onDisable() {
        rabbitApi.disconnect()
        databaseApi.shutdown()
    }
}
