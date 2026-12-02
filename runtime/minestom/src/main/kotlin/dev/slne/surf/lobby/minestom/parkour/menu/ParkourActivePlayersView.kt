package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTitles
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.context.RenderContext
import me.devnatan.inventoryframework.context.OpenContext
import net.kyori.adventure.text.Component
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
    }.elementFactory { context, builder, _, entry ->
        builder.withItem(activePlayerItem(context.player.uuid, entry)).onClick { context ->
            context.playGeneralClickSound()
        }
    }.layoutTarget('R').build()

    override fun onInit(config: ViewConfigBuilder) {
        config
            .title(Component.empty())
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

    override fun onOpen(open: OpenContext) {
        open.modifyConfig().title(ParkourMenuTitles.title(open.player.uuid, ParkourMenuTitles.STATISTICS))
    }

    override fun onFirstRender(render: RenderContext) {
        val pagination = paginationState.get(render)

        render.layoutSlot('O', outlineItem)
        render.layoutSlot('B', backItem(render.player.uuid)).onClick { context ->
            context.openForPlayer(ParkourOverviewView::class.java)
        }
        render
            .layoutSlot('P')
            .renderWith { previousItem(render.player.uuid) }
            .watch(paginationState)
            .onClick { context ->
                context.playNewPageSound()
                pagination.back()
            }

        render
            .layoutSlot('N')
            .renderWith { nextItem(render.player.uuid) }
            .watch(paginationState)
            .onClick { context ->
                context.playNewPageSound()
                pagination.advance()
            }
    }
}

private fun activePlayerItem(viewer: UUID, entry: ActivePlayer) = playerHead(entry.playerUuid).named(
    ParkourMenuContent.activePlayerName(viewer, ParkourPlatform.playerName(entry.playerUuid)),
    ParkourMenuContent.activePlayerLore(viewer, entry.currentJumps, entry.parkourName)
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
