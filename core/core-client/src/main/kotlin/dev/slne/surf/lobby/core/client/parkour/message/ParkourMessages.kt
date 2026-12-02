package dev.slne.surf.lobby.core.client.parkour.message

import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.pagination.Pagination
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.model.geometry.serializeLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.serializeRegion
import dev.slne.surf.lobby.core.client.parkour.util.formattedDuration
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.HoverEvent

/**
 * Every chat and action bar message of the parkour feature, rendered in the language of the
 * receiver they are built for (texts: `i18n/parkour`).
 */
object ParkourMessages {

    /** The stats overview `/parkour stats` answers with. */
    fun personalStats(receiver: Audience, stats: ParkourStats): Component = receiver.translate(
        "parkour.stats.overview",
        "runs" to stats.totalRuns,
        "jumps" to stats.totalJumps,
        "average" to stats.averageJumps,
        "highscore" to stats.highscore,
    )

    /** `/parkour stats` for a player who has never finished a run. */
    fun noStats(receiver: Audience): Component = receiver.translate("parkour.stats.none")

    /** Page [page] of [parkours] the way `/parkour list` shows it. */
    fun parkourList(receiver: Audience, parkours: Collection<Parkour>, page: Int): Component {
        val pagination = Pagination<Parkour> {
            title {
                append(receiver.translate("parkour.list.title"))
            }

            rowRenderer { parkour, _ ->
                listOf(
                    receiver.translate(
                        "parkour.list.entry",
                        "name" to parkour.displayName,
                        "players" to parkour.players.size,
                    ).hoverEvent(
                        HoverEvent.showText(
                            receiver.translate(
                                "parkour.list.entry-hover",
                                "identifier" to parkour.identifier,
                                "world" to parkour.world,
                            )
                        )
                    )
                )
            }
        }

        return pagination.renderComponent(parkours, page)
    }

    /** Every detail of [parkours], for `/surflobby parkour list`. */
    fun adminParkourList(receiver: Audience, parkours: Collection<Parkour>): Component = buildText {
        append(receiver.translate("parkour.admin.list.title", "count" to parkours.size))

        for (parkour in parkours) {
            appendNewline()
            append(
                receiver.translate(
                    "parkour.admin.list.entry",
                    "identifier" to parkour.identifier,
                    "name" to parkour.displayName,
                    "players" to parkour.players.size,
                ).hoverEvent(
                    HoverEvent.showText(
                        receiver.translate(
                            "parkour.admin.list.entry-hover",
                            "uuid" to parkour.uuid.toString(),
                            "world" to parkour.world,
                            "region" to serializeRegion(parkour.boundingBox),
                            "respawn" to serializeLocation(parkour.respawnLocation),
                        )
                    )
                )
            )
        }
    }

    fun noParkourFound(receiver: Audience): Component = receiver.translate("parkour.general.none-found")

    /** The player is already running the parkour named [displayName] (`/parkour play`). */
    fun alreadyInParkour(receiver: Audience, displayName: String): Component =
        receiver.translate("parkour.play.already-running", "parkour" to displayName)

    /** The player is already running a parkour (menu). */
    fun alreadyInAnyParkour(receiver: Audience): Component = receiver.translate("parkour.play.already-running-any")

    fun parkourStarted(receiver: Audience, displayName: String): Component =
        receiver.translate("parkour.play.started", "parkour" to displayName)

    fun pleaseWait(receiver: Audience): Component = receiver.translate("parkour.play.please-wait")

    fun noFreeSpot(receiver: Audience): Component = receiver.translate("parkour.play.no-free-spot")

    fun identifierContainsSpaces(receiver: Audience): Component =
        receiver.translate("parkour.admin.create.identifier-spaces")

    fun identifierTaken(receiver: Audience): Component = receiver.translate("parkour.admin.create.identifier-taken")

    fun parkourCreated(receiver: Audience, displayName: String): Component =
        receiver.translate("parkour.admin.create.created", "parkour" to displayName)

    fun worldWithoutName(receiver: Audience): Component =
        receiver.translate("parkour.admin.create.world-without-name")

    fun noParkoursAvailable(receiver: Audience): Component = receiver.translate("parkour.play.none-available")

    fun unknownParkour(receiver: Audience, identifier: String): Component =
        receiver.translate("parkour.play.unknown-parkour", "parkour" to identifier)

    fun fell(receiver: Audience): Component = receiver.translate("parkour.run.fell")

    fun newHighscore(receiver: Audience, jumps: Int): Component =
        receiver.translate("parkour.run.new-highscore", "jumps" to jumps)

    /** What the action bar of a running player shows. */
    fun actionBar(receiver: Audience, jumps: Int, durationMillis: Long): Component = receiver.translate(
        "parkour.run.action-bar",
        "jumps" to jumps,
        "time" to durationMillis.formattedDuration,
    )

    /**
     * Tells [audience] how starting a parkour went. [viaCommand] selects the texts of
     * `/parkour play`, which also confirms a successful start; the menu does not.
     */
    fun sendStartResult(audience: Audience, result: ParkourStartResult, viaCommand: Boolean) {
        val message = when (result) {
            is ParkourStartResult.Started ->
                if (viaCommand) parkourStarted(audience, result.parkour.displayName) else null

            is ParkourStartResult.AlreadyInParkour ->
                if (viaCommand) alreadyInParkour(audience, result.parkour.displayName) else alreadyInAnyParkour(audience)

            ParkourStartResult.StillResetting -> pleaseWait(audience)
            ParkourStartResult.NoFreeSpot -> noFreeSpot(audience)
            ParkourStartResult.UnknownParkour -> noParkourFound(audience)
            ParkourStartResult.PlayerNotOnline -> audience.translate(CommandMessages.PLAYER_NOT_ONLINE)
        }

        message?.let(audience::sendMessage)
    }
}
