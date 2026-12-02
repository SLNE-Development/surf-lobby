package dev.slne.surf.lobby.core.client.cosmetic.purchase

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.transaction.SurfTransactionApi
import dev.slne.surf.core.api.transaction.currency.Currency
import dev.slne.surf.core.api.transaction.data.TransactionData
import dev.slne.surf.core.api.SurfCoreApi
import dev.slne.surf.lobby.api.cosmetic.event.CosmeticUnlockEvent
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.permission.CosmeticPermissions
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.client.currency.Funken
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseStart
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseUpdateResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.toRejectedPurchaseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.*

private val log = logger()

/**
 * Buying cosmetics and variants with Funken (spec 7.5):
 *
 * 1. checks on this server (the player is online here, use permission, premium base: the
 *    microservice knows no permissions, so a player on another server gets
 *    [PurchaseResult.NoPermission]), generates a purchase id and calls
 *    `createPurchase` (the microservice validates and stores PENDING with the catalog price),
 * 2. reserves the price on currency [Funken.CURRENCY_NAME] with
 *    `TransactionUser.withPendingWithdrawalDecision` (additional data `cosmetic`, `variant`,
 *    `purchase`) and attaches the transaction inside it (ownership is granted there),
 * 3. completes or fails the purchase; unclear outcomes are left to [CosmeticPurchaseRecovery].
 *
 * Steps 2 and 3 run [NonCancellable], so a caller that gives up waiting (a menu timeout) does not
 * leave a half-finished purchase behind.
 */
object CosmeticPurchaseService {
    const val DATA_COSMETIC = "cosmetic"
    const val DATA_VARIANT = "variant"
    const val DATA_PURCHASE = "purchase"

    /**
     * The Funken currency, or `null` if surf-core does not know it or its `transaction` feature is
     * off on this server (every Funken operation then reports [PurchaseResult.CurrencyUnavailable]).
     */
    fun currency(): Currency? {
        if (!CoreFeature.TRANSACTION.isEnabled) return null
        return SurfTransactionApi.findCurrency(Funken.CURRENCY_NAME)
    }

    /** The player's Funken balance (also while the currency is disabled), or `null` if the currency is unknown. */
    suspend fun balance(playerUuid: UUID): Long? {
        val currency = currency() ?: return null
        return SurfCoreApi.player(playerUuid).balance(currency, ignoreDisabled = true).toFunken()
    }

    /**
     * The locally cached Funken balance without suspending (for menus), or `null` if it is not
     * cached yet (loading starts in the background) or the currency is unknown.
     */
    fun cachedBalance(playerUuid: UUID): Long? {
        val currency = currency() ?: return null
        return SurfCoreApi.player(playerUuid).cachedBalance(currency, ignoreDisabled = true)?.toFunken()
    }

    private fun BigDecimal.toFunken(): Long = setScale(0, java.math.RoundingMode.DOWN).toLong()

    /** Players with a purchase running on this server. */
    private val inFlight = InFlightKeys<UUID>()

    /**
     * Buys [cosmeticId] (or its [variantKey]) for the player at the current catalog price. A
     * second purchase by the same player while one is still running on this server is answered
     * with [PurchaseResult.AlreadyPending] right away (whatever it buys).
     */
    suspend fun purchase(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): PurchaseResult {
        localRejection(playerUuid, cosmeticId, variantKey)?.let { return it }

        return inFlight.runExclusive(playerUuid, busy = { PurchaseResult.AlreadyPending(cosmeticId, variantKey) }) {
            purchaseExclusive(playerUuid, cosmeticId, variantKey)
        }
    }

