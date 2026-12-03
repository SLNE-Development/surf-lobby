package dev.slne.surf.lobby.core.client.cosmetic

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.core.client.LobbyClient
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CatalogChange
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalogChannel
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalogListener
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticPlayerChannel
import dev.slne.surf.lobby.core.client.cosmetic.color.RecentColors
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CosmeticCooldowns
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.purchase.CosmeticPurchaseRecovery
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticPlaytimeService
import dev.slne.surf.lobby.core.common.cosmetic.catalog.CosmeticCatalogChangedMessage
import dev.slne.surf.lobby.core.common.cosmetic.catalog.CosmeticPlayerChangedMessage
import kotlinx.coroutines.CancellationException
import java.util.*

private val log = logger()

/**
 * Drives the platform-independent part of the cosmetic feature; the runtime feature
 * (`CosmeticMinestomFeature`) forwards its lifecycle here.
 *
 * - [enable]: loads the catalog in the background (retrying), subscribes the catalog and the
 *   player-changed channel, starts the purchase recovery job.
 * - [onJoin]: loads the player's data ("drop if they left meanwhile"), unequips what is no longer
 *   usable, notifies [CosmeticListeners.onPlayerLoaded][dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticChangeListener.onPlayerLoaded],
 *   then claims playtime unlocks.
 * - [onQuit]: drops everything kept for the player.
 * - catalog changes: notify the listeners, re-check the online wearers, then reload the data of
 *   online players that refer to a deleted entry.
 */
object CosmeticLifecycle {

    private val catalogListener = CosmeticCatalogListener { change ->
        CosmeticListeners.fire { it.onCatalogChanged(change) }
        CosmeticPlatform.launch {
            try {
                when (change) {
                    is CatalogChange.Reloaded -> CosmeticAccess.revalidateOnline()
                    is CatalogChange.EntryChanged -> CosmeticAccess.revalidateOnline(change.cosmeticId)
                }
                refreshPlayersOf(change.removed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to re-check the cosmetics of the online players")
            }
        }
    }

    /**
     * A deleted catalog entry takes its player rows with it in the database (unlocks, styles,
     * settings, outfit items cascade). The re-check above already took it off and told the wearers;
     * this reloads the data of the online players that still refer to it, so menus and outfits
     * stop showing it.
     */
    private suspend fun refreshPlayersOf(removed: Set<String>) {
        if (removed.isEmpty()) return
        for (playerUuid in CosmeticPlayerCache.cachedPlayers) {
            val state = CosmeticPlayerCache[playerUuid] ?: continue
            if (removed.none(state::references)) continue
            try {
                CosmeticPlayerCache.refresh(playerUuid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to reload the cosmetics of %s after a deletion", playerUuid)
            }
        }
    }

    fun enable() {
        CosmeticCatalog.addListener(catalogListener)
        CosmeticCatalog.startInitialLoad()

        try {
            CosmeticCatalogChannel.subscribe(LobbyClient.redisApi, ::onChannelMessage)
        } catch (e: Exception) {
            log.atSevere().withCause(e).log("Failed to subscribe the cosmetic catalog channel; catalog changes need a restart")
        }

        try {
            CosmeticPlayerChannel.subscribe(LobbyClient.redisApi, ::onPlayerChannelMessage)
        } catch (e: Exception) {
            log.atSevere().withCause(e).log("Failed to subscribe the cosmetic player channel; grants made elsewhere show after a rejoin")
        }

        CosmeticPurchaseRecovery.start()
    }

    fun disable() {
        CosmeticPurchaseRecovery.stop()
        CosmeticCatalogChannel.unsubscribe()
        CosmeticPlayerChannel.unsubscribe()
        CosmeticCatalog.stopLoading()
        CosmeticCatalog.removeListener(catalogListener)
    }

    private fun onChannelMessage(payload: String) {
        CosmeticPlatform.launch {
            try {
                CosmeticCatalog.handleChangeMessage(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to apply the catalog change %s", payload)
            }
        }
    }

    /**
     * Reloads the data of a player online on this server after a change made on another server or
     * in surf-web, and re-checks what they wear.
     */
    private fun onPlayerChannelMessage(payload: String) {
        val playerUuid = CosmeticPlayerChangedMessage.fromJson(payload)?.uuidOrNull()
        if (playerUuid == null) {
            log.atWarning().log("Ignoring malformed player change %s", payload)
            return
        }
        if (!CosmeticPlayerCache.isCached(playerUuid)) return

        CosmeticPlatform.launch {
            try {
                CosmeticPlayerCache.refresh(playerUuid)
                CosmeticAccess.revalidate(playerUuid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to reload the cosmetics of %s", playerUuid)
            }
        }
    }

    /**
     * Tells the lobby server [playerUuid] is on that their cosmetic data changed. Failures are only
     * logged: the player sees the change at their next join at the latest.
     */
    suspend fun announcePlayerChange(playerUuid: UUID) {
        try {
            CosmeticPlayerChannel.publish(LobbyClient.redisApi, CosmeticPlayerChangedMessage.of(playerUuid).toJson())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("Failed to announce the cosmetic change of %s", playerUuid)
        }
    }

    /**
     * Announces a catalog change to every lobby server (this one included) through the catalog
     * channel. If Redis is not reachable, only this server reloads; returns `null` then, else the
     * number of servers that received it.
     */
    suspend fun requestCatalogReload(cosmeticId: String?): Long? = try {
        CosmeticCatalogChannel.publish(LobbyClient.redisApi, CosmeticCatalogChangedMessage(cosmeticId).toJson())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.atWarning().withCause(e).log("Failed to publish a catalog change, reloading locally")
        if (cosmeticId == null) CosmeticCatalog.reloadAll() else CosmeticCatalog.reload(cosmeticId)
        null
    }

    fun onJoin(playerUuid: UUID) {
        CosmeticPlatform.launch {
            try {
                CosmeticPlayerCache.loadJoined(playerUuid) { CosmeticPlatform.isOnline(playerUuid) } ?: return@launch
                CosmeticAccess.revalidate(playerUuid)
                CosmeticListeners.fire { it.onPlayerLoaded(playerUuid) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to load the cosmetics of %s", playerUuid)
                return@launch
            }

            claimPlaytime(playerUuid)
        }
    }

    fun onQuit(playerUuid: UUID) {
        CosmeticPlayerCache.invalidate(playerUuid)
        CosmeticCooldowns.clear(playerUuid)
        RecentColors.forget(playerUuid)
        CosmeticPlaytimeService.forget(playerUuid)
    }

    /**
     * Call when the wardrobe opens: re-checks what the player wears (permissions may have
     * changed) and claims playtime unlocks (at most once a minute). Runs in the background.
     */
    fun onWardrobeOpen(playerUuid: UUID) {
        CosmeticPlatform.launch {
            try {
                CosmeticAccess.revalidate(playerUuid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to re-check the cosmetics of %s", playerUuid)
            }
            try {
                CosmeticPlaytimeService.claimIfDue(playerUuid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to claim the playtime cosmetics of %s", playerUuid)
            }
        }
    }

    private suspend fun claimPlaytime(playerUuid: UUID) {
        try {
            CosmeticPlaytimeService.claim(playerUuid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("Failed to claim the playtime cosmetics of %s", playerUuid)
        }
    }
}
