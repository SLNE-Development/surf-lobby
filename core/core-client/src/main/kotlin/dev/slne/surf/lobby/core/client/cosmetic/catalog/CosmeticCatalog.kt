package dev.slne.surf.lobby.core.client.cosmetic.catalog

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.common.cosmetic.catalog.CosmeticCatalogChangedMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val log = logger()

/**
 * The cosmetic catalog cached on this lobby server: an immutable [CatalogSnapshot] in an
 * [AtomicReference].
 *
 * Loaded with `findCatalog` in the background when the feature is enabled ([startInitialLoad],
 * retried until the microservice answers) and updated when a message arrives on the catalog
 * channel ([CosmeticCatalogChannel]): one entry with `findCosmetic`, or everything with
 * `findCatalog`. Until the first load succeeded [isLoaded] is `false` and the catalog is empty;
 * nothing is unequipped meanwhile.
 */
object CosmeticCatalog {
    private val snapshot = AtomicReference(CatalogSnapshot.EMPTY)
    private val listeners = CopyOnWriteArrayList<CosmeticCatalogListener>()

    @Volatile
    private var loadJob: Job? = null

    /** Whether the catalog was loaded at least once. */
    @Volatile
    var isLoaded: Boolean = false
        private set

    /** The current snapshot; take it once when several reads must agree. */
    val current: CatalogSnapshot get() = snapshot.get()

    /** Every entry including inactive ones, ordered by slot, sort order and id. */
    val all: List<Cosmetic> get() = snapshot.get().all

    operator fun get(cosmeticId: String): Cosmetic? = snapshot.get()[cosmeticId]

    /** Every entry of [slot] (including inactive ones), ordered by sort order and id. */
    fun bySlot(slot: CosmeticSlot): List<Cosmetic> = snapshot.get().bySlot.getValue(slot)

    /** Calls [listener] after every change (see [CatalogChange]). */
    fun addListener(listener: CosmeticCatalogListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: CosmeticCatalogListener) {
        listeners.remove(listener)
    }

    /** Replaces the whole catalog with [cosmetics] and notifies the listeners. */
    fun replaceAll(cosmetics: Collection<Cosmetic>): CatalogChange.Reloaded {
        val next = CatalogSnapshot.of(cosmetics)
        val previous = snapshot.getAndSet(next)
        isLoaded = true
        return CatalogChange.Reloaded(previous, next).also(::notifyListeners)
    }

    /** Replaces (or, with `null`, removes) the entry [cosmeticId] and notifies the listeners. */
    fun replaceEntry(cosmeticId: String, cosmetic: Cosmetic?): CatalogChange.EntryChanged {
        require(cosmetic == null || cosmetic.id == cosmeticId) { "Entry ${cosmetic?.id} does not match $cosmeticId" }
        var previous: Cosmetic? = null
        snapshot.updateAndGet { current ->
            previous = current[cosmeticId]
            if (cosmetic == null) current.without(cosmeticId) else current.with(cosmetic)
        }
        return CatalogChange.EntryChanged(cosmeticId, previous, cosmetic).also(::notifyListeners)
    }

    /** Loads the whole catalog from the microservice. */
    suspend fun reloadAll(): CatalogChange.Reloaded {
        val cosmetics = cosmeticRpcService.findCatalog()
        log.atInfo().log("Loaded %d cosmetics", cosmetics.size)
        return replaceAll(cosmetics)
    }

    /** Loads the entry [cosmeticId] from the microservice (removes it if it is gone). */
    suspend fun reload(cosmeticId: String): CatalogChange {
        if (!isLoaded) return reloadAll()
        return replaceEntry(cosmeticId, cosmeticRpcService.findCosmetic(cosmeticId))
    }

    /**
     * Handles a raw payload of the catalog channel: reloads the named entry, or everything for `{}`
     * and unparsable payloads.
     */
    suspend fun handleChangeMessage(payload: String): CatalogChange {
        val cosmeticId = CosmeticCatalogChangedMessage.fromJson(payload)?.cosmeticId
        return if (cosmeticId == null) reloadAll() else reload(cosmeticId)
    }

    /**
     * Loads the catalog in the background, retrying with a growing delay (up to one minute) until
     * the microservice answers, so the server starts even while the microservice is down.
     */
    fun startInitialLoad(): Job {
        loadJob?.cancel()
        return CosmeticPlatform.launch {
            var attempt = 0
            while (!isLoaded) {
                try {
                    reloadAll()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val wait = retryDelay(attempt++)
                    log.atWarning().withCause(e).log("Failed to load the cosmetic catalog, retrying in %s", wait)
                    delay(wait)
                }
            }
        }.also { loadJob = it }
    }

    /** Stops a running [startInitialLoad]. */
    fun stopLoading() {
        loadJob?.cancel()
        loadJob = null
    }

    /** 5 s, 10 s, 20 s, 40 s, then every minute. */
    fun retryDelay(attempt: Int): Duration =
        if (attempt >= 4) 1.minutes else (5 shl attempt).seconds

    private fun notifyListeners(change: CatalogChange) {
        for (listener in listeners) {
            try {
                listener.onCatalogChanged(change)
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("A cosmetic catalog listener failed")
            }
        }
    }
}
