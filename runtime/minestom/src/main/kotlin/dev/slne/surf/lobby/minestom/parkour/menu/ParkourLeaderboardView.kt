package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.minestom.builder.buildItem
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardSortType
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuContent
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourMenuTitles
import dev.slne.surf.lobby.core.client.parkour.menu.parkourStatsFor
import dev.slne.surf.lobby.core.client.parkour.menu.playerName
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.component.Pagination
import me.devnatan.inventoryframework.context.RenderContext
import me.devnatan.inventoryframework.state.State
import me.devnatan.inventoryframework.context.OpenContext
import net.kyori.adventure.text.Component
import net.minestom.server.item.Material
import java.util.*

/**
 * The leaderboard of every player's parkour stats, sortable (S) and searchable by name (A).
 */
object ParkourLeaderboardView : View() {
    private val selectedSort = mutableState(ParkourLeaderboardSortType.HIGHSCORE)

    private fun searchItem(viewer: UUID) = buildItem(Material.BRUSH).named(ParkourMenuContent.searchName(viewer))

    private fun sortItem(viewer: UUID, state: ParkourLeaderboardSortType) =
        buildItem(Material.COMPARATOR)
            .named(ParkourMenuContent.sortName(viewer), ParkourMenuContent.sortLore(viewer, state))

    private val paginationState: State<Pagination> =
        buildLazyPaginationState { context ->
            parkourStatsFor(context.player.uuid).toMutableList()
        }.elementFactory { context, builder, _, rankedData ->
            val currentSort = selectedSort.get(context)
            builder.withItem(statsItem(context.player.uuid, rankedData.stats, rankedData.rank, currentSort))
                .onClick { clickContext ->
                    clickContext.playGeneralClickSound()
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
                "OAOPBNOOS"
            )
            .cancelInteractions()
    }

    override fun onOpen(open: OpenContext) {
        open.modifyConfig().title(ParkourMenuTitles.title(open.player.uuid, ParkourMenuTitles.STATISTICS))
    }

    override fun onFirstRender(render: RenderContext) {
        val pagination = paginationState.get(render)
        selectedSort.set(
            ParkourLeaderboardPreferences.sortingByPlayer(render.player.uuid),
            render
        )

        render.layoutSlot('B', backItem(render.player.uuid)).onClick { context ->
            context.openForPlayer(ParkourOverviewView::class.java)
        }

        render
            .layoutSlot('S')
            .updateOnClick()
            .renderWith { sortItem(render.player.uuid, selectedSort.get(render)) }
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
        render.layoutSlot('A', searchItem(render.player.uuid)).onClick { context ->
            context.playGeneralClickSound()
            context.player.closeInventory()
            context.player.showDialog(searchParkourStatsDialog(context.player.uuid))
        }

        render
            .layoutSlot('P')
            .updateOnStateChange(paginationState)
            .onRender { slotRender ->
                slotRender.item = if (pagination.canBack()) previousItem(render.player.uuid) else outlineItem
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
                slotRender.item = if (pagination.canAdvance()) nextItem(render.player.uuid) else outlineItem
            }
            .onClick { context ->
                pagination.advance()
                pagination.update()
                context.playNewPageSound()
            }
    }
}

private fun statsItem(viewer: UUID, stats: ParkourStats, rank: Int, sortType: ParkourLeaderboardSortType) =
    playerHead(stats.playerUuid).named(
        ParkourMenuContent.leaderboardEntryName(viewer, stats.playerName),
        ParkourMenuContent.leaderboardEntryLore(viewer, stats, rank, sortType)
    )
