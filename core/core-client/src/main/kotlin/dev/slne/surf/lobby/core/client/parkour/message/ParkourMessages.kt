package dev.slne.surf.lobby.core.client.parkour.message

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.CommonComponents
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.pagination.Pagination
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.model.geometry.serializeLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.serializeRegion
import dev.slne.surf.lobby.core.client.parkour.util.formattedDuration
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration

/**
 * Every chat and action bar message of the parkour feature.
 */
object ParkourMessages {

    /** The stats overview `/parkour stats` answers with. */
    fun personalStats(stats: ParkourStats): Component = buildText {
        appendNewline()
        primary("Deine Parkour-Statistiken".toSmallCaps(), TextDecoration.BOLD)
        appendNewline()

        appendNewline {
            appendLinePrefix()
            variableKey("Gesamte Läufe:")
            appendSpace()
            variableValue(stats.totalRuns)
        }

        appendNewline {
            appendLinePrefix()
            variableKey("Gesamte Sprünge:")
            appendSpace()
            variableValue(stats.totalJumps)
        }

        appendNewline {
            appendLinePrefix()
            variableKey("Durchschnittliche Sprünge:")
            appendSpace()
            variableValue(stats.averageJumps)
            spacer(" Sprünge")
        }

        appendNewline()

        appendNewline {
            appendLinePrefix()
            variableKey("Höchste Sprunganzahl:")
            appendSpace()
            variableValue(stats.highscore)
            spacer(" Sprünge")
        }
    }

    /** `/parkour stats` for a player who has never finished a run. */
    fun noStats(): Component = buildText {
        appendInfoPrefix()
        info("Du hast noch keinen Parkour-Lauf abgeschlossen.")
    }

    /** Page [page] of [parkours] the way `/parkour list` shows it. */
    fun parkourList(parkours: Collection<Parkour>, page: Int): Component {
        val pagination = Pagination<Parkour> {
            title {
                primary("Parkour Liste".toSmallCaps(), TextDecoration.BOLD)
            }

            rowRenderer { parkour, _ ->
                listOf(
                    buildText {
                        append(CommonComponents.EM_DASH)
                        appendSpace()
                        variableKey(parkour.displayName)
                        appendSpace()
                        spacer("(")
                        variableValue(parkour.players.size)
                        spacer(" Spieler)")
                        hoverEvent(buildText {
                            append(CommonComponents.EM_DASH)
                            appendSpace()
                            variableKey("Identifier:")
                            appendSpace()
                            variableValue(parkour.identifier)
                            appendNewline()
                            append(CommonComponents.EM_DASH)
                            appendSpace()
                            variableKey("Welt:")
                            appendSpace()
                            variableValue(parkour.world)
                        })
                    }
                )
            }
        }

        return pagination.renderComponent(parkours, page)
    }

    /** Every detail of [parkours], for `/surflobby parkour list`. */
    fun adminParkourList(parkours: Collection<Parkour>): Component = buildText {
        appendInfoPrefix()
        primary("Parkours".toSmallCaps(), TextDecoration.BOLD)
        spacer(" (")
        variableValue(parkours.size)
        spacer(")")

        for (parkour in parkours) {
            appendNewline()
            appendInfoPrefix()
            append(CommonComponents.EM_DASH)
            appendSpace()
            variableKey(parkour.identifier)
            spacer(" - ")
            variableValue(parkour.displayName)
            spacer(" (")
            variableValue(parkour.players.size)
            spacer(" Spieler)")
            hoverEvent(buildText {
                variableKey("UUID: ")
                variableValue(parkour.uuid.toString())
                appendNewline()
                variableKey("Welt: ")
                variableValue(parkour.world)
                appendNewline()
                variableKey("Bereich: ")
                variableValue(serializeRegion(parkour.boundingBox))
                appendNewline()
                variableKey("Respawn: ")
                variableValue(serializeLocation(parkour.respawnLocation))
            })
        }
    }

