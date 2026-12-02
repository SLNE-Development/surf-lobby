package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.api.minestom.inventory.framework.titleBuilder
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardSortType
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTitles
import dev.slne.surf.lobby.core.client.parkour.menu.parkourStatsFor
import dev.slne.surf.lobby.core.client.parkour.menu.playerName
import dev.slne.surf.lobby.core.client.parkour.message.parkourColored
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.component.Pagination
import me.devnatan.inventoryframework.context.RenderContext
import me.devnatan.inventoryframework.state.State
import net.kyori.adventure.text.format.TextDecoration
import net.minestom.server.item.Material

/**
 * The leaderboard of every player's parkour stats, sortable (S) and searchable by name (A).
 */
object ParkourLeaderboardView : View() {
    private val selectedSort = mutableState(ParkourLeaderboardSortType.HIGHSCORE)

    private val searchItem = buildItem(Material.BRUSH).named(ParkourMenuContent.searchName)

    private fun sortItem(state: ParkourLeaderboardSortType) =
        buildItem(Material.COMPARATOR)
            .named(ParkourMenuContent.sortName, ParkourMenuContent.sortLore(state))

    private val paginationState: State<Pagination> =
        buildLazyPaginationState { context ->
            parkourStatsFor(context.player.uuid).toMutableList()
        }.elementFactory { context, builder, _, rankedData ->
            val currentSort = selectedSort.get(context)
            builder.withItem(statsItem(rankedData.stats, rankedData.rank, currentSort))
                .onClick { clickContext ->
                    clickContext.playGeneralClickSound()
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
                "OAOPBNOOS"
            )
            .cancelInteractions()
    }

    override fun onFirstRender(render: RenderContext) {
        val pagination = paginationState.get(render)
        selectedSort.set(
            ParkourLeaderboardPreferences.sortingByPlayer(render.player.uuid),
            render
        )

        render.layoutSlot('B', backItem).onClick { context ->
            context.openForPlayer(ParkourOverviewView::class.java)
        }

        render
            .layoutSlot('S')
            .updateOnClick()
            .renderWith { sortItem(selectedSort.get(render)) }
            .onClick { context ->
                context.playGeneralClickSound()

                val nextSort =
                    if (context.isRightClick) {
                        selectedSort.get(render).previous()
                    } else {
                        selectedSort.get(render).next()
                    }
                selectedSort.set(nextSort, render)

                ParkourLeaderboardPreferences.setSorting(
                    context.player.uuid,
                    selectedSort.get(render)
                )

                // The inventory framework does not refresh lazy pagination states reliably; reopening does.
                context.openForPlayer(ParkourLeaderboardView::class.java)
            }
        render.layoutSlot('O', outlineItem)
        render.layoutSlot('A', searchItem).onClick { context ->
            context.playGeneralClickSound()
            context.player.closeInventory()
            context.player.showDialog(searchParkourStatsDialog())
        }

        render
            .layoutSlot('P')
            .updateOnStateChange(paginationState)
            .onRender { slotRender ->
                slotRender.item = if (pagination.canBack()) previousItem else outlineItem
            }
            .onClick { context ->
                pagination.back()
                pagination.update()
                context.playNewPageSound()
            }

        render
            .layoutSlot('N')
            .updateOnStateChange(paginationState)
            .onRender { slotRender ->
                slotRender.item = if (pagination.canAdvance()) nextItem else outlineItem
            }
            .onClick { context ->
                pagination.advance()
                pagination.update()
                context.playNewPageSound()
            }
    }
}

private fun statsItem(stats: ParkourStats, rank: Int, sortType: ParkourLeaderboardSortType) =
    playerHead(stats.playerUuid).named(
        ParkourMenuContent.leaderboardEntryName(stats.playerName),
        ParkourMenuContent.leaderboardEntryLore(stats, rank, sortType)
    )