    private suspend fun purchaseExclusive(playerUuid: UUID, cosmeticId: String, variantKey: String?): PurchaseResult {
        val currency = currency()
        if (currency == null || !currency.enabled) return PurchaseResult.CurrencyUnavailable

        val purchaseId = UUID.randomUUID()
        val start = cosmeticRpcService.createPurchase(purchaseId, playerUuid, cosmeticId, variantKey)
        start.toRejectedPurchaseResult()?.let { return it }
        val purchase = (start as PurchaseStart.Started).purchase

        return withContext(NonCancellable) {
            // The transaction this flow attached; failPurchase only fails the purchase if it still is.
            var attachedTransactionId: UUID? = null
            val outcome = try {
                val execution = SurfCoreApi.player(playerUuid).withPendingWithdrawalDecision(
                    amount = Funken.toAmount(purchase.price),
                    currency = currency,
                    additionalData = transactionData(cosmeticId, variantKey, purchaseId),
                ) { transactionId ->
                    val attach = cosmeticRpcService.attachPurchaseTransaction(purchaseId, transactionId)
                    if (attach is PurchaseUpdateResult.Updated) attachedTransactionId = transactionId
                    PurchaseOutcomes.decision(PurchaseOutcomes.attachOutcome(attach))
                }
                PurchaseOutcomes.of(execution, cosmeticId, variantKey, purchase.price)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nothing was committed: a thrown block leaves the reservation to expire.
                log.atWarning().withCause(e).log("Purchase %s of %s/%s failed", purchaseId, cosmeticId, variantKey ?: "-")
                PurchaseOutcome(PurchaseResult.Failed(cosmeticId, variantKey), PurchaseFollowUp.FAIL)
            }

            followUp(purchaseId, attachedTransactionId, outcome.followUp)
            afterPurchase(playerUuid, outcome.result)
            outcome.result
        }
    }

    /**
     * Checks that need this server ([PurchaseOutcomes.localRejection]): the player is online here,
     * has the use permission and, for variants of a premium cosmetic, the premium base.
     */
    private fun localRejection(playerUuid: UUID, cosmeticId: String, variantKey: String?): PurchaseResult? =
        PurchaseOutcomes.localRejection(
            cosmeticId = cosmeticId,
            variantKey = variantKey,
            cosmetic = CosmeticCatalog[cosmeticId],
            online = CosmeticPlatform.isOnline(playerUuid),
            hasUsePermission = { CosmeticPlatform.hasPermission(playerUuid, CosmeticPermissions.use(it)) },
            baseUnlocked = { CosmeticAccess.isUnlocked(playerUuid, it) },
        )

    private fun transactionData(cosmeticId: String, variantKey: String?, purchaseId: UUID): Set<TransactionData> = buildSet {
        add(TransactionData.of(DATA_COSMETIC, cosmeticId))
        if (variantKey != null) add(TransactionData.of(DATA_VARIANT, variantKey))
        add(TransactionData.of(DATA_PURCHASE, purchaseId.toString()))
    }

    /**
     * Completes or fails the purchase. A fail names [transactionId] (the one this flow attached, or
     * `null`); if the row holds another one (an attach whose answer was lost) the fail is refused
     * and the recovery job settles the purchase from surf-core's view of that transaction.
     */
    private suspend fun followUp(purchaseId: UUID, transactionId: UUID?, followUp: PurchaseFollowUp) {
        try {
            when (followUp) {
                PurchaseFollowUp.COMPLETE -> cosmeticRpcService.completePurchase(purchaseId)
                PurchaseFollowUp.FAIL -> {
                    val result = cosmeticRpcService.failPurchase(purchaseId, transactionId)
                    if (result is PurchaseUpdateResult.TransactionMismatch) {
                        log.atWarning().log("Purchase %s has another transaction; left to the recovery job", purchaseId)
                    }
                }

                PurchaseFollowUp.RECOVER -> log.atWarning().log("Purchase %s left to the recovery job", purchaseId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The recovery job finishes it within a few minutes.
            log.atWarning().withCause(e).log("Failed to %s purchase %s", followUp, purchaseId)
        }
    }

    /** Refreshes the buyer's cache (ownership may have changed either way) and fires the unlock event. */
    private suspend fun afterPurchase(playerUuid: UUID, result: PurchaseResult) {
        try {
            CosmeticPlayerCache.refresh(playerUuid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("Failed to refresh the cosmetics of %s after a purchase", playerUuid)
        }

        if (result is PurchaseResult.Purchased) {
            try {
                CosmeticUnlockEvent(playerUuid, result.cosmeticId, result.variantKey, UnlockSource.PURCHASE).call()
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("A listener of CosmeticUnlockEvent failed")
            }
        }
    }
}
