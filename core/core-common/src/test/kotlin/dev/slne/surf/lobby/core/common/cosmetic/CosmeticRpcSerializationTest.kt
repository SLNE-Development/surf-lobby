package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.common.LobbySerializerModule
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.NOW
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.core.common.cosmetic.rpc.*
import dev.slne.surf.rabbitmq.api.InternalRabbitMQ
import dev.slne.surf.rabbitmq.api.RabbitMQApi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.*

/** Round trips of the [CosmeticRpcService] payloads through the CBOR format of the RabbitMQ connection. */
@OptIn(InternalRabbitMQ::class, ExperimentalSerializationApi::class)
class CosmeticRpcSerializationTest {
    private val cbor = RabbitMQApi.createCbor(LobbySerializerModule.module)

    private fun <T> roundTrip(serializer: KSerializer<T>, value: T): T =
        cbor.decodeFromByteArray(serializer, cbor.encodeToByteArray(serializer, value))

    private inline fun <reified T> assertRoundTrip(value: T) =
        assertEquals(value, roundTrip(cbor.serializersModule.serializer<T>(), value))

    private val player = UUID.randomUUID()
    private val purchase = CosmeticPurchase(
        purchaseId = UUID.randomUUID(),
        playerUuid = player,
        cosmeticId = "chef_hat",
        variantKey = "gold",
        price = 250,
        transactionId = UUID.randomUUID(),
        state = PurchaseState.PENDING,
        createdAt = NOW,
        updatedAt = NOW,
        leaseUntil = NOW.plusSeconds(60),
    )

    @Test
    fun `catalog with every detail type survives a round trip`() {
        val catalog = CosmeticFixtures.catalog.values.toList()
            .map { it.copy(availableFrom = NOW, availableUntil = NOW.plusSeconds(3600)) }
        assertRoundTrip(catalog)
        assertRoundTrip<Cosmetic?>(null)
    }

    @Test
    fun `player data survives a round trip`() {
        assertRoundTrip(
            CosmeticPlayerData(
                playerUuid = player,
                unlocks = listOf(
                    CosmeticUnlock("chef_hat", null, UnlockSource.PURCHASE, UUID.randomUUID(), NOW),
                    CosmeticUnlock("chef_hat", "gold", UnlockSource.GRANT, null, NOW),
                ),
                styles = listOf(CosmeticStyle("chef_hat", "gold", CosmeticColor.fromHex("#12AB34"))),
                petSettings = listOf(PetSettings("cat", "Mietze", showName = false, baby = true, behavior = PetBehavior.SIT)),
                effectSettings = listOf(EffectSettings("flame_ring", EffectMode.WALKING)),
                equipped = listOf(EquippedCosmetic(CosmeticSlot.HEAD, "chef_hat", NOW)),
                outfits = listOf(
                    Outfit(7, 0, "Sommer", listOf(OutfitItem(CosmeticSlot.HEAD, "chef_hat", "gold", CosmeticColor.of(0)))),
                ),
            )
        )
    }

    @Test
    fun `nullable colour parameter survives a round trip`() {
        assertRoundTrip<CosmeticColor?>(CosmeticColor.fromHex("#00FF00"))
        assertRoundTrip<CosmeticColor?>(null)
    }

    @Test
    fun `sealed results survive a round trip`() {
        listOf<EquipResult>(
            EquipResult.Equipped(CosmeticSlot.HEAD, "chef_hat"),
            EquipResult.Unequipped(CosmeticSlot.PET),
            EquipResult.WrongSlot("cat", CosmeticSlot.PET),
            EquipResult.NotOwned("chef_hat"),
        ).forEach { assertRoundTrip(it) }

        listOf<GrantResult>(
            GrantResult.Granted(CosmeticUnlock("grapple", null, UnlockSource.GRANT, null, NOW)),
            GrantResult.NotGrantable("cat", null, UnlockType.FREE),
            GrantResult.WrongSlot("grapple", CosmeticSlot.GADGET, CosmeticSlot.TROPHY),
        ).forEach { assertRoundTrip(it) }

        listOf<PurchaseResult>(
            PurchaseResult.Purchased("chef_hat", null, 500),
            PurchaseResult.CurrencyUnavailable,
            PurchaseResult.InsufficientFunds(500),
        ).forEach { assertRoundTrip(it) }

        listOf<PurchaseStart>(
            PurchaseStart.Started(purchase),
            PurchaseStart.AlreadyPending("chef_hat", null, UUID.randomUUID()),
            PurchaseStart.BaseNotOwned("chef_hat", "gold"),
        ).forEach { assertRoundTrip(it) }

        listOf<PurchaseUpdateResult>(
            PurchaseUpdateResult.Updated(purchase),
            PurchaseUpdateResult.UnknownPurchase(UUID.randomUUID()),
            PurchaseUpdateResult.AlreadyOwned(purchase.copy(transactionId = null, leaseUntil = null)),
            PurchaseUpdateResult.Leased(purchase.copy(transactionId = null)),
            PurchaseUpdateResult.TransactionMismatch(purchase),
        ).forEach { assertRoundTrip(it) }

        listOf<StyleResult>(
            StyleResult.Saved(CosmeticStyle("chef_hat", null, null)),
            StyleResult.NotTintable("chef_hat", "gold"),
        ).forEach { assertRoundTrip(it) }

        listOf<CosmeticSettingsResult>(
            CosmeticSettingsResult.Saved,
            CosmeticSettingsResult.InvalidName("§c"),
        ).forEach { assertRoundTrip(it) }

        listOf<OutfitSaveResult>(
            OutfitSaveResult.Saved(Outfit(1, 2, "Winter")),
            OutfitSaveResult.WrongSlot("cat", CosmeticSlot.HEAD, CosmeticSlot.PET),
        ).forEach { assertRoundTrip(it) }
    }

    @Test
    fun `purchases and trophies survive a round trip`() {
        assertRoundTrip(listOf(purchase, purchase.copy(variantKey = null, transactionId = null, leaseUntil = null)))
        assertRoundTrip(listOf(OwnedTrophy("event_winner_2026", NOW, equipped = true)))
    }
}
