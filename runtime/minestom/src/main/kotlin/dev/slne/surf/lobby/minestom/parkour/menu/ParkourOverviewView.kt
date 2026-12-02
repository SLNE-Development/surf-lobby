package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTextures
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTitles
import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourStatsService
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.context.RenderContext
import me.devnatan.inventoryframework.context.SlotClickContext
import me.devnatan.inventoryframework.context.OpenContext
import net.kyori.adventure.text.Component
import net.minestom.server.entity.Player
import net.minestom.server.item.Material
import java.util.*

/**
 * The parkour menu: the player's own stats (M), the leaderboard (L), the active players (A) and
 * the start button (S). With several parkours, the start button gives way to one entry per
 * parkour in the third row.
 */
object ParkourOverviewView : View() {
    /** The first slot of the parkour entries: third row, second column. */
    private const val FIRST_PARKOUR_SLOT = 2 * 9 + 1

    /** How many parkour entries fit into the third row. */
    private const val MAX_PARKOUR_ENTRIES = 7

    override fun onInit(config: ViewConfigBuilder) {
        config
            .title(Component.empty())
            .size(5)
            .layout(
                "OOOOOOOOO",
                "O   M   O",
                "O       O",
                "O L S A O",
                "OOOOCOOOO"
            )
            .cancelInteractions()
    }

    override fun onOpen(open: OpenContext) {
        open.modifyConfig().title(ParkourMenuTitles.title(open.player.uuid, ParkourMenuTitles.OVERVIEW))
    }

    override fun onFirstRender(render: RenderContext) {
        val parkours = ParkourService.parkours
        val viewer = render.player.uuid

        render.layoutSlot('O', outlineItem)
        render.layoutSlot('C', closeItem(viewer)).onClick { context ->
            context.playGeneralClickSound()
            context.closeForPlayer()
        }
        render.layoutSlot('L', leaderBoardItem(viewer)).onClick { context ->
            context.playGeneralClickSound()
            context.openForPlayer(ParkourLeaderboardView::class.java)
        }

        if (parkours.size <= 1) {
            render.layoutSlot('S', startItem(viewer)).onClick { context ->
                start(context, parkours.firstOrNull())
            }
        } else {
            parkours.take(MAX_PARKOUR_ENTRIES).forEachIndexed { index, parkour ->
                render.slot(FIRST_PARKOUR_SLOT + index, parkourItem(viewer, parkour)).onClick { context ->
                    start(context, parkour)
                }
            }
        }

        render.layoutSlot('A', activeItem(viewer)).onClick { context ->
            context.playGeneralClickSound()
            context.openForPlayer(ParkourActivePlayersView::class.java)
        }
        render.layoutSlot('M', ownItem(render.player))
    }

    private fun start(context: SlotClickContext, parkour: Parkour?) {
        val player = context.player

        if (parkour == null) {
            player.sendMessage(ParkourMessages.noParkoursAvailable(player))
            return
        }

        context.closeForPlayer()

        ParkourPlatform.launch {
            val result = ParkourService.start(player.uuid, parkour)
            ParkourMessages.sendStartResult(player, result, viaCommand = false)
        }
    }

    /** Opens the menu for [player] with a fresh leaderboard search. */
    fun openFor(player: Player) {
        ParkourLeaderboardPreferences.setSearch(player.uuid, null)
        open(player)
    }
}

private fun ownItem(player: Player) = playerHead(player.uuid).named(
    ParkourMenuContent.ownStatsName(player.uuid),
    ParkourMenuContent.ownStatsLore(player.uuid, ParkourStatsService.cached(player.uuid))
)

private fun parkourItem(viewer: UUID, parkour: Parkour) = buildItem(Material.RECOVERY_COMPASS).named(
    ParkourMenuContent.parkourEntryName(parkour.displayName),
    ParkourMenuContent.parkourEntryLore(viewer, parkour.players.size)
)

private fun closeItem(viewer: UUID) = playerHeadOf(ParkourMenuTextures.CROSS)
    .named(ParkourMenuContent.closeName(viewer))

private fun leaderBoardItem(viewer: UUID) = buildItem(Material.NETHER_STAR)
    .named(ParkourMenuContent.leaderboardName(viewer))

private fun startItem(viewer: UUID) = buildItem(Material.RECOVERY_COMPASS)
    .named(ParkourMenuContent.startName(viewer))

private fun activeItem(viewer: UUID) = buildItem(Material.WRITABLE_BOOK)
    .named(ParkourMenuContent.activePlayersName(viewer))
