package dev.slne.surf.lobby.core.client.parkour.model.geometry

/**
 * Whether a parkour configured for [world] lies in the world stored under [worldKey] (e.g.
 * `surf:lobby`): [world] may be the full key or only its value (`lobby`).
 */
fun matchesWorld(worldKey: String, world: String): Boolean =
    worldKey == world || worldKey.substringAfter(':') == world

/** The name a parkour addresses the world stored under [worldKey] by: the key's value. */
fun worldNameOf(worldKey: String): String = worldKey.substringAfter(':')
