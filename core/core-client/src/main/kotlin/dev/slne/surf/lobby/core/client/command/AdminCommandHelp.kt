package dev.slne.surf.lobby.core.client.command

import dev.slne.surf.api.core.messages.CommonComponents
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component

/**
 * The root permission of the admin command (`/surflobby`) and the scheme of the permissions of
 * its actions.
 */
object AdminPermissions {
    /** Needed to see the admin command at all. */
    const val ADMIN = "surf.lobby.admin"

    /** The permission of the admin action [action] of [feature]. */
    fun action(feature: String, action: String) = "$ADMIN.$feature.$action"
}

/**
 * What the help of the admin command shows about one action of a feature: `/<root> <feature>
 * <name> <arguments>` and its [description] (a translation key, see [HelpEntry]). Only senders
 * holding [permission] see it.
 */
data class AdminActionHelp(
    val name: String,
    val arguments: String,
    val description: String,
    val permission: String,
) {
    fun usage(root: String, feature: String): String =
        listOf("/$root", feature, name, arguments).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * Renders the help of the admin command.
 */
object AdminCommandHelp {

    /**
     * The overview `/<root>` shows [receiver]: every feature they may administrate with the actions
     * they may run in it.
     */
    fun overview(
        receiver: Audience,
        root: String,
        features: Map<String, List<AdminActionHelp>>,
        hasPermission: (String) -> Boolean,
    ): Component = buildText {
        appendInfoPrefix()
        append(receiver.translate("lobby.admin.title"))

        val visible = features.mapValues { (_, actions) -> actions.filter { hasPermission(it.permission) } }
            .filterValues { it.isNotEmpty() }

        if (visible.isEmpty()) {
            appendNewline()
            appendInfoPrefix()
            append(receiver.translate(CommandMessages.NOTHING_AVAILABLE))
            return@buildText
        }

        for ((feature, actions) in visible) {
            appendNewline()
            appendInfoPrefix()
            append(CommonComponents.EM_DASH)
            appendSpace()
            append {
                variableKey("/$root $feature")
                hoverEvent(receiver.translate("lobby.admin.click-to-show"))
                clickRunsCommand("/$root $feature")
            }
            spacer(" - ")
            info(actions.joinToString(", ") { it.name })
        }
    }

    /**
     * The help `/<root> <feature>` shows [receiver]: every action of [feature] they may run.
     */
    fun feature(
        receiver: Audience,
        root: String,
        feature: String,
        actions: List<AdminActionHelp>,
        hasPermission: (String) -> Boolean,
    ): Component = CommandHelp.renderHelp(
        receiver,
        "/$root $feature",
        actions.filter { hasPermission(it.permission) }
            .map { HelpEntry(it.usage(root, feature), it.description, it.permission) }
    )
}
