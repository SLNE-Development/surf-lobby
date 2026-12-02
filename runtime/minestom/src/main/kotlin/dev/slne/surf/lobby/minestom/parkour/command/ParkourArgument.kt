package dev.slne.surf.lobby.minestom.parkour.command

import dev.slne.surf.api.minestom.command.CommandAPICommand
import dev.slne.surf.api.minestom.command.argument.Argument
import dev.slne.surf.api.minestom.command.argument.CustomArgument
import dev.slne.surf.api.minestom.command.argument.StringArgument
import dev.slne.surf.api.minestom.command.exception.CommandSyntaxException
import dev.slne.surf.api.minestom.command.suggestion.ArgumentSuggestions
import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService

/** A parkour of this server, addressed by its identifier. */
class ParkourArgument(nodeName: String) : CustomArgument<Parkour, String>(
    StringArgument(nodeName),
    { info ->
        ParkourService.getParkour(info.baseValue)
            ?: throw CommandSyntaxException(ParkourMessages.unknownParkour(info.sender, info.baseValue))
    }) {
    init {
        replaceSuggestions(ArgumentSuggestions.stringCollection {
            ParkourService.parkours.map { it.identifier }
        })
    }
}

fun CommandAPICommand.parkourArgument(
    nodeName: String,
    optional: Boolean = false,
    block: Argument<Parkour>.() -> Unit = {}
): CommandAPICommand = withArguments(ParkourArgument(nodeName).setOptional(optional).apply(block))
