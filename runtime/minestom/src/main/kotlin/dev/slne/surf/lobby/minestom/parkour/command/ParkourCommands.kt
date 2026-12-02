package dev.slne.surf.lobby.minestom.parkour.command

import dev.slne.surf.api.minestom.command.dsl.anyExecutor
import dev.slne.surf.api.minestom.command.dsl.blockPositionArgument
import dev.slne.surf.api.minestom.command.dsl.commandAPICommand
import dev.slne.surf.api.minestom.command.dsl.integerArgument
import dev.slne.surf.api.minestom.command.dsl.locationArgument
import dev.slne.surf.api.minestom.command.dsl.playerExecutor
import dev.slne.surf.api.minestom.command.dsl.stringArgument
import dev.slne.surf.api.minestom.command.dsl.subcommand
import dev.slne.surf.api.minestom.command.dsl.textArgument
import dev.slne.surf.lobby.core.client.command.CommandHelp
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.command.HelpEntry
import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourRegion
import dev.slne.surf.lobby.core.client.parkour.permission.ParkourPermissions
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourStatsService
import dev.slne.surf.lobby.minestom.command.MinestomAdminAction
import dev.slne.surf.lobby.minestom.command.helpExecutor
import dev.slne.surf.lobby.minestom.command.playerExecutorSuspend
import dev.slne.surf.lobby.minestom.parkour.world.parkourWorldNameOf
import dev.slne.surf.lobby.minestom.parkour.world.toParkourVector
import net.minestom.server.coordinate.Vec
import kotlin.system.measureTimeMillis

private val parkourHelp = CommandHelp(
    "/parkour",
    listOf(
        HelpEntry("/parkour play <parkour>", "parkour.help.play", ParkourPermissions.COMMAND_PLAY),
        HelpEntry("/parkour list [seite]", "parkour.help.list", ParkourPermissions.COMMAND_LIST),
        HelpEntry("/parkour stats", "parkour.help.stats", ParkourPermissions.COMMAND_STATS),
    )
)

/** `/parkour`: the player commands of the parkour feature; alone it shows the help. */
fun parkourCommand() = commandAPICommand("parkour") {
    withPermission(ParkourPermissions.COMMAND_PARKOUR)
    helpExecutor(parkourHelp)

    withSubcommand(subcommand("play") {
        withPermission(ParkourPermissions.COMMAND_PLAY)
        parkourArgument("parkour")

        playerExecutorSuspend { player, args ->
            val parkour = args.get<Parkour>("parkour")
            val result = ParkourService.start(player.uuid, parkour)
            ParkourMessages.sendStartResult(player, result, viaCommand = true)
        }
    })

    withSubcommand(subcommand("list") {
        withPermission(ParkourPermissions.COMMAND_LIST)
        integerArgument("seite", 1, Int.MAX_VALUE, optional = true)

        anyExecutor { sender, args ->
            val page = args.getOptional<Int>("seite") ?: 1
            val parkours = ParkourService.parkours

            if (parkours.isEmpty()) {
                sender.sendMessage(ParkourMessages.noParkourFound(sender))
                return@anyExecutor
            }

            sender.sendMessage(ParkourMessages.parkourList(sender, parkours, page))
        }
    })

    withSubcommand(subcommand("stats") {
        withPermission(ParkourPermissions.COMMAND_STATS)

        playerExecutorSuspend { player, _ ->
            val stats = ParkourStatsService.stats(player.uuid)
            player.sendMessage(if (stats == null) ParkourMessages.noStats(player) else ParkourMessages.personalStats(player, stats))
        }
    })
}

/** The actions of `/surflobby parkour`. */
fun parkourAdminActions() = listOf(
    MinestomAdminAction(
        "create",
        ParkourPermissions.ADMIN_CREATE,
        "parkour.admin.help.create",
        "<identifier> <displayname> <respawn> <ecke1> <ecke2>"
    ) {
        stringArgument("identifier")
        textArgument("displayname")
        locationArgument("respawn")
        blockPositionArgument("corner1")
        blockPositionArgument("corner2")

        playerExecutor { player, args ->
            val identifier = args.get<String>("identifier")
            val displayName = args.get<String>("displayname")
            val respawn = args.get<Vec>("respawn")
            val corner1 = args.get<Vec>("corner1")
            val corner2 = args.get<Vec>("corner2")

            if (identifier.contains(" ")) {
                player.sendMessage(ParkourMessages.identifierContainsSpaces(player))
                return@playerExecutor
            }

            if (ParkourService.exists(identifier)) {
                player.sendMessage(ParkourMessages.identifierTaken(player))
                return@playerExecutor
            }

            val world = player.instance?.let(::parkourWorldNameOf) ?: run {
                player.sendMessage(ParkourMessages.worldWithoutName(player))
                return@playerExecutor
            }

            val position = player.position
            ParkourService.createParkour(
                identifier,
                displayName,
                ParkourRegion.of(corner1.toParkourVector(), corner2.toParkourVector()),
                world,
                ParkourLocation(world, respawn.x(), respawn.y(), respawn.z(), position.yaw(), position.pitch())
            )

            player.sendMessage(ParkourMessages.parkourCreated(player, displayName))
        }
    },

    MinestomAdminAction("reload", ParkourPermissions.ADMIN_RELOAD, "parkour.admin.help.reload") {
        anyExecutor { sender, _ ->
            val message = try {
                CommandMessages.configReloaded(sender, "parkour", measureTimeMillis { ParkourService.reload() })
            } catch (e: Exception) {
                CommandMessages.configReloadFailed(sender, "parkour", e.message)
            }

            sender.sendMessage(message)
        }
    },

    MinestomAdminAction("list", ParkourPermissions.ADMIN_LIST, "parkour.admin.help.list") {
        anyExecutor { sender, _ ->
            val parkours = ParkourService.parkours
            sender.sendMessage(
                if (parkours.isEmpty()) ParkourMessages.noParkourFound(sender) else ParkourMessages.adminParkourList(sender, parkours)
            )
        }
    },
)
