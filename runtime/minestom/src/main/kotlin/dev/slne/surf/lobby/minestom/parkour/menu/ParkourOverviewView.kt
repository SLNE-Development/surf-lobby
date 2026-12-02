package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.api.minestom.inventory.framework.titleBuilder
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTextures
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTitles
import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.message.parkourColored
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.core.client.parkour.service.ParkourService
import dev.slne.surf.lobby.core.client.parkour.service.ParkourStatsService
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.context.RenderContext
import me.devnatan.inventoryframework.context.SlotClickContext
import net.kyori.adventure.text.format.TextDecoration
import net.minestom.server.entity.Player
import net.minestom.server.item.Material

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
            .titleBuilder {
                parkourColored(ParkourMenuTitles.OVERVIEW.toSmallCaps(), TextDecoration.BOLD)
            }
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

    override fun onFirstRender(render: RenderContext) {
        val parkours = ParkourService.parkours

        render.layoutSlot('O', outlineItem)
        render.layoutSlot('C', closeItem).onClick { context ->
            context.playGeneralClickSound()
            context.closeForPlayer()
        }
        render.layoutSlot('L', leaderBoardItem).onClick { context ->
            context.playGeneralClickSound()
            context.openForPlayer(ParkourLeaderboardView::class.java)
        }

        if (parkours.size <= 1) {
            render.layoutSlot('S', startItem).onClick { context ->
                start(context, parkours.firstOrNull())
            }
        } else {
            parkours.take(MAX_PARKOUR_ENTRIES).forEachIndexed { index, parkour ->
                render.slot(FIRST_PARKOUR_SLOT + index, parkourItem(parkour)).onClick { context ->
                    start(context, parkour)
                }
            }
        }

        render.layoutSlot('A', activeItem).onClick { context ->
            context.playGeneralClickSound()
            context.openForPlayer(ParkourActivePlayersView::class.java)
        }
        render.layoutSlot('M', ownItem(render.player))
    }

    private fun start(context: SlotClickContext, parkour: Parkour?) {
        val player = context.player

        if (parkour == null) {
            player.sendMessage(ParkourMessages.noParkoursAvailable())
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
    ParkourMenuContent.ownStatsName,
    ParkourMenuContent.ownStatsLore(ParkourStatsService.cached(player.uuid))
)

private fun parkourItem(parkour: Parkour) = buildItem(Material.RECOVERY_COMPASS).named(
    ParkourMenuContent.parkourEntryName(parkour.displayName),
    ParkourMenuContent.parkourEntryLore(parkour.players.size)
)

private val closeItem = playerHeadOf(ParkourMenuTextures.CROSS)
    .named(ParkourMenuContent.closeName)

private val leaderBoardItem = buildItem(Material.NETHER_STAR)
    .named(ParkourMenuContent.leaderboardName)

private val startItem = buildItem(Material.RECOVERY_COMPASS)
    .named(ParkourMenuContent.startName)

private val activeItem = buildItem(Material.WRITABLE_BOOK)
    .named(ParkourMenuContent.activePlayersName)
