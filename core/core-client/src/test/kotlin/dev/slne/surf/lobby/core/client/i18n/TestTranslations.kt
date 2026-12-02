package dev.slne.surf.lobby.core.client.i18n

import dev.slne.surf.core.api.i18n.SurfTranslationsApi
import dev.slne.surf.core.api.i18n.TranslationRegistration
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.yaml.snakeyaml.Yaml
import java.util.*

/**
 * Stands in for surf-core's translations in tests (registered as the `SurfTranslationsApi` service
 * of the test classpath): renders the texts of surf-lobby's own files as **plain text** (tags
 * dropped, placeholders and plurals filled in) so tests can assert the words. Every receiver is
 * German; unknown keys (e.g. surf-core's `common.*`) render as the key itself.
 */
class TestTranslations : SurfTranslationsApi {
    override val languages = listOf("de", "en")

    override fun registerTranslations(namespace: String, classLoader: ClassLoader): TranslationRegistration =
        TranslationRegistration.Registered(namespace, texts.getValue("de").count { it.key.startsWith("$namespace.") }, emptyList())

    override fun registeredNamespaces() = LobbyTranslations.NAMESPACES.toSet()
    override fun language(audience: Audience) = "de"
    override fun language(uuid: UUID) = "de"

    override fun translate(audience: Audience, key: String, vararg placeholders: Pair<String, Any?>) =
        translate("de", key, *placeholders)

    override fun translate(uuid: UUID, key: String, vararg placeholders: Pair<String, Any?>) =
        translate("de", key, *placeholders)

    override fun translate(language: String, key: String, vararg placeholders: Pair<String, Any?>): Component {
        val text = texts[language]?.get(key) ?: texts.getValue("de")[key] ?: return Component.text(key)
        return Component.text(render(text, placeholders.toMap()))
    }

    companion object {
        /** language → key → raw text of every surf-lobby namespace. */
        val texts: Map<String, Map<String, String>> = listOf("de", "en").associateWith { language ->
            LobbyTranslations.NAMESPACES.flatMap { load(it, language).entries }.associate { it.key to it.value }
        }

        /** The raw texts of `i18n/<namespace>/<language>.yml`, empty if the file does not exist. */
        fun load(namespace: String, language: String): Map<String, String> {
            val stream = TestTranslations::class.java.classLoader.getResourceAsStream("i18n/$namespace/$language.yml")
                ?: return emptyMap()
            val map: Map<String, Any?> = stream.use { Yaml().load(it) } ?: emptyMap()
            return map.mapValues { it.value.toString() }
        }

        private val plain = PlainTextComponentSerializer.plainText()

        /** [text] without tags, with [values] and plurals (`=n`, `one` for 1, else `other`) filled in. */
        fun render(text: String, values: Map<String, Any?>): String {
            val out = StringBuilder()
            var i = 0
            while (i < text.length) {
                val c = text[i]
                when {
                    c == '\\' && i + 1 < text.length -> {
                        out.append(text[i + 1]); i += 2
                    }

                    c == '<' -> i = text.indexOf('>', i).let { if (it < 0) text.length else it + 1 }
                    c == '{' -> {
                        val end = matching(text, i)
                        out.append(placeholder(text.substring(i + 1, end), values))
                        i = end + 1
                    }

                    else -> {
                        out.append(c); i++
                    }
                }
            }
            return out.toString()
        }

        private fun matching(text: String, open: Int): Int {
            var depth = 0
            for (j in open until text.length) {
                when (text[j]) {
                    '{' -> depth++
                    '}' -> if (--depth == 0) return j
                }
            }
            return text.length - 1
        }

        private val option = Regex("""(=?\w+)\s*\{""")

        private fun placeholder(body: String, values: Map<String, Any?>): String {
            val parts = body.split(",", limit = 3).map { it.trim() }
            val value = values[parts[0]]
            val asText = if (value is Component) plain.serialize(value) else value.toString()
            if (parts.size < 3 || parts[1] != "plural") return asText

            val n = (value as? Number)?.toLong() ?: 0
            val choices = option.findAll(parts[2]).associate { m ->
                val start = m.range.last
                m.groupValues[1] to parts[2].substring(start + 1, matching(parts[2], start))
            }
            val chosen = choices["=$n"] ?: (if (n == 1L) choices["one"] else null) ?: choices["other"].orEmpty()
            return render(chosen.replace("#", n.toString()), values)
        }
    }
}
