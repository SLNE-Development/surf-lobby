package dev.slne.surf.lobby.microservice.cosmetic

import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticRpcService
import dev.slne.surf.lobby.microservice.LobbyMicroserviceModule
import dev.slne.surf.lobby.microservice.LobbySchemas
import dev.slne.surf.lobby.microservice.cosmetic.db.table.*
import dev.slne.surf.lobby.microservice.cosmetic.rpc.CosmeticRpcServiceImpl
import dev.slne.surf.lobby.microservice.createSchemaWithTables
import dev.slne.surf.rabbitmq.api.ServerRabbitMQApi

/**
 * Cosmetics and trophies: owns the catalog and player tables in [LobbySchemas.cosmetics] (see
 * `docs/cosmetics-schema.md`) and serves [CosmeticRpcService].
 *
 * Enums are `varchar` columns with CHECK constraints, so every constraint is part of the
 * `CREATE TABLE` Exposed issues; no extra migration is needed. `SchemaUtils.create` only creates
 * missing tables, so startup is idempotent. A later change to an existing table (new enum value,
 * new column) needs an explicit idempotent migration here.
 */
object CosmeticMicroserviceModule : LobbyMicroserviceModule {
    override suspend fun createTables() {
        createSchemaWithTables(
            LobbySchemas.cosmetics,
            CosmeticTable,
            CosmeticVariantTable,
            CosmeticPetTable,
            CosmeticPetAbilityTable,
            CosmeticEffectTable,
            CosmeticGadgetTable,
            CosmeticTitleTable,
            CosmeticEmoteTable,
            CosmeticUnlockTable,
            CosmeticVariantUnlockTable,
            CosmeticStyleTable,
            CosmeticPetSettingsTable,
            CosmeticEffectSettingsTable,
            CosmeticEquippedTable,
            CosmeticOutfitTable,
            CosmeticOutfitItemTable,
            CosmeticPurchaseTable,
        )
    }

    override fun registerRpcServices(rabbit: ServerRabbitMQApi) {
        rabbit.registerRpcService<CosmeticRpcService>(CosmeticRpcServiceImpl)
    }
}
