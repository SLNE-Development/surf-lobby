package dev.slne.surf.lobby.minestom.cosmetic.render

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.access.ResolvedCosmetic
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CatalogChange
import net.minestom.server.entity.Player

/**
 * EXTENSION POINT for the rendering of cosmetics (spec 7.7): wearables, back items, titles,
 * trophies, balloons, pets, particle effects, the gadget hotbar item and emote bubbles.
 *
 * The cosmetic feature calls these hooks; the renderer decides what to show. Every member has an
 * empty default, so the feature runs (without visuals) until a renderer is set with
 * [CosmeticRendering.renderer] (one line in `CosmeticMinestomFeature.onLoad`).
 *
 * Threading: every hook is called on the server's main scheduler thread (`minestomScope`), never
 * concurrently. [onPlayerQuit] is called on the thread of the disconnect event.
 *
 * What to read while rendering (all in core-client, `dev.slne.surf.lobby.core.client.cosmetic`):
 * - `access.CosmeticAccess.resolveEquipped(uuid, slot)` / `resolveAllEquipped(uuid)`: what to show,
 *   with the variant falling back to the base and the colour resolved ([ResolvedCosmetic]),
 * - `player.CosmeticPlayerCache[uuid]?.petSettings(id)` / `.effectSettings(id)`,
 * - `catalog.CosmeticCatalog` for the details (`pet`, `effect`, `gadget`, `title`, `emote`),
 * - pure math in `render`: `BalloonPhysics`, `PetFollow`, `EffectShapes`, `EffectRules`,
 *   `TrailRules`, `Vec3`; cooldowns in `cooldown.CosmeticCooldowns`; colours in
 *   `color.CosmeticColors` / `toTextColor()`,
 * - gadget use: `service.CosmeticActions.tryUseGadget(uuid)` (parkour + cooldown checks), then
 *   show the gadget; its [ActionCheck.message][dev.slne.surf.lobby.core.client.cosmetic.service.ActionCheck.message]
 *   otherwise.
 */
interface CosmeticRenderer {

    /** The feature loads (before Redis is frozen; register views or event types here). */
    fun onLoad() = Unit

    /** The feature is enabled; start tick tasks and listeners here. */
    fun onEnable() = Unit

    /** The feature is disabled; remove every entity and stop every task. */
    fun onDisable() = Unit

    /**
     * The cosmetic data of [player] is loaded and checked (after the first spawn). Show everything
     * equipped ([CosmeticAccess.resolveAllEquipped]) and play the ARRIVAL effect.
     */
    fun onPlayerJoin(player: Player) = Unit

    /** [player] disconnects; their data is still cached during this call. Remove what belongs to them. */
    fun onPlayerQuit(player: Player) = Unit

    /**
     * What [player] has equipped in [slot] changed. [current] is what to show now (`null`: nothing,
     * also when the new cosmetic is not usable).
     */
    fun onEquipChanged(player: Player, slot: CosmeticSlot, previousCosmeticId: String?, current: ResolvedCosmetic?) = Unit

    /** The variant or colour of [cosmeticId] changed; re-render it if it is equipped. */
    fun onStyleChanged(player: Player, cosmeticId: String) = Unit

    /** The pet settings (name, baby, behaviour) of [cosmeticId] changed. */
    fun onPetSettingsChanged(player: Player, cosmeticId: String) = Unit

    /** The effect mode of [cosmeticId] changed. */
    fun onEffectSettingsChanged(player: Player, cosmeticId: String) = Unit

    /**
     * The catalog changed (models, colours, details, flags). Re-render what is affected
     * ([CatalogChange.affects]); wearers of cosmetics that became unusable get
     * [onEquipChanged] right after.
     */
    fun onCatalogChanged(change: CatalogChange) = Unit

    /**
     * Shows [emote] for [player] (speech bubble for 3 s). The checks (ownership, cooldown) are done.
     * Returns whether it was shown; `false` makes `/emote` report that emotes are unavailable.
     */
    fun playEmote(player: Player, emote: Cosmetic): Boolean = false

    companion object {
        /** Renders nothing. */
        val NONE: CosmeticRenderer = object : CosmeticRenderer {}
    }
}

/** Holds the active [CosmeticRenderer]. */
object CosmeticRendering {
    @Volatile
    var renderer: CosmeticRenderer = CosmeticRenderer.NONE
}
