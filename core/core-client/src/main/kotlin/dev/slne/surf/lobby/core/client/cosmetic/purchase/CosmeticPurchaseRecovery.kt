package dev.slne.surf.lobby.core.client.cosmetic.purchase

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.transaction.SurfTransactionApi
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private val log = logger()

/**
 * Settles purchases a lobby server left PENDING (crash, lost answers, commit failures): every
 * [INTERVAL] it claims stale purchases with a lease (`claimStalePurchases`, so two servers never
 * handle the same one), looks their transaction up in surf-core and completes them
 * (COMMITTED) or fails them (ROLLED_BACK, EXPIRED, no transaction). Still pending transactions are
 * retried once the lease expired. See [PurchaseOutcomes.recovery].
 */
object CosmeticPurchaseRecovery {
    val INTERVAL: Duration = 1.minutes
    const val BATCH_SIZE = 50
    const val LEASE_SECONDS = 120

    @Volatile
    private var job: Job? = null

    fun start() {
        stop()
        job = CosmeticPlatform.launch {
            while (isActive) {
                delay(INTERVAL)
                try {
                    runOnce()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.atWarning().withCause(e).log("The cosmetic purchase recovery failed")
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    /**
     * One recovery pass; returns how many purchases were completed or failed. Skipped while the
     * `transaction` feature of surf-core is off here, so this server does not lease purchases it
     * cannot look up (a lobby with transactions settles them).
     */
    suspend fun runOnce(): Int {
        if (!CoreFeature.TRANSACTION.isEnabled) return 0
        val purchases = cosmeticRpcService.claimStalePurchases(BATCH_SIZE, LEASE_SECONDS)
        var settled = 0
        for (purchase in purchases) {
            try {
                if (settle(purchase)) settled++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to recover purchase %s", purchase.purchaseId)
            }
        }
        if (settled > 0) log.atInfo().log("Recovered %d cosmetic purchases", settled)
        return settled
    }

    private suspend fun settle(purchase: CosmeticPurchase): Boolean {
        val transaction = purchase.transactionId?.let { SurfTransactionApi.findTransaction(it) }
        when (PurchaseOutcomes.recovery(purchase, transaction?.state)) {
            RecoveryAction.COMPLETE -> cosmeticRpcService.completePurchase(purchase.purchaseId)
            // Only if the transaction is still the one of the snapshot (see PurchaseOutcomes.recovery).
            RecoveryAction.FAIL -> cosmeticRpcService.failPurchase(purchase.purchaseId, purchase.transactionId)
            RecoveryAction.WAIT -> return false
        }
        if (CosmeticPlayerCache.isCached(purchase.playerUuid)) CosmeticPlayerCache.refresh(purchase.playerUuid)
        return true
    }
}
