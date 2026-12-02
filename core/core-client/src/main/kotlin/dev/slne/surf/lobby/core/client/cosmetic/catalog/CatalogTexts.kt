package dev.slne.surf.lobby.core.client.cosmetic.catalog

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts

/*
 * The texts of catalog entries in a language. The catalog stores translation keys only
 * (`CosmeticRules.TEXT_KEY_PATTERN`); the German and English texts are surf-core translations.
 */

/** The display name in [language]. */
fun Cosmetic.displayName(language: String): String = CosmeticMenuTexts.plain(language, nameKey)

/** The display name in [language]. */
fun CosmeticVariant.displayName(language: String): String = CosmeticMenuTexts.plain(language, nameKey)

/** The description in [language], empty if there is none. */
fun Cosmetic.description(language: String): String = catalogText(language, descriptionKey).orEmpty()

/** The description in [language], empty if there is none. */
fun CosmeticVariant.description(language: String): String = catalogText(language, descriptionKey).orEmpty()

/** How to get this entry, in [language], or `null`. */
fun Cosmetic.unlockHint(language: String): String? = catalogText(language, unlockHintKey)

/** How to get this variant, in [language], or `null`. */
fun CosmeticVariant.unlockHint(language: String): String? = catalogText(language, unlockHintKey)

private fun catalogText(language: String, key: String?): String? =
    key?.takeIf { it.isNotEmpty() }?.let { CosmeticMenuTexts.plain(language, it) }
