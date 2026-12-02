package dev.slne.surf.lobby.core.common

/**
 * The key of a Redis structure owned by surf-lobby: `surf-lobby:<feature>:<name>`.
 *
 * Every raw Redisson key, topic, cache and sync structure of every feature is named with this
 * function, so all surf-lobby data on Redis lives below one prefix. See `docs/protocol.md`.
 */
fun lobbyRedisKey(feature: String, name: String): String = "$LOBBY_CONNECTION_NAME:$feature:$name"
