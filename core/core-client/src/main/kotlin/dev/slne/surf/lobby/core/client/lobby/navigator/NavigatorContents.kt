package dev.slne.surf.lobby.core.client.lobby.navigator

import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.adventure.key
import dev.slne.surf.api.core.minimessage.miniMessage
import dev.slne.surf.core.api.SurfCoreApi
import dev.slne.surf.core.api.server.SurfServer
import dev.slne.surf.core.api.server.state.SurfServerState
import dev.slne.surf.event.data.EventDataSource
import dev.slne.surf.event.state.EventServerState
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.event.EventServerStates
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.empty
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import java.util.*

/**
 * The names and lore lines of the navigator and the lobby selector, rendered in the language of
 * the player `uuid` who opens it.
 */
object NavigatorContents {
    fun lobbySelectorName(uuid: UUID) = translate(uuid, "lobby.navigator.lobby-selector")
    fun spawnName(uuid: UUID) = translate(uuid, "lobby.navigator.spawn")
    fun rulesName(uuid: UUID) = translate(uuid, "lobby.navigator.rules")
    fun wardrobeName(uuid: UUID) = translate(uuid, "lobby.navigator.wardrobe")

    val survivalServerName = buildText {
        append(miniMessage.deserialize("<gradient:#6edb53:#2cf58d>CastSMP "))
        darkSpacer("[Survival]")
    }

    /** The name of the event server item: the current event's name, read on every call. */
    fun eventServerName() = buildText {
        val eventName = currentEvent()?.displayName ?: "Event Server"
        append(miniMessage.deserialize("<gradient:#34e1eb:#1fb2db>$eventName "))
        darkSpacer("[Event]")
    }
    fun noLobbyAvailableName(uuid: UUID) = translate(uuid, "lobby.navigator.no-lobby")

    fun survivalServerLore(uuid: UUID): List<Component> = buildList {
        val survivalSurfServer = SurfCoreApi.getServerByName(lobbyConfig.survivalServerName)
        val survivalState = survivalSurfServer?.state

        add(empty())
        add(translate(uuid, "lobby.navigator.survival-description-1"))
        add(translate(uuid, "lobby.navigator.survival-description-2"))

        add(empty())
        add(translate(uuid, "lobby.navigator.among-others"))

        add(buildText {
            appendSpace()
            white("▪ ")
            append(translate(uuid, "lobby.navigator.feature-plots"))
            white("/protect", TextDecoration.UNDERLINED)
        })
        add(buildText {
            appendSpace()
            white("▪ ")
            append(translate(uuid, "lobby.navigator.feature-shop"))
            white("/shop", TextDecoration.UNDERLINED)
        })
        add(buildText {
            appendSpace()
            white("▪ ")
            append(translate(uuid, "lobby.navigator.feature-heads"))
            white("/hdb", TextDecoration.UNDERLINED)
        })

        add(empty())

        if (survivalState == SurfServerState.RUNNING) {
            add(players(uuid, survivalSurfServer.getPlayerCount()))

            add(empty())
            add(buildText {
                append {
                    white("ꑰ")
                    font(key("surf:menu"))
                }
                appendSpace()
                append(white(uuid, "lobby.navigator.connect-survival"))
                appendSpace()
                darkSpacer("[")
                note("Premium")
                darkSpacer("]")
            })
            add(buildText {
                append {
                    white("ꑲ")
                    font(key("surf:menu"))
                }
                appendSpace()

                append(white(uuid, "lobby.navigator.teleport-survival"))
            })
        } else {
            add(translate(uuid, "lobby.navigator.unavailable"))
        }
    }

    fun eventServerLore(uuid: UUID): List<Component> = buildList {
        val eventSurfServer = SurfCoreApi.getServerByName(lobbyConfig.eventServerName)
        val eventState = EventServerStates.state
        val currentEvent = currentEvent()

        add(empty())

        if (currentEvent == null) {
            add(translate(uuid, "lobby.navigator.no-event"))
        } else {
            currentEvent.description.split("<br>").forEach {
                add(buildText {
                    spacer(it)
                })
            }

            if (currentEvent.features.isNotEmpty()) {
                add(empty())
                add(translate(uuid, "lobby.navigator.among-others"))

                currentEvent.features.shuffled().take(3).forEach { feature ->
                    add(buildText {
                        appendSpace()
                        white("▪ ")
                        spacer("${feature.displayName}: ")
                        white(feature.additions, TextDecoration.UNDERLINED)
                    })
                }
            }

            add(empty())

            if (eventSurfServer?.state == SurfServerState.RUNNING) {
                add(players(uuid, eventSurfServer.getPlayerCount()))

                if (eventState == EventServerState.OPEN) {
                    add(empty())
                    add(buildText {
                        append {
                            white("ꑰ")
                            font(key("surf:menu"))
                        }
                        appendSpace()

                        append(white(uuid, "lobby.navigator.connect-event"))
                        appendSpace()
                        darkSpacer("[")
                        note("Premium")
                        darkSpacer("]")
                    })
                    add(buildText {
                        append {
                            white("ꑲ")
                            font(key("surf:menu"))
                        }
                        appendSpace()
                        append(white(uuid, "lobby.navigator.teleport-event"))
                    })
                } else {
                    add(translate(uuid, "lobby.navigator.closed"))
                }
            } else {
                add(translate(uuid, "lobby.navigator.unavailable"))
            }
        }
    }

    fun lobbyServerName(server: SurfServer) = buildText { variableValue(server.displayName) }

    fun lobbyServerLore(uuid: UUID, server: SurfServer): List<Component> = buildList {
        val state = server.state

        add(empty())
        // "Online" and "Offline" are the same in every language.
        add(translate(uuid, "lobby.selector.status", "status" to if (state == SurfServerState.RUNNING) "Online" else "Offline"))
        add(
            translate(
                uuid,
                "lobby.selector.players",
                "players" to server.getPlayerCount().toString(),
                "max" to server.maxPlayers.toString()
            )
        )

        if (state == SurfServerState.RUNNING) {
            add(empty())
            add(translate(uuid, "lobby.selector.click-to-connect"))
        }
    }

    fun lobbyServers(): List<SurfServer> = SurfCoreApi
        .getServerByCategory(lobbyConfig.lobbyCategory)
        .sortedBy { it.displayName }

    /** `» Spieler: 12 👤` with the count coloured by how full the server is. */
    private fun players(uuid: UUID, playerCount: Int) =
        translate(uuid, "lobby.navigator.players", "count" to coloredPlayerCount(playerCount, " 👤"))

    /** [key] in white (the text itself has no colour). */
    private fun white(uuid: UUID, key: String) = translate(uuid, key).colorIfAbsent(NamedTextColor.WHITE)

    private fun coloredPlayerCount(playerCount: Int, extra: String) = buildText {
        when (playerCount) {
            0 -> error("${0}$extra")
            in 1..10 -> warning("$playerCount$extra")
            else -> success("$playerCount$extra")
        }
    }

    /** The latest of the running events announced on the website. */
    private fun currentEvent() = EventDataSource.getActiveEvents().maxByOrNull { it.startDate }
}
