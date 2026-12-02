package dev.slne.surf.lobby.minestom.cosmetic.render.effect

import dev.slne.surf.lobby.core.client.cosmetic.render.EffectShapes

/**
 * Caps the particles one player causes per tick at [MAX_PER_TICK] (spec 7.7) across all effect
 * slots. Groups are served in the order given (one-shot effects first), each as far as the budget
 * reaches.
 */
object ParticleBudget {
    const val MAX_PER_TICK = EffectShapes.MAX_POINTS

    fun <G, P> take(groups: List<Pair<G, List<P>>>, max: Int = MAX_PER_TICK): List<Pair<G, List<P>>> {
        var left = max
        val result = ArrayList<Pair<G, List<P>>>(groups.size)
        for ((group, points) in groups) {
            if (left <= 0) break
            if (points.isEmpty()) continue
            val taken = if (points.size <= left) points else points.subList(0, left)
            left -= taken.size
            result += group to taken
        }
        return result
    }
}
