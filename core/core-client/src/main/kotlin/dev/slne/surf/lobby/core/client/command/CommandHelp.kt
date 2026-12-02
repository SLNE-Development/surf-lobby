package dev.slne.surf.lobby.core.client.command

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.CommonComponents
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration

/**
 * One line of a command help: the full command line with its arguments ([usage], e.g.
 * `/parkour info <spieler>`), the translation key of a short [description] (a plain text without
 * tags or placeholders) and the [permission] a sender needs to see the line (`null`: every sender who
 * may use the root command).
 */
data class HelpEntry(
    val usage: String,
    val description: String,
    val permission: String? = null,
)

/**
 * The styled help of a root command, shown when the root is run without arguments.
 *
 * Only the lines the sender has the permission for are shown.
 */
class CommandHelp(
    val title: String,
    val entries: List<HelpEntry>,
) {
    /**
     * Renders the help for [receiver], who holds exactly the permissions [hasPermission] returns
     * `true` for.
     */
    fun render(receiver: Audience, hasPermission: (String) -> Boolean): Component =
        renderHelp(receiver, title, entries.filter { entry -> entry.permission?.let(hasPermission) ?: true })

    companion object {
        /**
         * Renders [entries] under [title] for [receiver]: one line per entry with the usage (clicking
         * it puts the command into the chat) and its description.
         */
        fun renderHelp(receiver: Audience, title: String, entries: List<HelpEntry>): Component = buildText {
            appendInfoPrefix()
            primary(title.toSmallCaps(), TextDecoration.BOLD)

            if (entries.isEmpty()) {
                appendNewline()
                appendInfoPrefix()
                append(receiver.translate(CommandMessages.NOTHING_AVAILABLE))
                return@buildText
            }

            for (entry in entries) {
                appendNewline()
                appendInfoPrefix()
                append(CommonComponents.EM_DASH)
                appendSpace()
                append {
                    variableKey(entry.usage)
                    hoverEvent(receiver.translate("lobby.help.click-to-insert"))
                    clickSuggestsCommand(suggestionOf(entry.usage))
                }
                spacer(" - ")
                append(receiver.translate(entry.description))
            }
        }

        /**
         * The part of [usage] in front of the first argument placeholder, which is what clicking a
         * help line puts into the chat.
         */
        fun suggestionOf(usage: String): String {
            val argumentStart = usage.indexOfFirst { it == '<' || it == '[' }
            if (argumentStart < 0) return usage

            return usage.substring(0, argumentStart)
        }
    }
}
