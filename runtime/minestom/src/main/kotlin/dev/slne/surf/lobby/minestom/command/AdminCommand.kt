package dev.slne.surf.lobby.minestom.command

import dev.slne.surf.api.minestom.command.CommandAPICommand
import dev.slne.surf.api.minestom.command.dsl.anyExecutor
import dev.slne.surf.api.minestom.command.dsl.commandAPICommand
import dev.slne.surf.api.minestom.command.dsl.subcommand
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.lobby.core.client.command.AdminActionHelp
import dev.slne.surf.lobby.core.client.command.AdminCommandHelp
import dev.slne.surf.lobby.core.client.command.AdminPermissions
import dev.slne.surf.lobby.minestom.MinestomLobbyFeature

/**
 * One action of a feature below `/surflobby <feature>`: `/surflobby <feature> <name> <arguments>`.
 * [description] is the translation key of a plain text (`<feature>.admin.help.<name>`).
 *
 * [configure] adds the arguments and executors to the action's subcommand; the subcommand already
 * requires [permission].
 */
class MinestomAdminAction(
    val name: String,
    val permission: String,
    val description: String,
    val arguments: String = "",
    val configure: CommandAPICommand.() -> Unit,
) {
    val help get() = AdminActionHelp(name, arguments, description, permission)
}

/**
 * The single admin command of the Minestom plugin, `/surflobby`. Each feature contributes its
 * actions through [MinestomLobbyFeature.adminActions].
 */
object MinestomAdminCommand {
    const val NAME = "surflobby"

    fun register(features: List<MinestomLobbyFeature>) {
        val subtrees = features.associate { it.id to it.adminActions() }.filterValues { it.isNotEmpty() }
        val help = subtrees.mapValues { (_, actions) -> actions.map { it.help } }

        commandAPICommand(NAME) {
            withPermission(AdminPermissions.ADMIN)

            anyExecutor { sender, _ ->
                sender.sendMessage(AdminCommandHelp.overview(sender, NAME, help) { sender.hasPermission(it) })
            }

            for ((feature, actions) in subtrees) {
                withSubcommand(subcommand(feature) {
                    withRequirement { sender -> actions.any { sender.hasPermission(it.permission) } }

                    anyExecutor { sender, _ ->
                        sender.sendMessage(
                            AdminCommandHelp.feature(sender, NAME, feature, help.getValue(feature)) { sender.hasPermission(it) }
                        )
                    }

                    for (action in actions) {
                        withSubcommand(subcommand(action.name) {
                            withPermission(action.permission)
                            action.configure(this)
                        })
                    }
                })
            }
        }
    }
}
