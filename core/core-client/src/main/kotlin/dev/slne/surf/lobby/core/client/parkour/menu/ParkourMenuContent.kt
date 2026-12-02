package dev.slne.surf.lobby.core.client.parkour.menu

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.builder.SurfComponentBuilder
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.parkour.message.inParkourColor
import dev.slne.surf.lobby.core.client.parkour.message.parkourColored
import dev.slne.surf.lobby.core.client.parkour.util.formatMillis
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import java.util.*

/**
 * The names and lore the parkour menus render, each in the language of the [viewer][UUID] the
 * menu is shown to.
 */
object ParkourMenuContent {
    fun ownStatsName(viewer: UUID) = translate(viewer, "parkour.menu.own-stats")
    fun leaderboardName(viewer: UUID) = translate(viewer, "parkour.menu.leaderboard")
    fun startName(viewer: UUID) = translate(viewer, "parkour.menu.start")
    fun activePlayersName(viewer: UUID) = translate(viewer, "parkour.menu.active-players")
    fun closeName(viewer: UUID) = translate(viewer, "parkour.menu.close")
    fun backName(viewer: UUID) = translate(viewer, "parkour.menu.back")

    fun previousPageName(viewer: UUID) = accent(viewer, "parkour.menu.previous-page")
    fun nextPageName(viewer: UUID) = accent(viewer, "parkour.menu.next-page")
    fun searchName(viewer: UUID) = accent(viewer, "parkour.menu.search")
    fun sortName(viewer: UUID) = accent(viewer, "parkour.menu.sort")

    fun unknownPlayerName(viewer: UUID): Component = accent(viewer, "parkour.menu.unknown-player")

    /**
     * The name of the player [playerName] belongs to, as the active-players menu writes it.
     */
    fun activePlayerName(viewer: UUID, playerName: String?): Component =
        if (playerName == null) unknownPlayerName(viewer) else buildText {
            parkourColored(playerName, TextDecoration.BOLD)
        }

    /**
     * The name of a leaderboard entry belonging to [playerName].
     */
    fun leaderboardEntryName(viewer: UUID, playerName: String?): Component =
        if (playerName == null) unknownPlayerName(viewer) else buildText {
            parkourColored(playerName)
        }

    /**
     * The lore of a player's entry in the active-players menu. [parkourName] names the parkour they
     * run; it is only shown while the server has several parkours.
     */
    fun activePlayerLore(viewer: UUID, currentJumps: Int, parkourName: String? = null) = buildLore {
        emptyLine()
        +accent(viewer, "parkour.menu.current-run-heading")
        if (parkourName != null) {
            +accent(viewer, "parkour.menu.lore-parkour", "parkour" to parkourName)
        }
        +accent(viewer, "parkour.menu.lore-jumps", "jumps" to currentJumps)
    }

    /**
     * The lore of the player's own stats in the overview menu; `null` if they have never finished
     * a run.
     */
    fun ownStatsLore(viewer: UUID, stats: ParkourStats?) = buildLore {
        emptyLine()
        +accent(viewer, "parkour.menu.stats-heading")
        if (stats == null) {
            +accent(viewer, "parkour.menu.lore-no-runs")
        } else {
            appendStatLines(viewer, stats)
        }
    }

    /** The name of a parkour in the overview of a server with several parkours. */
    fun parkourEntryName(displayName: String): Component = buildText {
        primary(displayName.toSmallCaps(), TextDecoration.BOLD)
    }

    /** The lore of a parkour in the overview of a server with several parkours. */
    fun parkourEntryLore(viewer: UUID, activePlayers: Int) = buildLore {
        emptyLine()
        +accent(viewer, "parkour.menu.lore-active-players", "players" to activePlayers)
        emptyLine()
        +accent(viewer, "parkour.menu.lore-click-to-start")
    }

    /**
     * The lore of a leaderboard entry ranked [rank] under [sortType].
     */
    fun leaderboardEntryLore(
        viewer: UUID,
        stats: ParkourStats,
        rank: Int,
        sortType: ParkourLeaderboardSortType
    ) = buildLore {
        emptyLine()
        +accent(viewer, "parkour.menu.ranking-heading", "sort" to sortType.label(viewer))
        +accent(viewer, "parkour.menu.lore-rank", "rank" to "#$rank")
        emptyLine()
        +accent(viewer, "parkour.menu.stats-heading")
        appendStatLines(viewer, stats)
    }

    /**
     * The lore of the sort button, marking [selected] as the sorting in use.
     */
    fun sortLore(viewer: UUID, selected: ParkourLeaderboardSortType) = buildLore {
        emptyLine()
        +accent(viewer, "parkour.menu.sort-heading")

        ParkourLeaderboardSortType.entries.forEach { type ->
            val label = type.label(viewer)
            line {
                if (selected == type) {
                    appendSpace()
                    spacer("-")
                    appendSpace()
                    parkourColored(label)
                } else {
                    spacer("-")
                    appendSpace()
                    white(label)
                }
            }
        }
    }

    private fun LoreBuilder.appendStatLines(viewer: UUID, stats: ParkourStats) {
        +accent(viewer, "parkour.menu.lore-highscore", "highscore" to stats.highscore)
        +accent(viewer, "parkour.menu.lore-tries", "tries" to stats.totalRuns)
        +accent(viewer, "parkour.menu.lore-total-jumps", "jumps" to stats.totalJumps)
        +accent(viewer, "parkour.menu.lore-average-time", "time" to formatMillis(stats.averageTimeMillis))
    }

    /** [key] for [viewer] in the parkour accent colour. */
    private fun accent(viewer: UUID, key: String, vararg placeholders: Pair<String, Any?>): Component =
        translate(viewer, key, *placeholders).inParkourColor()
}

/**
 * Collects the lines of an item's lore.
 */
class LoreBuilder {
    private val lines = mutableListOf<Component>()

    /**
     * Adds a line built from [block].
     */
    fun line(block: SurfComponentBuilder.() -> Unit) {
        lines.add(SurfComponentBuilder(block))
    }

    /**
     * Adds [this] as a line.
     */
    operator fun Component.unaryPlus() {
        lines.add(this)
    }

    /**
     * Adds an empty line.
     */
    fun emptyLine() {
        lines.add(Component.empty())
    }

    internal fun build(): List<Component> = lines
}

/**
 * Builds the lines of an item's lore.
 */
fun buildLore(block: LoreBuilder.() -> Unit): List<Component> = LoreBuilder().apply(block).build()
