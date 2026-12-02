package dev.slne.surf.lobby.minestom.cosmetic.render.pet

/**
 * Interprets `CosmeticVariant.petVariant` (free text from surf-web) per entity type. Pure, so the
 * matching is unit-tested; unknown values give `null` and the entity keeps its default.
 */
object PetVariants {
    /** Parrot colours in the order of the vanilla variant ids (also the shoulder entity data). */
    val PARROT_COLORS: List<String> = listOf("red_blue", "blue", "green", "yellow_blue", "grey")

    val FOX_VARIANTS: List<String> = listOf("red", "snow")

    /** `minecraft:black`, `Black`, `black` -> `black`; namespaced keys of other namespaces stay as they are. */
    fun normalize(value: String): String {
        val trimmed = value.trim().lowercase().replace(' ', '_').replace('-', '_')
        return trimmed.removePrefix("minecraft:")
    }

    /** The index of the parrot colour, also accepting `gray` and `red` for red_blue. */
    fun parrotColor(value: String?): Int? {
        val name = value?.let(::normalize) ?: return null
        val alias = when (name) {
            "gray" -> "grey"
            "red" -> "red_blue"
            "yellow" -> "yellow_blue"
            "cyan" -> "yellow_blue"
            else -> name
        }
        return PARROT_COLORS.indexOf(alias).takeIf { it >= 0 }
    }

    /** The fox variant index (0 red, 1 snow), also accepting `white`. */
    fun foxVariant(value: String?): Int? {
        val name = value?.let(::normalize) ?: return null
        val alias = if (name == "white") "snow" else name
        return FOX_VARIANTS.indexOf(alias).takeIf { it >= 0 }
    }

    /** A registry key (`minecraft:<name>` unless namespaced) for registry based variants (cat, wolf). */
    fun registryKey(value: String?): String? {
        val raw = value?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        if (':' in raw) return raw
        return "minecraft:" + normalize(raw)
    }
}
