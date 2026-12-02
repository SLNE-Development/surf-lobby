package dev.slne.surf.lobby.core.client.cosmetic.catalog

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.core.common.cosmetic.catalog.COSMETIC_CATALOG_CHANGED_CHANNEL
import dev.slne.surf.lobby.core.common.cosmetic.catalog.COSMETIC_PLAYER_CHANGED_CHANNEL
import dev.slne.surf.redis.RedisApi
import dev.slne.surf.redis.libs.redisson.api.RTopic
import dev.slne.surf.redis.libs.redisson.client.codec.StringCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val log = logger()

/**
 * A plain Redis pub/sub channel, used as a raw Redisson topic with a String codec (no surf-redis
 * envelope), so senders that are not written in Kotlin (surf-web) can publish to it.
 *
 * The topic is not a surf-redis structure, so nothing has to be registered before Redis is frozen;
 * it is subscribed once Redis is connected ([RedisApi.redisson] only exists then), i.e. in the
 * feature's enable phase. Redisson resubscribes by itself after a reconnect. surf-redis shades
 * Redisson to `dev.slne.surf.redis.libs.redisson`.
 */
class RawRedisChannel(private val name: String) {
    @Volatile
    private var topic: RTopic? = null

    @Volatile
    private var listenerId: Int? = null

    /** Subscribes [onMessage], which is called on a Redisson thread with the raw payload. */
    @Synchronized
    fun subscribe(redisApi: RedisApi, onMessage: (String) -> Unit) {
        unsubscribe()
        val topic = redisApi.redisson.getTopic(name, StringCodec.INSTANCE)
        listenerId = topic.addListener(String::class.java) { _, payload -> onMessage(payload) }
        this.topic = topic
    }

    @Synchronized
    fun unsubscribe() {
        val topic = topic ?: return
        try {
            listenerId?.let { topic.removeListener(it) }
        } catch (e: Exception) {
            log.atFine().withCause(e).log("Failed to remove the listener of channel %s", name)
        }
        this.topic = null
        listenerId = null
    }

    /**
     * Publishes [payload] to every lobby server, this one included. Returns the number of
     * subscribers that received it.
     */
    suspend fun publish(redisApi: RedisApi, payload: String): Long = withContext(Dispatchers.IO) {
        redisApi.redisson.getTopic(name, StringCodec.INSTANCE).publish(payload)
    }
}

/** Catalog changes, see [COSMETIC_CATALOG_CHANGED_CHANNEL]. */
val CosmeticCatalogChannel = RawRedisChannel(COSMETIC_CATALOG_CHANGED_CHANNEL)

/** Changes of one player's cosmetic data made elsewhere, see [COSMETIC_PLAYER_CHANGED_CHANNEL]. */
val CosmeticPlayerChannel = RawRedisChannel(COSMETIC_PLAYER_CHANGED_CHANNEL)
