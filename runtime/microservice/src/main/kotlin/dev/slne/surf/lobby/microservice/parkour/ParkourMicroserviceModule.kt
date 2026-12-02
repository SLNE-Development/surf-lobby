package dev.slne.surf.lobby.microservice.parkour

import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourRpcService
import dev.slne.surf.lobby.microservice.LobbyMicroserviceModule
import dev.slne.surf.lobby.microservice.LobbySchemas
import dev.slne.surf.lobby.microservice.createSchemaWithTables
import dev.slne.surf.lobby.microservice.parkour.db.table.ParkourRunsTable
import dev.slne.surf.lobby.microservice.parkour.db.table.ParkourTexturesTable
import dev.slne.surf.lobby.microservice.parkour.rpc.ParkourRpcServiceImpl
import dev.slne.surf.rabbitmq.api.ServerRabbitMQApi

/**
 * The parkour runs and player textures. The tables already exist from surf-parkour in
 * [LobbySchemas.parkour]; creating them is a no-op there.
 */
object ParkourMicroserviceModule : LobbyMicroserviceModule {
    override suspend fun createTables() {
        createSchemaWithTables(LobbySchemas.parkour, ParkourRunsTable, ParkourTexturesTable)
    }

    override fun registerRpcServices(rabbit: ServerRabbitMQApi) {
        rabbit.registerRpcService<ParkourRpcService>(ParkourRpcServiceImpl)
    }
}
