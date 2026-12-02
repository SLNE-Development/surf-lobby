package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.minestom.dialog.search.searchDialog
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourSearchTexts
import java.util.*

/** Asks [viewer] for a player name and shows the leaderboard filtered by it. */
fun searchParkourStatsDialog(viewer: UUID) = searchDialog(
    title = { append(ParkourSearchTexts.title(viewer)) },
    searchInput = {
        label = { append(ParkourSearchTexts.inputLabel(viewer)) }
    },
    body = {
        plainMessage { append(ParkourSearchTexts.body(viewer)) }
    },
    searchButton = {
        label = { append(ParkourSearchTexts.searchButton(viewer)) }
        tooltip = { append(ParkourSearchTexts.searchButtonHover(viewer)) }
    },
    cancelButton = {
        label = { append(ParkourSearchTexts.cancelButton(viewer)) }
        tooltip = { append(ParkourSearchTexts.cancelButtonHover(viewer)) }
    },
    onSearch = { player, query ->
        ParkourLeaderboardPreferences.setSearch(player.uuid, query)
        ParkourLeaderboardView.open(player)
    },
    onClose = { player, query ->
        ParkourLeaderboardPreferences.setSearch(player.uuid, query)
        ParkourLeaderboardView.open(player)
    }
)
