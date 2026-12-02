package dev.slne.surf.lobby.minestom.command

import dev.slne.surf.api.minestom.command.CommandAPI
import dev.slne.surf.api.minestom.command.CommandAPICommand
import dev.slne.surf.api.minestom.command.dsl.anyExecutor
import dev.slne.surf.api.minestom.command.executor.CommandArguments
import dev.slne.surf.api.minestom.command.executor.CommandExecutable
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.lobby.core.client.command.CommandHelp
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.command.INTERACTIVE_RPC_TIMEOUT
import dev.slne.surf.lobby.core.client.command.runServiceCall
import dev.slne.surf.lobby.core.client.i18n.translate
import kotlinx.coroutines.CoroutineScope
import net.kyori.adventure.audience.Audience
import net.minestom.server.command.CommandSender
import net.minestom.server.entity.Player
import kotlin.time.Duration
import dev.slne.surf.api.minestom.command.dsl.anyExecutorSuspend as surfAnyExecutorSuspend
import dev.slne.surf.api.minestom.command.dsl.playerExecutorSuspend as surfPlayerExecutorSuspend

/**
 * Aborts the running command and shows [sender] the text [key] (a complete error message with its
 * prefix) in their language.
 */
fun failCommand(sender: Audience, key: String, vararg placeholders: Pair<String, Any?>): Nothing =
    CommandAPI.failWithMessage(sender.translate(key, *placeholders))

/**
 * Runs [block], which calls the microservice, waiting at most [timeout] (no limit when `null`); if
 * the microservice cannot be reached the command fails for [sender] with
 * [CommandMessages.SERVICE_UNAVAILABLE].
 */
suspend fun <T> serviceCall(
    sender: Audience,
    timeout: Duration? = INTERACTIVE_RPC_TIMEOUT,
    block: suspend CoroutineScope.() -> T,
): T = runServiceCall(timeout, { failCommand(sender, CommandMessages.SERVICE_UNAVAILABLE) }, block)

/**
 * surf-api's `anyExecutorSuspend` with the executor run as a [serviceCall]: every suspending
 * command of surf-lobby reports an unreachable microservice the same way, after [timeout].
 */
fun <SELF : CommandExecutable<SELF>> SELF.anyExecutorSuspend(
    timeout: Duration? = INTERACTIVE_RPC_TIMEOUT,
    executor: suspend CoroutineScope.(CommandSender, CommandArguments) -> Unit,
): SELF = surfAnyExecutorSuspend { sender, arguments ->
    serviceCall(sender, timeout) { executor(sender, arguments) }
}

/**
 * surf-api's `playerExecutorSuspend` with the executor run as a [serviceCall], see
 * [anyExecutorSuspend].
 */
fun <SELF : CommandExecutable<SELF>> SELF.playerExecutorSuspend(
    timeout: Duration? = INTERACTIVE_RPC_TIMEOUT,
    executor: suspend CoroutineScope.(Player, CommandArguments) -> Unit,
): SELF = surfPlayerExecutorSuspend { player, arguments ->
    serviceCall(player, timeout) { executor(player, arguments) }
}

/**
 * Shows [help] when the command is run without arguments.
 */
fun CommandAPICommand.helpExecutor(help: CommandHelp): CommandAPICommand = apply {
    anyExecutor { sender, _ -> sender.sendMessage(help.render(sender) { sender.hasPermission(it) }) }
}
