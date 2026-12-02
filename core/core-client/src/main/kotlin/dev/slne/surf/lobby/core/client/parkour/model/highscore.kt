package dev.slne.surf.lobby.core.client.parkour.model

/**
 * Whether a run with [jumps] sets a new highscore for a player whose stored highscore is
 * [storedHighscore] (`null` if they have never finished a run).
 *
 * Only a run beating the stored highscore counts; without one, a run needs at least one jump.
 */
fun isNewHighscore(storedHighscore: Int?, jumps: Int): Boolean = jumps > (storedHighscore ?: 0)