    fun noParkourFound(): Component = buildText {
        appendErrorPrefix()
        error("Es wurde kein Parkour gefunden.")
    }

    /** The player is already running the parkour named [displayName] (`/parkour play`). */
    fun alreadyInParkour(displayName: String): Component = buildText {
        appendErrorPrefix()
        error("Du bist bereits in dem Parkour ")
        variableValue(displayName)
        error(".")
    }

    /** The player is already running a parkour (menu). */
    fun alreadyInAnyParkour(): Component = buildText {
        appendErrorPrefix()
        error("Du bist bereits in einem Parkour!")
    }

    fun parkourStarted(displayName: String): Component = buildText {
        appendSuccessPrefix()
        success("Du hast den Parkour ")
        variableValue(displayName)
        success(" gestartet.")
    }

    fun pleaseWait(): Component = buildText {
        appendErrorPrefix()
        error("Bitte warte einen Moment, bevor du den Parkour erneut betrittst.")
    }

    fun noFreeSpot(): Component = buildText {
        appendErrorPrefix()
        error("Für den Parkour wurde gerade kein freier Platz gefunden. Bitte versuche es erneut.")
    }

    fun identifierContainsSpaces(): Component = buildText {
        appendErrorPrefix()
        error("Die Kennung darf keine Leerzeichen enthalten.")
    }

    fun identifierTaken(): Component = buildText {
        appendErrorPrefix()
        error("Ein Parkour mit dieser Kennung existiert bereits.")
    }

    fun parkourCreated(displayName: String): Component = buildText {
        appendSuccessPrefix()
        success("Der Parkour ")
        variableValue(displayName)
        success(" wurde erstellt.")
    }

    fun worldWithoutName(): Component = buildText {
        appendErrorPrefix()
        error("Die Welt, in der du dich befindest, hat keinen Namen.")
    }

    fun noParkoursAvailable(): Component = buildText {
        appendErrorPrefix()
        error("Es sind derzeit keine Parkours verfügbar.")
    }

    fun unknownParkour(identifier: String): Component = buildText {
        appendErrorPrefix()
        error("Der Parkour ")
        variableValue(identifier)
        error(" wurde nicht gefunden.")
    }

    fun fell(): Component = buildText {
        appendInfoPrefix()
        info("Du bist runtergefallen...")
    }

    fun newHighscore(jumps: Int): Component = buildText {
        appendSuccessPrefix()
        success("Du hast mit ")
        variableValue(jumps)
        success(" Sprüngen einen neuen Highscore aufgestellt.")
    }

    /** What the action bar of a running player shows. */
    fun actionBar(jumps: Int, durationMillis: Long): Component = buildText {
        darkSpacer("»")
        appendSpace()
        variableKey("Sprünge:")
        appendSpace()
        variableValue(jumps)
        appendSpace()
        spacer("|")
        appendSpace()
        variableKey("Zeit:")
        appendSpace()
        variableValue(durationMillis.formattedDuration)
        appendSpace()
        darkSpacer("«")
    }

    /**
     * Tells [audience] how starting a parkour went. [viaCommand] selects the texts of
     * `/parkour play`, which also confirms a successful start; the menu does not.
     */
    fun sendStartResult(audience: Audience, result: ParkourStartResult, viaCommand: Boolean) {
        val message = when (result) {
            is ParkourStartResult.Started -> if (viaCommand) parkourStarted(result.parkour.displayName) else null
            is ParkourStartResult.AlreadyInParkour ->
                if (viaCommand) alreadyInParkour(result.parkour.displayName) else alreadyInAnyParkour()

            ParkourStartResult.StillResetting -> pleaseWait()
            ParkourStartResult.NoFreeSpot -> noFreeSpot()
            ParkourStartResult.UnknownParkour -> noParkourFound()
            ParkourStartResult.PlayerNotOnline -> buildText {
                appendErrorPrefix()
                error(CommandMessages.PLAYER_NOT_ONLINE)
            }
        }

        message?.let(audience::sendMessage)
    }
}
