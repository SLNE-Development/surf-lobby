package dev.slne.surf.lobby.core.client.feature

import dev.slne.surf.core.api.feature.FeatureDisabledException
import dev.slne.surf.core.api.feature.SurfFeatures

/**
 * The surf-core features the lobby uses. Each can be switched off per server; their API then
 * throws [FeatureDisabledException], so callers check [isEnabled] first and fall back.
 */
enum class CoreFeature(val id: String) {
    PROFILE("profile"),
    SETTINGS("settings"),
    QUEUE("queue"),
    FRIENDS("friends"),
    PLAYTIME("playtime"),
    TRANSACTION("transaction");

    /** Whether the feature runs on this server ([SurfFeatures.isEnabled]). */
    val isEnabled: Boolean get() = SurfFeatures.isEnabled(id)
}

/**
 * [block], or [fallback] when [feature] is off on this server (checked up front and, for a race
 * with the feature decision at startup, by catching [FeatureDisabledException]).
 */
inline fun <T> withCoreFeature(feature: CoreFeature, fallback: () -> T, block: () -> T): T {
    if (!feature.isEnabled) return fallback()
    return try {
        block()
    } catch (_: FeatureDisabledException) {
        fallback()
    }
}
