package dev.slne.surf.lobby.microservice.cosmetic

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.TransactionManager
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticRpcService
import dev.slne.surf.lobby.microservice.LobbyMicroserviceModule
import dev.slne.surf.lobby.microservice.LobbySchemas
import dev.slne.surf.lobby.microservice.cosmetic.db.table.*
import dev.slne.surf.lobby.microservice.cosmetic.rpc.CosmeticRpcServiceImpl
import dev.slne.surf.lobby.microservice.createSchemaWithTables
import dev.slne.surf.rabbitmq.api.ServerRabbitMQApi
import kotlinx.coroutines.flow.toList

private val log = logger()

/**
 * Cosmetics and trophies: owns the catalog and player tables in [LobbySchemas.cosmetics] (see
 * `docs/cosmetics-schema.md`) and serves [CosmeticRpcService].
 *
 * Enums are `varchar` columns with CHECK constraints, so every constraint is part of the
 * `CREATE TABLE` Exposed issues; no extra migration is needed. `SchemaUtils.create` only creates
 * missing tables, so startup is idempotent. A later change to an existing table (new enum value,
 * new column) needs an explicit idempotent migration here.
 *
 * Migrations: the partial unique index [CosmeticPurchaseSql.pendingIndex] (one PENDING purchase
 * per player and entry) is created with `IF NOT EXISTS` on every start.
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
        createPendingPurchaseIndex()
    }

    /**
     * Creates [CosmeticPurchaseSql.PENDING_INDEX] unless it exists. If the table already holds
     * duplicate PENDING purchases (left by a version without the index) the index cannot be built:
     * it is skipped with an error and retried on the next start, once the recovery job settled
     * the duplicates; until then only the checks of `createPurchase` guard against duplicates.
     */
    private suspend fun createPendingPurchaseIndex() {
        val transaction = TransactionManager.current()
        val schema = LobbySchemas.cosmetics
        val duplicates = transaction.exec(CosmeticPurchaseSql.pendingDuplicates(schema)) { 1 }?.toList().orEmpty()
        if (duplicates.isNotEmpty()) {
            log.atSevere().log(
                "Not creating %s: cosmetic_purchase holds duplicate PENDING purchases; retrying on the next start",
                CosmeticPurchaseSql.PENDING_INDEX,
            )
            return
        }
        transaction.exec(CosmeticPurchaseSql.pendingIndex(schema))
    }

    override fun registerRpcServices(rabbit: ServerRabbitMQApi) {
        rabbit.registerRpcService<CosmeticRpcService>(CosmeticRpcServiceImpl)
    }
}
