package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.minestom.inventory.framework.titleBuilder
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTitles
import dev.slne.surf.lobby.core.client.parkour.message.parkourColored
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.context.RenderContext
import net.kyori.adventure.text.format.TextDecoration
import java.util.*

/** A player running a parkour, as the active players menu lists them. */
private data class ActivePlayer(
    val playerUuid: UUID,
    val currentJumps: Int,
    /** The parkour they run; only set while the server has several parkours. */
    val parkourName: String?,
)

/**
 * Every player running a parkour on this server, with the jumps of their current run.
 */
object ParkourActivePlayersView : View() {
    private val paginationState = buildLazyPaginationState<ActivePlayer> { _ ->
        activePlayers().toMutableList()
    }.elementFactory { _, builder, _, entry ->
        builder.withItem(activePlayerItem(entry)).onClick { context ->
            context.playGeneralClickSound()
        }
    }.layoutTarget('R').build()

    override fun onInit(config: ViewConfigBuilder) {
        config
            .titleBuilder {
                parkourColored(ParkourMenuTitles.STATISTICS.toSmallCaps(), TextDecoration.BOLD)
            }
            .size(6)
            .layout(
                "OOOOOOOOO",
                "ORRRRRRRO",
                "ORRRRRRRO",
                "ORRRRRRRO",
                "ORRRRRRRO",
                "OOOPBNOOO"
            )
            .cancelInteractions()
    }

    override fun onFirstRender(render: RenderContext) {
        val pagination = paginationState.get(render)

        render.layoutSlot('O', outlineItem)
        render.layoutSlot('B', backItem).onClick { context ->
            context.openForPlayer(ParkourOverviewView::class.java)
        }
        render
            .layoutSlot('P')
            .renderWith { previousItem }
            .watch(paginationState)
            .onClick { context ->
                context.playNewPageSound()
                pagination.back()
            }

        render
            .layoutSlot('N')
            .renderWith { nextItem }
            .watch(paginationState)
            .onClick { context ->
                context.playNewPageSound()
                pagination.advance()
            }
    }
}

private fun activePlayerItem(entry: ActivePlayer) = playerHead(entry.playerUuid).named(
    ParkourMenuContent.activePlayerName(ParkourPlatform.playerName(entry.playerUuid)),
    ParkourMenuContent.activePlayerLore(entry.currentJumps, entry.parkourName)
)

/** Everyone running any parkour of this server. */
private fun activePlayers(): List<ActivePlayer> {
    val parkours = ParkourService.parkours
    val several = parkours.size > 1

    return parkours.flatMap { parkour ->
        parkour.players.map { player ->
            ActivePlayer(player, parkour.getCurrentIndex(player), parkour.displayName.takeIf { several })
        }
    }
}
