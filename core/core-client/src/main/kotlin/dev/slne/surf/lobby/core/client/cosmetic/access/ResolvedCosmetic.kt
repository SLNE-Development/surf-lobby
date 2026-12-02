package dev.slne.surf.lobby.core.client.cosmetic.access

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticStyle
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName

/**
 * What a renderer shows for an equipped cosmetic: the cosmetic with the player's style applied
 * and every fallback already decided.
 *
 * @property variant the selected variant, `null` for the base (also when the selected one is not usable)
 * @property model [CosmeticVariant.model] if set, else [Cosmetic.model]; `null` = slot fallback icon
 * @property color the colour to dye with: the chosen colour, else the default colour; `null` when
 *   the shown entry is not tintable or has no default
 * @property petVariant the vanilla pet variant of the selected variant
 */
data class ResolvedCosmetic(
    val cosmetic: Cosmetic,
    val variant: CosmeticVariant?,
    val model: String?,
    val color: CosmeticColor?,
    val petVariant: String?,
) {
    val cosmeticId: String get() = cosmetic.id

    /** The name to show in [language]: the variant's name if one is selected, else the cosmetic's. */
    fun displayName(language: String): String = variant?.displayName(language) ?: cosmetic.displayName(language)

    companion object {
        /**
         * Applies [style] to [cosmetic]. The selected variant is used only if it exists and
         * [variantUsable] accepts it; otherwise the base is shown (spec 7.3: variant not usable ->
         * fall back to the base). A colour is used only if the shown entry is tintable.
         */
        fun resolve(
            cosmetic: Cosmetic,
            style: CosmeticStyle?,
            variantUsable: (CosmeticVariant) -> Boolean,
        ): ResolvedCosmetic {
            val variant = style?.variantKey?.let(cosmetic::variant)?.takeIf(variantUsable)
            val tintable = variant?.tintable ?: cosmetic.tintable
            val color = if (tintable) style?.color ?: variant?.defaultColor ?: cosmetic.defaultColor else null
            return ResolvedCosmetic(
                cosmetic = cosmetic,
                variant = variant,
                model = variant?.model ?: cosmetic.model,
                color = color,
                petVariant = variant?.petVariant,
            )
        }
    }
}
