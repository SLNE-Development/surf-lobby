package dev.slne.surf.lobby.core.client.i18n

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.core.api.i18n.SurfTranslationsApi
import dev.slne.surf.core.api.i18n.TranslationRegistration
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import java.util.*

/**
 * The player texts of surf-lobby, rendered by surf-core's translations in each receiver's language.
 *
 * The texts live in `i18n/<namespace>/de.yml` and `en.yml` of core-client (shaded into the plugin
 * jar), keys `<namespace>.<area>.<name>`, in surf-core's text format (surf-core
 * `docs/translations.md`). Shared texts such as "player not found" are surf-core's `common.*` keys.
 */
object LobbyTranslations {
    const val LOBBY = "lobby"
    const val PARKOUR = "parkour"
    const val COSMETIC = "cosmetic"

    /** Every namespace surf-lobby registers. */
    val NAMESPACES = listOf(LOBBY, PARKOUR, COSMETIC)

    private val log = logger()

    /**
     * Registers every namespace from [classLoader] (the plugin's). A namespace surf-core refuses
     * is logged; its keys then show as the key itself.
     */
    fun register(classLoader: ClassLoader) {
        for (namespace in NAMESPACES) {
            when (val result = SurfTranslationsApi.registerTranslations(namespace, classLoader)) {
                is TranslationRegistration.Registered ->
                    result.warnings.forEach { log.atWarning().log("Translations of %s: %s", namespace, it) }

                else -> log.atSevere().log("Translations of %s not registered: %s", namespace, result)
            }
        }
    }
}

/** [key] rendered in the language of this audience with [placeholders]. */
fun Audience.translate(key: String, vararg placeholders: Pair<String, Any?>): Component =
    SurfTranslationsApi.translate(this, key, *placeholders)

/** Sends [key] rendered in the language of this audience with [placeholders]. */
fun Audience.sendTranslated(key: String, vararg placeholders: Pair<String, Any?>) =
    sendMessage(translate(key, *placeholders))

/** [key] rendered in the language of the player [uuid] (menus, items and dialogs prepared ahead). */
fun translate(uuid: UUID, key: String, vararg placeholders: Pair<String, Any?>): Component =
    SurfTranslationsApi.translate(uuid, key, *placeholders)

/** [key] rendered in [language] (`de`, `en`). */
fun translate(language: String, key: String, vararg placeholders: Pair<String, Any?>): Component =
    SurfTranslationsApi.translate(language, key, *placeholders)

/** The language (`de`, `en`) of this audience. */
fun Audience.language(): String = SurfTranslationsApi.language(this)

/** The language (`de`, `en`) of the player [uuid]. */
fun languageOf(uuid: UUID): String = SurfTranslationsApi.language(uuid)
