package dev.slne.surf.lobby.minestom.parkour.menu

import dev.slne.surf.api.minestom.dialog.search.searchDialog
import dev.slne.surf.api.minestom.inventory.framework.open
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourSearchTexts.appendSearchBody
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourSearchTexts.appendSearchTitle

/** Asks for a player name and shows the leaderboard filtered by it. */
fun searchParkourStatsDialog() = searchDialog(
    title = { appendSearchTitle() },
    searchInput = {},
    body = {
        plainMessage { appendSearchBody() }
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
