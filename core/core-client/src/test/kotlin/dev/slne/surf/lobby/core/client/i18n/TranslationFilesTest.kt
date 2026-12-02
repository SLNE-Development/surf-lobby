package dev.slne.surf.lobby.core.client.i18n

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory

/**
 * The checks surf-core runs on registration, so a broken file fails the build instead of showing
 * keys in game: both languages exist with the same keys and placeholders, every key starts with its
 * namespace, tags are known and balanced.
 */
class TranslationFilesTest {

    private val knownTags = setOf(
        "info-prefix", "success-prefix", "warning-prefix", "error-prefix", "prefix",
        "primary", "secondary", "info", "note", "success", "warning", "error", "key", "var", "spacer", "dark",
        "bold", "italic", "underlined", "strikethrough", "smallcaps",
    )

    private val keyPattern = Regex("[a-z0-9.-]+")
    private val tagPattern = Regex("""(?<!\\)<(/?)([a-z-]+)(/?)>""")

    @TestFactory
    fun files() = LobbyTranslations.NAMESPACES.map { namespace ->
        DynamicTest.dynamicTest(namespace) {
            val de = TestTranslations.load(namespace, "de")
            val en = TestTranslations.load(namespace, "en")

            assertTrue(de.isNotEmpty(), "i18n/$namespace/de.yml is missing or empty")
            assertEquals(de.keys.sorted(), en.keys.sorted(), "$namespace: de and en have different keys")

            for ((key, text) in de) {
                val english = en.getValue(key)
                assertTrue(key.startsWith("$namespace."), "$key does not start with $namespace.")
                assertTrue(keyPattern.matches(key), "$key: keys are lowercase words separated by - and .")
                assertEquals(placeholders(text), placeholders(english), "$key: placeholders differ")
                checkTags("de $key", text)
                checkTags("en $key", english)
            }
        }
    }

    /**
     * The placeholder names of [text]. A `{` that opens an odd depth starts a placeholder; one that
     * opens an even depth is the text of a plural choice (`one {# Seite}`), not a placeholder.
     */
    private fun placeholders(text: String): Set<String> {
        val names = mutableSetOf<String>()
        var depth = 0
        var i = 0
        while (i < text.length) {
            when (text[i]) {
                '\\' -> i++
                '{' -> {
                    depth++
                    if (depth % 2 == 1) names += text.substring(i + 1).takeWhile { it != ',' && it != '}' }.trim()
                }

                '}' -> depth--
            }
            i++
        }
        return names
    }

    private fun checkTags(where: String, text: String) {
        val open = ArrayDeque<String>()
        for (match in tagPattern.findAll(text)) {
            val (closing, name, selfClosing) = match.destructured
            assertTrue(name in knownTags, "$where: unknown tag <$name>")
            when {
                selfClosing.isNotEmpty() -> {}
                closing.isEmpty() -> open.addLast(name)
                else -> assertEquals(name, open.removeLastOrNull(), "$where: </$name> closes the wrong tag")
            }
        }
        assertTrue(open.isEmpty(), "$where: unclosed tags $open")
    }
}
